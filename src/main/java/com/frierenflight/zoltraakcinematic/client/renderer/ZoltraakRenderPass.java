// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.client.renderer;

import com.frierenflight.zoltraakcinematic.ZoltraakCinematicMod;
import com.frierenflight.zoltraakcinematic.client.compat.ZoltraakArcaneLightCompat;
import com.frierenflight.zoltraakcinematic.client.renderer.bridge.IShaderPackBridge;
import com.frierenflight.zoltraakcinematic.client.renderer.bridge.ShaderPackBridgeManager;
import com.frierenflight.zoltraakcinematic.config.ZoltraakCinematicClientConfig;
import com.frierenflight.zoltraakcinematic.entity.IZoltraakVisualEntity;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.mojang.renderpearl.api.commands.CommandEncoder;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.device.GpuDevice;
import com.mojang.renderpearl.api.pipeline.CompiledRenderPipeline;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import com.mojang.renderpearl.api.textures.FilterMode;
import com.mojang.renderpearl.api.textures.GpuSampler;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.oit.OitStage;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureHandle;
import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.resources.Identifier;
import net.neoforged.neoforge.client.event.ExtractLevelRenderStateEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;
import org.joml.Vector4f;
import org.joml.Vector4fc;
import org.jspecify.annotations.Nullable;
import org.lwjgl.system.MemoryStack;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Pure MC 26.4 Renderpearl render pass orchestrator (ZERO raw OpenGL / ZERO GlStateManager / ZERO live Entity refs).
 *
 * <p>Lifecycle per frame:</p>
 * <ol>
 *   <li>{@link #onRenderFramePre}: resets frame draw queues &amp; flags.</li>
 *   <li>{@link #onExtractLevelRenderState}: extracts an immutable, entity-free {@link ZoltraakLevelRenderState}
 *       snapshot and attaches it to {@code LevelRenderState} via {@link ZoltraakLevelRenderState#KEY}.</li>
 *   <li>{@link #onRenderLevelStageAfterWeather}: runs registered Iris Phase-1 emissive callbacks inside MC's active
 *       world {@link RenderPass} when a shaderpack is active.</li>
 *   <li>{@link #onRenderLevelStageOitTranslucent}: runs registered OIT-aware translucent stage callbacks.</li>
 *   <li>{@link #onRenderLevelStageAfterLevel}: orchestrates in strict depth/compositing order:
 *       (a) {@link GargantuaPostProcessor#render},
 *       (b) deferred Renderpearl world geometry replay (supporting all 9 Tier-2 push-constant pipelines &amp; Tier-1 pipelines),
 *       (c) {@link ExplosionPostProcessor#render},
 *       (d) {@link ZoltraakImpactPostProcessor#render}.</li>
 * </ol>
 */
public final class ZoltraakRenderPass implements AutoCloseable {

    public static final Identifier PROXY_TEX = ZoltraakCinematicMod.id("textures/spell/zoltraak_glow.png");

    /**
     * Immutable, entity-free deferred world geometry draw command executed inside a Renderpearl
     * {@link RenderPass} targeting {@link ZoltraakRenderPipelines#WORLD_COLOR_DEPTH}.
     * Supports BOTH Tier-1 standard pipelines and Tier-2 push-constant pipelines ({@code <= 128B}).
     */
    public record ExtractedDraw(
            RenderPipeline pipeline,
            byte[] vertexData,
            int vertexCount,
            @Nullable byte[] pushConstants,
            Matrix4f modelViewMatrix,
            Vector4f colorModulator,
            @Nullable Identifier sampler0,
            @Nullable Identifier sampler1,
            @Nullable Identifier sampler2,
            boolean bindOverlaySampler1,
            boolean bindLightmapSampler2
    ) {
        public ExtractedDraw {
            if (pipeline == null) {
                throw new IllegalArgumentException("ExtractedDraw pipeline must not be null");
            }
            if (vertexData == null || vertexData.length == 0 || vertexCount <= 0) {
                throw new IllegalArgumentException("ExtractedDraw requires non-empty vertex data");
            }
            if (pushConstants != null && pushConstants.length > 128) {
                throw new IllegalArgumentException("Push constants exceed Vulkan 128B minimum guarantee: " + pushConstants.length);
            }
            modelViewMatrix = modelViewMatrix != null ? new Matrix4f(modelViewMatrix) : new Matrix4f();
            colorModulator = colorModulator != null ? new Vector4f(colorModulator) : new Vector4f(1.0f, 1.0f, 1.0f, 1.0f);
        }
    }

    /** Callback executed during {@link RenderLevelStageEvent.AfterWeather} with the active world {@link RenderPass}. */
    @FunctionalInterface
    public interface WeatherStageCallback {
        void render(ZoltraakLevelRenderState state, RenderPass renderPass, Matrix4fc modelViewMatrix);
    }

    /** Callback executed during {@link RenderLevelStageEvent.OitTranslucent} with the active {@link OitStage}. */
    @FunctionalInterface
    public interface OitStageCallback {
        void render(ZoltraakLevelRenderState state, OitStage oitStage, RenderPass renderPass, Matrix4fc modelViewMatrix);
    }

    private static final ZoltraakRenderPass INSTANCE = new ZoltraakRenderPass();

    private static final List<ExtractedDraw> DEFERRED_DRAWS = new ArrayList<>(64);
    private static final List<WeatherStageCallback> WEATHER_CALLBACKS = new CopyOnWriteArrayList<>();
    private static final List<OitStageCallback> OIT_CALLBACKS = new CopyOnWriteArrayList<>();

    private static volatile ZoltraakLevelRenderState latestState;
    private static boolean framePostExecuted;
    private static boolean replaying;
    private static boolean loggedErrorOnce;

    private ByteBuffer vertexUploadScratch;

    private ZoltraakRenderPass() {}

    public static ZoltraakRenderPass instance() {
        return INSTANCE;
    }

    public static boolean isReplaying() {
        return replaying;
    }

    @Nullable
    public static ZoltraakLevelRenderState getLatestState() {
        return latestState;
    }

    public static float getSpellBloomScale(@Nullable IZoltraakVisualEntity visual) {
        if (visual == null) {
            return 1.0f;
        }
        return switch (visual.mode()) {
            case LARGE -> ZoltraakCinematicClientConfig.getGreatZoltraakGlow();
            case RAPID -> ZoltraakCinematicClientConfig.getBarrageGlow();
            default -> ZoltraakCinematicClientConfig.getZoltraakGlow();
        };
    }

    public static void registerWeatherStageCallback(WeatherStageCallback callback) {
        if (callback != null && !WEATHER_CALLBACKS.contains(callback)) {
            WEATHER_CALLBACKS.add(callback);
        }
    }

    public static void unregisterWeatherStageCallback(WeatherStageCallback callback) {
        if (callback != null) {
            WEATHER_CALLBACKS.remove(callback);
        }
    }

    public static void registerOitStageCallback(OitStageCallback callback) {
        if (callback != null && !OIT_CALLBACKS.contains(callback)) {
            OIT_CALLBACKS.add(callback);
        }
    }

    public static void unregisterOitStageCallback(OitStageCallback callback) {
        if (callback != null) {
            OIT_CALLBACKS.remove(callback);
        }
    }

    /** Enqueues an immutable entity-free draw command for deferred Renderpearl execution in {@code AfterLevel}. */
    public static void submitDeferredDraw(ExtractedDraw draw) {
        if (draw == null || ShaderPackBridgeManager.isShadowPass()) {
            return;
        }
        DEFERRED_DRAWS.add(draw);
    }

    /** Convenience overload copying vertex &amp; optional push-constant bytes into an immutable {@link ExtractedDraw}. */
    public static void submitDeferredDraw(
            RenderPipeline pipeline,
            ByteBuffer vertexBytes,
            int vertexCount,
            @Nullable ByteBuffer pushConstants,
            Matrix4fc modelViewMatrix,
            Vector4fc colorModulator,
            @Nullable Identifier sampler0
    ) {
        if (pipeline == null || vertexBytes == null || vertexCount <= 0 || ShaderPackBridgeManager.isShadowPass()) {
            return;
        }
        byte[] vbCopy = copyRemainingBytes(vertexBytes);
        if (vbCopy.length == 0) {
            return;
        }
        byte[] pcCopy = pushConstants != null ? copyRemainingBytes(pushConstants) : null;
        DEFERRED_DRAWS.add(new ExtractedDraw(
                pipeline, vbCopy, vertexCount, pcCopy,
                new Matrix4f(modelViewMatrix),
                colorModulator != null ? new Vector4f(colorModulator) : new Vector4f(1.0f, 1.0f, 1.0f, 1.0f),
                sampler0, null, null, false, false
        ));
    }

    /** Convenience overload for {@code mirror_clone} and entity-format Tier-2 draws needing Sampler0 + Overlay + Lightmap. */
    public static void submitDeferredEntityDraw(
            RenderPipeline pipeline,
            ByteBuffer vertexBytes,
            int vertexCount,
            @Nullable ByteBuffer pushConstants,
            Matrix4fc modelViewMatrix,
            Vector4fc colorModulator,
            Identifier diffuseTexture
    ) {
        if (pipeline == null || vertexBytes == null || vertexCount <= 0 || ShaderPackBridgeManager.isShadowPass()) {
            return;
        }
        byte[] vbCopy = copyRemainingBytes(vertexBytes);
        if (vbCopy.length == 0) {
            return;
        }
        byte[] pcCopy = pushConstants != null ? copyRemainingBytes(pushConstants) : null;
        DEFERRED_DRAWS.add(new ExtractedDraw(
                pipeline, vbCopy, vertexCount, pcCopy,
                new Matrix4f(modelViewMatrix),
                colorModulator != null ? new Vector4f(colorModulator) : new Vector4f(1.0f, 1.0f, 1.0f, 1.0f),
                diffuseTexture, null, null, true, true
        ));
    }

    // =========================================================================
    // NeoForge 26.4 Event Handlers (wired by ZoltraakClientMod)
    // =========================================================================
    public static void onRenderFramePre(RenderFrameEvent.Pre event) {
        DEFERRED_DRAWS.clear();
        framePostExecuted = false;
        replaying = false;
    }

    public static void onExtractLevelRenderState(ExtractLevelRenderStateEvent event) {
        Minecraft mc = Minecraft.getInstance();
        float partial = event.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        IShaderPackBridge bridge = ShaderPackBridgeManager.get();
        ZoltraakLevelRenderState state = ZoltraakLevelRenderState.extract(
                mc,
                event.getLevel(),
                event.getCamera(),
                event.getRenderState(),
                partial,
                bridge
        );
        event.getRenderState().setRenderData(ZoltraakLevelRenderState.KEY, state);
        latestState = state;
    }

    public static void onRenderLevelStageAfterWeather(RenderLevelStageEvent.AfterWeather event) {
        IShaderPackBridge bridge = ShaderPackBridgeManager.get();
        if (bridge.isShadowPass() || WEATHER_CALLBACKS.isEmpty()) {
            return;
        }
        ZoltraakLevelRenderState state = event.getLevelRenderState().getRenderData(ZoltraakLevelRenderState.KEY);
        if (state == null) {
            state = latestState;
        }
        if (state == null) {
            return;
        }
        RenderPass pass = event.getRenderPass();
        if (pass == null) {
            return;
        }
        for (WeatherStageCallback cb : WEATHER_CALLBACKS) {
            cb.render(state, pass, event.getModelViewMatrix());
        }
    }

    public static void onRenderLevelStageOitTranslucent(RenderLevelStageEvent.OitTranslucent event) {
        IShaderPackBridge bridge = ShaderPackBridgeManager.get();
        if (bridge.isShadowPass() || OIT_CALLBACKS.isEmpty()) {
            return;
        }
        ZoltraakLevelRenderState state = event.getLevelRenderState().getRenderData(ZoltraakLevelRenderState.KEY);
        if (state == null) {
            state = latestState;
        }
        if (state == null) {
            return;
        }
        RenderPass pass = event.getRenderPass();
        if (pass == null) {
            return;
        }
        for (OitStageCallback cb : OIT_CALLBACKS) {
            cb.render(state, event.getOitStage(), pass, event.getModelViewMatrix());
        }
    }

    public static void onRenderLevelStageAfterLevel(RenderLevelStageEvent.AfterLevel event) {
        IShaderPackBridge bridge = ShaderPackBridgeManager.get();
        if (bridge.isShadowPass() || framePostExecuted) {
            return;
        }
        framePostExecuted = true;

        ZoltraakLevelRenderState state = event.getLevelRenderState().getRenderData(ZoltraakLevelRenderState.KEY);
        if (state == null) {
            state = latestState;
        }
        if (state == null) {
            DEFERRED_DRAWS.clear();
            return;
        }

        try {
            // 1. Gargantua HDR raymarch + 6-mip bloom + gravitational lensing composite BEFORE foreground spells
            if (!state.gargantuas().isEmpty()) {
                GargantuaPostProcessor.render(state, bridge);
            }

            // 2. Deferred world geometry replay (Tier-1 & Tier-2 push-constant RenderPipelines)
            if (!DEFERRED_DRAWS.isEmpty()) {
                INSTANCE.flushDeferredDraws(Minecraft.getInstance());
            }

            // 3. Explosion Magic fullscreen post-process (firelight, sky eclipse, shockwave refraction)
            if (state.primaryExplosion() != null) {
                ExplosionPostProcessor.render(state, bridge);
            }

            // 4. Unified Zoltraak World-Light, Volumetric Bloom & Sakuga Impact Frame post-process
            ZoltraakImpactPostProcessor.render(state, bridge);
        } catch (Throwable t) {
            logErrorOnce("Renderpearl AfterLevel pass failed", t);
        } finally {
            DEFERRED_DRAWS.clear();
            replaying = false;
        }
    }

    /** Replays all enqueued entity-free {@link ExtractedDraw} commands on main target (Color + Depth). */
    private void flushDeferredDraws(@Nullable Minecraft mc) {
        if (mc == null || mc.gameRenderer == null || DEFERRED_DRAWS.isEmpty()) {
            return;
        }
        GpuDevice device = RenderSystem.tryGetDevice();
        RenderTarget main = mc.gameRenderer.mainRenderTarget();
        if (device == null || main == null) {
            return;
        }
        GpuTextureView colorView = main.getColorTextureView();
        GpuTextureView depthView = main.getDepthTextureView();
        if (colorView == null || colorView.isClosed() || depthView == null || depthView.isClosed()) {
            return;
        }

        TextureManager textureManager = mc.getTextureManager();
        OverlayTexture overlayTex = mc.gameRenderer.overlayTexture();
        GpuTextureView lightmapView = mc.gameRenderer.levelLightmap();
        GpuSampler clampLinear = RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR);
        GpuSampler clampNearest = RenderSystem.getSamplerCache().getClampToEdge(FilterMode.NEAREST);

        CommandEncoder encoder = device.createCommandEncoder();
        replaying = true;
        try (RenderPass pass = encoder.createRenderPass(
                () -> "Zoltraak Deferred World Geometry",
                ZoltraakRenderPipelines.WORLD_COLOR_DEPTH,
                colorView,
                Optional.empty(),
                depthView,
                OptionalDouble.empty()
        )) {
            RenderSystem.bindDefaultUniforms(pass);

            for (ExtractedDraw draw : DEFERRED_DRAWS) {
                RenderPipeline pipeline = draw.pipeline();
                CompiledRenderPipeline compiled = ZoltraakRenderPipelines.getCompiled(
                        pipeline, ZoltraakRenderPipelines.WORLD_COLOR_DEPTH
                );
                if (compiled == null || compiled.isClosed()) {
                    continue;
                }

                ByteBuffer scratch = ensureVertexScratch(draw.vertexData().length);
                scratch.clear();
                scratch.put(draw.vertexData());
                scratch.flip();
                GpuBufferSlice vertexSlice = encoder.transientMemory().uploadGpu(
                        scratch, 16L, GpuBuffer.USAGE_VERTEX
                );
                GpuBufferSlice dynamicTransform = RenderSystem.getDynamicUniforms()
                        .writeTransform(draw.modelViewMatrix(), draw.colorModulator());

                pass.setPipeline(compiled);
                RenderSystem.bindDefaultUniforms(pass);
                pass.setUniform("DynamicTransforms", dynamicTransform);

                bindOptionalSampler(pass, textureManager, "Sampler0", draw.sampler0());
                if (draw.bindOverlaySampler1() && overlayTex != null) {
                    GpuTextureView ovView = overlayTex.getTextureView();
                    if (ovView != null && !ovView.isClosed()) {
                        pass.setUniform("Sampler1", ovView, clampNearest);
                    }
                } else {
                    bindOptionalSampler(pass, textureManager, "Sampler1", draw.sampler1());
                }
                if (draw.bindLightmapSampler2() && lightmapView != null && !lightmapView.isClosed()) {
                    pass.setUniform("Sampler2", lightmapView, clampLinear);
                } else {
                    bindOptionalSampler(pass, textureManager, "Sampler2", draw.sampler2());
                }

                int requiredPc = pipeline.pushConstantSize();
                if (requiredPc > 0) {
                    byte[] pcBytes = draw.pushConstants();
                    if (pcBytes == null || pcBytes.length < requiredPc) {
                        continue;
                    }
                    try (MemoryStack stack = MemoryStack.stackPush()) {
                        ByteBuffer pcBuf = stack.malloc(requiredPc);
                        pcBuf.put(pcBytes, 0, requiredPc).flip();
                        pass.pushConstants(pcBuf);
                    }
                }

                pass.setVertexBuffer(0, vertexSlice);
                PrimitiveTopology topology = pipeline.getPrimitiveTopology();
                if (topology == PrimitiveTopology.QUADS) {
                    int indexCount = topology.indexCount(draw.vertexCount());
                    if (indexCount > 0) {
                        RenderSystem.AutoStorageIndexBuffer seqIdx = RenderSystem.getSequentialBuffer(topology);
                        pass.setIndexBuffer(seqIdx.getBuffer(indexCount), seqIdx.type());
                        pass.drawIndexed(0, indexCount, 0, 1, 0);
                    }
                } else {
                    pass.draw(draw.vertexCount(), 1, 0, 0);
                }
            }
        } finally {
            replaying = false;
        }
    }

    private static void bindOptionalSampler(
            RenderPass pass,
            TextureManager textureManager,
            String uniformName,
            @Nullable Identifier textureId
    ) {
        if (textureId == null || textureManager == null) {
            return;
        }
        TextureHandle handle = textureManager.getTexture(textureId);
        if (handle != null && handle.textureView() != null && !handle.textureView().isClosed()) {
            pass.setUniform(uniformName, handle.textureView(), handle.sampler());
        }
    }

    private ByteBuffer ensureVertexScratch(int minBytes) {
        if (vertexUploadScratch == null || vertexUploadScratch.capacity() < minBytes) {
            int alloc = Math.max(65536, Integer.highestOneBit(Math.max(1, minBytes - 1)) << 1);
            vertexUploadScratch = ByteBuffer.allocateDirect(alloc).order(ByteOrder.nativeOrder());
        }
        return vertexUploadScratch;
    }

    private static byte[] copyRemainingBytes(ByteBuffer buffer) {
        int remaining = buffer.remaining();
        if (remaining <= 0) {
            return new byte[0];
        }
        byte[] copy = new byte[remaining];
        ByteBuffer dup = buffer.duplicate();
        dup.get(copy);
        return copy;
    }

    // =========================================================================
    // Resize, World Unload & Shutdown Resource Cleanup
    // =========================================================================
    public static void onWindowResize(int width, int height) {
        if (width <= 0 || height <= 0) {
            return;
        }
        GargantuaPostProcessor.onWindowResize(width, height);
        ExplosionPostProcessor.onWindowResize(width, height);
        ZoltraakImpactPostProcessor.onWindowResize(width, height);
    }

    public static void onWorldUnload() {
        DEFERRED_DRAWS.clear();
        latestState = null;
        framePostExecuted = false;
        replaying = false;
        GargantuaPostProcessor.onWorldUnload();
        ExplosionPostProcessor.onWorldUnload();
        ZoltraakImpactPostProcessor.onWorldUnload();
    }

    public static void release() {
        INSTANCE.close();
    }

    @Override
    public void close() {
        DEFERRED_DRAWS.clear();
        latestState = null;
        framePostExecuted = false;
        replaying = false;
        vertexUploadScratch = null;
        GargantuaPostProcessor.release();
        ExplosionPostProcessor.release();
        ZoltraakImpactPostProcessor.release();
        ZoltraakRenderTypes.clearCaches();
        ZoltraakArcaneLightCompat.detachIfAttached();
        ShaderPackBridgeManager.reset();
    }

    private static void logErrorOnce(String context, Throwable t) {
        if (loggedErrorOnce) {
            return;
        }
        loggedErrorOnce = true;
        System.err.println("[ZoltraakCinematic] " + context + ": " + t.getClass().getSimpleName() + ": " + t.getMessage());
    }
}
