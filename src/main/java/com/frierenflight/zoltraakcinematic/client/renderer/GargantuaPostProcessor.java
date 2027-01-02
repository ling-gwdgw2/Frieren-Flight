// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.client.renderer;

import com.frierenflight.zoltraakcinematic.ZoltraakCinematicMod;
import com.frierenflight.zoltraakcinematic.api.light.ZoltraakLightBridge;
import com.frierenflight.zoltraakcinematic.client.cinematic.CinematicRigController;
import com.frierenflight.zoltraakcinematic.client.renderer.ZoltraakLevelRenderState.GargantuaSnapshot;
import com.frierenflight.zoltraakcinematic.client.renderer.bridge.IShaderPackBridge;
import com.frierenflight.zoltraakcinematic.config.ZoltraakCinematicClientConfig;
import com.frierenflight.zoltraakcinematic.logic.SpellMath;
import com.frierenflight.zoltraakcinematic.logic.VulkanRenderMath;
import com.mojang.blaze3d.buffers.Std140Builder;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.mojang.renderpearl.api.commands.CommandEncoder;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.device.GpuDevice;
import com.mojang.renderpearl.api.pipeline.CompiledRenderPipeline;
import com.mojang.renderpearl.api.pipeline.RenderPassLayout;
import com.mojang.renderpearl.api.textures.AddressMode;
import com.mojang.renderpearl.api.textures.FilterMode;
import com.mojang.renderpearl.api.textures.GpuSampler;
import com.mojang.renderpearl.api.textures.GpuTexture;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MappableRingBuffer;
import net.minecraft.client.renderer.texture.TextureHandle;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;
import org.joml.Vector3f;
import org.joml.Vector4f;

import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.OptionalDouble;

/**
 * Native MC 26.4 Renderpearl (Vulkan 1.2 &amp; OpenGL fallback) multi-pass HDR black hole post-processor
 * for active Gargantua singularities. Carries ZERO raw OpenGL or {@code GlStateManager} calls:
 * <ol>
 *   <li>Pass 1 ({@code gargantua}): Relativistic volumetric Kerr raymarching into an adaptive
 *       {@link GpuFormat#RGBA16_FLOAT} HDR target (with safe {@link GpuFormat#RGBA8_UNORM} fallback).</li>
 *   <li>Pass 2 ({@code gargantua_bloom_down}): 6-level energy-preserving downsample pyramid backed by
 *       multi-mip ping-pong {@link GpuTexture}s and per-mip {@link GpuTextureView}s.</li>
 *   <li>Pass 3 ({@code gargantua_bloom_up}): 5-level bicubic B-spline + tent upsample pyramid.</li>
 *   <li>Pass 4 ({@code gargantua_composite}): Analytic gravitational lensing, chromatic aberration,
 *       world glow, and filmic tonemapping directly into the main color target.</li>
 * </ol>
 */
public final class GargantuaPostProcessor implements AutoCloseable {

    private static final Identifier NOISE_TEX =
            Identifier.fromNamespaceAndPath(ZoltraakCinematicMod.MODID, "textures/effect/noise_tile.png");

    private static final int BLOOM_LEVELS = VulkanRenderMath.BLOOM_MIP_LEVELS;
    private static final int MAX_HOLES_PER_FRAME = 8;
    private static final int RENDER_TARGET_USAGE =
            GpuTexture.USAGE_COPY_DST
                    | GpuTexture.USAGE_COPY_SRC
                    | GpuTexture.USAGE_TEXTURE_BINDING
                    | GpuTexture.USAGE_RENDER_ATTACHMENT;
    private static final int RING_UBO_USAGE = GpuBuffer.USAGE_UNIFORM | GpuBuffer.USAGE_MAP_WRITE;
    private static final Vector4f CLEAR_BLACK = new Vector4f(0.0f, 0.0f, 0.0f, 1.0f);

    private static final GargantuaPostProcessor INSTANCE = new GargantuaPostProcessor();

    // Allocated Renderpearl samplers (explicitly closed in close())
    private GpuSampler linearClampSampler;
    private GpuSampler nearestDepthSampler;
    private GpuSampler noiseRepeatSampler;

    // Scene copy & optional LDR fallback target (only when main color format != RGBA8_UNORM)
    private int sceneWidth = -1;
    private int sceneHeight = -1;
    private GpuFormat sceneCopyFormat;
    private GpuTexture sceneCopyTex;
    private GpuTextureView sceneCopyView;
    private GpuTexture postTargetTex;
    private GpuTextureView postTargetView;

    // Adaptive HDR target + multi-mip 6-level bloom chain (ping-ponged so src != dst GpuTexture)
    private int hdrWidth = -1;
    private int hdrHeight = -1;
    private int activeBloomLevels = 0;
    private GpuFormat activeHdrFormat = GpuFormat.RGBA16_FLOAT;
    private GpuTexture hdrTex;
    private GpuTextureView hdrView;
    private GpuTexture bloomDownEvenTex;
    private GpuTexture bloomDownOddTex;
    private GpuTexture bloomUpEvenTex;
    private GpuTexture bloomUpOddTex;
    private final GpuTextureView[] bloomDownViews = new GpuTextureView[BLOOM_LEVELS];
    private final GpuTextureView[] bloomUpViews = new GpuTextureView[BLOOM_LEVELS - 1];
    private final int[] mipWidths = new int[BLOOM_LEVELS];
    private final int[] mipHeights = new int[BLOOM_LEVELS];

    // Triple-buffered aligned std140 UBO rings (rotated at most ONCE per frame)
    private int gargantuaUboStride = 0;
    private int bloomUboStride = 0;
    private MappableRingBuffer gargantuaUbo;
    private MappableRingBuffer bloomDownUbo;
    private MappableRingBuffer bloomUpUbo;
    private MappableRingBuffer compositeUbo;

    private boolean bloomOutputCleared = false;
    private boolean loggedErrorOnce = false;

    // Reusable per-frame scratch math objects (zero hot-path allocations)
    private final Matrix4f scratchInvProj = new Matrix4f();
    private final Matrix4f scratchViewRot = new Matrix4f();
    private final Vector3f scratchRelPos = new Vector3f();
    private final Vector3f scratchEyeCenter = new Vector3f();
    private final Vector3f scratchEyeAxis = new Vector3f();
    private final Vector3f scratchEyeDiskU = new Vector3f();
    private final Vector4f scratchCorner = new Vector4f();
    private final int[] scratchBounds = new int[4];
    private final List<GargantuaSnapshot> scratchRenderList = new ArrayList<>(4);

    private GargantuaPostProcessor() {}

    public static GargantuaPostProcessor getInstance() {
        return INSTANCE;
    }

    public static void render(ZoltraakLevelRenderState state, IShaderPackBridge bridge) {
        INSTANCE.renderFrame(state, bridge);
    }

    public static void onWindowResize(int width, int height) {
        INSTANCE.handleResize(width, height);
    }

    public static void onWorldUnload() {
        INSTANCE.handleWorldUnload();
    }

    public static void release() {
        INSTANCE.close();
    }

    private void renderFrame(ZoltraakLevelRenderState state, IShaderPackBridge bridge) {
        if (state == null || state.isShadowPass()) {
            return;
        }
        List<GargantuaSnapshot> snapshots = state.gargantuas();
        if (snapshots == null || snapshots.isEmpty() || !RenderSystem.isOnRenderThread()) {
            return;
        }
        if (bridge != null && bridge.isShadowPass()) {
            return;
        }

        Minecraft mc = Minecraft.getInstance();
        if (mc == null || mc.level == null || mc.gameRenderer == null) {
            return;
        }
        RenderTarget main = mc.gameRenderer.mainRenderTarget();
        if (main == null || main.width <= 0 || main.height <= 0) {
            return;
        }
        GpuTexture mainColorTex = main.getColorTexture();
        GpuTextureView mainColorView = main.getColorTextureView();
        if (mainColorTex == null || mainColorTex.isClosed() || mainColorView == null || mainColorView.isClosed()) {
            return;
        }

        GpuTextureView depthView = bridge != null ? bridge.getSceneDepthTextureView() : null;
        if (depthView == null || depthView.isClosed()) {
            depthView = main.getDepthTextureView();
        }
        if (depthView == null || depthView.isClosed()) {
            return;
        }

        TextureHandle noiseHandle = mc.getTextureManager().getTexture(NOISE_TEX);
        GpuTextureView noiseView = noiseHandle != null ? noiseHandle.textureView() : null;
        if (noiseView == null || noiseView.isClosed()) {
            return;
        }

        GpuDevice device = RenderSystem.tryGetDevice();
        if (device == null) {
            return;
        }

        Matrix4fc projection = state.projectionMatrix();
        Matrix4fc viewRot = state.viewRotationMatrix();
        Vec3 camPos = state.cameraPos();
        if (projection == null || viewRot == null || camPos == null) {
            return;
        }

        int holeStepsCfg = ZoltraakCinematicClientConfig.getHoleSteps();
        float hdrScale = SpellMath.computeGargantuaHdrScale(holeStepsCfg);
        boolean isShaderPack = state.isShaderPackActive() || (bridge != null && bridge.isShaderPackActive());
        boolean configWorldGlow = ZoltraakCinematicClientConfig.isWorldGlowActive(isShaderPack);
        boolean worldGlowActive = !ZoltraakLightBridge.isNativeTerrainLightingActive() && configWorldGlow;
        float diskSizeCfg = ZoltraakCinematicClientConfig.getDiskSize();
        float discScaleUnit = Math.max(0.45f, Math.min(1.80f, diskSizeCfg / 22.0f)) * 1.22f;
        float boundRadiusUnit = Math.max(7.5f, 6.2f * discScaleUnit + 1.5f);

        scratchInvProj.set(projection).invert();
        scratchViewRot.set(viewRot).setTranslation(0.0f, 0.0f, 0.0f);

        // Filter visible singularities, sort back-to-front, and compute peak Act 3 vignette once
        scratchRenderList.clear();
        float maxActiveVignetteCrit = 0.0f;
        for (int i = 0; i < snapshots.size(); i++) {
            GargantuaSnapshot cand = snapshots.get(i);
            if (cand == null) continue;
            float rg = cand.gravitationalRadius();
            float opened = cand.opened();
            float brightness = cand.brightness();
            if (rg < 0.01f || opened <= 0.0005f || brightness <= 0.0f) continue;

            boolean isBlasting = cand.blasting();
            float blastProg = isBlasting ? cand.blastProgress() : 0.0f;
            float crit = cand.criticality();

            scratchRelPos.set(
                    (float) (cand.centerX() - camPos.x),
                    (float) (cand.centerY() - camPos.y),
                    (float) (cand.centerZ() - camPos.z)
            );
            scratchViewRot.transformPosition(scratchRelPos, scratchEyeCenter);

            float uScale = Math.max(rg * 1.65f, 0.05f);
            float sedov = isBlasting ? (float) Math.pow(Math.max(blastProg, 1.0e-4f), 0.54) : 0.0f;
            float shockR = 0.45f + 12.2f * sedov;
            float jetBoundUnit = (isBlasting && blastProg < 0.62f)
                    ? (Mth.lerp((float) Math.pow(Math.clamp(blastProg / 0.20f, 0.0f, 1.0f), 0.42), 2.5f, 24.0f) * 1.25f + 3.0f)
                    : 0.0f;
            float activeBoundUnit = isBlasting
                    ? Math.max(boundRadiusUnit, Math.max(shockR * 1.28f + 4.5f, jetBoundUnit))
                    : boundRadiusUnit;

            boolean hasFullScreenEffect = worldGlowActive
                    || (isBlasting ? (blastProg < 0.045f) : (crit > 0.01f));
            float pass1VisualRadius = activeBoundUnit * uScale * 1.25f;
            int pass1Status = computeProjectedBounds(
                    scratchEyeCenter, pass1VisualRadius, projection, main.width, main.height, scratchBounds
            );
            if (pass1Status < 0 && !hasFullScreenEffect) {
                float bloomVisualRadius = activeBoundUnit * uScale * 2.4f;
                if (computeProjectedBounds(scratchEyeCenter, bloomVisualRadius, projection, main.width, main.height, scratchBounds) < 0) {
                    continue;
                }
            }

            scratchRenderList.add(cand);
            if (!isBlasting && crit > maxActiveVignetteCrit) {
                maxActiveVignetteCrit = crit;
            }
        }

        if (scratchRenderList.isEmpty()) {
            return;
        }

        if (scratchRenderList.size() > 1) {
            scratchRenderList.sort((a, b) -> {
                double da = distSq(a.centerX() - camPos.x, a.centerY() - camPos.y, a.centerZ() - camPos.z);
                double db = distSq(b.centerX() - camPos.x, b.centerY() - camPos.y, b.centerZ() - camPos.z);
                return Double.compare(db, da);
            });
        }

        int holeCount = Math.min(scratchRenderList.size(), MAX_HOLES_PER_FRAME);
        boolean usedGargantuaUbo = false;
        boolean usedBloomDownUbo = false;
        boolean usedBloomUpUbo = false;
        boolean usedCompositeUbo = false;

        try {
            ensureResources(device, main.width, main.height, mainColorTex.getFormat(), hdrScale);

            RenderPassLayout hdrLayout = (activeHdrFormat == GpuFormat.RGBA16_FLOAT)
                    ? ZoltraakRenderPipelines.HDR_COLOR_ONLY
                    : ZoltraakRenderPipelines.LDR_COLOR_ONLY;
            RenderPassLayout ldrLayout = ZoltraakRenderPipelines.LDR_COLOR_ONLY;

            CompiledRenderPipeline rayPipe = ZoltraakRenderPipelines.getCompiled(ZoltraakRenderPipelines.GARGANTUA, hdrLayout);
            CompiledRenderPipeline downPipe = ZoltraakRenderPipelines.getCompiled(ZoltraakRenderPipelines.GARGANTUA_BLOOM_DOWN, hdrLayout);
            CompiledRenderPipeline upPipe = ZoltraakRenderPipelines.getCompiled(ZoltraakRenderPipelines.GARGANTUA_BLOOM_UP, hdrLayout);
            CompiledRenderPipeline compPipe = ZoltraakRenderPipelines.getCompiled(ZoltraakRenderPipelines.GARGANTUA_COMPOSITE, ldrLayout);
            if (rayPipe == null || downPipe == null || upPipe == null || compPipe == null) {
                return;
            }

            CommandEncoder encoder = device.createCommandEncoder();
            boolean directToMain = (mainColorTex.getFormat() == GpuFormat.RGBA8_UNORM);
            GpuTextureView compositeTargetView = directToMain ? mainColorView : postTargetView;
            if (compositeTargetView == null || compositeTargetView.isClosed()) {
                return;
            }

            boolean lensingEnabled = ZoltraakCinematicClientConfig.isLightBendingEnabled();
            boolean chromaticEnabled = ZoltraakCinematicClientConfig.isColorFringeEnabled();
            float lensMult = !lensingEnabled ? 0.0f : (chromaticEnabled ? 2.0f : 1.0f);
            float cinematicWeight = CinematicRigController.isPlaying()
                    ? CinematicRigController.rigWeight()
                    : 0.0f;
            float timeSec = ((state.gameTime() % 72000L) + state.partialTick()) / 20.0f;
            float holeSteps = (float) holeStepsCfg;
            float rayGlowFlag = configWorldGlow ? 1.0f : 0.0f;
            float worldGlowFlag = worldGlowActive ? 1.0f : 0.0f;
            float lensFlareFlag = ZoltraakCinematicClientConfig.isLensFlaresEnabled() ? 1.0f : 0.0f;
            float glowConfigMult = ZoltraakCinematicClientConfig.getGargantuaGlow();

            for (int holeIdx = 0; holeIdx < holeCount; holeIdx++) {
                GargantuaSnapshot hole = scratchRenderList.get(holeIdx);
                float rg = hole.gravitationalRadius();
                float opened = hole.opened();
                float brightness = hole.brightness();
                boolean isBlasting = hole.blasting();
                float blastProg = isBlasting ? hole.blastProgress() : 0.0f;
                float crit = hole.criticality();
                float critAndBlast = isBlasting ? (1.005f + 0.995f * blastProg) : Math.min(0.998f, crit);
                float swallowed = (float) Math.min(Math.max(0, hole.swallowedCount()), 10);
                float effectiveBrightness = brightness * glowConfigMult;

                scratchRelPos.set(
                        (float) (hole.centerX() - camPos.x),
                        (float) (hole.centerY() - camPos.y),
                        (float) (hole.centerZ() - camPos.z)
                );
                scratchViewRot.transformPosition(scratchRelPos, scratchEyeCenter);

                // Spin axis and disk tangent vector in eye space
                float ax = hole.axisX();
                float ay = hole.axisY();
                float az = hole.axisZ();
                float axisLen = (float) Math.sqrt(ax * ax + ay * ay + az * az);
                if (axisLen > 1.0e-5f) {
                    ax /= axisLen;
                    ay /= axisLen;
                    az /= axisLen;
                } else {
                    ax = 0.0f;
                    ay = 1.0f;
                    az = 0.0f;
                }
                scratchEyeAxis.set(ax, ay, az);
                scratchViewRot.transformDirection(scratchEyeAxis).normalize();

                // Cross axis with (0,1,0) or (1,0,0) for orthogonal disk tangent DiskU
                float tx;
                float ty;
                float tz;
                if (Math.abs(ay) < 0.99f) {
                    tx = -az;
                    ty = 0.0f;
                    tz = ax;
                } else {
                    tx = 0.0f;
                    ty = az;
                    tz = -ay;
                }
                scratchEyeDiskU.set(tx, ty, tz).normalize();
                scratchViewRot.transformDirection(scratchEyeDiskU).normalize();

                // Compute projected screen bounds for Pass 1 raymarch optimization
                float uScale = Math.max(rg * 1.65f, 0.05f);
                float sedov = isBlasting ? (float) Math.pow(Math.max(blastProg, 1.0e-4f), 0.54) : 0.0f;
                float shockR = 0.45f + 12.2f * sedov;
                float jetBoundUnit = (isBlasting && blastProg < 0.62f)
                        ? (Mth.lerp((float) Math.pow(Math.clamp(blastProg / 0.20f, 0.0f, 1.0f), 0.42), 2.5f, 24.0f) * 1.25f + 3.0f)
                        : 0.0f;
                float activeBoundUnit = isBlasting
                        ? Math.max(boundRadiusUnit, Math.max(shockR * 1.28f + 4.5f, jetBoundUnit))
                        : boundRadiusUnit;

                boolean usePass1Scissor = false;
                int px0 = 0;
                int py0 = 0;
                int px1 = main.width;
                int py1 = main.height;
                int pass1Status = computeProjectedBounds(
                        scratchEyeCenter, activeBoundUnit * uScale * 1.25f, projection, main.width, main.height, scratchBounds
                );
                if (pass1Status < 0) {
                    usePass1Scissor = true;
                    px0 = 0;
                    py0 = 0;
                    px1 = 0;
                    py1 = 0;
                } else if (pass1Status == 1) {
                    usePass1Scissor = true;
                    px0 = scratchBounds[0];
                    py0 = scratchBounds[1];
                    px1 = scratchBounds[2];
                    py1 = scratchBounds[3];
                }

                int hdrPx0 = 0;
                int hdrPy0 = 0;
                int hdrPx1 = hdrWidth;
                int hdrPy1 = hdrHeight;
                if (usePass1Scissor) {
                    if (px1 <= px0 || py1 <= py0) {
                        hdrPx0 = 0;
                        hdrPy0 = 0;
                        hdrPx1 = 0;
                        hdrPy1 = 0;
                    } else {
                        float sx = (float) hdrWidth / (float) main.width;
                        float sy = (float) hdrHeight / (float) main.height;
                        hdrPx0 = Math.clamp((int) Math.floor(px0 * sx) - 2, 0, hdrWidth);
                        hdrPy0 = Math.clamp((int) Math.floor(py0 * sy) - 2, 0, hdrHeight);
                        hdrPx1 = Math.clamp((int) Math.ceil(px1 * sx) + 2, 0, hdrWidth);
                        hdrPy1 = Math.clamp((int) Math.ceil(py1 * sy) + 2, 0, hdrHeight);
                    }
                }

                boolean runPass1 = !usePass1Scissor || (hdrPx1 > hdrPx0 && hdrPy1 > hdrPy0);

                // =========================================================================
                // PASS 1: Relativistic Volumetric Raymarching -> hdrTex
                // =========================================================================
                if (runPass1) {
                    GpuBufferSlice raySlice = gargantuaUbo.currentBuffer().slice(
                            (long) holeIdx * gargantuaUboStride, VulkanRenderMath.UBO_GARGANTUA_BYTES);
                    try (GpuBufferSlice.MappedView mapped = raySlice.map(false, true)) {
                        Std140Builder.intoBuffer(mapped.data())
                                .putMat4f(scratchInvProj)
                                .putVec4(scratchEyeCenter.x, scratchEyeCenter.y, scratchEyeCenter.z, rg)
                                .putVec4(scratchEyeAxis.x, scratchEyeAxis.y, scratchEyeAxis.z, lensMult)
                                .putVec4(opened, critAndBlast, timeSec, swallowed)
                                .putVec4(rayGlowFlag, diskSizeCfg, holeSteps, effectiveBrightness)
                                .putVec4(scratchEyeDiskU.x, scratchEyeDiskU.y, scratchEyeDiskU.z, cinematicWeight);
                    }
                    usedGargantuaUbo = true;

                    Optional<org.joml.Vector4fc> clearOpt = usePass1Scissor ? Optional.of(CLEAR_BLACK) : Optional.empty();
                    try (RenderPass pass = encoder.createRenderPass(
                            () -> "zoltraak_gargantua_ray", hdrLayout, hdrView, clearOpt)) {
                        pass.setPipeline(rayPipe);
                        if (usePass1Scissor) {
                            pass.enableScissor(hdrPx0, hdrPy0, hdrPx1 - hdrPx0, hdrPy1 - hdrPy0);
                        }
                        pass.setUniform("GargantuaParams", raySlice);
                        pass.setUniform("DepthSampler", depthView, nearestDepthSampler);
                        pass.setUniform("NoiseSampler", noiseView, noiseRepeatSampler);
                        pass.draw(3, 1, 0, 0);
                    }

                    // =========================================================================
                    // PASS 2: 6-Level HDR Bloom Mip Downsample & Gaussian Blur Pyramid
                    // =========================================================================
                    long downBaseOffset = (long) holeIdx * BLOOM_LEVELS * bloomUboStride;
                    GpuBufferSlice downBlock = bloomDownUbo.currentBuffer().slice(
                            downBaseOffset, (long) activeBloomLevels * bloomUboStride);
                    try (GpuBufferSlice.MappedView mapped = downBlock.map(false, true)) {
                        ByteBuffer buf = mapped.data();
                        for (int lvl = 0; lvl < activeBloomLevels; lvl++) {
                            int srcW = (lvl == 0) ? hdrWidth : mipWidths[lvl - 1];
                            int srcH = (lvl == 0) ? hdrHeight : mipHeights[lvl - 1];
                            buf.position(lvl * bloomUboStride);
                            Std140Builder.intoBuffer(buf)
                                    .putVec4(1.0f / srcW, 1.0f / srcH, (float) lvl, 1.0f + lvl * 0.15f);
                        }
                    }
                    usedBloomDownUbo = true;

                    for (int lvl = 0; lvl < activeBloomLevels; lvl++) {
                        GpuTextureView srcView = (lvl == 0) ? hdrView : bloomDownViews[lvl - 1];
                        GpuBufferSlice lvlSlice = bloomDownUbo.currentBuffer().slice(
                                downBaseOffset + (long) lvl * bloomUboStride,
                                VulkanRenderMath.UBO_GARGANTUA_BLOOM_DOWN_BYTES);
                        try (RenderPass pass = encoder.createRenderPass(
                                () -> "zoltraak_gargantua_bloom_down", hdrLayout, bloomDownViews[lvl], Optional.empty())) {
                            pass.setPipeline(downPipe);
                            pass.setUniform("BloomDownParams", lvlSlice);
                            pass.setUniform("SourceSampler", srcView, linearClampSampler);
                            pass.draw(3, 1, 0, 0);
                        }
                    }

                    // =========================================================================
                    // PASS 3: 5-Level Bicubic B-Spline + Tent Filter Bloom Upsample Pyramid
                    // =========================================================================
                    if (activeBloomLevels >= 2) {
                        int upLevels = activeBloomLevels - 1;
                        long upBaseOffset = (long) holeIdx * (BLOOM_LEVELS - 1) * bloomUboStride;
                        GpuBufferSlice upBlock = bloomUpUbo.currentBuffer().slice(
                                upBaseOffset, (long) upLevels * bloomUboStride);
                        try (GpuBufferSlice.MappedView mapped = upBlock.map(false, true)) {
                            ByteBuffer buf = mapped.data();
                            for (int lvl = 0; lvl < upLevels; lvl++) {
                                float highW = VulkanRenderMath.BLOOM_OCTAVE_WEIGHTS[lvl];
                                float lowW = (lvl == upLevels - 1)
                                        ? VulkanRenderMath.BLOOM_OCTAVE_WEIGHTS[lvl + 1]
                                        : 1.0f;
                                int lowWRes = mipWidths[lvl + 1];
                                int lowHRes = mipHeights[lvl + 1];
                                buf.position(lvl * bloomUboStride);
                                Std140Builder.intoBuffer(buf)
                                        .putVec4(1.0f / lowWRes, 1.0f / lowHRes, highW, lowW);
                            }
                        }
                        usedBloomUpUbo = true;

                        for (int lvl = upLevels - 1; lvl >= 0; lvl--) {
                            GpuTextureView lowView = (lvl == upLevels - 1)
                                    ? bloomDownViews[lvl + 1]
                                    : bloomUpViews[lvl + 1];
                            GpuBufferSlice lvlSlice = bloomUpUbo.currentBuffer().slice(
                                    upBaseOffset + (long) lvl * bloomUboStride,
                                    VulkanRenderMath.UBO_GARGANTUA_BLOOM_UP_BYTES);
                            try (RenderPass pass = encoder.createRenderPass(
                                    () -> "zoltraak_gargantua_bloom_up", hdrLayout, bloomUpViews[lvl], Optional.empty())) {
                                pass.setPipeline(upPipe);
                                pass.setUniform("BloomUpParams", lvlSlice);
                                pass.setUniform("HighMipSampler", bloomDownViews[lvl], linearClampSampler);
                                pass.setUniform("LowMipSampler", lowView, linearClampSampler);
                                pass.draw(3, 1, 0, 0);
                            }
                        }
                    }
                    bloomOutputCleared = false;
                } else {
                    // Singularity off-screen: clear HDR & bloom output once so fullscreen vignette/world glow runs cleanly
                    if (!bloomOutputCleared) {
                        encoder.clearColorTexture(hdrTex, CLEAR_BLACK);
                        GpuTexture bloomOutTex = (activeBloomLevels >= 2) ? bloomUpEvenTex : bloomDownEvenTex;
                        if (bloomOutTex != null && !bloomOutTex.isClosed()) {
                            encoder.clearColorTexture(bloomOutTex, CLEAR_BLACK);
                        }
                        bloomOutputCleared = true;
                    }
                }

                // =========================================================================
                // PASS 4: Analytic Lensing, World Glow & Filmic Composite (Always Fullscreen)
                // =========================================================================
                encoder.copyTextureToTexture(mainColorTex, sceneCopyTex, 0, 0, 0, 0, 0, main.width, main.height);

                float vignetteCrit = (holeIdx == holeCount - 1) ? maxActiveVignetteCrit : 0.0f;
                GpuBufferSlice compSlice = compositeUbo.currentBuffer().slice(
                        (long) holeIdx * gargantuaUboStride, VulkanRenderMath.UBO_GARGANTUA_COMPOSITE_BYTES);
                try (GpuBufferSlice.MappedView mapped = compSlice.map(false, true)) {
                    Std140Builder.intoBuffer(mapped.data())
                            .putMat4f(scratchInvProj)
                            .putVec4(scratchEyeCenter.x, scratchEyeCenter.y, scratchEyeCenter.z, rg)
                            .putVec4(scratchEyeAxis.x, scratchEyeAxis.y, scratchEyeAxis.z, lensMult)
                            .putVec4(opened, critAndBlast, vignetteCrit, swallowed)
                            .putVec4(worldGlowFlag, diskSizeCfg, lensFlareFlag, effectiveBrightness)
                            .putVec4(scratchEyeDiskU.x, scratchEyeDiskU.y, scratchEyeDiskU.z, cinematicWeight);
                }
                usedCompositeUbo = true;

                GpuTextureView bloomFinalView = (activeBloomLevels >= 2) ? bloomUpViews[0] : bloomDownViews[0];
                try (RenderPass pass = encoder.createRenderPass(
                        () -> "zoltraak_gargantua_composite", ldrLayout, compositeTargetView, Optional.empty())) {
                    pass.setPipeline(compPipe);
                    pass.setUniform("GargantuaCompositeParams", compSlice);
                    pass.setUniform("SceneSampler", sceneCopyView, linearClampSampler);
                    pass.setUniform("DepthSampler", depthView, nearestDepthSampler);
                    pass.setUniform("HdrSampler", hdrView, linearClampSampler);
                    pass.setUniform("BloomSampler", bloomFinalView, linearClampSampler);
                    pass.draw(3, 1, 0, 0);
                }

                if (!directToMain && postTargetTex != null && !postTargetTex.isClosed()) {
                    encoder.copyTextureToTexture(postTargetTex, mainColorTex, 0, 0, 0, 0, 0, main.width, main.height);
                }
            }
        } catch (Throwable t) {
            if (!loggedErrorOnce) {
                loggedErrorOnce = true;
                System.err.println("[ZoltraakCinematic] Gargantua Renderpearl post-processing error: " + t.getMessage());
                t.printStackTrace();
            }
        } finally {
            // Rotate each used triple-buffered UBO ring AT MOST ONCE per frame
            if (usedGargantuaUbo && gargantuaUbo != null) gargantuaUbo.rotate();
            if (usedBloomDownUbo && bloomDownUbo != null) bloomDownUbo.rotate();
            if (usedBloomUpUbo && bloomUpUbo != null) bloomUpUbo.rotate();
            if (usedCompositeUbo && compositeUbo != null) compositeUbo.rotate();
        }
    }

    private void ensureResources(GpuDevice device, int width, int height, GpuFormat mainColorFormat, float hdrScale) {
        ensureSamplersAndUbos(device);

        // Scene copy & optional LDR fallback target
        GpuFormat desiredSceneFormat = mainColorFormat != null ? mainColorFormat : GpuFormat.RGBA8_UNORM;
        boolean needFallbackPost = (desiredSceneFormat != GpuFormat.RGBA8_UNORM);
        if (sceneCopyTex == null || sceneCopyTex.isClosed()
                || sceneWidth != width || sceneHeight != height
                || sceneCopyFormat != desiredSceneFormat
                || (needFallbackPost && (postTargetTex == null || postTargetTex.isClosed()))) {
            destroySceneTargets();
            sceneWidth = width;
            sceneHeight = height;
            sceneCopyFormat = desiredSceneFormat;
            sceneCopyTex = device.createTexture(
                    () -> "zoltraak_gargantua_scene_copy", RENDER_TARGET_USAGE, desiredSceneFormat, width, height, 1, 1);
            sceneCopyView = device.createTextureView(sceneCopyTex);
            if (needFallbackPost) {
                postTargetTex = device.createTexture(
                        () -> "zoltraak_gargantua_post_ldr", RENDER_TARGET_USAGE, GpuFormat.RGBA8_UNORM, width, height, 1, 1);
                postTargetView = device.createTextureView(postTargetTex);
            }
        }

        int targetHdrW = SpellMath.computeScaledDimension(width, hdrScale);
        int targetHdrH = SpellMath.computeScaledDimension(height, hdrScale);
        if (hdrTex == null || hdrTex.isClosed() || hdrWidth != targetHdrW || hdrHeight != targetHdrH) {
            allocateHdrAndBloomChain(device, targetHdrW, targetHdrH);
        }
    }

    private void ensureSamplersAndUbos(GpuDevice device) {
        if (linearClampSampler == null || linearClampSampler.isClosed()) {
            linearClampSampler = device.createSampler(
                    AddressMode.CLAMP_TO_EDGE, AddressMode.CLAMP_TO_EDGE,
                    FilterMode.LINEAR, FilterMode.LINEAR, 1, OptionalDouble.empty());
        }
        if (nearestDepthSampler == null || nearestDepthSampler.isClosed()) {
            nearestDepthSampler = device.createSampler(
                    AddressMode.CLAMP_TO_EDGE, AddressMode.CLAMP_TO_EDGE,
                    FilterMode.NEAREST, FilterMode.NEAREST, 1, OptionalDouble.empty());
        }
        if (noiseRepeatSampler == null || noiseRepeatSampler.isClosed()) {
            noiseRepeatSampler = device.createSampler(
                    AddressMode.REPEAT, AddressMode.REPEAT,
                    FilterMode.LINEAR, FilterMode.LINEAR, 1, OptionalDouble.empty());
        }

        if (gargantuaUbo == null) {
            int minAlign = device.getDeviceInfo().limits().minUniformOffsetAlignment();
            gargantuaUboStride = VulkanRenderMath.alignUniformBufferOffset(VulkanRenderMath.UBO_GARGANTUA_BYTES, minAlign);
            bloomUboStride = VulkanRenderMath.alignUniformBufferOffset(VulkanRenderMath.UBO_GARGANTUA_BLOOM_DOWN_BYTES, minAlign);

            gargantuaUbo = new MappableRingBuffer(
                    () -> "zoltraak_gargantua_params", RING_UBO_USAGE, MAX_HOLES_PER_FRAME * gargantuaUboStride);
            bloomDownUbo = new MappableRingBuffer(
                    () -> "zoltraak_gargantua_bloom_down", RING_UBO_USAGE, MAX_HOLES_PER_FRAME * BLOOM_LEVELS * bloomUboStride);
            bloomUpUbo = new MappableRingBuffer(
                    () -> "zoltraak_gargantua_bloom_up", RING_UBO_USAGE, MAX_HOLES_PER_FRAME * (BLOOM_LEVELS - 1) * bloomUboStride);
            compositeUbo = new MappableRingBuffer(
                    () -> "zoltraak_gargantua_composite", RING_UBO_USAGE, MAX_HOLES_PER_FRAME * gargantuaUboStride);
        }
    }

    private void allocateHdrAndBloomChain(GpuDevice device, int targetHdrW, int targetHdrH) {
        destroyHdrTargets();
        try {
            allocateHdrTargetsWithFormat(device, targetHdrW, targetHdrH, GpuFormat.RGBA16_FLOAT);
            activeHdrFormat = GpuFormat.RGBA16_FLOAT;
        } catch (RuntimeException ex) {
            destroyHdrTargets();
            allocateHdrTargetsWithFormat(device, targetHdrW, targetHdrH, GpuFormat.RGBA8_UNORM);
            activeHdrFormat = GpuFormat.RGBA8_UNORM;
        }
    }

    private void allocateHdrTargetsWithFormat(GpuDevice device, int targetHdrW, int targetHdrH, GpuFormat format) {
        hdrWidth = targetHdrW;
        hdrHeight = targetHdrH;

        hdrTex = device.createTexture(
                () -> "zoltraak_gargantua_hdr", RENDER_TARGET_USAGE, format, targetHdrW, targetHdrH, 1, 1);
        hdrView = device.createTextureView(hdrTex);

        int bloomBaseW = VulkanRenderMath.bloomMipDimension(targetHdrW, 0);
        int bloomBaseH = VulkanRenderMath.bloomMipDimension(targetHdrH, 0);
        activeBloomLevels = VulkanRenderMath.clampBloomMipCount(bloomBaseW, bloomBaseH, BLOOM_LEVELS);
        for (int lvl = 0; lvl < BLOOM_LEVELS; lvl++) {
            mipWidths[lvl] = VulkanRenderMath.bloomMipDimension(targetHdrW, lvl);
            mipHeights[lvl] = VulkanRenderMath.bloomMipDimension(targetHdrH, lvl);
        }

        // Ping-pong multi-mip textures guarantee sampled texture != attachment texture on every RenderPass
        bloomDownEvenTex = device.createTexture(
                () -> "zoltraak_gargantua_bloom_down_even", RENDER_TARGET_USAGE, format,
                bloomBaseW, bloomBaseH, 1, activeBloomLevels);
        if (activeBloomLevels >= 2) {
            bloomDownOddTex = device.createTexture(
                    () -> "zoltraak_gargantua_bloom_down_odd", RENDER_TARGET_USAGE, format,
                    bloomBaseW, bloomBaseH, 1, activeBloomLevels);
            bloomUpEvenTex = device.createTexture(
                    () -> "zoltraak_gargantua_bloom_up_even", RENDER_TARGET_USAGE, format,
                    bloomBaseW, bloomBaseH, 1, activeBloomLevels);
        }
        if (activeBloomLevels >= 3) {
            bloomUpOddTex = device.createTexture(
                    () -> "zoltraak_gargantua_bloom_up_odd", RENDER_TARGET_USAGE, format,
                    bloomBaseW, bloomBaseH, 1, activeBloomLevels);
        }

        for (int mip = 0; mip < activeBloomLevels; mip++) {
            GpuTexture downOwner = ((mip & 1) == 0) ? bloomDownEvenTex : bloomDownOddTex;
            bloomDownViews[mip] = device.createTextureView(downOwner, mip, 1);
            if (mip < activeBloomLevels - 1) {
                GpuTexture upOwner = ((mip & 1) == 0) ? bloomUpEvenTex : bloomUpOddTex;
                bloomUpViews[mip] = device.createTextureView(upOwner, mip, 1);
            }
        }
        bloomOutputCleared = false;
    }

    private int computeProjectedBounds(
            Vector3f eyeCenter, float radius, Matrix4fc projection, int width, int height, int[] outBounds
    ) {
        if (eyeCenter.z - radius >= -0.25f) {
            return -1;
        }
        if (eyeCenter.z + radius >= -0.25f) {
            return 0;
        }

        float minX = Float.POSITIVE_INFINITY;
        float maxX = Float.NEGATIVE_INFINITY;
        float minY = Float.POSITIVE_INFINITY;
        float maxY = Float.NEGATIVE_INFINITY;

        for (int sx = -1; sx <= 1; sx += 2) {
            float cx = eyeCenter.x + sx * radius;
            for (int sy = -1; sy <= 1; sy += 2) {
                float cy = eyeCenter.y + sy * radius;
                for (int sz = -1; sz <= 1; sz += 2) {
                    scratchCorner.set(cx, cy, eyeCenter.z + sz * radius, 1.0f);
                    projection.transform(scratchCorner);
                    if (scratchCorner.w <= 1.0e-4f) {
                        return 0;
                    }
                    float nx = scratchCorner.x / scratchCorner.w;
                    float ny = scratchCorner.y / scratchCorner.w;
                    if (nx < minX) minX = nx;
                    if (nx > maxX) maxX = nx;
                    if (ny < minY) minY = ny;
                    if (ny > maxY) maxY = ny;
                }
            }
        }

        if (maxX < -1.0f || minX > 1.0f || maxY < -1.0f || minY > 1.0f) {
            return -1;
        }

        int px0 = Math.clamp((int) Math.floor(((minX + 1.0f) * 0.5f) * width) - 24, 0, width);
        int py0 = Math.clamp((int) Math.floor(((minY + 1.0f) * 0.5f) * height) - 24, 0, height);
        int px1 = Math.clamp((int) Math.ceil(((maxX + 1.0f) * 0.5f) * width) + 24, 0, width);
        int py1 = Math.clamp((int) Math.ceil(((maxY + 1.0f) * 0.5f) * height) + 24, 0, height);
        if (px1 <= px0 || py1 <= py0) {
            return -1;
        }

        outBounds[0] = px0;
        outBounds[1] = py0;
        outBounds[2] = px1;
        outBounds[3] = py1;
        return 1;
    }

    private static double distSq(double dx, double dy, double dz) {
        return dx * dx + dy * dy + dz * dz;
    }

    private void handleResize(int width, int height) {
        if (width != sceneWidth || height != sceneHeight) {
            destroySceneTargets();
            destroyHdrTargets();
        }
    }

    private void handleWorldUnload() {
        bloomOutputCleared = false;
        loggedErrorOnce = false;
        scratchRenderList.clear();
    }

    private void destroySceneTargets() {
        if (sceneCopyView != null) {
            if (!sceneCopyView.isClosed()) sceneCopyView.close();
            sceneCopyView = null;
        }
        if (sceneCopyTex != null) {
            if (!sceneCopyTex.isClosed()) sceneCopyTex.close();
            sceneCopyTex = null;
        }
        if (postTargetView != null) {
            if (!postTargetView.isClosed()) postTargetView.close();
            postTargetView = null;
        }
        if (postTargetTex != null) {
            if (!postTargetTex.isClosed()) postTargetTex.close();
            postTargetTex = null;
        }
        sceneWidth = -1;
        sceneHeight = -1;
        sceneCopyFormat = null;
    }

    private void destroyHdrTargets() {
        bloomOutputCleared = false;
        for (int i = 0; i < BLOOM_LEVELS; i++) {
            if (bloomDownViews[i] != null) {
                if (!bloomDownViews[i].isClosed()) bloomDownViews[i].close();
                bloomDownViews[i] = null;
            }
            if (i < BLOOM_LEVELS - 1 && bloomUpViews[i] != null) {
                if (!bloomUpViews[i].isClosed()) bloomUpViews[i].close();
                bloomUpViews[i] = null;
            }
        }
        if (hdrView != null) {
            if (!hdrView.isClosed()) hdrView.close();
            hdrView = null;
        }
        if (bloomUpOddTex != null) {
            if (!bloomUpOddTex.isClosed()) bloomUpOddTex.close();
            bloomUpOddTex = null;
        }
        if (bloomUpEvenTex != null) {
            if (!bloomUpEvenTex.isClosed()) bloomUpEvenTex.close();
            bloomUpEvenTex = null;
        }
        if (bloomDownOddTex != null) {
            if (!bloomDownOddTex.isClosed()) bloomDownOddTex.close();
            bloomDownOddTex = null;
        }
        if (bloomDownEvenTex != null) {
            if (!bloomDownEvenTex.isClosed()) bloomDownEvenTex.close();
            bloomDownEvenTex = null;
        }
        if (hdrTex != null) {
            if (!hdrTex.isClosed()) hdrTex.close();
            hdrTex = null;
        }
        hdrWidth = -1;
        hdrHeight = -1;
        activeBloomLevels = 0;
    }

    @Override
    public void close() {
        loggedErrorOnce = false;
        scratchRenderList.clear();
        destroyHdrTargets();
        destroySceneTargets();

        if (gargantuaUbo != null) {
            gargantuaUbo.close();
            gargantuaUbo = null;
        }
        if (bloomDownUbo != null) {
            bloomDownUbo.close();
            bloomDownUbo = null;
        }
        if (bloomUpUbo != null) {
            bloomUpUbo.close();
            bloomUpUbo = null;
        }
        if (compositeUbo != null) {
            compositeUbo.close();
            compositeUbo = null;
        }
        if (linearClampSampler != null) {
            if (!linearClampSampler.isClosed()) linearClampSampler.close();
            linearClampSampler = null;
        }
        if (nearestDepthSampler != null) {
            if (!nearestDepthSampler.isClosed()) nearestDepthSampler.close();
            nearestDepthSampler = null;
        }
        if (noiseRepeatSampler != null) {
            if (!noiseRepeatSampler.isClosed()) noiseRepeatSampler.close();
            noiseRepeatSampler = null;
        }
    }
}
