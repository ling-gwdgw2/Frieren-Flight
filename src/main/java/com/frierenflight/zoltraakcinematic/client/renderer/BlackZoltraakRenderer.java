// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.client.renderer;

import com.frierenflight.zoltraakcinematic.client.renderer.ZoltraakPhotonBeamRenderer.FirstPersonCircleView;
import com.frierenflight.zoltraakcinematic.client.renderer.ZoltraakRenderer.BeamRenderState;
import com.frierenflight.zoltraakcinematic.config.ZoltraakCinematicClientConfig;
import com.frierenflight.zoltraakcinematic.entity.IZoltraakVisualEntity;
import com.frierenflight.zoltraakcinematic.entity.ZoltraakMode;
import com.frierenflight.zoltraakcinematic.logic.SpellMath;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider.Context;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;
import org.joml.Vector3f;
import org.joml.Vector4f;

/**
 * Qual's Corrupted / Black Zoltraak renderer for MC 26.4 Renderpearl (zero raw OpenGL, zero live
 * {@link Entity} references in render state). Submits 2-pass 48-byte {@code cinematic_abyssal_beam}
 * volumetric ray-capsule draws (void-black core + electric indigo/cyan aura), corrupted SDF magic
 * circle, dual-blend singularity muzzle, perimeter speed threads, Mach shock rings, and 3D Sakuga impact.
 */
public final class BlackZoltraakRenderer<T extends Entity & IZoltraakVisualEntity>
        extends EntityRenderer<T, BeamRenderState> {

    private static final int SHOCK_RING_SEGS = 44;
    private static final float[] RING44_COS = new float[SHOCK_RING_SEGS + 1];
    private static final float[] RING44_SIN = new float[SHOCK_RING_SEGS + 1];

    static {
        for (int i = 0; i <= SHOCK_RING_SEGS; i++) {
            double a = i * (Math.PI * 2.0 / SHOCK_RING_SEGS);
            RING44_COS[i] = (float) Math.cos(a);
            RING44_SIN[i] = (float) Math.sin(a);
        }
    }

    public BlackZoltraakRenderer(Context context) {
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
        ZoltraakRenderer.extractBeamState(entity, state, partialTick);
    }

    @Override
    public void submit(BeamRenderState state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState cameraState) {
        submitBeam(state, pose, cameraState);
    }

    /** Submits Qual's 2-Pass MADHOUSE Black Zoltraak beam from a pre-extracted {@link BeamRenderState}. */
    public static void submitBeam(BeamRenderState state, PoseStack pose, CameraRenderState cameraState) {
        float bloomScale = state.mode == ZoltraakMode.LARGE
                ? ZoltraakCinematicClientConfig.getGreatZoltraakGlow()
                : (state.mode == ZoltraakMode.RAPID
                        ? ZoltraakCinematicClientConfig.getBarrageGlow()
                        : ZoltraakCinematicClientConfig.getZoltraakGlow());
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
        if (state.mode == ZoltraakMode.RAPID) {
            circleAlpha = 0.72F * ease(t / 4.0F) * (1.0F - ease((shot - 2.0F) / 8.0F));
        }

        double radius = (state.mode == ZoltraakMode.LARGE
                ? 6.2
                : (state.mode == ZoltraakMode.RAPID ? 1.15 : 1.85 * state.scale))
                * SpellMath.animeCircleSnapScale(rawAge, chargeTicks);
        FirstPersonCircleView fpCircle = state.fpCircle;
        if (state.firstPerson && state.mode == ZoltraakMode.RAPID) {
            radius *= 0.6;
        }

        Vec3 primaryCenter = dir.scale(0.03);
        Vec3 beamDir = dir;
        Vec3 beamU = u;
        Vec3 beamV = v;
        double head = (state.fired && shot >= 0.0F) ? state.weldedHead() : 0.0;
        double halfWidthBase = 1.78;
        double fpMuzzleScale = state.mode == ZoltraakMode.SINGLE
                ? fpCircle.phase2MuzzleSizeScale()
                : (state.firstPerson ? 0.56 : 1.0);
        float fpComfortFade = 0.0F;

        if (state.firstPerson && state.mode == ZoltraakMode.SINGLE) {
            ZoltraakRenderer.FirstPersonBeamFrame fpFrame = ZoltraakRenderer.resolveFirstPersonBeamFrame(
                    state, shot, camera, camRight, camUp
            );
            primaryCenter = fpFrame.primaryCenter();
            beamDir = fpFrame.beamDir();
            beamU = fpFrame.beamU();
            beamV = fpFrame.beamV();
            if (state.chargeRatio < 0.0F) {
                head = fpFrame.beamHead();
            }
            radius *= fpFrame.circleRadiusScale();
            halfWidthBase = fpFrame.beamHalfWidthBase();
            fpMuzzleScale = fpFrame.muzzleSizeScale();
            fpComfortFade = fpFrame.fpComfortFade();
        }

        Vec3 side = beamDir.cross(camera.subtract(primaryCenter));
        side = side.lengthSqr() < 1.0E-4 ? beamU : side.normalize();

        float tremor = SpellMath.animeAnticipationTremor(rawAge, chargeTicks);
        Vec3 circleCenter = primaryCenter;
        if (tremor > 0.001F && !fpCircle.reduceVisuals()) {
            double jitU = (Math.sin(rawAge * 29.0) * 0.022 + Math.cos(rawAge * 47.0) * 0.014) * tremor * state.scale;
            double jitV = (Math.cos(rawAge * 33.0) * 0.022 + Math.sin(rawAge * 53.0) * 0.014) * tremor * state.scale;
            circleCenter = primaryCenter.add(beamU.scale(jitU)).add(beamV.scale(jitV));
        }

        double snapRot = SpellMath.animeCircleSnapRotation(rawAge) / 0.38;
        boolean viewedFromBehind = camera.subtract(primaryCenter).dot(beamDir) < 0.0;
        float charge = ease(t / 14.0F);
        float widthScale = state.fired && shot >= 0.0F ? SpellMath.animeBeamWidthScale(shot) : 0.0F;
        float energy = state.fired && shot >= 0.0F ? SpellMath.animeBeamEnergy(shot) : 0.0F;
        float muzzle = shot < 0.0F
                ? charge * (0.85F + 0.25F * tremor)
                : Math.max((float) Math.exp(-Math.max(0.0F, shot) * 0.28), energy * 0.85F);
        double widthMult = state.scale * Math.max(0.18F, widthScale);
        double halfWidth = halfWidthBase * widthMult;
        boolean hasBeam = state.fired && shot >= 0.0F && head > 0.05 && energy > 0.0F && widthScale > 0.005F;

        if (viewedFromBehind && hasBeam) {
            ZoltraakPhotonBeamRenderer.submitTwoPassAnalyticDarkBeam(
                    viewRot, mat, primaryCenter, beamDir, beamU, beamV, camera,
                    fpComfortFade, head, halfWidth, t, energy, bloomScale
            );
        }

        float drawnCircleAlpha = state.skipMagicCircle
                ? 0.0F
                : (circleAlpha * (state.mode == ZoltraakMode.SINGLE ? fpCircle.phase2CircleAlphaScale() : 1.0F));
        float stageT = ProceduralMagicCircleEmitter.singleStageT(rawAge, chargeTicks, shot);
        if (drawnCircleAlpha > 0.001F) {
            ProceduralMagicCircleEmitter.submit3DStack(
                    viewRot, mat, circleCenter, beamDir, beamU, beamV,
                    radius, snapRot, stageT, drawnCircleAlpha, true,
                    state.firstPerson && state.mode == ZoltraakMode.SINGLE, false, fpCircle, viewedFromBehind, bloomScale
            );
        }

        Vector4f colorMod = ZoltraakPhotonBeamRenderer.bloomColorMod(bloomScale);

        // Muzzle flash: Additive Cold Indigo-Periwinkle & Ice-Cyan rays FIRST, then Translucent Void Black singularity ON TOP
        double muzzleSizeScale = fpMuzzleScale;
        muzzle *= state.mode == ZoltraakMode.SINGLE
                ? fpCircle.phase2MuzzleAlphaScale()
                : (state.firstPerson ? 0.75F : 1.0F);
        if (muzzle > 0.003F && muzzleSizeScale > 0.01) {
            final Vec3 fPrimary = primaryCenter;
            final Vec3 fCircle = circleCenter;
            final Vec3 fBeamDir = beamDir;
            final float fMuzzle = muzzle;
            final double size = (0.17 + charge * 0.35 + (shot >= 0.0F ? 0.56 * Math.exp(-shot * 0.24) : 0.0))
                    * muzzleSizeScale * state.scale;
            final boolean lensFlares = ZoltraakCinematicClientConfig.isLensFlaresEnabled();

            ZoltraakPhotonBeamRenderer.submitGeometry(
                    ZoltraakRenderPipelines.CINEMATIC_FLARE_ADDITIVE,
                    viewRot,
                    colorMod,
                    ZoltraakRenderTypes.TEX_GLOW,
                    null,
                    1024,
                    addGlow -> {
                        if (shot >= 0.0F) {
                            quad(addGlow, mat, fPrimary, camRight.scale(size * 2.15), camUp.scale(size * 2.15), 0.153F, 0.310F, 0.522F, fMuzzle * 0.42F);
                            quad(addGlow, mat, fPrimary.add(fBeamDir.scale(0.035)), camRight.scale(size * 1.05), camUp.scale(size * 1.05), 0.502F, 0.447F, 0.820F, fMuzzle * 0.70F);
                            if (lensFlares) {
                                quad(addGlow, mat, fPrimary.add(fBeamDir.scale(0.04)), camRight.scale(size * 3.1), camUp.scale(size * 0.12), 0.718F, 0.922F, 0.976F, fMuzzle * 0.78F);
                                quad(addGlow, mat, fPrimary.add(fBeamDir.scale(0.04)), camRight.scale(size * 0.09), camUp.scale(size * 1.8), 0.502F, 0.447F, 0.820F, fMuzzle * 0.58F);
                            }
                        } else {
                            float pinch = 1.0F - 0.30F * tremor;
                            Vec3 focalPos = fCircle.add(fBeamDir.scale(0.025));
                            quad(addGlow, mat, focalPos, camRight.scale(size * 0.92 * pinch), camUp.scale(size * 0.92 * pinch), 0.412F, 0.482F, 0.757F, fMuzzle * (0.54F + 0.28F * tremor));
                            if (lensFlares && charge > 0.22F) {
                                double glintLen = size * (1.02 + 0.92 * tremor);
                                double glintW = size * (0.090 - 0.028 * tremor);
                                float glintA = fMuzzle * (0.42F + 0.46F * tremor);
                                quad(addGlow, mat, focalPos.add(fBeamDir.scale(0.008)), camRight.scale(glintLen), camUp.scale(glintW), 0.718F, 0.922F, 0.976F, glintA);
                                quad(addGlow, mat, focalPos.add(fBeamDir.scale(0.008)), camRight.scale(glintW), camUp.scale(glintLen * 0.84), 0.502F, 0.447F, 0.820F, glintA * 0.82F);
                            }
                        }
                    }
            );

            ZoltraakPhotonBeamRenderer.submitGeometry(
                    ZoltraakRenderPipelines.CINEMATIC_FLARE_TRANSLUCENT,
                    viewRot,
                    colorMod,
                    ZoltraakRenderTypes.TEX_GLOW,
                    null,
                    512,
                    darkCoreGlow -> {
                        if (shot >= 0.0F) {
                            quad(darkCoreGlow, mat, fPrimary.add(fBeamDir.scale(0.055)), camRight.scale(size * 0.60), camUp.scale(size * 0.60), 0.020F, 0.012F, 0.039F, fMuzzle * 0.95F);
                        } else {
                            float pinch = 1.0F - 0.28F * tremor;
                            quad(darkCoreGlow, mat, fCircle.add(fBeamDir.scale(0.04)), camRight.scale(size * 0.42 * pinch), camUp.scale(size * 0.42 * pinch), 0.020F, 0.012F, 0.039F, fMuzzle * (0.82F + 0.16F * tremor));
                        }
                    }
            );
        }

        if (!viewedFromBehind && hasBeam) {
            ZoltraakPhotonBeamRenderer.submitTwoPassAnalyticDarkBeam(
                    viewRot, mat, primaryCenter, beamDir, beamU, beamV, camera,
                    fpComfortFade, head, halfWidth, t, energy, bloomScale
            );
        }

        final Vec3 fCircleCenter = circleCenter;
        final Vec3 fPrimaryCenter = primaryCenter;
        final Vec3 fBeamDir = beamDir;
        final Vec3 fBeamU = beamU;
        final Vec3 fBeamV = beamV;
        final Vec3 fSide = side;
        final double fRadius = radius;
        final double fHead = head;
        final double fHalfWidth = halfWidth;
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
                                fRadius, rawAge, stageT, drawnCircleAlpha, true, fpCircle
                        );
                    }

                    if (shot < 0.0F) {
                        ZoltraakRenderer.emitChargeConvergenceSpirals(
                                lines, mat, fCircleCenter, fBeamDir, fBeamU, fBeamV, fSide, camRight, camUp,
                                rawAge, charge, tremor, state.scale, fpCircle, state.firstPerson, state.mode, true,
                                0.412F, 0.482F, 0.757F, 0.502F, 0.447F, 0.820F
                        );
                    }

                    if (state.fired && shot >= 0.0F && fHasBeam) {
                        Vec3 a = fPrimaryCenter;
                        double localOuterR = fHalfWidth * 0.31;

                        // 8 Restrained dual-tone perimeter speed threads strictly along silhouette flanks
                        for (int k = 0; k < 8; k++) {
                            double z = (shot * 8.6F + k * 6.41) % Math.max(1.0, fHead);
                            double r = localOuterR + (0.14 + 0.07 * Math.sin(t * 0.75 + k)) * state.scale;
                            Vec3 radial = ring(fBeamU, fBeamV, k * 2.4 + t * 0.10, r);
                            double sideAlign = Math.abs(radial.normalize().dot(fSide));
                            if (sideAlign < 0.54) {
                                continue;
                            }
                            boolean iceAccent = (k % 3 == 0);
                            float sr = iceAccent ? 0.718F : 0.502F;
                            float sg = iceAccent ? 0.922F : 0.447F;
                            float sb = iceAccent ? 0.976F : 0.820F;
                            ribbon(
                                    lines, mat,
                                    a.add(fBeamDir.scale(Math.max(0.0, z - 2.4))).add(radial),
                                    a.add(fBeamDir.scale(z)).add(radial),
                                    fSide, (iceAccent ? 0.0085F : 0.0070F) * state.scale,
                                    energy * 0.56F * (float) sideAlign, sr, sg, sb
                            );
                        }

                        // Razor-thin expanding Ice-Cyan / Periwinkle 3D Mach shock rings flying downrange
                        int machRingCount = state.chargeRatio >= 0.70F ? 4 : (state.chargeRatio >= 0.30F ? 3 : 2);
                        for (int k = 0; k < machRingCount; k++) {
                            float ringAge = shot - k * 1.8F;
                            double z = ringAge * 4.1;
                            if (ringAge > 0.08F && z > 0.32 && z < fHead) {
                                float ringFade = (1.0F - ease(ringAge / 9.0F)) * energy;
                                if (ringFade > 0.015F) {
                                    double r = localOuterR + ((state.firstPerson ? 0.16 : 0.22) + ringAge * 0.09) * state.scale;
                                    float rWidth = (0.012F * (1.0F - 0.35F * ease(ringAge / 9.0F))) * state.scale;
                                    fastRing44(lines, mat, a.add(fBeamDir.scale(z)), fBeamU, fBeamV, r, rWidth, ringFade * 0.50F, 0.718F, 0.922F, 0.976F);
                                }
                            }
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
                    t, dt, state.impactScale, true, state.mode == ZoltraakMode.LARGE, impactDur
            );
        }

        pose.popPose();
    }

    private static float ease(float v) {
        v = Math.clamp(v, 0.0F, 1.0F);
        return v * v * (3.0F - 2.0F * v);
    }

    private static Vec3 ring(Vec3 u, Vec3 v, double angle, double radius) {
        return u.scale(Math.cos(angle) * radius).add(v.scale(Math.sin(angle) * radius));
    }

    private static void fastRing44(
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

        for (int i = 0; i < SHOCK_RING_SEGS; i++) {
            float c0 = RING44_COS[i], s0 = RING44_SIN[i];
            float c1 = RING44_COS[i + 1], s1 = RING44_SIN[i + 1];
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
