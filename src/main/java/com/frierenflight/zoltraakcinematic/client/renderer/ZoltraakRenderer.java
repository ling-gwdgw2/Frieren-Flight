// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.client.renderer;

import com.frierenflight.zoltraakcinematic.client.cinematic.CinematicRigController;
import com.frierenflight.zoltraakcinematic.client.renderer.ZoltraakPhotonBeamRenderer.FirstPersonCircleView;
import com.frierenflight.zoltraakcinematic.config.ZoltraakCinematicClientConfig;
import com.frierenflight.zoltraakcinematic.entity.IZoltraakVisualEntity;
import com.frierenflight.zoltraakcinematic.entity.ZoltraakChargeCircleEntity;
import com.frierenflight.zoltraakcinematic.entity.ZoltraakCinematicBeamEntity;
import com.frierenflight.zoltraakcinematic.entity.ZoltraakMode;
import com.frierenflight.zoltraakcinematic.logic.SpellMath;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider.Context;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;
import org.joml.Vector3f;
import org.joml.Vector4f;
import org.jspecify.annotations.Nullable;

/**
 * Primary MC 26.4 {@link EntityRenderer} for {@code ModCinematicEntities.ZOLTRAAK_BEAM}.
 *
 * <p>Uses strict {@link EntityRenderState} extraction/submission separation (ZERO live {@link Entity}
 * references in {@link BeamRenderState}), dispatches {@code LARGE}, {@code RAPID}, and corrupted
 * {@code BLACK} variants, and renders Human Zoltraak via Renderpearl {@link ZoltraakRenderPass}
 * with 48-byte {@code cinematic_photon_beam} push constants.</p>
 */
public final class ZoltraakRenderer<T extends Entity & IZoltraakVisualEntity>
        extends EntityRenderer<T, ZoltraakRenderer.BeamRenderState> {

    private static final int MACH_RING_SEGS = 40;
    private static final float[] RING40_COS = new float[MACH_RING_SEGS + 1];
    private static final float[] RING40_SIN = new float[MACH_RING_SEGS + 1];

    static {
        for (int i = 0; i <= MACH_RING_SEGS; i++) {
            double a = i * (Math.PI * 2.0 / MACH_RING_SEGS);
            RING40_COS[i] = (float) Math.cos(a);
            RING40_SIN[i] = (float) Math.sin(a);
        }
    }

    /** Immutable-at-submit snapshot of a Zoltraak beam entity (holds ZERO live Entity/Level references). */
    public static final class BeamRenderState extends EntityRenderState {
        public ZoltraakMode mode = ZoltraakMode.SINGLE;
        public boolean black;
        public float rawAge;
        public float chargeTicks = 14.0F;
        public float age;
        public boolean fired;
        public boolean impact;
        public float impactAge;
        public float largeImpactTime;
        public float impactDuration = ZoltraakImpactFx.IMPACT_DURATION;
        public float impactScale = 1.0F;
        public float beamDurationScale = 1.0F;
        public float chargeRatio = -1.0F;
        public boolean skipMagicCircle;
        public float scale = 1.0F;
        public double length;
        public double baseLength;
        public double beamFront;
        public int casterId = -1;
        public int entityId = -1;
        public Vec3 origin = Vec3.ZERO;
        public Vec3 dir = new Vec3(0.0, 0.0, 1.0);
        public Vec3 u = new Vec3(1.0, 0.0, 0.0);
        public Vec3 v = new Vec3(0.0, 1.0, 0.0);
        public Vec3 entityPos = Vec3.ZERO;
        public Vec3 end = Vec3.ZERO;
        public Vec3 normal = new Vec3(0.0, 1.0, 0.0);
        public boolean firstPerson;
        public FirstPersonCircleView fpCircle = FirstPersonCircleView.INACTIVE;
        public boolean hasStaffClippedOrigin;
        public Vec3 staffClippedLocal = Vec3.ZERO;
        public final RapidZoltraakRenderer.RapidRenderState rapidState = new RapidZoltraakRenderer.RapidRenderState();

        public double weldedHead() {
            if (beamFront <= 0.0 || baseLength <= 1.0E-4) {
                return 0.0;
            }
            double frac = Math.clamp(beamFront / baseLength, 0.0, 1.0);
            return length * frac;
        }
    }

    public ZoltraakRenderer(Context context) {
        super(context);
        this.shadowRadius = 0.0F;
    }

    @Override
    public BeamRenderState createRenderState() {
        return new BeamRenderState();
    }

    @Override
    protected boolean affectedByCulling(T entity) {
        return false;
    }

    @Override
    public boolean shouldRender(T entity, Frustum frustum, double camX, double camY, double camZ, float partialTick) {
        return entity.shouldRender(camX, camY, camZ);
    }

    @Override
    public void extractRenderState(T entity, BeamRenderState state, float partialTick) {
        super.extractRenderState(entity, state, partialTick);
        extractBeamState(entity, state, partialTick);
    }

    /** Shared extraction entry point used by {@link ZoltraakRenderer}, {@link BlackZoltraakRenderer}, and {@link GreatZoltraakRenderer}. */
    static <E extends Entity & IZoltraakVisualEntity> void extractBeamState(E entity, BeamRenderState state, float partialTick) {
        state.mode = entity.mode();
        state.black = entity.black();
        state.entityId = entity.getId();
        state.casterId = entity.casterId();
        state.rawAge = entity.rawAge(partialTick);
        state.chargeTicks = (float) entity.chargeTicks();
        state.age = entity.age(partialTick);
        state.fired = entity.fired();
        state.impact = entity.impact();
        state.impactAge = entity.impactAge();
        state.largeImpactTime = entity.largeImpactTime();
        state.impactDuration = entity.impactDuration();
        state.impactScale = entity.impactScale();
        state.beamDurationScale = entity.beamDurationScale();
        state.chargeRatio = entity.chargeRatio();
        state.skipMagicCircle = entity.skipMagicCircle();
        state.scale = entity.scale();
        state.beamFront = entity.beamFront(partialTick);
        state.entityPos = entity.getPosition(partialTick);
        state.end = entity.end();
        state.normal = entity.normal();
        state.hasStaffClippedOrigin = false;
        state.staffClippedLocal = Vec3.ZERO;

        if (state.mode == ZoltraakMode.RAPID) {
            RapidZoltraakRenderer.extractBoltState(entity, entity, state.rapidState, partialTick);
            return;
        }

        Vec3 rawOrigin = entity.visualOrigin(partialTick);
        Vec3 rawDir = entity.visualDirection(partialTick);
        if (rawDir.lengthSqr() < 1.0E-6) {
            rawDir = new Vec3(0.0, 0.0, 1.0);
        } else {
            rawDir = rawDir.normalize();
        }
        Vec3 rawU = rawDir.cross(new Vec3(0.0, 1.0, 0.0));
        rawU = rawU.lengthSqr() < 0.01 ? new Vec3(1.0, 0.0, 0.0) : rawU.normalize();
        Vec3 rawV = rawU.cross(rawDir).normalize();

        ChargedBeamAnchor anchor = resolveChargedBeamAnchor(entity, partialTick, rawOrigin, rawDir, rawU, rawV);
        state.origin = anchor.origin();
        state.dir = anchor.dir();
        state.u = anchor.u();
        state.v = anchor.v();
        state.length = anchor.length();
        state.baseLength = anchor.baseLength();

        Minecraft mc = Minecraft.getInstance();
        boolean first = mc != null
                && mc.player != null
                && mc.options != null
                && state.casterId == mc.player.getId()
                && mc.getCameraEntity() == mc.player
                && mc.options.getCameraType().isFirstPerson()
                && !CinematicRigController.isPlaying();
        state.firstPerson = first;
        state.fpCircle = FirstPersonCircleView.resolve(state.casterId, state.mode, state.length);

        // Pre-compute STAFF_BEAM collider clip during extraction so submit() never touches Level or Entity.
        if (first && state.mode == ZoltraakMode.SINGLE && state.chargeRatio < 0.0F) {
            String beamStyle = ZoltraakCinematicClientConfig.getFirstPersonBeamStyle();
            if (!"WORLD_POV".equals(beamStyle) && !"OVER_SHOULDER".equals(beamStyle)) {
                double targetReach = state.impact ? state.end.distanceTo(state.origin) : state.length;
                double fpStaffScale = SpellMath.computeFirstPersonStaffOffsetScale(targetReach);
                double fpForward = Math.min(0.32, Math.max(0.12, targetReach * 0.20));
                Camera mainCam = mc.gameRenderer.mainCamera();
                Vec3 camRight = new Vec3(new Vector3f(1.0F, 0.0F, 0.0F).rotate(mainCam.rotation()));
                Vec3 camUp = new Vec3(new Vector3f(0.0F, 1.0F, 0.0F).rotate(mainCam.rotation()));
                Vec3 desiredLocal = state.dir.scale(fpForward)
                        .add(camRight.scale(0.36 * fpStaffScale))
                        .add(camUp.scale(-0.18 * fpStaffScale));

                Level level = entity.level();
                if (level != null && mc.player != null) {
                    Vec3 camWorld = mainCam.position();
                    Vec3 desiredWorld = state.origin.add(desiredLocal);
                    BlockHitResult hit = level.clip(new ClipContext(
                            camWorld, desiredWorld, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, mc.player
                    ));
                    if (hit.getType() != HitResult.Type.MISS) {
                        Vec3 camRel = camWorld.subtract(state.origin);
                        desiredLocal = camRel.lerp(hit.getLocation().subtract(state.origin), 0.78);
                    }
                }
                state.hasStaffClippedOrigin = true;
                state.staffClippedLocal = desiredLocal;
            }
        }
    }

    @Override
    public void submit(BeamRenderState state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState cameraState) {
        if (state.mode == ZoltraakMode.LARGE) {
            GreatZoltraakRenderer.submitBeam(state, pose, cameraState);
            return;
        }
        if (state.mode == ZoltraakMode.RAPID) {
            RapidZoltraakRenderer.submitBolt(state.rapidState, pose, cameraState, true);
            return;
        }
        if (state.black) {
            BlackZoltraakRenderer.submitBeam(state, pose, cameraState);
            return;
        }

        float bloomScale = ZoltraakCinematicClientConfig.getZoltraakGlow();
        if (bloomScale <= 0.004F) {
            return;
        }

        float rawAge = state.rawAge;
        float chargeTicks = state.chargeTicks;
        float t = state.age;
        float shot = t - 14.0F;

        Vec3 origin = state.origin;
        Vec3 dir = state.dir;
        Vec3 u = state.u;
        Vec3 v = state.v;

        Vec3 offset = origin.subtract(state.entityPos);
        pose.pushPose();
        pose.translate(offset.x, offset.y, offset.z);
        Matrix4f mat = new Matrix4f(pose.last().pose());
        Matrix4fc viewRot = cameraState.viewRotationMatrix;

        Vec3 camera = cameraState.pos.subtract(origin);
        Vec3 camRight = new Vec3(new Vector3f(1.0F, 0.0F, 0.0F).rotate(cameraState.orientation));
        Vec3 camUp = new Vec3(new Vector3f(0.0F, 1.0F, 0.0F).rotate(cameraState.orientation));

        float circleAlpha = SpellMath.animeResidualCircleAlpha(rawAge, shot);
        double radius = 1.65 * state.scale * SpellMath.animeCircleSnapScale(rawAge, chargeTicks);
        FirstPersonCircleView fpCircle = state.fpCircle;

        Vec3 primaryCenter = dir.scale(0.03);
        Vec3 beamDir = dir;
        Vec3 beamU = u;
        Vec3 beamV = v;
        double beamHead = (state.fired && shot >= 0.0F) ? state.weldedHead() : 0.0;
        double beamHalfWidthBase = 1.88;
        double fpMuzzleScale = state.mode == ZoltraakMode.SINGLE
                ? fpCircle.phase2MuzzleSizeScale()
                : (state.firstPerson ? 0.56 : 1.0);
        float fpComfortFade = 0.0F;

        if (state.firstPerson && state.mode == ZoltraakMode.SINGLE) {
            FirstPersonBeamFrame fpFrame = resolveFirstPersonBeamFrame(state, shot, camera, camRight, camUp);
            primaryCenter = fpFrame.primaryCenter();
            beamDir = fpFrame.beamDir();
            beamU = fpFrame.beamU();
            beamV = fpFrame.beamV();
            if (state.chargeRatio < 0.0F) {
                beamHead = fpFrame.beamHead();
            }
            radius *= fpFrame.circleRadiusScale();
            beamHalfWidthBase = fpFrame.beamHalfWidthBase();
            fpMuzzleScale = fpFrame.muzzleSizeScale();
            fpComfortFade = fpFrame.fpComfortFade();
        }

        Vec3 side = beamDir.cross(camera.subtract(primaryCenter));
        side = side.lengthSqr() < 1.0E-4 ? beamU : side.normalize();

        // Phase 2 Anticipation micro-shake across final 0.35s before firing
        float tremor = SpellMath.animeAnticipationTremor(rawAge, chargeTicks);
        Vec3 circleCenter = primaryCenter;
        if (tremor > 0.001F && !fpCircle.reduceVisuals()) {
            double jitU = (Math.sin(rawAge * 29.0) * 0.020 + Math.cos(rawAge * 47.0) * 0.012) * tremor * state.scale;
            double jitV = (Math.cos(rawAge * 33.0) * 0.020 + Math.sin(rawAge * 53.0) * 0.012) * tremor * state.scale;
            circleCenter = primaryCenter.add(beamU.scale(jitU)).add(beamV.scale(jitV));
        }

        double snapRot = SpellMath.animeCircleSnapRotation(rawAge) / 0.38;
        float charge = ease(t / 14.0F);
        float widthScale = state.fired && shot >= 0.0F ? SpellMath.animeBeamWidthScale(shot) : 0.0F;
        float energy = state.fired && shot >= 0.0F ? SpellMath.animeBeamEnergy(shot) : 0.0F;
        float muzzle = shot < 0.0F
                ? charge * (0.55F + 0.25F * tremor)
                : Math.max((float) Math.exp(-Math.max(0.0F, shot) * 0.30), energy * 0.80F);

        boolean hasBeam = state.fired && shot >= 0.0F && beamHead > 0.05 && energy > 0.0F && widthScale > 0.005F;
        float drawnCircleAlpha = state.skipMagicCircle
                ? 0.0F
                : (circleAlpha * (state.mode == ZoltraakMode.SINGLE ? fpCircle.phase2CircleAlphaScale() : 1.0F));
        boolean viewedFromBehind = camera.subtract(primaryCenter).dot(beamDir) < 0.0;

        if (viewedFromBehind && hasBeam) {
            ZoltraakPhotonBeamRenderer.submitAnalyticWhiteBeam(
                    viewRot, mat, primaryCenter, beamDir, beamU, beamV, camera,
                    fpComfortFade, beamHalfWidthBase, state.scale, widthScale, beamHead, t, energy, bloomScale
            );
        }

        float stageT = ProceduralMagicCircleEmitter.singleStageT(rawAge, chargeTicks, shot);
        if (drawnCircleAlpha > 0.001F) {
            ProceduralMagicCircleEmitter.submit3DStack(
                    viewRot, mat, circleCenter, beamDir, beamU, beamV,
                    radius, snapRot, stageT, drawnCircleAlpha, false,
                    state.firstPerson && state.mode == ZoltraakMode.SINGLE, false, fpCircle, viewedFromBehind, bloomScale
            );
        }

        if (!viewedFromBehind && hasBeam) {
            ZoltraakPhotonBeamRenderer.submitAnalyticWhiteBeam(
                    viewRot, mat, primaryCenter, beamDir, beamU, beamV, camera,
                    fpComfortFade, beamHalfWidthBase, state.scale, widthScale, beamHead, t, energy, bloomScale
            );
        }

        Vector4f colorMod = ZoltraakPhotonBeamRenderer.bloomColorMod(bloomScale);

        double muzzleSizeScale = fpMuzzleScale;
        muzzle *= state.mode == ZoltraakMode.SINGLE
                ? fpCircle.phase2MuzzleAlphaScale()
                : (state.firstPerson ? 0.75F : 1.0F);
        if (muzzle > 0.003F && muzzleSizeScale > 0.01) {
            final Vec3 fPrimary = primaryCenter;
            final Vec3 fCircle = circleCenter;
            final Vec3 fBeamDir = beamDir;
            final Vec3 fBeamU = beamU;
            final Vec3 fBeamV = beamV;
            final float fMuzzle = muzzle;
            final double size = (0.17 + charge * 0.34 + (shot >= 0.0F ? 0.54 * Math.exp(-shot * 0.24) : 0.0))
                    * muzzleSizeScale * state.scale;
            final boolean lensFlares = ZoltraakCinematicClientConfig.isLensFlaresEnabled();
            ZoltraakPhotonBeamRenderer.submitGeometry(
                    ZoltraakRenderPipelines.CINEMATIC_FLARE_ADDITIVE,
                    viewRot,
                    colorMod,
                    ZoltraakRenderTypes.TEX_GLOW,
                    null,
                    1024,
                    glow -> {
                        if (shot >= 0.0F) {
                            quad(glow, mat, fPrimary, fBeamU.scale(size * 0.92), fBeamV.scale(size * 0.92), 0.306F, 0.431F, 0.949F, fMuzzle * 0.36F);
                            quad(glow, mat, fPrimary.add(fBeamDir.scale(0.04)), fBeamU.scale(size * 0.50), fBeamV.scale(size * 0.50), 0.960F, 0.990F, 1.000F, fMuzzle * 0.64F);
                        } else {
                            float pinch = 1.0F - 0.34F * tremor;
                            Vec3 focalPos = fCircle.add(fBeamDir.scale(0.025));
                            quad(glow, mat, focalPos, camRight.scale(size * 0.84 * pinch), camUp.scale(size * 0.84 * pinch), 0.369F, 0.560F, 0.960F, fMuzzle * (0.44F + 0.26F * tremor));
                            quad(glow, mat, focalPos.add(fBeamDir.scale(0.01)), camRight.scale(size * 0.40 * pinch), camUp.scale(size * 0.40 * pinch), 0.960F, 0.990F, 1.000F, fMuzzle * (0.74F + 0.24F * tremor));
                            if (lensFlares && charge > 0.22F) {
                                double glintLen = size * (0.92 + 0.90 * tremor);
                                double glintW = size * (0.088 - 0.028 * tremor);
                                float glintA = fMuzzle * (0.36F + 0.50F * tremor);
                                quad(glow, mat, focalPos.add(fBeamDir.scale(0.015)), camRight.scale(glintLen), camUp.scale(glintW), 0.698F, 0.886F, 1.000F, glintA);
                                quad(glow, mat, focalPos.add(fBeamDir.scale(0.015)), camRight.scale(glintW), camUp.scale(glintLen * 0.82), 1.000F, 0.992F, 0.941F, glintA * 0.88F);
                            }
                        }
                    }
            );
        }

        // Additive energy lines: floating sparks + charge convergence spirals + mana threads + Mach shock rings + spine
        final Vec3 fCircleCenter = circleCenter;
        final Vec3 fPrimaryCenter = primaryCenter;
        final Vec3 fBeamDir = beamDir;
        final Vec3 fBeamU = beamU;
        final Vec3 fBeamV = beamV;
        final Vec3 fSide = side;
        final double fRadius = radius;
        final double fBeamHead = beamHead;
        final double fBeamHalfWidthBase = beamHalfWidthBase;
        final boolean fHasBeam = hasBeam;
        ZoltraakPhotonBeamRenderer.submitGeometry(
                ZoltraakRenderPipelines.POSITION_COLOR_ADDITIVE,
                viewRot,
                colorMod,
                null,
                null,
                16384,
                lines -> {
                    if (drawnCircleAlpha > 0.001F) {
                        ProceduralMagicCircleEmitter.emitFloatingSparks(
                                lines, mat, fCircleCenter, fBeamDir, fBeamU, fBeamV, fSide,
                                fRadius, rawAge, stageT, drawnCircleAlpha, false, fpCircle
                        );
                    }

                    if (shot < 0.0F) {
                        emitChargeConvergenceSpirals(
                                lines, mat, fCircleCenter, fBeamDir, fBeamU, fBeamV, fSide, camRight, camUp,
                                rawAge, charge, tremor, state.scale, fpCircle, state.firstPerson, state.mode, false,
                                0.839F, 0.941F, 1.000F, 0.369F, 0.651F, 1.000F
                        );
                    }

                    if (state.fired && shot >= 0.0F) {
                        if (fHasBeam) {
                            Vec3 a = fPrimaryCenter;
                            double beamHalfW = fBeamHalfWidthBase * state.scale * Math.max(0.18F, widthScale);
                            double localCoreR = beamHalfW * 0.37;

                            for (int k = 0; k < 6; k++) {
                                double z = (shot * 9.5F + k * 6.27) % Math.max(1.0, fBeamHead);
                                double r = localCoreR * 1.18 + 0.03 * Math.sin(t * 0.8 + k);
                                Vec3 radial = ring(fBeamU, fBeamV, k * 2.094 + t * 0.10, r);
                                boolean iceTint = (k % 2 == 0);
                                ribbon(
                                        lines, mat,
                                        a.add(fBeamDir.scale(Math.max(0.0, z - 3.0))).add(radial),
                                        a.add(fBeamDir.scale(z)).add(radial),
                                        fSide,
                                        0.0055F * state.scale,
                                        energy * 0.28F,
                                        iceTint ? 0.820F : 0.306F,
                                        iceTint ? 0.915F : 0.431F,
                                        iceTint ? 1.000F : 0.949F
                                );
                            }

                            int machRingCount = state.chargeRatio >= 0.70F ? 4 : (state.chargeRatio >= 0.30F ? 3 : 2);
                            for (int k = 0; k < machRingCount; k++) {
                                float ringAge = shot - k * 1.5F;
                                double z = ringAge * 4.4;
                                if (ringAge > 0.08F && z > 0.30 && z < fBeamHead) {
                                    float ringFade = (1.0F - ease(ringAge / 8.5F)) * energy;
                                    if (ringFade > 0.015F) {
                                        double baseRingR = Math.max(0.28, fBeamHalfWidthBase * 0.37);
                                        double r = (baseRingR + ringAge * 0.095) * state.scale;
                                        float rWidth = (0.011F * (1.0F - 0.35F * ease(ringAge / 8.5F))) * state.scale;
                                        fastRing40(lines, mat, a.add(fBeamDir.scale(z)), fBeamU, fBeamV, r, rWidth, ringFade * 0.46F, 0.722F, 0.863F, 1.000F);
                                    }
                                }
                            }
                        }

                        double spineStart = fpCircle.reduceVisuals() ? Math.min(fBeamHead * 0.5, 0.95) : 0.2;
                        if (shot > 5.0F && shot < 18.0F && fBeamHead > spineStart + 0.05) {
                            float aRibbon = (1.0F - ease((shot - 5.0F) / 13.0F)) * 0.20F * energy;
                            ribbon(lines, mat, fPrimaryCenter.add(fBeamDir.scale(spineStart)), fPrimaryCenter.add(fBeamDir.scale(fBeamHead)), fSide, 0.013F * state.scale, aRibbon, 0.306F, 0.431F, 0.949F);
                        }
                    }
                }
        );

        float dt = (state.chargeRatio >= 0.0F)
                ? ((t - state.impactAge) * state.beamDurationScale)
                : (t - state.impactAge);
        float impactDur = state.impactDuration;
        if (state.fired && state.impact && dt >= 0.0F && dt < impactDur) {
            ZoltraakImpactFx.submitImpact(
                    viewRot, mat, origin, state.end, state.normal, u, camera, camRight, camUp,
                    t, dt, state.impactScale, false, false, impactDur
            );
        }

        pose.popPose();
    }

    /** Finds the caster's active {@link ZoltraakChargeCircleEntity} on the client level during extraction. */
    @Nullable
    public static ZoltraakChargeCircleEntity findClientChargeCircleForOwner(
            @Nullable Level level, int ownerId, boolean allowDispersing
    ) {
        if (ownerId < 0 || !(level instanceof ClientLevel clientLevel)) {
            return null;
        }
        ZoltraakChargeCircleEntity best = null;
        for (Entity entity : clientLevel.entitiesForRendering()) {
            if (entity instanceof ZoltraakChargeCircleEntity circle
                    && !circle.isRemoved()
                    && circle.getOwnerId() == ownerId
                    && (allowDispersing || !circle.isDispersing())) {
                if (best == null || circle.getId() > best.getId()) {
                    best = circle;
                }
            }
        }
        return best;
    }

    record ChargedBeamAnchor(
            Vec3 origin,
            Vec3 dir,
            Vec3 u,
            Vec3 v,
            double length,
            double baseLength
    ) {}

    /**
     * Welds a Convergent charged beam's visual emergence origin flush onto the caster's active
     * {@link ZoltraakChargeCircleEntity} during knockback recoil (called strictly during {@code extractRenderState}).
     */
    static <E extends Entity & IZoltraakVisualEntity> ChargedBeamAnchor resolveChargedBeamAnchor(
            E e, float partial, Vec3 baseOrigin, Vec3 baseDir, Vec3 baseU, Vec3 baseV
    ) {
        double baseLen = Math.max(0.05, e.length());
        if (e.chargeRatio() < 0.0F || !(e instanceof ZoltraakCinematicBeamEntity beam)) {
            return new ChargedBeamAnchor(baseOrigin, baseDir, baseU, baseV, baseLen, baseLen);
        }

        Vec3 fixedEnd = baseOrigin.add(baseDir.scale(baseLen));
        Vec3 weldedOrigin;
        if (beam.isClientWeldDetached()) {
            weldedOrigin = beam.getCachedClientWeldedOrigin(baseOrigin);
        } else {
            ZoltraakChargeCircleEntity circle = findClientChargeCircleForOwner(e.level(), e.casterId(), true);
            Vec3 circlePos = circle != null ? circle.getVisualOrigin(partial) : null;
            Vec3 circleDir = circle != null ? circle.getVisualDirection(partial) : null;
            boolean dispersing = circle != null && circle.isDispersing();
            weldedOrigin = beam.updateClientWeldedOrigin(circlePos, circleDir, dispersing, baseOrigin, baseDir, fixedEnd);
        }
        if (weldedOrigin.distanceToSqr(baseOrigin) <= 1.0E-6) {
            return new ChargedBeamAnchor(baseOrigin, baseDir, baseU, baseV, baseLen, baseLen);
        }

        Vec3 toEnd = fixedEnd.subtract(weldedOrigin);
        double weldedLen = toEnd.length();
        if (weldedLen <= 0.05) {
            return new ChargedBeamAnchor(baseOrigin, baseDir, baseU, baseV, baseLen, baseLen);
        }
        Vec3 weldedDir = toEnd.scale(1.0 / weldedLen);
        Vec3 weldedU = weldedDir.cross(new Vec3(0.0, 1.0, 0.0));
        weldedU = weldedU.lengthSqr() < 0.01 ? new Vec3(1.0, 0.0, 0.0) : weldedU.normalize();
        Vec3 weldedV = weldedU.cross(weldedDir).normalize();
        return new ChargedBeamAnchor(weldedOrigin, weldedDir, weldedU, weldedV, weldedLen, baseLen);
    }

    record FirstPersonBeamFrame(
            Vec3 primaryCenter,
            Vec3 beamDir,
            Vec3 beamU,
            Vec3 beamV,
            double beamHead,
            double circleRadiusScale,
            double beamHalfWidthBase,
            double muzzleSizeScale,
            float fpComfortFade
    ) {}

    /**
     * Pure snapshot-based 1st-person beam frame resolver (never queries {@link Level} or {@link Entity}).
     */
    static FirstPersonBeamFrame resolveFirstPersonBeamFrame(
            BeamRenderState state, float shot, Vec3 camera, Vec3 camRight, Vec3 camUp
    ) {
        String beamStyle = ZoltraakCinematicClientConfig.getFirstPersonBeamStyle();
        FirstPersonCircleView fpCircle = state.fpCircle;
        double targetReach = state.impact ? state.end.distanceTo(state.origin) : state.length;
        Vec3 dir = state.dir;
        Vec3 u = state.u;
        Vec3 v = state.v;

        if (state.chargeRatio >= 0.0F) {
            float r = Math.clamp(state.chargeRatio, 0.0F, 1.0F);
            double beamHead = (state.fired && shot >= 0.0F) ? Math.min(state.length, state.beamFront) : 0.0;
            boolean worldPovStyle = "WORLD_POV".equals(beamStyle) || "OVER_SHOULDER".equals(beamStyle);
            double minHalfW = worldPovStyle
                    ? (fpCircle.reduceVisuals() ? 1.32 : 1.76)
                    : (fpCircle.reduceVisuals() ? 0.54 : 0.62);
            double beamHalfW = Mth.lerp(r, minHalfW, 1.88);
            double muzzleScale = Mth.lerp(r, fpCircle.reduceVisuals() ? 0.48 : 0.60, 0.95);
            float comfort = fpCircle.reduceVisuals() ? Mth.lerp(r, 0.24F, 0.38F) : 0.0F;
            return new FirstPersonBeamFrame(dir.scale(0.03), dir, u, v, beamHead, 1.0, beamHalfW, muzzleScale, comfort);
        }

        if ("WORLD_POV".equals(beamStyle) || "OVER_SHOULDER".equals(beamStyle)) {
            double beamHead = (state.fired && shot >= 0.0F) ? Math.min(state.length, state.beamFront) : 0.0;
            double circleScale = fpCircle.reduceVisuals() ? 0.85 : 1.0;
            double beamHalfW = fpCircle.reduceVisuals() ? 1.32 : 1.76;
            double muzzleScale = fpCircle.reduceVisuals() ? fpCircle.phase2MuzzleSizeScale() : 0.85;
            float comfort = fpCircle.reduceVisuals()
                    ? ("EDGE_ONLY".equals(fpCircle.mode()) ? 0.92F : Math.clamp(0.95F - fpCircle.opacity() * 0.50F, 0.42F, 0.88F))
                    : 0.0F;
            return new FirstPersonBeamFrame(dir.scale(0.03), dir, u, v, beamHead, circleScale, beamHalfW, muzzleScale, comfort);
        }

        // STAFF_BEAM: True-perspective constant-radius 3D laser launching from the right-hand staff
        double fpStaffScale = SpellMath.computeFirstPersonStaffOffsetScale(targetReach);
        double fpForward = Math.min(0.32, Math.max(0.12, targetReach * 0.20));
        Vec3 desiredLocal = state.hasStaffClippedOrigin
                ? state.staffClippedLocal
                : dir.scale(fpForward).add(camRight.scale(0.36 * fpStaffScale)).add(camUp.scale(-0.18 * fpStaffScale));

        Vec3 aimTarget = state.impact
                ? state.end.subtract(state.origin)
                : camera.add(dir.scale(Math.max(state.length, 128.0)));
        Vec3 toAim = aimTarget.subtract(desiredLocal);
        double aimDist = toAim.length();
        Vec3 beamDir = dir;
        Vec3 beamU = u;
        Vec3 beamV = v;
        double beamHead = (state.fired && shot >= 0.0F)
                ? Math.min(Math.max(0.12, targetReach - fpForward), state.beamFront)
                : 0.0;
        if (aimDist > 0.25) {
            beamDir = toAim.scale(1.0 / aimDist);
            beamU = beamDir.cross(new Vec3(0.0, 1.0, 0.0));
            beamU = beamU.lengthSqr() < 0.01 ? new Vec3(1.0, 0.0, 0.0) : beamU.normalize();
            beamV = beamU.cross(beamDir).normalize();
            if (state.fired && shot >= 0.0F) {
                double progressFrac = Math.clamp(state.beamFront / Math.max(0.25, targetReach), 0.0, 1.0);
                beamHead = aimDist * progressFrac;
            }
        }

        double circleScale = fpCircle.reduceVisuals() ? (fpCircle.radiusScale() * 0.76) : 0.46;
        double beamHalfW = fpCircle.reduceVisuals() ? 0.50 : 0.58;
        double muzzleScale = fpCircle.reduceVisuals() ? Math.min(0.55, fpCircle.phase2MuzzleSizeScale() * 0.85) : 0.58;
        float comfort = fpCircle.reduceVisuals() && "EDGE_ONLY".equals(fpCircle.mode()) ? 0.25F : 0.0F;
        return new FirstPersonBeamFrame(desiredLocal, beamDir, beamU, beamV, beamHead, circleScale, beamHalfW, muzzleScale, comfort);
    }

    static void fastRing40(
            VertexConsumer b, Matrix4f m, Vec3 center, Vec3 u, Vec3 v,
            double r, float width, float alpha, float red, float green, float blue
    ) {
        float cx = (float) center.x, cy = (float) center.y, cz = (float) center.z;
        float ux = (float) u.x, uy = (float) u.y, uz = (float) u.z;
        float vx = (float) v.x, vy = (float) v.y, vz = (float) v.z;
        float rf = (float) r;
        float rc = Math.clamp(red, 0.0F, 1.0F);
        float gc = Math.clamp(green, 0.0F, 1.0F);
        float bc = Math.clamp(blue, 0.0F, 1.0F);
        float ac = Math.clamp(alpha, 0.0F, 1.0F);
        float rIn = Math.max(0.01F, rf - width);
        float rOut = rf + width;

        for (int i = 0; i < MACH_RING_SEGS; i++) {
            float c0 = RING40_COS[i], s0 = RING40_SIN[i];
            float c1 = RING40_COS[i + 1], s1 = RING40_SIN[i + 1];
            float d0x = ux * c0 + vx * s0, d0y = uy * c0 + vy * s0, d0z = uz * c0 + vz * s0;
            float d1x = ux * c1 + vx * s1, d1y = uy * c1 + vy * s1, d1z = uz * c1 + vz * s1;

            float p0ix = cx + d0x * rIn, p0iy = cy + d0y * rIn, p0iz = cz + d0z * rIn;
            float p0ox = cx + d0x * rOut, p0oy = cy + d0y * rOut, p0oz = cz + d0z * rOut;
            float p1ix = cx + d1x * rIn, p1iy = cy + d1y * rIn, p1iz = cz + d1z * rIn;
            float p1ox = cx + d1x * rOut, p1oy = cy + d1y * rOut, p1oz = cz + d1z * rOut;

            b.addVertex(m, p0ix, p0iy, p0iz).setColor(rc, gc, bc, ac);
            b.addVertex(m, p0ox, p0oy, p0oz).setColor(rc, gc, bc, ac);
            b.addVertex(m, p1ox, p1oy, p1oz).setColor(rc, gc, bc, ac);
            b.addVertex(m, p0ix, p0iy, p0iz).setColor(rc, gc, bc, ac);
            b.addVertex(m, p1ox, p1oy, p1oz).setColor(rc, gc, bc, ac);
            b.addVertex(m, p1ix, p1iy, p1iz).setColor(rc, gc, bc, ac);
        }
    }

    /**
     * Emits Studio MADHOUSE charge-up mana gathering VFX into an already-open {@code POSITION_COLOR_ADDITIVE}
     * {@link VertexConsumer} (zero per-vertex Vec3 allocations).
     */
    static void emitChargeConvergenceSpirals(
            VertexConsumer lines, Matrix4f mat, Vec3 anchorCenter, Vec3 dir, Vec3 u, Vec3 v, Vec3 side,
            Vec3 camRight, Vec3 camUp, float rawAge, float charge, float tremor, float scale,
            FirstPersonCircleView fpCircle, boolean first, ZoltraakMode mode, boolean black,
            float spiralR, float spiralG, float spiralB,
            float streamR, float streamG, float streamB
    ) {
        boolean singleFp = first && mode == ZoltraakMode.SINGLE;
        float alphaScale = (!singleFp || !fpCircle.reduceVisuals()) ? 1.0F
                : ("EDGE_ONLY".equals(fpCircle.mode()) ? 0.0F : Math.clamp(fpCircle.opacity() * ("MINIMAL".equals(fpCircle.mode()) ? 0.55F : 0.85F), 0.0F, 1.0F));
        float introFade = Math.clamp(rawAge / 2.5F, 0.0F, 1.0F);
        alphaScale *= introFade * introFade * (3.0F - 2.0F * introFade);
        if (alphaScale <= 0.004F) {
            return;
        }

        final double radiusScale = singleFp ? fpCircle.radiusScale() : 1.0;
        final double spinSign = black ? 1.0 : -1.0;
        final double ax = anchorCenter.x, ay = anchorCenter.y, az = anchorCenter.z;
        final double dx = dir.x, dy = dir.y, dz = dir.z;
        final double ux = u.x, uy = u.y, uz = u.z;
        final double vx = v.x, vy = v.y, vz = v.z;
        final double sx = side.x, sy = side.y, sz = side.z;
        final double crx = camRight.x, cry = camRight.y, crz = camRight.z;
        final double cux = camUp.x, cuy = camUp.y, cuz = camUp.z;

        // 1. 5 Tightening Helical Mana Spirals
        final double collapse = (0.82 - 0.36 * charge - 0.16 * tremor) * scale * radiusScale;
        final double baseRadOffset = 0.04 * radiusScale;
        final float spiralAlpha = (0.45F + 0.45F * charge) * alphaScale;
        for (int k = 0; k < 5; k++) {
            double a = k * (Math.PI * 2.0 / 5.0) + spinSign * rawAge * 0.14;
            double c0 = Math.cos(a), s0 = Math.sin(a);
            double r0 = collapse + baseRadOffset;
            double pax = ax + (ux * c0 + vx * s0) * r0;
            double pay = ay + (uy * c0 + vy * s0) * r0;
            double paz = az + (uz * c0 + vz * s0) * r0;
            for (int j = 0; j < 18; j++) {
                double p = j / 18.0;
                double q = (j + 1) / 18.0;
                double aq = a + q * 1.55 * -spinSign;
                double cq = Math.cos(aq), sq = Math.sin(aq);
                double rq = collapse * (1.0 - q) + baseRadOffset;
                double pbx = ax + (ux * cq + vx * sq) * rq;
                double pby = ay + (uy * cq + vy * sq) * rq;
                double pbz = az + (uz * cq + vz * sq) * rq;

                double sideX = ux * c0 + vx * s0;
                double sideY = uy * c0 + vy * s0;
                double sideZ = uz * c0 + vz * s0;
                ribbonRaw(
                        lines, mat, pax, pay, paz, pbx, pby, pbz, sideX, sideY, sideZ,
                        (float) (0.020 * radiusScale * Math.sin(p * Math.PI)),
                        spiralAlpha, spiralR, spiralG, spiralB
                );
                c0 = cq;
                s0 = sq;
                pax = pbx;
                pay = pby;
                paz = pbz;
            }
        }

        // 2. Swirling 3D Mana Dust Motes & 4-Point Anime Sparkles
        int moteCount = singleFp && fpCircle.reduceVisuals() ? 28 : 56;
        double cfx = cry * cuz - crz * cuy;
        double cfy = crz * cux - crx * cuz;
        double cfz = crx * cuy - cry * cux;
        for (int k = 0; k < moteCount; k++) {
            double speed = 0.058 + (k % 5) * 0.014 + tremor * 0.028;
            double p = (rawAge * speed + k * 0.6180339887) % 1.0;
            double inv = 1.0 - p;
            double radEase = inv * inv;
            double zEase = inv * Math.sqrt(inv);

            double rMax = (1.55 + (k % 7) * 0.27) * scale * radiusScale;
            double zMax = (((k * 17) % 11) / 10.0 - 0.45) * 1.95 * scale * radiusScale;
            double swirlRate = -spinSign * (1.15 + (k % 3) * 0.32);
            double baseAng = k * 2.3999632;
            double ang = baseAng + p * swirlRate;

            double rNow = rMax * radEase;
            double ca = Math.cos(ang) * rNow, sa = Math.sin(ang) * rNow;
            double zNow = zMax * zEase;
            double px = ax + ux * ca + vx * sa + dx * zNow;
            double py = ay + uy * ca + vy * sa + dy * zNow;
            double pz = az + uz * ca + vz * sa + dz * zNow;

            float env = (float) Math.sin(p * Math.PI);
            float moteAlpha = Math.clamp(env * (0.48F + 0.52F * charge) * (0.88F + 0.32F * tremor) * alphaScale, 0.0F, 1.0F);
            if (moteAlpha <= 0.015F) {
                continue;
            }

            double pPrev = Math.max(0.0, p - 0.065);
            double invPrev = 1.0 - pPrev;
            double angPrev = baseAng + pPrev * swirlRate;
            double rPrev = rMax * invPrev * invPrev;
            double cap = Math.cos(angPrev) * rPrev, sap = Math.sin(angPrev) * rPrev;
            double zPrev = zMax * invPrev * Math.sqrt(invPrev);
            double tpx = ax + ux * cap + vx * sap + dx * zPrev;
            double tpy = ay + uy * cap + vy * sap + dy * zPrev;
            double tpz = az + uz * cap + vz * sap + dz * zPrev;

            float mr, mg, mb;
            int tone = k & 3;
            if (black) {
                if (tone == 0) { mr = 0.867F; mg = 0.886F; mb = 1.000F; }
                else if (tone == 1) { mr = 0.718F; mg = 0.922F; mb = 0.976F; }
                else if (tone == 2) { mr = 0.502F; mg = 0.447F; mb = 0.820F; }
                else { mr = 0.412F; mg = 0.482F; mb = 0.757F; }
            } else {
                if (tone == 0) { mr = 1.000F; mg = 1.000F; mb = 1.000F; }
                else if (tone == 1) { mr = 1.000F; mg = 0.992F; mb = 0.941F; }
                else if (tone == 2) { mr = 0.682F; mg = 0.886F; mb = 1.000F; }
                else { mr = 0.306F; mg = 0.431F; mb = 0.949F; }
            }

            double moteSize = (0.016 + (k % 4) * 0.0085) * scale * radiusScale * (0.55 + 0.65 * env);

            double mdx = px - tpx, mdy = py - tpy, mdz = pz - tpz;
            if (mdx * mdx + mdy * mdy + mdz * mdz > 1.0E-5) {
                double tsx = mdy * cfz - mdz * cfy;
                double tsy = mdz * cfx - mdx * cfz;
                double tsz = mdx * cfy - mdy * cfx;
                double tsLenSq = tsx * tsx + tsy * tsy + tsz * tsz;
                if (tsLenSq > 1.0E-5) {
                    double invTs = 1.0 / Math.sqrt(tsLenSq);
                    tsx *= invTs;
                    tsy *= invTs;
                    tsz *= invTs;
                } else {
                    tsx = sx;
                    tsy = sy;
                    tsz = sz;
                }
                ribbonRaw(lines, mat, tpx, tpy, tpz, px, py, pz, tsx, tsy, tsz, (float) (moteSize * 0.42), moteAlpha * 0.55F, mr, mg, mb);
            }

            if (k % 3 == 0) {
                emitSparkleStarRaw(lines, mat, px, py, pz, crx, cry, crz, cux, cuy, cuz, moteSize * 2.15, moteSize * 0.36, moteAlpha, mr, mg, mb);
            } else {
                emitDiamondMoteRaw(lines, mat, px, py, pz, crx, cry, crz, cux, cuy, cuz, moteSize, moteAlpha * 0.95F, mr, mg, mb);
            }
        }

        // 3. 28 Curved Inward Mana Suction Streams
        final float streamW = (float) ((0.010 + 0.005 * tremor) * radiusScale * scale);
        final float streamAlphaScale = (0.45F + 0.45F * charge) * (0.85F + 0.30F * tremor) * alphaScale;
        for (int k = 0; k < 28; k++) {
            double p = (rawAge * (0.068 + tremor * 0.024) + k * 0.6180339) % 1.0;
            double inv = 1.0 - p;
            double a = k * 2.3999632 - spinSign * p * 0.65;
            double r = (Math.pow(inv, 1.55) * 2.15 + 0.05) * scale * radiusScale;
            double rTail = r + (0.14 + 0.34 * p) * scale * radiusScale;
            double zOff = (((k % 5) - 2) * 0.16 - 0.20) * scale * radiusScale * inv;
            double ca = Math.cos(a) * r, sa = Math.sin(a) * r;
            double hx = ax + ux * ca + vx * sa + dx * zOff;
            double hy = ay + uy * ca + vy * sa + dy * zOff;
            double hz = az + uz * ca + vz * sa + dz * zOff;

            double aTail = a + spinSign * 0.08;
            double cat = Math.cos(aTail) * rTail, sat = Math.sin(aTail) * rTail;
            double zTail = zOff * 1.15;
            double tx = ax + ux * cat + vx * sat + dx * zTail;
            double ty = ay + uy * cat + vy * sat + dy * zTail;
            double tz = az + uz * cat + vz * sat + dz * zTail;

            ribbonRaw(lines, mat, tx, ty, tz, hx, hy, hz, sx, sy, sz, streamW, (float) Math.sin(p * Math.PI) * streamAlphaScale, streamR, streamG, streamB);
        }

        // 4. Final 0.35s Breath-Holding Focal Collapse Ring
        if (tremor > 0.02F) {
            double rCollapse = (0.64 - 0.54 * tremor) * scale * radiusScale;
            float ringAlpha = (float) Math.sin(tremor * Math.PI) * 0.62F * alphaScale;
            if (ringAlpha > 0.015F && rCollapse > 0.04) {
                fastRing40(lines, mat, anchorCenter.add(dir.scale(0.02)), u, v, rCollapse, (float) (0.011 * scale * radiusScale), ringAlpha, spiralR, spiralG, spiralB);
            }
        }
    }

    private static float ease(float v) {
        v = Math.clamp(v, 0.0F, 1.0F);
        return v * v * (3.0F - 2.0F * v);
    }

    private static Vec3 ring(Vec3 u, Vec3 v, double angle, double radius) {
        return u.scale(Math.cos(angle) * radius).add(v.scale(Math.sin(angle) * radius));
    }

    private static void emitDiamondMoteRaw(
            VertexConsumer b, Matrix4f m,
            double cx, double cy, double cz,
            double rx, double ry, double rz,
            double ux, double uy, double uz,
            double size, float alpha, float r, float g, float blue
    ) {
        double prx = rx * size, pry = ry * size, prz = rz * size;
        double pux = ux * size, puy = uy * size, puz = uz * size;
        float topX = (float) (cx + pux), topY = (float) (cy + puy), topZ = (float) (cz + puz);
        float botX = (float) (cx - pux), botY = (float) (cy - puy), botZ = (float) (cz - puz);
        float lftX = (float) (cx - prx), lftY = (float) (cy - pry), lftZ = (float) (cz - prz);
        float rgtX = (float) (cx + prx), rgtY = (float) (cy + pry), rgtZ = (float) (cz + prz);
        float rc = Math.clamp(r, 0.0F, 1.0F), gc = Math.clamp(g, 0.0F, 1.0F), bc = Math.clamp(blue, 0.0F, 1.0F), ac = Math.clamp(alpha, 0.0F, 1.0F);
        b.addVertex(m, topX, topY, topZ).setColor(rc, gc, bc, ac);
        b.addVertex(m, rgtX, rgtY, rgtZ).setColor(rc, gc, bc, ac);
        b.addVertex(m, botX, botY, botZ).setColor(rc, gc, bc, ac);
        b.addVertex(m, topX, topY, topZ).setColor(rc, gc, bc, ac);
        b.addVertex(m, botX, botY, botZ).setColor(rc, gc, bc, ac);
        b.addVertex(m, lftX, lftY, lftZ).setColor(rc, gc, bc, ac);
    }

    private static void emitSparkleStarRaw(
            VertexConsumer b, Matrix4f m,
            double cx, double cy, double cz,
            double rx, double ry, double rz,
            double ux, double uy, double uz,
            double armLen, double armHalfW, float alpha, float r, float g, float blue
    ) {
        float rc = Math.clamp(r, 0.0F, 1.0F), gc = Math.clamp(g, 0.0F, 1.0F), bc = Math.clamp(blue, 0.0F, 1.0F), ac = Math.clamp(alpha, 0.0F, 1.0F);
        double rlx = rx * armLen, rly = ry * armLen, rlz = rz * armLen;
        double uwX = ux * armHalfW, uwY = uy * armHalfW, uwZ = uz * armHalfW;
        float hlX = (float) (cx - rlx), hlY = (float) (cy - rly), hlZ = (float) (cz - rlz);
        float hrX = (float) (cx + rlx), hrY = (float) (cy + rly), hrZ = (float) (cz + rlz);
        float htX = (float) (cx + uwX), htY = (float) (cy + uwY), htZ = (float) (cz + uwZ);
        float hbX = (float) (cx - uwX), hbY = (float) (cy - uwY), hbZ = (float) (cz - uwZ);
        b.addVertex(m, hlX, hlY, hlZ).setColor(rc, gc, bc, ac);
        b.addVertex(m, htX, htY, htZ).setColor(rc, gc, bc, ac);
        b.addVertex(m, hrX, hrY, hrZ).setColor(rc, gc, bc, ac);
        b.addVertex(m, hlX, hlY, hlZ).setColor(rc, gc, bc, ac);
        b.addVertex(m, hrX, hrY, hrZ).setColor(rc, gc, bc, ac);
        b.addVertex(m, hbX, hbY, hbZ).setColor(rc, gc, bc, ac);

        double ulx = ux * armLen, uly = uy * armLen, ulz = uz * armLen;
        double rwX = rx * armHalfW, rwY = ry * armHalfW, rwZ = rz * armHalfW;
        float vtX = (float) (cx + ulx), vtY = (float) (cy + uly), vtZ = (float) (cz + ulz);
        float vbX = (float) (cx - ulx), vbY = (float) (cy - uly), vbZ = (float) (cz - ulz);
        float vlX = (float) (cx - rwX), vlY = (float) (cy - rwY), vlZ = (float) (cz - rwZ);
        float vrX = (float) (cx + rwX), vrY = (float) (cy + rwY), vrZ = (float) (cz + rwZ);
        b.addVertex(m, vtX, vtY, vtZ).setColor(rc, gc, bc, ac);
        b.addVertex(m, vrX, vrY, vrZ).setColor(rc, gc, bc, ac);
        b.addVertex(m, vbX, vbY, vbZ).setColor(rc, gc, bc, ac);
        b.addVertex(m, vtX, vtY, vtZ).setColor(rc, gc, bc, ac);
        b.addVertex(m, vbX, vbY, vbZ).setColor(rc, gc, bc, ac);
        b.addVertex(m, vlX, vlY, vlZ).setColor(rc, gc, bc, ac);
    }

    private static void ribbonRaw(
            VertexConsumer b, Matrix4f m,
            double ax, double ay, double az,
            double cx, double cy, double cz,
            double sideX, double sideY, double sideZ,
            float width, float alpha, float r, float g, float blue
    ) {
        double wx = sideX * width, wy = sideY * width, wz = sideZ * width;
        float rc = Math.clamp(r, 0.0F, 1.0F), gc = Math.clamp(g, 0.0F, 1.0F), bc = Math.clamp(blue, 0.0F, 1.0F), ac = Math.clamp(alpha, 0.0F, 1.0F);
        float a0x = (float) (ax - wx), a0y = (float) (ay - wy), a0z = (float) (az - wz);
        float a1x = (float) (ax + wx), a1y = (float) (ay + wy), a1z = (float) (az + wz);
        float c1x = (float) (cx + wx), c1y = (float) (cy + wy), c1z = (float) (cz + wz);
        float c0x = (float) (cx - wx), c0y = (float) (cy - wy), c0z = (float) (cz - wz);
        b.addVertex(m, a0x, a0y, a0z).setColor(rc, gc, bc, ac);
        b.addVertex(m, a1x, a1y, a1z).setColor(rc, gc, bc, ac);
        b.addVertex(m, c1x, c1y, c1z).setColor(rc, gc, bc, ac);
        b.addVertex(m, a0x, a0y, a0z).setColor(rc, gc, bc, ac);
        b.addVertex(m, c1x, c1y, c1z).setColor(rc, gc, bc, ac);
        b.addVertex(m, c0x, c0y, c0z).setColor(rc, gc, bc, ac);
    }

    private static void ribbon(VertexConsumer b, Matrix4f m, Vec3 a, Vec3 c, Vec3 side, float width, float alpha, float r, float g, float blue) {
        Vec3 w = side.scale(width);
        tri(b, m, a.subtract(w), a.add(w), c.add(w), r, g, blue, alpha);
        tri(b, m, a.subtract(w), c.add(w), c.subtract(w), r, g, blue, alpha);
    }

    private static void tri(VertexConsumer b, Matrix4f m, Vec3 a, Vec3 c, Vec3 d, float r, float g, float blue, float alpha) {
        float rc = Math.clamp(r, 0.0F, 1.0F);
        float gc = Math.clamp(g, 0.0F, 1.0F);
        float bc = Math.clamp(blue, 0.0F, 1.0F);
        float ac = Math.clamp(alpha, 0.0F, 1.0F);
        b.addVertex(m, (float) a.x, (float) a.y, (float) a.z).setColor(rc, gc, bc, ac);
        b.addVertex(m, (float) c.x, (float) c.y, (float) c.z).setColor(rc, gc, bc, ac);
        b.addVertex(m, (float) d.x, (float) d.y, (float) d.z).setColor(rc, gc, bc, ac);
    }

    private static void quad(VertexConsumer b, Matrix4f m, Vec3 c, Vec3 u, Vec3 v, float r, float g, float blue, float a) {
        tex(b, m, c.subtract(u).subtract(v), 0.0F, 1.0F, r, g, blue, a);
        tex(b, m, c.add(u).subtract(v), 1.0F, 1.0F, r, g, blue, a);
        tex(b, m, c.add(u).add(v), 1.0F, 0.0F, r, g, blue, a);
        tex(b, m, c.subtract(u).add(v), 0.0F, 0.0F, r, g, blue, a);
    }

    private static void tex(VertexConsumer b, Matrix4f m, Vec3 p, float u, float v, float r, float g, float blue, float a) {
        b.addVertex(m, (float) p.x, (float) p.y, (float) p.z)
                .setUv(u, v)
                .setColor(Math.clamp(r, 0.0F, 1.0F), Math.clamp(g, 0.0F, 1.0F), Math.clamp(blue, 0.0F, 1.0F), Math.clamp(a, 0.0F, 1.0F));
    }
}
