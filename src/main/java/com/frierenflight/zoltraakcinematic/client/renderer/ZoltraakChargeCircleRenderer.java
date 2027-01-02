// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.client.renderer;

import com.frierenflight.zoltraakcinematic.client.cinematic.CinematicRigController;
import com.frierenflight.zoltraakcinematic.client.renderer.ZoltraakPhotonBeamRenderer.FirstPersonCircleView;
import com.frierenflight.zoltraakcinematic.config.ZoltraakCinematicClientConfig;
import com.frierenflight.zoltraakcinematic.entity.ZoltraakChargeCircleEntity;
import com.frierenflight.zoltraakcinematic.entity.ZoltraakMode;
import com.frierenflight.zoltraakcinematic.logic.SpellMath;
import com.frierenflight.zoltraakcinematic.logic.ZoltraakChargeMath;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;
import org.joml.Vector3f;
import org.joml.Vector4f;

/**
 * MC 26.4 Renderpearl {@link EntityRenderer} for {@link ZoltraakChargeCircleEntity}
 * (Hold-RMB Convergent Zoltraak coplanar 3D procedural SDF magic circle).
 *
 * <p>Uses strict {@link EntityRenderState} extraction/submission separation with ZERO live
 * {@link ZoltraakChargeCircleEntity} references in {@link ChargeCircleRenderState} and ZERO raw OpenGL.</p>
 */
public final class ZoltraakChargeCircleRenderer
        extends EntityRenderer<ZoltraakChargeCircleEntity, ZoltraakChargeCircleRenderer.ChargeCircleRenderState> {

    /** Entity-free render snapshot for Convergent Zoltraak charging circles. */
    public static final class ChargeCircleRenderState extends EntityRenderState {
        public Vec3 origin = Vec3.ZERO;
        public Vec3 dir = new Vec3(0.0, 0.0, 1.0);
        public Vec3 entityPos = Vec3.ZERO;
        public double radius;
        public float chargeRatio;
        public float disperseProg;
        public float ageTicks;
        public float recoilAge = -1.0F;
        public boolean corrupted;
        public boolean isLocalFirstPerson;
        public FirstPersonCircleView fpCircle = FirstPersonCircleView.INACTIVE;
    }

    public ZoltraakChargeCircleRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.shadowRadius = 0.0F;
    }

    /** Lifecycle reset hook invoked on client level unload / disconnect. */
    public static void resetState() {
        // Stateless under MC 26.4 EntityRenderState + ZoltraakRenderPass deferred queue.
    }

    @Override
    public ChargeCircleRenderState createRenderState() {
        return new ChargeCircleRenderState();
    }

    @Override
    protected boolean affectedByCulling(ZoltraakChargeCircleEntity entity) {
        return false;
    }

    @Override
    public boolean shouldRender(ZoltraakChargeCircleEntity entity, Frustum frustum, double camX, double camY, double camZ, float partialTick) {
        return entity.shouldRender(camX, camY, camZ);
    }

    @Override
    public void extractRenderState(ZoltraakChargeCircleEntity entity, ChargeCircleRenderState state, float partialTick) {
        super.extractRenderState(entity, state, partialTick);

        float ageTicks = (float) entity.tickCount + partialTick;
        float chargeRatio = entity.getSmoothedChargeRatio(partialTick);
        float visualRatio = entity.getVisualChargeRatio(partialTick);
        float disperseProg = entity.getDisperseProgress(partialTick);
        boolean corrupted = entity.isCorrupted();

        int recoilTick = entity.getRecoilTick();
        float recoilAge = recoilTick >= 0 ? (ageTicks - (float) recoilTick) : -1.0F;

        Vec3 origin = entity.getVisualOrigin(partialTick);
        Vec3 dir = entity.getVisualDirection(partialTick);
        if (dir.lengthSqr() < 1.0E-6) {
            dir = new Vec3(0.0, 0.0, 1.0);
        } else {
            dir = dir.normalize();
        }

        double baseRadius = ZoltraakChargeMath.computeCircleRadius(visualRatio, corrupted);
        float snapScale = ageTicks < 4.2F ? SpellMath.animeCircleSnapScale(ageTicks, 18.0F) : 1.0F;
        float recoilKick = (recoilAge >= 0.0F && recoilAge < 2.2F)
                ? 1.0F + 0.06F * (float) Math.sin((recoilAge / 2.2F) * Math.PI)
                : 1.0F;
        double radius = baseRadius * snapScale * recoilKick;

        Minecraft mc = Minecraft.getInstance();
        boolean isLocalFirst = mc != null
                && mc.player != null
                && mc.options != null
                && entity.getOwnerId() == mc.player.getId()
                && mc.getCameraEntity() == mc.player
                && mc.options.getCameraType().isFirstPerson()
                && !CinematicRigController.isPlaying();
        FirstPersonCircleView fpCircle = isLocalFirst
                ? FirstPersonCircleView.resolveForOwner(entity.getOwnerId(), 48.0)
                : FirstPersonCircleView.INACTIVE;

        if (isLocalFirst && fpCircle.reduceVisuals()) {
            radius *= Math.min(0.88D, fpCircle.radiusScale() * 1.15D);
        }

        state.origin = origin;
        state.dir = dir;
        state.entityPos = entity.getPosition(partialTick);
        state.radius = radius;
        state.chargeRatio = chargeRatio;
        state.disperseProg = disperseProg;
        state.ageTicks = ageTicks;
        state.recoilAge = recoilAge;
        state.corrupted = corrupted;
        state.isLocalFirstPerson = isLocalFirst;
        state.fpCircle = fpCircle;
    }

    @Override
    public void submit(ChargeCircleRenderState state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState cameraState) {
        if (state.isInvisible) {
            return;
        }
        float bloomScale = ZoltraakCinematicClientConfig.getZoltraakGlow();
        if (bloomScale <= 0.004F) {
            return;
        }

        float baseAlpha = computeBaseAlpha(state);
        if (baseAlpha <= 0.003F || state.radius <= 0.02) {
            return;
        }

        Vec3 origin = state.origin;
        Vec3 dir = state.dir;
        Vec3 u = dir.cross(new Vec3(0.0, 1.0, 0.0));
        u = u.lengthSqr() < 0.01 ? new Vec3(1.0, 0.0, 0.0) : u.normalize();
        Vec3 v = u.cross(dir).normalize();

        Vec3 offset = origin.subtract(state.entityPos);
        pose.pushPose();
        pose.translate(offset.x, offset.y, offset.z);
        Matrix4f mat = new Matrix4f(pose.last().pose());
        Matrix4fc viewRot = cameraState.viewRotationMatrix;

        Vec3 camera = cameraState.pos.subtract(origin);
        Vec3 camRight = new Vec3(new Vector3f(1.0F, 0.0F, 0.0F).rotate(cameraState.orientation));
        Vec3 camUp = new Vec3(new Vector3f(0.0F, 1.0F, 0.0F).rotate(cameraState.orientation));

        Vec3 primaryCenter = dir.scale(0.03);
        Vec3 side = dir.cross(camera.subtract(primaryCenter));
        side = side.lengthSqr() < 1.0E-4 ? u : side.normalize();

        boolean black = state.corrupted;
        float stageT = computeStageT(state);
        double rot = computeSpinRot(state);
        boolean viewedFromBehind = camera.subtract(primaryCenter).dot(dir) < 0.0;
        float drawnCircleAlpha = baseAlpha * (state.isLocalFirstPerson ? state.fpCircle.phase2CircleAlphaScale() : 1.0F);
        boolean firingFlash = state.recoilAge >= 0.0F && state.recoilAge < 8.0F;
        float charge = smooth01(state.ageTicks / 14.0F);
        float ratio = state.chargeRatio;
        float collapseTremor = (!firingFlash && state.disperseProg <= 0.001F && state.ageTicks < 18.0F)
                ? SpellMath.animeAnticipationTremor(state.ageTicks, 18.0F)
                : 0.0F;
        float circleEquivScale = 1.15F + 0.70F * ratio;
        float focalScale = 0.85F + 0.85F * ratio;

        // 1. Single Coplanar 3D Procedural SDF Magic Circle
        if (drawnCircleAlpha > 0.002F) {
            ProceduralMagicCircleEmitter.submit3DStack(
                    viewRot, mat, primaryCenter, dir, u, v,
                    state.radius, rot, stageT, drawnCircleAlpha, black,
                    state.isLocalFirstPerson, false, state.fpCircle, viewedFromBehind, bloomScale
            );
        }

        Vector4f colorMod = ZoltraakPhotonBeamRenderer.bloomColorMod(bloomScale);

        // 2. Condensing Focal Pinpoint (charging) -> Flush Circular Aperture Bloom (firing)
        double muzzleSizeScale = state.isLocalFirstPerson ? state.fpCircle.phase2MuzzleSizeScale() : 1.0;
        float muzzle = firingFlash
                ? Math.max((float) Math.exp(-state.recoilAge * 0.30D), 0.55F * (1.0F - smooth01(state.recoilAge / 8.0F)))
                : (black ? charge * (0.85F + 0.25F * collapseTremor) : charge * (0.55F + 0.25F * collapseTremor));
        muzzle *= baseAlpha * (state.isLocalFirstPerson ? state.fpCircle.phase2MuzzleAlphaScale() : 1.0F);
        if (muzzle > 0.003F && muzzleSizeScale > 0.01) {
            final float fMuzzle = muzzle;
            final double size = (0.17 + charge * (black ? 0.35 : 0.34)
                    + (firingFlash ? (black ? 0.56 : 0.54) * Math.exp(-state.recoilAge * 0.24D) : 0.0))
                    * muzzleSizeScale * focalScale;
            final boolean lensFlares = ZoltraakCinematicClientConfig.isLensFlaresEnabled();
            final Vec3 fU = u;
            final Vec3 fV = v;

            ZoltraakPhotonBeamRenderer.submitGeometry(
                    ZoltraakRenderPipelines.CINEMATIC_FLARE_ADDITIVE,
                    viewRot,
                    colorMod,
                    ZoltraakRenderTypes.TEX_GLOW,
                    null,
                    1024,
                    addGlow -> {
                        if (black) {
                            if (firingFlash) {
                                quad(addGlow, mat, primaryCenter, camRight.scale(size * 2.15), camUp.scale(size * 2.15),
                                        0.153F, 0.310F, 0.522F, fMuzzle * 0.42F);
                                quad(addGlow, mat, primaryCenter.add(dir.scale(0.035)), camRight.scale(size * 1.05), camUp.scale(size * 1.05),
                                        0.502F, 0.447F, 0.820F, fMuzzle * 0.70F);
                                if (lensFlares) {
                                    quad(addGlow, mat, primaryCenter.add(dir.scale(0.04)), camRight.scale(size * 3.1), camUp.scale(size * 0.12),
                                            0.718F, 0.922F, 0.976F, fMuzzle * 0.78F);
                                    quad(addGlow, mat, primaryCenter.add(dir.scale(0.04)), camRight.scale(size * 0.09), camUp.scale(size * 1.8),
                                            0.502F, 0.447F, 0.820F, fMuzzle * 0.58F);
                                }
                            } else {
                                float pinch = 1.0F - 0.30F * collapseTremor;
                                Vec3 focalPos = primaryCenter.add(dir.scale(0.025));
                                quad(addGlow, mat, focalPos, camRight.scale(size * 0.92 * pinch), camUp.scale(size * 0.92 * pinch),
                                        0.412F, 0.482F, 0.757F, fMuzzle * (0.54F + 0.28F * collapseTremor));
                                if (lensFlares && charge > 0.22F) {
                                    double glintLen = size * (1.02 + 0.92 * collapseTremor);
                                    double glintW = size * (0.090 - 0.028 * collapseTremor);
                                    float glintA = fMuzzle * (0.42F + 0.46F * collapseTremor);
                                    quad(addGlow, mat, focalPos.add(dir.scale(0.008)), camRight.scale(glintLen), camUp.scale(glintW),
                                            0.718F, 0.922F, 0.976F, glintA);
                                    quad(addGlow, mat, focalPos.add(dir.scale(0.008)), camRight.scale(glintW), camUp.scale(glintLen * 0.84),
                                            0.502F, 0.447F, 0.820F, glintA * 0.82F);
                                }
                            }
                        } else {
                            if (firingFlash) {
                                quad(addGlow, mat, primaryCenter, fU.scale(size * 0.92), fV.scale(size * 0.92),
                                        0.306F, 0.431F, 0.949F, fMuzzle * 0.36F);
                                quad(addGlow, mat, primaryCenter.add(dir.scale(0.04)), fU.scale(size * 0.50), fV.scale(size * 0.50),
                                        0.960F, 0.990F, 1.000F, fMuzzle * 0.64F);
                            } else {
                                float pinch = 1.0F - 0.34F * collapseTremor;
                                Vec3 focalPos = primaryCenter.add(dir.scale(0.025));
                                quad(addGlow, mat, focalPos, camRight.scale(size * 0.84 * pinch), camUp.scale(size * 0.84 * pinch),
                                        0.369F, 0.560F, 0.960F, fMuzzle * (0.44F + 0.26F * collapseTremor));
                                quad(addGlow, mat, focalPos.add(dir.scale(0.01)), camRight.scale(size * 0.40 * pinch), camUp.scale(size * 0.40 * pinch),
                                        0.960F, 0.990F, 1.000F, fMuzzle * (0.74F + 0.24F * collapseTremor));
                                if (lensFlares && charge > 0.22F) {
                                    double glintLen = size * (0.92 + 0.90 * collapseTremor);
                                    double glintW = size * (0.088 - 0.028 * collapseTremor);
                                    float glintA = fMuzzle * (0.36F + 0.50F * collapseTremor);
                                    quad(addGlow, mat, focalPos.add(dir.scale(0.015)), camRight.scale(glintLen), camUp.scale(glintW),
                                            0.698F, 0.886F, 1.000F, glintA);
                                    quad(addGlow, mat, focalPos.add(dir.scale(0.015)), camRight.scale(glintW), camUp.scale(glintLen * 0.82),
                                            1.000F, 0.992F, 0.941F, glintA * 0.88F);
                                }
                            }
                        }
                    }
            );

            if (black) {
                ZoltraakPhotonBeamRenderer.submitGeometry(
                        ZoltraakRenderPipelines.CINEMATIC_FLARE_TRANSLUCENT,
                        viewRot,
                        colorMod,
                        ZoltraakRenderTypes.TEX_GLOW,
                        null,
                        512,
                        darkCoreGlow -> {
                            if (firingFlash) {
                                quad(darkCoreGlow, mat, primaryCenter.add(dir.scale(0.055)),
                                        camRight.scale(size * 0.60), camUp.scale(size * 0.60),
                                        0.020F, 0.012F, 0.039F, fMuzzle * 0.95F);
                            } else {
                                float pinch = 1.0F - 0.28F * collapseTremor;
                                quad(darkCoreGlow, mat, primaryCenter.add(dir.scale(0.04)),
                                        camRight.scale(size * 0.42 * pinch), camUp.scale(size * 0.42 * pinch),
                                        0.020F, 0.012F, 0.039F, fMuzzle * (0.82F + 0.16F * collapseTremor));
                            }
                        }
                );
            }
        }

        // 3. Rim Sparks, Drifting Motes, & Circle-Scaled Inward Mana Convergence Spirals
        final Vec3 fU = u;
        final Vec3 fV = v;
        final Vec3 fSide = side;
        ZoltraakPhotonBeamRenderer.submitGeometry(
                ZoltraakRenderPipelines.POSITION_COLOR_ADDITIVE,
                viewRot,
                colorMod,
                null,
                null,
                16384,
                lines -> {
                    if (drawnCircleAlpha > 0.002F) {
                        ProceduralMagicCircleEmitter.emitFloatingSparks(
                                lines, mat, primaryCenter, dir, fU, fV, fSide,
                                state.radius, state.ageTicks, stageT, drawnCircleAlpha, black, state.fpCircle
                        );
                    }

                    if (state.disperseProg <= 0.05F && !(state.recoilAge >= 0.0F && state.recoilAge < 6.0F)) {
                        if (black) {
                            ZoltraakRenderer.emitChargeConvergenceSpirals(
                                    lines, mat, primaryCenter, dir, fU, fV, fSide, camRight, camUp,
                                    state.ageTicks, charge, collapseTremor, circleEquivScale,
                                    state.fpCircle, state.isLocalFirstPerson, ZoltraakMode.SINGLE, true,
                                    0.412F, 0.482F, 0.757F, 0.502F, 0.447F, 0.820F
                            );
                        } else {
                            ZoltraakRenderer.emitChargeConvergenceSpirals(
                                    lines, mat, primaryCenter, dir, fU, fV, fSide, camRight, camUp,
                                    state.ageTicks, charge, collapseTremor, circleEquivScale,
                                    state.fpCircle, state.isLocalFirstPerson, ZoltraakMode.SINGLE, false,
                                    0.839F, 0.941F, 1.000F, 0.369F, 0.651F, 1.000F
                            );
                        }
                    }
                }
        );

        pose.popPose();
    }

    private static float computeStageT(ChargeCircleRenderState state) {
        if (state.disperseProg > 0.001F) {
            return 0.86F + 0.14F * Math.clamp(state.disperseProg, 0.0F, 1.0F);
        }
        if (state.recoilAge >= 0.0F && state.recoilAge < 8.0F) {
            return 0.75F + Math.clamp(state.recoilAge / 8.0F, 0.0F, 1.0F) * 0.11F;
        }
        float age = state.ageTicks;
        if (age < 4.2F) {
            return Math.clamp(age / 4.2F, 0.0F, 1.0F) * 0.48F;
        }
        if (age < 13.4F) {
            return 0.48F + Math.clamp((age - 4.2F) / 9.2F, 0.0F, 1.0F) * 0.18F;
        }
        return 0.66F + 0.09F * Math.clamp(state.chargeRatio, 0.0F, 1.0F);
    }

    private static float computeBaseAlpha(ChargeCircleRenderState state) {
        float intro = Math.clamp(state.ageTicks / 1.5F, 0.0F, 1.0F);
        float disperseFade = 1.0F - smooth01(state.disperseProg);
        return Math.clamp(intro * disperseFade, 0.0F, 1.0F);
    }

    private static double computeSpinRot(ChargeCircleRenderState state) {
        return SpellMath.animeCircleSnapRotation(state.ageTicks) / 0.38D;
    }

    private static void quad(VertexConsumer b, Matrix4f m, Vec3 c, Vec3 u, Vec3 v, float r, float g, float blue, float a) {
        float rc = Math.clamp(r, 0.0F, 1.0F);
        float gc = Math.clamp(g, 0.0F, 1.0F);
        float bc = Math.clamp(blue, 0.0F, 1.0F);
        float ac = Math.clamp(a, 0.0F, 1.0F);
        double cx = c.x, cy = c.y, cz = c.z;
        double ux = u.x, uy = u.y, uz = u.z;
        double vx = v.x, vy = v.y, vz = v.z;
        b.addVertex(m, (float) (cx - ux - vx), (float) (cy - uy - vy), (float) (cz - uz - vz)).setUv(0.0F, 1.0F).setColor(rc, gc, bc, ac);
        b.addVertex(m, (float) (cx + ux - vx), (float) (cy + uy - vy), (float) (cz + uz - vz)).setUv(1.0F, 1.0F).setColor(rc, gc, bc, ac);
        b.addVertex(m, (float) (cx + ux + vx), (float) (cy + uy + vy), (float) (cz + uz + vz)).setUv(1.0F, 0.0F).setColor(rc, gc, bc, ac);
        b.addVertex(m, (float) (cx - ux + vx), (float) (cy - uy + vy), (float) (cz - uz + vz)).setUv(0.0F, 0.0F).setColor(rc, gc, bc, ac);
    }

    private static float smooth01(float x) {
        float t = Math.clamp(x, 0.0F, 1.0F);
        return t * t * (3.0F - 2.0F * t);
    }
}
