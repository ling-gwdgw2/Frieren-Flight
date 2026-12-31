// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.client.renderer;

import com.frierenflight.zoltraakcinematic.ZoltraakCinematicMod;
import com.frierenflight.zoltraakcinematic.client.cinematic.CinematicRigController;
import com.frierenflight.zoltraakcinematic.config.ZoltraakCinematicClientConfig;
import com.frierenflight.zoltraakcinematic.entity.ZoltraakChargeCircleEntity;
import com.frierenflight.zoltraakcinematic.entity.ZoltraakMode;
import com.frierenflight.zoltraakcinematic.logic.SpellMath;
import com.frierenflight.zoltraakcinematic.logic.ZoltraakChargeMath;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexSorting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Matrix4fStack;
import org.joml.Vector3f;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * MC 26.4-Ready deferred renderer for {@link ZoltraakChargeCircleEntity} (Hold-RMB Convergent Zoltraak).
 *
 * <ul>
 *   <li><b>Zero raw OpenGL</b>: routes exclusively through {@link ProceduralMagicCircleEmitter},
 *       {@link ZoltraakRenderTypes}, and {@link ZoltraakRenderPass}.</li>
 *   <li><b>Immutable Pre-Split {@code RenderState}</b>: extracts {@link ChargeCircleRenderState} once
 *       per frame; {@link DeferredChargeDraw} holds zero {@link ZoltraakChargeCircleEntity} references.</li>
 *   <li><b>Iris/Oculus Dual-Pass</b>: Phase 1 ({@code AFTER_WEATHER}) emits scaled HDR bloom proxies;
 *       Phase 2 ({@code AFTER_LEVEL}) composites the growing 3D Procedural SDF magic circle stack,
 *       tier-unlocked harmonic outer rings, inward mana convergence spirals, focal singularity,
 *       and tactile firing recoil shockwave rings.</li>
 * </ul>
 */
public final class ZoltraakChargeCircleRenderer extends EntityRenderer<ZoltraakChargeCircleEntity> {

    private static final ResourceLocation TEX_FALLBACK =
            ResourceLocation.fromNamespaceAndPath(ZoltraakCinematicMod.MODID, "textures/spell/zoltraak_magic_circle.png");

    private static final Map<Integer, DeferredChargeDraw> DEFERRED_DRAWS = new LinkedHashMap<>();

    public record ChargeCircleRenderState(
            Vec3 origin,
            Vec3 dir,
            Vec3 entityPos,
            double radius,
            float chargeRatio,
            float disperseProg,
            float ageTicks,
            float recoilAge,
            boolean corrupted,
            boolean isLocalFirstPerson,
            ZoltraakRenderPass.FirstPersonCircleView fpCircle
    ) {}

    public record DeferredChargeDraw(
            ZoltraakChargeCircleRenderer renderer,
            ChargeCircleRenderState state,
            PoseStack pose,
            Matrix4f modelView,
            Matrix4f projection
    ) {}

    public ZoltraakChargeCircleRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.shadowRadius = 0.0f;
    }

    @Override
    public ResourceLocation getTextureLocation(ZoltraakChargeCircleEntity entity) {
        return TEX_FALLBACK;
    }

    @Override
    public boolean shouldRender(ZoltraakChargeCircleEntity entity, Frustum frustum, double camX, double camY, double camZ) {
        return entity.shouldRender(camX, camY, camZ);
    }

    public static boolean hasDeferredDraw() {
        return !DEFERRED_DRAWS.isEmpty();
    }

    public static void clearDeferred() {
        DEFERRED_DRAWS.clear();
    }

    public static void renderIrisPhase1(MultiBufferSource.BufferSource bufferSource, Matrix4fStack modelViewStack) {
        if (DEFERRED_DRAWS.isEmpty()) {
            return;
        }
        float bloomScale = ZoltraakCinematicClientConfig.getZoltraakGlow();
        if (bloomScale <= 0.004f) {
            return;
        }
        for (DeferredChargeDraw draw : DEFERRED_DRAWS.values()) {
            modelViewStack.set(draw.modelView);
            RenderSystem.applyModelViewMatrix();
            RenderSystem.setProjectionMatrix(draw.projection, VertexSorting.DISTANCE_TO_ORIGIN);
            ZoltraakRenderPass.renderIrisScaled(bufferSource, bloomScale,
                    () -> draw.renderer.emitIrisBloomProxy(draw.state, draw.pose, bufferSource));
        }
    }

    public static void renderDeferred(MultiBufferSource.BufferSource bufferSource, Matrix4fStack modelViewStack) {
        if (DEFERRED_DRAWS.isEmpty()) {
            return;
        }
        for (DeferredChargeDraw draw : DEFERRED_DRAWS.values()) {
            modelViewStack.set(draw.modelView);
            RenderSystem.applyModelViewMatrix();
            RenderSystem.setProjectionMatrix(draw.projection, VertexSorting.DISTANCE_TO_ORIGIN);
            draw.renderer.draw(draw.state, draw.pose, bufferSource);
        }
        DEFERRED_DRAWS.clear();
    }

    public ChargeCircleRenderState extractState(ZoltraakChargeCircleEntity entity, float partialTick) {
        float ageTicks = (float) entity.tickCount + partialTick;
        float chargeRatio = entity.getSmoothedChargeRatio(partialTick);
        float visualRatio = entity.getVisualChargeRatio(partialTick);
        float disperseProg = entity.getDisperseProgress(partialTick);
        boolean corrupted = entity.isCorrupted();

        int recoilTick = entity.getRecoilTick();
        float recoilAge = recoilTick >= 0 ? (ageTicks - (float) recoilTick) : -1.0f;

        Vec3 origin = entity.getVisualOrigin(partialTick);
        Vec3 dir = entity.getVisualDirection(partialTick);
        if (dir.lengthSqr() < 1.0e-6) {
            dir = new Vec3(0.0, 0.0, 1.0);
        } else {
            dir = dir.normalize();
        }

        double baseRadius = ZoltraakChargeMath.computeCircleRadius(visualRatio, corrupted);
        // Exact Regular Zoltraak MADHOUSE 4-tick elastic pop-in (0 -> 110% -> 100%) & crisp 2.2-tick release kick
        float snapScale = ageTicks < 4.2f
                ? SpellMath.animeCircleSnapScale(ageTicks, 18.0f)
                : 1.0f;
        float recoilKick = (recoilAge >= 0.0f && recoilAge < 2.2f)
                ? 1.0f + 0.06f * (float) Math.sin((recoilAge / 2.2f) * Math.PI)
                : 1.0f;
        double radius = baseRadius * snapScale * recoilKick;

        Minecraft mc = Minecraft.getInstance();
        boolean isLocalFirst = mc.player != null
                && entity.getOwnerId() == mc.player.getId()
                && mc.getCameraEntity() == mc.player
                && mc.options.getCameraType().isFirstPerson()
                && !CinematicRigController.isPlaying();
        ZoltraakRenderPass.FirstPersonCircleView fpCircle = isLocalFirst
                ? ZoltraakRenderPass.FirstPersonCircleView.resolveForOwner(entity.getOwnerId(), 48.0)
                : ZoltraakRenderPass.FirstPersonCircleView.INACTIVE;

        if (isLocalFirst && fpCircle.reduceVisuals()) {
            radius *= Math.min(0.88d, fpCircle.radiusScale() * 1.15d);
        }

        return new ChargeCircleRenderState(
                origin,
                dir,
                entity.getPosition(partialTick),
                radius,
                chargeRatio,
                disperseProg,
                ageTicks,
                recoilAge,
                corrupted,
                isLocalFirst,
                fpCircle
        );
    }

    @Override
    public void render(
            ZoltraakChargeCircleEntity entity,
            float yaw,
            float partialTick,
            PoseStack poseStack,
            MultiBufferSource bufferSource,
            int packedLight
    ) {
        com.frierenflight.zoltraakcinematic.client.ZoltraakCinematicClientEvents.registerClientChargeCircle(entity);
        if (entity.isInvisible() || ShaderCompatibility.isShadowPass()) {
            return;
        }
        if (ZoltraakCinematicClientConfig.getZoltraakGlow() <= 0.004f) {
            return;
        }
        ChargeCircleRenderState state = extractState(entity, partialTick);
        if (ZoltraakRenderPass.shouldDefer()) {
            PoseStack copy = new PoseStack();
            copy.last().pose().set(poseStack.last().pose());
            copy.last().normal().set(poseStack.last().normal());
            DEFERRED_DRAWS.put(entity.getId(), new DeferredChargeDraw(
                    this,
                    state,
                    copy,
                    new Matrix4f(RenderSystem.getModelViewMatrix()),
                    new Matrix4f(RenderSystem.getProjectionMatrix())
            ));
            return;
        }
        draw(state, poseStack, bufferSource);
    }

    private static float computeStageT(ChargeCircleRenderState state) {
        if (state.disperseProg() > 0.001f) {
            return 0.86f + 0.14f * Mth.clamp(state.disperseProg(), 0.0f, 1.0f);
        }
        // Exact Regular Zoltraak discharge circuitWave + firePulse + crest recoil (8.0t)
        if (state.recoilAge() >= 0.0f && state.recoilAge() < 8.0f) {
            return 0.75f + Mth.clamp(state.recoilAge() / 8.0f, 0.0f, 1.0f) * 0.11f;
        }
        // Exact Regular Zoltraak MADHOUSE opening & lock-in ring pace (matches singleStageT(age, 18, -1) tick-for-tick):
        //   0.0..4.2t  -> 0.00..0.48 (360-deg rune sweep, medallion cascade, gothic star unfold)
        //   4.2..13.4t -> 0.48..0.66 (crisp expanding Lock-In Pulse Ring across 0.44..0.58)
        //   13.4t+     -> 0.66..0.75 (calm luminous hold rising smoothly into preFireSurge at 5.0s MAX)
        float age = state.ageTicks();
        if (age < 4.2f) {
            return Mth.clamp(age / 4.2f, 0.0f, 1.0f) * 0.48f;
        }
        if (age < 13.4f) {
            return 0.48f + Mth.clamp((age - 4.2f) / 9.2f, 0.0f, 1.0f) * 0.18f;
        }
        return 0.66f + 0.09f * Mth.clamp(state.chargeRatio(), 0.0f, 1.0f);
    }

    private static float computeBaseAlpha(ChargeCircleRenderState state) {
        float intro = Mth.clamp(state.ageTicks() / 1.5f, 0.0f, 1.0f);
        float disperseFade = 1.0f - smooth01(state.disperseProg());
        return Mth.clamp(intro * disperseFade, 0.0f, 1.0f);
    }

    private static double computeSpinRot(ChargeCircleRenderState state) {
        // Strictly monotonic MADHOUSE snap-in whip -> calm majestic drift (identical to standard Zoltraak,
        // zero speed kink at 5.0s and zero backward angle jump when LMB resets chargeRatio to 0).
        return SpellMath.animeCircleSnapRotation(state.ageTicks()) / 0.38d;
    }

    private void draw(ChargeCircleRenderState state, PoseStack pose, MultiBufferSource buffers) {
        float baseAlpha = computeBaseAlpha(state);
        if (baseAlpha <= 0.003f || state.radius() <= 0.02) {
            return;
        }

        Vec3 origin = state.origin();
        Vec3 dir = state.dir();
        Vec3 u = dir.cross(new Vec3(0.0, 1.0, 0.0));
        u = u.lengthSqr() < 0.01 ? new Vec3(1.0, 0.0, 0.0) : u.normalize();
        Vec3 v = u.cross(dir).normalize();

        Vec3 offset = origin.subtract(state.entityPos());
        pose.pushPose();
        pose.translate(offset.x, offset.y, offset.z);
        Matrix4f mat = pose.last().pose();

        Vec3 camera = this.entityRenderDispatcher.camera.getPosition().subtract(origin);
        Vec3 camRight = new Vec3(new Vector3f(1.0F, 0.0F, 0.0F).rotate(this.entityRenderDispatcher.cameraOrientation()));
        Vec3 camUp = new Vec3(new Vector3f(0.0F, 1.0F, 0.0F).rotate(this.entityRenderDispatcher.cameraOrientation()));

        Vec3 primaryCenter = dir.scale(0.03);
        Vec3 side = dir.cross(camera.subtract(primaryCenter));
        side = side.lengthSqr() < 1.0E-4 ? u : side.normalize();

        boolean black = state.corrupted();
        float stageT = computeStageT(state);
        double rot = computeSpinRot(state);
        boolean viewedFromBehind = camera.subtract(primaryCenter).dot(dir) < 0.0;
        float drawnCircleAlpha = baseAlpha * (state.isLocalFirstPerson() ? state.fpCircle().phase2CircleAlphaScale() : 1.0f);
        boolean firingFlash = state.recoilAge() >= 0.0f && state.recoilAge() < 8.0f;
        float charge = smooth01(state.ageTicks() / 14.0f);
        // Calm, rock-steady full-size circle (zero prolonged charging jitter); brief opening focal collapse matches Regular Zoltraak.
        // Energy condensation (focal core + inward spirals) intensifies visibly across 0..5.0s inside the steady full-size circle.
        float ratio = state.chargeRatio();
        float collapseTremor = (!firingFlash && state.disperseProg() <= 0.001f && state.ageTicks() < 18.0f)
                ? SpellMath.animeAnticipationTremor(state.ageTicks(), 18.0f)
                : 0.0f;
        float circleEquivScale = 1.15f + 0.70f * ratio;
        float focalScale = 0.85f + 0.85f * ratio;

        // 1. Single Coplanar 3D Procedural SDF Magic Circle (identical aesthetic & opening cadence to Regular Zoltraak)
        if (drawnCircleAlpha > 0.002f) {
            RenderType circleType = black ? ZoltraakRenderTypes.BLACK_CIRCLE : ZoltraakRenderTypes.ZOL_CIRCLE;
            VertexConsumer circleVc = buffers.getBuffer(circleType);
            ProceduralMagicCircleEmitter.emit3DStack(
                    circleVc, mat, primaryCenter, dir, u, v,
                    state.radius(), rot, stageT, drawnCircleAlpha, black,
                    state.isLocalFirstPerson(), false, state.fpCircle(), viewedFromBehind
            );
            flush(buffers, circleType);
        }

        // 2. Exact Regular Zoltraak Condensing Focal Pinpoint (charging) -> Flush Circular Aperture Bloom (firing)
        double muzzleSizeScale = state.isLocalFirstPerson() ? state.fpCircle().phase2MuzzleSizeScale() : 1.0;
        float muzzle = firingFlash
                ? Math.max((float) Math.exp(-state.recoilAge() * 0.30d), 0.55f * (1.0f - smooth01(state.recoilAge() / 8.0f)))
                : (black ? charge * (0.85f + 0.25f * collapseTremor) : charge * (0.55f + 0.25f * collapseTremor));
        muzzle *= baseAlpha * (state.isLocalFirstPerson() ? state.fpCircle().phase2MuzzleAlphaScale() : 1.0f);
        if (muzzle > 0.003f && muzzleSizeScale > 0.01) {
            double size = (0.17 + charge * (black ? 0.35 : 0.34)
                    + (firingFlash ? (black ? 0.56 : 0.54) * Math.exp(-state.recoilAge() * 0.24d) : 0.0))
                    * muzzleSizeScale * focalScale;
            boolean lensFlares = ZoltraakCinematicClientConfig.isLensFlaresEnabled();

            VertexConsumer addGlow = buffers.getBuffer(ZoltraakRenderTypes.ZOL_GLOW);
            if (black) {
                if (firingFlash) {
                    quad(addGlow, mat, primaryCenter, camRight.scale(size * 2.15), camUp.scale(size * 2.15),
                            0.153F, 0.310F, 0.522F, muzzle * 0.42F);
                    quad(addGlow, mat, primaryCenter.add(dir.scale(0.035)), camRight.scale(size * 1.05), camUp.scale(size * 1.05),
                            0.502F, 0.447F, 0.820F, muzzle * 0.70F);
                    if (lensFlares) {
                        quad(addGlow, mat, primaryCenter.add(dir.scale(0.04)), camRight.scale(size * 3.1), camUp.scale(size * 0.12),
                                0.718F, 0.922F, 0.976F, muzzle * 0.78F);
                        quad(addGlow, mat, primaryCenter.add(dir.scale(0.04)), camRight.scale(size * 0.09), camUp.scale(size * 1.8),
                                0.502F, 0.447F, 0.820F, muzzle * 0.58F);
                    }
                } else {
                    float pinch = 1.0f - 0.30f * collapseTremor;
                    Vec3 focalPos = primaryCenter.add(dir.scale(0.025));
                    quad(addGlow, mat, focalPos, camRight.scale(size * 0.92 * pinch), camUp.scale(size * 0.92 * pinch),
                            0.412F, 0.482F, 0.757F, muzzle * (0.54F + 0.28F * collapseTremor));
                    if (lensFlares && charge > 0.22f) {
                        double glintLen = size * (1.02 + 0.92 * collapseTremor);
                        double glintW = size * (0.090 - 0.028 * collapseTremor);
                        float glintA = muzzle * (0.42F + 0.46F * collapseTremor);
                        quad(addGlow, mat, focalPos.add(dir.scale(0.008)), camRight.scale(glintLen), camUp.scale(glintW),
                                0.718F, 0.922F, 0.976F, glintA);
                        quad(addGlow, mat, focalPos.add(dir.scale(0.008)), camRight.scale(glintW), camUp.scale(glintLen * 0.84),
                                0.502F, 0.447F, 0.820F, glintA * 0.82F);
                    }
                }
            } else {
                if (firingFlash) {
                    // Exact Regular Zoltraak flush circular aperture bloom lying flat on the magic circle plane
                    quad(addGlow, mat, primaryCenter, u.scale(size * 0.92), v.scale(size * 0.92),
                            0.306F, 0.431F, 0.949F, muzzle * 0.36F);
                    quad(addGlow, mat, primaryCenter.add(dir.scale(0.04)), u.scale(size * 0.50), v.scale(size * 0.50),
                            0.960F, 0.990F, 1.000F, muzzle * 0.64F);
                } else {
                    float pinch = 1.0f - 0.34f * collapseTremor;
                    Vec3 focalPos = primaryCenter.add(dir.scale(0.025));
                    quad(addGlow, mat, focalPos, camRight.scale(size * 0.84 * pinch), camUp.scale(size * 0.84 * pinch),
                            0.369F, 0.560F, 0.960F, muzzle * (0.44F + 0.26F * collapseTremor));
                    quad(addGlow, mat, focalPos.add(dir.scale(0.01)), camRight.scale(size * 0.40 * pinch), camUp.scale(size * 0.40 * pinch),
                            0.960F, 0.990F, 1.000F, muzzle * (0.74F + 0.24F * collapseTremor));
                    if (lensFlares && charge > 0.22f) {
                        double glintLen = size * (0.92 + 0.90 * collapseTremor);
                        double glintW = size * (0.088 - 0.028 * collapseTremor);
                        float glintA = muzzle * (0.36F + 0.50F * collapseTremor);
                        quad(addGlow, mat, focalPos.add(dir.scale(0.015)), camRight.scale(glintLen), camUp.scale(glintW),
                                0.698F, 0.886F, 1.000F, glintA);
                        quad(addGlow, mat, focalPos.add(dir.scale(0.015)), camRight.scale(glintW), camUp.scale(glintLen * 0.82),
                                1.000F, 0.992F, 0.941F, glintA * 0.88F);
                    }
                }
            }
            flush(buffers, ZoltraakRenderTypes.ZOL_GLOW);

            if (black) {
                VertexConsumer darkCoreGlow = buffers.getBuffer(ZoltraakRenderTypes.BLACK_GLOW);
                if (firingFlash) {
                    quad(darkCoreGlow, mat, primaryCenter.add(dir.scale(0.055)),
                            camRight.scale(size * 0.60), camUp.scale(size * 0.60),
                            0.020F, 0.012F, 0.039F, muzzle * 0.95F);
                } else {
                    float pinch = 1.0f - 0.28f * collapseTremor;
                    quad(darkCoreGlow, mat, primaryCenter.add(dir.scale(0.04)),
                            camRight.scale(size * 0.42 * pinch), camUp.scale(size * 0.42 * pinch),
                            0.020F, 0.012F, 0.039F, muzzle * (0.82F + 0.16F * collapseTremor));
                }
                flush(buffers, ZoltraakRenderTypes.BLACK_GLOW);
            }
        }

        // 3. Exact Regular Zoltraak Rim Sparks, Drifting Motes, & Circle-Scaled Inward Mana Convergence Spirals
        VertexConsumer lines = buffers.getBuffer(ZoltraakRenderTypes.LIGHT);

        if (drawnCircleAlpha > 0.002f) {
            ProceduralMagicCircleEmitter.emitFloatingSparks(
                    lines, mat, primaryCenter, dir, u, v, side,
                    state.radius(), state.ageTicks(), stageT, drawnCircleAlpha, black, state.fpCircle()
            );
        }

        if (state.disperseProg() <= 0.05f && !(state.recoilAge() >= 0.0f && state.recoilAge() < 6.0f)) {
            if (black) {
                ZoltraakRenderer.emitChargeConvergenceSpirals(
                        lines, mat, primaryCenter, dir, u, v, side, camRight, camUp,
                        state.ageTicks(), charge, collapseTremor, circleEquivScale,
                        state.fpCircle(), state.isLocalFirstPerson(), ZoltraakMode.SINGLE, true,
                        0.412F, 0.482F, 0.757F, 0.502F, 0.447F, 0.820F
                );
            } else {
                ZoltraakRenderer.emitChargeConvergenceSpirals(
                        lines, mat, primaryCenter, dir, u, v, side, camRight, camUp,
                        state.ageTicks(), charge, collapseTremor, circleEquivScale,
                        state.fpCircle(), state.isLocalFirstPerson(), ZoltraakMode.SINGLE, false,
                        0.839F, 0.941F, 1.000F, 0.369F, 0.651F, 1.000F
                );
            }
        }

        flush(buffers, ZoltraakRenderTypes.LIGHT);
        pose.popPose();
    }

    private void emitIrisBloomProxy(
            ChargeCircleRenderState state,
            PoseStack pose,
            MultiBufferSource.BufferSource buffers
    ) {
        float baseAlpha = computeBaseAlpha(state);
        if (baseAlpha <= 0.015f || state.radius() <= 0.02) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        Vec3 origin = state.origin();
        Vec3 dir = state.dir();
        Vec3 u = dir.cross(new Vec3(0.0, 1.0, 0.0));
        u = u.lengthSqr() < 0.01 ? new Vec3(1.0, 0.0, 0.0) : u.normalize();
        Vec3 v = u.cross(dir).normalize();

        Vec3 relOrigin = origin.subtract(state.entityPos());
        Vec3 camRight = new Vec3(new Vector3f(1.0F, 0.0F, 0.0F).rotate(mc.getEntityRenderDispatcher().cameraOrientation()));
        Vec3 camUp = new Vec3(new Vector3f(0.0F, 1.0F, 0.0F).rotate(mc.getEntityRenderDispatcher().cameraOrientation()));

        pose.pushPose();
        pose.translate(relOrigin.x, relOrigin.y, relOrigin.z);
        Matrix4f mat = pose.last().pose();

        try {
            boolean black = state.corrupted();
            float stageT = computeStageT(state);
            double rot = computeSpinRot(state);
            Vec3 primaryCenter = dir.scale(0.03);
            boolean firingFlash = state.recoilAge() >= 0.0f && state.recoilAge() < 8.0f;
            float charge = smooth01(state.ageTicks() / 14.0f);
            float ratio = state.chargeRatio();
            float collapseTremor = (!firingFlash && state.disperseProg() <= 0.001f && state.ageTicks() < 18.0f)
                    ? SpellMath.animeAnticipationTremor(state.ageTicks(), 18.0f)
                    : 0.0f;
            float circleEquivScale = 1.15f + 0.70f * ratio;
            float focalScale = 0.85f + 0.85f * ratio;

            ProceduralMagicCircleEmitter.emitIris3DProxy(
                    buffers, mat, primaryCenter, dir, u, v,
                    state.radius(), rot, stageT, baseAlpha, black,
                    state.isLocalFirstPerson(), false, false, state.fpCircle()
            );

            VertexConsumer quadVc = buffers.getBuffer(ZoltraakRenderTypes.IRIS_EMISSIVE_QUAD);
            float guard = ZoltraakRenderPass.irisFadeGuard(baseAlpha);
            float irisMuzzleScale = state.isLocalFirstPerson() ? state.fpCircle().irisMuzzleAlphaScale() : 1.0f;
            if (irisMuzzleScale > 0.01f) {
                double mScale = state.isLocalFirstPerson() ? state.fpCircle().irisMuzzleSizeScale() : 1.0;
                double pinch = firingFlash ? 1.0 : (1.0 - 0.30 * collapseTremor);
                float muzzle = firingFlash
                        ? Math.max((float) Math.exp(-state.recoilAge() * 0.28d), 0.55f * (1.0f - smooth01(state.recoilAge() / 8.0f)))
                        : charge * (0.55f + 0.25f * collapseTremor);
                double mSize = (0.55 + charge * 0.85 + (firingFlash ? 1.35 * Math.exp(-state.recoilAge() * 0.22d) : 0.0))
                        * mScale * focalScale * pinch;
                float ma = Mth.clamp(muzzle * baseAlpha * irisMuzzleScale * (black && firingFlash ? 0.52f : 0.74f), 0.0f, 0.78f);
                if (ma > 0.015f) {
                    if (black) {
                        ZoltraakRenderPass.emitFeatheredStarBurst(quadVc, mat, primaryCenter, camRight, camUp, mSize * 1.25, 8,
                                0.480F * guard, 0.450F * guard, 0.860F * guard, ma * 0.74F);
                        ZoltraakRenderPass.emitFeatheredStarBurst(quadVc, mat, primaryCenter, camRight, camUp, mSize * 0.52, 8,
                                0.718F * guard, 0.922F * guard, 0.976F * guard, ma * 0.84F);
                    } else {
                        ZoltraakRenderPass.emitFeatheredStarBurst(quadVc, mat, primaryCenter, camRight, camUp, mSize * 0.58, 8,
                                0.302F * guard, 0.651F * guard, 1.000F * guard, ma * 0.48F);
                        ZoltraakRenderPass.emitFeatheredStarBurst(quadVc, mat, primaryCenter, camRight, camUp, mSize * 0.32, 8,
                                0.839F * guard, 0.941F * guard, 1.000F * guard, ma * 0.78F);
                    }
                }

                // Swirling inward mana dust motes (zero-GC primitive 6-seg bursts to keep gbuffers_spidereyes fill-rate crisp)
                if (!firingFlash && state.disperseProg() <= 0.05f && irisMuzzleScale > 0.02f && !state.fpCircle().reduceVisuals()) {
                    float cr = (black ? 0.620F : 0.718F) * guard;
                    float cg = (black ? 0.780F : 0.922F) * guard;
                    float cb = (black ? 1.000F : 0.976F) * guard;
                    double spinSign = black ? 1.0 : -1.0;
                    double pcx = primaryCenter.x, pcy = primaryCenter.y, pcz = primaryCenter.z;
                    double ux = u.x, uy = u.y, uz = u.z;
                    double vx = v.x, vy = v.y, vz = v.z;
                    double dx = dir.x, dy = dir.y, dz = dir.z;
                    double crx = camRight.x, cry = camRight.y, crz = camRight.z;
                    double cux = camUp.x, cuy = camUp.y, cuz = camUp.z;
                    for (int k = 0; k < 10; k++) {
                        double speed = 0.058 + (k % 5) * 0.014 + collapseTremor * 0.028;
                        double p = (state.ageTicks() * speed + k * 0.6180339887) % 1.0;
                        double inv = 1.0 - p;
                        double rMax = (1.55 + (k % 7) * 0.27) * circleEquivScale;
                        double zMax = (((k * 17) % 11) / 10.0 - 0.45) * 1.95 * circleEquivScale;
                        double ang = k * 2.3999632 - spinSign * p * (1.15 + (k % 3) * 0.32);
                        double rNow = rMax * inv * inv;
                        double ca = Math.cos(ang) * rNow;
                        double sa = Math.sin(ang) * rNow;
                        double zNow = zMax * inv * Math.sqrt(inv);
                        float env = (float) Math.sin(p * Math.PI);
                        float moteA = Mth.clamp(env * charge * 0.46F * baseAlpha * irisMuzzleScale, 0.0F, 0.54F);
                        if (moteA > 0.015F) {
                            ZoltraakRenderPass.emitFeatheredStarBurstRaw(
                                    quadVc, mat,
                                    pcx + ux * ca + vx * sa + dx * zNow,
                                    pcy + uy * ca + vy * sa + dy * zNow,
                                    pcz + uz * ca + vz * sa + dz * zNow,
                                    crx, cry, crz, cux, cuy, cuz,
                                    (0.14 + (k % 3) * 0.06) * focalScale, 6, cr, cg, cb, moteA
                            );
                        }
                    }
                }
            }

            ZoltraakRenderTypes.endIrisBatch(buffers, ZoltraakRenderTypes.IRIS_EMISSIVE_QUAD);
        } finally {
            pose.popPose();
        }
    }

    private static void quad(VertexConsumer b, Matrix4f m, Vec3 c, Vec3 u, Vec3 v, float r, float g, float blue, float a) {
        float rc = Mth.clamp(r, 0.0F, 1.0F);
        float gc = Mth.clamp(g, 0.0F, 1.0F);
        float bc = Mth.clamp(blue, 0.0F, 1.0F);
        float ac = Mth.clamp(a, 0.0F, 1.0F);
        double cx = c.x, cy = c.y, cz = c.z;
        double ux = u.x, uy = u.y, uz = u.z;
        double vx = v.x, vy = v.y, vz = v.z;
        b.addVertex(m, (float) (cx - ux - vx), (float) (cy - uy - vy), (float) (cz - uz - vz)).setUv(0.0F, 1.0F).setColor(rc, gc, bc, ac);
        b.addVertex(m, (float) (cx + ux - vx), (float) (cy + uy - vy), (float) (cz + uz - vz)).setUv(1.0F, 1.0F).setColor(rc, gc, bc, ac);
        b.addVertex(m, (float) (cx + ux + vx), (float) (cy + uy + vy), (float) (cz + uz + vz)).setUv(1.0F, 0.0F).setColor(rc, gc, bc, ac);
        b.addVertex(m, (float) (cx - ux + vx), (float) (cy - uy + vy), (float) (cz - uz + vz)).setUv(0.0F, 0.0F).setColor(rc, gc, bc, ac);
    }

    private static void flush(MultiBufferSource b, RenderType t) {
        ZoltraakRenderPass.endBatchWithBloom(b, t, ZoltraakCinematicClientConfig.getZoltraakGlow());
    }

    private static float smooth01(float x) {
        float t = Mth.clamp(x, 0.0f, 1.0f);
        return t * t * (3.0f - 2.0f * t);
    }
}
