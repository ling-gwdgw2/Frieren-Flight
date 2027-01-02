// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.client.renderer;

import com.frierenflight.zoltraakcinematic.client.renderer.ZoltraakPhotonBeamRenderer.FirstPersonCircleView;
import com.frierenflight.zoltraakcinematic.client.renderer.ZoltraakRenderer.BeamRenderState;
import com.frierenflight.zoltraakcinematic.config.ZoltraakCinematicClientConfig;
import com.frierenflight.zoltraakcinematic.entity.IZoltraakVisualEntity;
import com.frierenflight.zoltraakcinematic.logic.SpellMath;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider.Context;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;
import org.joml.Vector3f;
import org.joml.Vector4f;
import org.lwjgl.system.MemoryStack;

import java.nio.ByteBuffer;

/**
 * Colossal Great Zoltraak / Great Corrupted Zoltraak renderer for MC 26.4 Renderpearl.
 *
 * <p>Packs exact 16-byte {@code GreatBeamPushConstants} ({@code vec4 BeamParams}) for
 * {@code cinematic_great_photon} / {@code cinematic_great_abyssal} and delegates the 10 cel-shaded
 * backwash plasma plumes ({@code cinematic_plasma_plume}, 16B PC) to
 * {@link ZoltraakPhotonBeamRenderer#submitGreatPlasmaPlumes}.</p>
 */
public final class GreatZoltraakRenderer<T extends Entity & IZoltraakVisualEntity>
        extends EntityRenderer<T, BeamRenderState> {

    private static final int CYL_SIDES = 36;
    private static final int CYL_BODY_SEGS = 16;
    private static final int CYL_CAP_SEGS = 8;
    private static final int CYL_RINGS = CYL_BODY_SEGS + CYL_CAP_SEGS + 1;
    private static final int SHOCK_RING_SEGS = 64;

    private static final float[] CYL36_COS = new float[CYL_SIDES + 1];
    private static final float[] CYL36_SIN = new float[CYL_SIDES + 1];
    private static final float[] RING64_COS = new float[SHOCK_RING_SEGS + 1];
    private static final float[] RING64_SIN = new float[SHOCK_RING_SEGS + 1];

    static {
        for (int i = 0; i <= CYL_SIDES; i++) {
            double a = i * (Math.PI * 2.0 / CYL_SIDES);
            CYL36_COS[i] = (float) Math.cos(a);
            CYL36_SIN[i] = (float) Math.sin(a);
        }
        for (int i = 0; i <= SHOCK_RING_SEGS; i++) {
            double a = i * (Math.PI * 2.0 / SHOCK_RING_SEGS);
            RING64_COS[i] = (float) Math.cos(a);
            RING64_SIN[i] = (float) Math.sin(a);
        }
    }

    public GreatZoltraakRenderer(Context context) {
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

    /** Submits the colossal Great Zoltraak / Great Corrupted Zoltraak pillar from a pre-extracted {@link BeamRenderState}. */
    public static void submitBeam(BeamRenderState state, PoseStack pose, CameraRenderState cameraState) {
        float bloomScale = ZoltraakCinematicClientConfig.getGreatZoltraakGlow();
        if (bloomScale <= 0.004F) {
            return;
        }
        float t = state.rawAge;
        float release = t - 20.0F;
        float charge = ease(t / 18.0F);
        float fade = 1.0F - ease((t - 100.0F) / 26.0F);
        if (t < 0.0F || fade <= 0.0F) {
            return;
        }

        Vec3 origin = state.origin;
        Vec3 dir = state.dir;
        Vec3 u = state.u;
        Vec3 v = state.v;
        Vec3 shift = origin.subtract(state.entityPos);

        pose.pushPose();
        pose.translate(shift.x, shift.y, shift.z);
        Matrix4f mat = new Matrix4f(pose.last().pose());
        Matrix4fc viewRot = cameraState.viewRotationMatrix;

        Vec3 camera = cameraState.pos.subtract(origin);
        Vec3 side = dir.cross(camera);
        side = side.lengthSqr() < 0.01 ? u : side.normalize();
        Vec3 cameraRight = new Vec3(new Vector3f(1.0F, 0.0F, 0.0F).rotate(cameraState.orientation));
        Vec3 cameraUp = new Vec3(new Vector3f(0.0F, 1.0F, 0.0F).rotate(cameraState.orientation));
        boolean black = state.black;
        Vector4f colorMod = ZoltraakPhotonBeamRenderer.bloomColorMod(bloomScale);

        // 1. Subtle atmospheric aura haze behind the colossal 9.3m magic circle
        RenderPipeline hazePipe = black
                ? ZoltraakRenderPipelines.CINEMATIC_FLARE_TRANSLUCENT
                : ZoltraakRenderPipelines.CINEMATIC_FLARE_ADDITIVE;
        float hazeR = black ? 0.412F : 0.278F;
        float hazeG = black ? 0.482F : 0.384F;
        float hazeB = black ? 0.757F : 0.788F;
        ZoltraakPhotonBeamRenderer.submitGeometry(
                hazePipe,
                viewRot,
                colorMod,
                ZoltraakRenderTypes.TEX_GLOW,
                null,
                2048,
                haze -> {
                    for (int k = 0; k < 8; k++) {
                        double phase = (t * 0.010 + k * 0.618) % 1.0;
                        double a = k * 2.399;
                        Vec3 p = radial(u, v, a, 2.8 + phase * 4.2).add(v.scale(-3.2)).add(dir.scale(-1.0 - phase * 1.8));
                        double size = 1.9 + phase * 1.8;
                        quad(
                                haze, mat, p, cameraRight.scale(size), cameraUp.scale(size * 0.62),
                                hazeR, hazeG, hazeB, charge * fade * (float) Math.sin(phase * Math.PI) * 0.20F
                        );
                    }
                }
        );

        double sealRadius = 9.3 * SpellMath.animeCircleSnapScale(t, 20.0F);
        double baseRot = SpellMath.animeCircleSnapRotation(t);
        float sealStageT = ProceduralMagicCircleEmitter.greatStageT(t, release);
        float sealAlpha = Math.clamp(t / 1.5F, 0.0F, 1.0F) * fade;
        boolean behindSeal = camera.dot(dir) < -0.08;
        if (!behindSeal && sealRadius > 0.01 && sealAlpha > 0.004F) {
            ProceduralMagicCircleEmitter.submit3DStack(
                    viewRot, mat, dir.scale(-0.08), dir, u, v,
                    sealRadius, baseRot, sealStageT, sealAlpha, black,
                    false, true, FirstPersonCircleView.INACTIVE, false, bloomScale
            );
        }

        // 2. Dramatic Charge-Up Phase (Ticks 0..20): Condensing focal singularity
        float chargePinch = SpellMath.computeGreatZoltraakChargePinch(t);
        if (release < 0.0F && chargePinch > 0.005F) {
            Vec3 focalPos = dir.scale(0.06);
            double orbR = 1.6 + 3.8 * chargePinch;
            boolean lensFlares = ZoltraakCinematicClientConfig.isLensFlaresEnabled();
            float squeezeBoost = Math.clamp((t - 13.0F) / 7.0F, 0.0F, 1.0F);

            ZoltraakPhotonBeamRenderer.submitGeometry(
                    ZoltraakRenderPipelines.CINEMATIC_FLARE_ADDITIVE,
                    viewRot,
                    colorMod,
                    ZoltraakRenderTypes.TEX_GLOW,
                    null,
                    1024,
                    addC -> {
                        if (black) {
                            quad(addC, mat, focalPos, cameraRight.scale(orbR * 1.65), cameraUp.scale(orbR * 1.65), 0.412F, 0.482F, 0.757F, charge * (0.58F + 0.30F * squeezeBoost));
                            if (lensFlares && t > 5.0F) {
                                quad(addC, mat, focalPos, cameraRight.scale(orbR * (2.2 + 2.2 * squeezeBoost)), cameraUp.scale(orbR * 0.14), 0.718F, 0.922F, 0.976F, charge * (0.46F + 0.48F * squeezeBoost));
                                quad(addC, mat, focalPos, cameraRight.scale(orbR * 0.11), cameraUp.scale(orbR * (1.8 + 1.4 * squeezeBoost)), 0.502F, 0.447F, 0.820F, charge * (0.40F + 0.42F * squeezeBoost));
                            }
                        } else {
                            quad(addC, mat, focalPos, cameraRight.scale(orbR * 1.50), cameraUp.scale(orbR * 1.50), 0.306F, 0.431F, 0.949F, charge * (0.50F + 0.32F * squeezeBoost));
                            quad(addC, mat, focalPos.add(dir.scale(0.03)), cameraRight.scale(orbR * 0.72), cameraUp.scale(orbR * 0.72), 0.970F, 0.992F, 1.000F, charge * (0.78F + 0.20F * squeezeBoost));
                            if (lensFlares && t > 5.0F) {
                                quad(addC, mat, focalPos.add(dir.scale(0.04)), cameraRight.scale(orbR * (2.4 + 2.4 * squeezeBoost)), cameraUp.scale(orbR * 0.13), 0.722F, 0.863F, 1.000F, charge * (0.42F + 0.50F * squeezeBoost));
                                quad(addC, mat, focalPos.add(dir.scale(0.04)), cameraRight.scale(orbR * 0.10), cameraUp.scale(orbR * (1.9 + 1.5 * squeezeBoost)), 1.000F, 1.000F, 1.000F, charge * (0.38F + 0.44F * squeezeBoost));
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
                        darkC -> quad(darkC, mat, focalPos.add(dir.scale(0.04)), cameraRight.scale(orbR * 0.86), cameraUp.scale(orbR * 0.86), 0.020F, 0.012F, 0.039F, charge * (0.85F + 0.13F * squeezeBoost))
                );
            }
        }

        // 3. Monumental Great Beam Pillar (16B GreatBeamPushConstants: BeamParams)
        double front = (state.fired && release >= 0.0F) ? state.beamFront : 0.0;
        double tail = release > 80.0F ? (release - 80.0F) * 2.5 : 0.0;
        float widthScale = (state.fired && release >= 0.0F) ? SpellMath.animeGreatBeamWidthScale(release) : 0.0F;
        float bodyFade = (state.fired && release >= 0.0F) ? SpellMath.animeGreatBeamEnergy(release) : 0.0F;
        if (state.fired && release >= 0.0F && front > tail + 0.15 && widthScale > 0.005F && bodyFade > 0.005F) {
            final double beamFront = front;
            final double beamTail = tail;
            final double beamWidth = 22.5 * widthScale;
            final float beamSpan = (float) Math.max(0.025, beamFront - beamTail);
            final Vec3 fSide = side;

            if (black) {
                // Pass 1 (Translucent): Shadow veil (uv.y 0..1) + 36-side 3D Fresnel Void Pillar (uv.y 2..3)
                try (MemoryStack stack = MemoryStack.stackPush()) {
                    ByteBuffer pc1 = ZoltraakPhotonBeamRenderer.packGreatBeamPushConstants(stack, t, beamSpan, (float) beamWidth);
                    ZoltraakPhotonBeamRenderer.submitGeometry(
                            ZoltraakRenderPipelines.CINEMATIC_GREAT_ABYSSAL_TRANSLUCENT,
                            viewRot,
                            colorMod,
                            null,
                            pc1,
                            65536,
                            beam -> {
                                rimBeam(beam, mat, dir.scale(beamTail), dir.scale(beamFront), fSide, beamWidth, t, bodyFade, 0.0F);
                                volumeBeam(beam, mat, dir, u, v, camera, beamTail, beamFront, beamWidth, t, bodyFade);
                            }
                    );
                }

                // Pass 2 (Additive): Electric Violet Rim + Stippled Outer Aura (uv.y 4..5)
                double auraW = beamWidth * 1.14;
                try (MemoryStack stack = MemoryStack.stackPush()) {
                    ByteBuffer pc2 = ZoltraakPhotonBeamRenderer.packGreatBeamPushConstants(stack, t, beamSpan, (float) auraW);
                    ZoltraakPhotonBeamRenderer.submitGeometry(
                            ZoltraakRenderPipelines.CINEMATIC_GREAT_ABYSSAL_ADDITIVE,
                            viewRot,
                            colorMod,
                            null,
                            pc2,
                            512,
                            auraBeam -> rimBeam(auraBeam, mat, dir.scale(beamTail), dir.scale(beamFront), fSide, auraW, t, bodyFade, 4.0F)
                    );
                }
            } else {
                // Outer architectural ultramarine-violet halo FIRST, then 3D pure-white pillar ON TOP
                try (MemoryStack stack = MemoryStack.stackPush()) {
                    ByteBuffer pc = ZoltraakPhotonBeamRenderer.packGreatBeamPushConstants(stack, t, beamSpan, (float) beamWidth);
                    ZoltraakPhotonBeamRenderer.submitGeometry(
                            ZoltraakRenderPipelines.CINEMATIC_GREAT_PHOTON,
                            viewRot,
                            colorMod,
                            null,
                            pc,
                            65536,
                            beam -> {
                                rimBeam(beam, mat, dir.scale(beamTail), dir.scale(beamFront), fSide, beamWidth, t, bodyFade, 0.0F);
                                volumeBeam(beam, mat, dir, u, v, camera, beamTail, beamFront, beamWidth, t, bodyFade);
                            }
                    );
                }
            }
        }

        // 4. Release Discharge Burst
        if (release >= 0.0F && release < 10.0F) {
            float power = (float) Math.exp(-release * 0.38);
            boolean lensFlares = ZoltraakCinematicClientConfig.isLensFlaresEnabled();
            ZoltraakPhotonBeamRenderer.submitGeometry(
                    ZoltraakRenderPipelines.CINEMATIC_FLARE_ADDITIVE,
                    viewRot,
                    colorMod,
                    ZoltraakRenderTypes.TEX_GLOW,
                    null,
                    1024,
                    burst -> {
                        if (black) {
                            quad(burst, mat, dir.scale(0.08), u.scale(14.0), v.scale(14.0), 0.412F, 0.482F, 0.757F, power * 0.78F);
                            if (lensFlares) {
                                quad(burst, mat, dir.scale(0.10), u.scale(19.5), v.scale(0.36), 0.718F, 0.922F, 0.976F, power * 0.90F);
                                quad(burst, mat, dir.scale(0.105), u.scale(0.30), v.scale(11.5), 0.502F, 0.447F, 0.820F, power * 0.68F);
                            }
                        } else {
                            quad(burst, mat, dir.scale(0.09), u.scale(13.8), v.scale(13.8), 0.176F, 0.196F, 0.627F, power * 0.56F);
                            quad(burst, mat, dir.scale(0.11), u.scale(10.0), v.scale(10.0), 0.306F, 0.431F, 0.949F, power * 0.82F);
                            if (lensFlares) {
                                quad(burst, mat, dir.scale(0.12), u.scale(19.0), v.scale(0.34), 0.960F, 0.990F, 1.000F, power * 0.95F);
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
                        darkBurst -> quad(darkBurst, mat, dir.scale(0.13), u.scale(6.8), v.scale(6.8), 0.020F, 0.012F, 0.039F, power * 0.94F)
                );
            }
        }

        // 5. Additive Line Effects: Floating Sparks, Charge Convergence Lines & Pinch Ring, Travelling 64-Seg Mach Shock Rings
        final Vec3 fSide = side;
        final double fFront = front;
        final double fTail = tail;
        ZoltraakPhotonBeamRenderer.submitGeometry(
                ZoltraakRenderPipelines.POSITION_COLOR_ADDITIVE,
                viewRot,
                colorMod,
                null,
                null,
                24576,
                lightBuffer -> {
                    if (!behindSeal) {
                        ProceduralMagicCircleEmitter.emitFloatingSparks(
                                lightBuffer, mat, dir.scale(-0.08), dir, u, v, fSide,
                                sealRadius, t, sealStageT, sealAlpha, black, FirstPersonCircleView.INACTIVE
                        );
                    }

                    if (release < 0.0F && chargePinch > 0.005F) {
                        float squeezeBoost = Math.clamp((t - 13.0F) / 7.0F, 0.0F, 1.0F);
                        float cr1 = 0.718F, cg1 = 0.922F, cb1 = 0.976F;
                        float cr2 = black ? 0.502F : 0.278F;
                        float cg2 = black ? 0.447F : 0.384F;
                        float cb2 = black ? 0.820F : 0.788F;

                        for (int k = 0; k < 36; k++) {
                            double p = (t * (0.055 + 0.035 * squeezeBoost) + k * 0.6180339) % 1.0;
                            double inv = 1.0 - p;
                            double ang = k * 2.3999632 + (black ? 0.45 : -0.45) * p;
                            double rHead = (inv * inv) * 11.2 + 0.35;
                            double rTail = rHead + 1.2 + 2.6 * p;
                            double zOff = (((k % 5) - 2) * 0.75) * inv;
                            Vec3 pHead = radial(u, v, ang, rHead).add(dir.scale(zOff));
                            Vec3 pTail = radial(u, v, ang + (black ? -0.05 : 0.05), rTail).add(dir.scale(zOff * 1.15));
                            boolean bright = (k % 2 == 0);
                            float lineAlpha = (float) Math.sin(p * Math.PI) * charge * (0.58F + 0.34F * squeezeBoost);
                            ribbon(lightBuffer, mat, pTail, pHead, fSide, 0.045F + 0.025F * squeezeBoost, lineAlpha,
                                    bright ? cr1 : cr2, bright ? cg1 : cg2, bright ? cb1 : cb2);
                        }

                        if (squeezeBoost > 0.02F) {
                            double pinchR = 8.4 * chargePinch;
                            float ringA = (float) Math.sin(squeezeBoost * Math.PI) * 0.78F;
                            if (ringA > 0.015F && pinchR > 0.4) {
                                fastRing64(lightBuffer, mat, dir.scale(0.08), u, v, pinchR, 0.085F, ringA, cr1, cg1, cb1);
                            }
                        }
                    }

                    if (state.fired && release >= 0.0F && release < 88.0F && widthScale > 0.08F) {
                        float ringR1 = black ? 0.502F : 0.718F;
                        float ringG1 = black ? 0.447F : 0.922F;
                        float ringB1 = black ? 0.820F : 0.976F;
                        float ringR2 = black ? 0.718F : 1.000F;
                        float ringG2 = black ? 0.922F : 0.992F;
                        float ringB2 = black ? 0.976F : 0.941F;
                        double machRadiusScale = Math.min(1.22, widthScale);
                        for (int k = 0; k < 3; k++) {
                            double z = (release * 3.6 - k * 16.0) % (state.length + 16.0);
                            if (z >= Math.max(0.25, fTail) && z <= fFront - 0.1 && z <= state.length) {
                                float a = (1.0F - ease((release - 78.0F) / 10.0F)) * 0.82F;
                                fastRing64(lightBuffer, mat, dir.scale(z), u, v, (7.15 + 0.16 * Math.sin(t * 0.30 + k)) * machRadiusScale, 0.072F, a, ringR1, ringG1, ringB1);
                                fastRing64(lightBuffer, mat, dir.scale(z + 0.11), u, v, 7.26 * machRadiusScale, 0.022F, a * 0.65F, ringR2, ringG2, ringB2);
                            }
                        }
                    }
                }
        );

        // 6. Unified 3D Sakuga Impact + Signature Great Zoltraak Cel-Shaded Backwash Plasma Plumes (16B PC)
        float impactTime = state.largeImpactTime;
        float impact = t - impactTime;
        float largeImpactDur = SpellMath.computeGreatZoltraakImpactDuration(impactTime);
        boolean hasImpact = state.fired && state.impact && impact >= 0.0F && impact < largeImpactDur;
        if (hasImpact) {
            ZoltraakImpactFx.submitImpact(
                    viewRot, mat, origin, state.end, state.normal, u, camera, cameraRight, cameraUp,
                    t, impact, 1.0F, black, true, largeImpactDur
            );

            Vec3 normal = state.normal;
            Vec3 center = state.end.subtract(origin).add(normal.scale(0.18));
            Vec3 iu = normal.cross(new Vec3(0.0, 1.0, 0.0));
            iu = iu.lengthSqr() < 0.01 ? u : iu.normalize();
            Vec3 iv = iu.cross(normal).normalize();
            float spread = ease(impact / 13.0F);
            float plumeOutFade = 1.0F - ease((impact - largeImpactDur * 0.70F) / Math.max(1.0F, largeImpactDur * 0.30F));
            float impactFade = plumeOutFade * fade * ease(impact / 2.0F);

            ZoltraakPhotonBeamRenderer.submitGreatPlasmaPlumes(
                    viewRot, mat, center, dir, normal, iu, iv, camera,
                    t, spread, impactFade, black, bloomScale
            );
        }

        // 7. Rear-view Magic Circle & Sparks (drawn after beam when camera is behind the seal plane)
        if (behindSeal && sealRadius > 0.01 && sealAlpha > 0.004F) {
            ProceduralMagicCircleEmitter.submit3DStack(
                    viewRot, mat, dir.scale(-0.08), dir, u, v,
                    sealRadius, baseRot, sealStageT, sealAlpha, black,
                    false, true, FirstPersonCircleView.INACTIVE, true, bloomScale
            );
            ZoltraakPhotonBeamRenderer.submitGeometry(
                    ZoltraakRenderPipelines.POSITION_COLOR_ADDITIVE,
                    viewRot,
                    colorMod,
                    null,
                    null,
                    4096,
                    sealSparks -> ProceduralMagicCircleEmitter.emitFloatingSparks(
                            sealSparks, mat, dir.scale(-0.08), dir, u, v, fSide,
                            sealRadius, t, sealStageT, sealAlpha, black, FirstPersonCircleView.INACTIVE
                    )
            );
        }

        pose.popPose();
    }

    /** Zero-Vec3-allocation 36-side architectural pillar mesh. */
    private static void volumeBeam(
            VertexConsumer b, Matrix4f m, Vec3 axis, Vec3 u, Vec3 v, Vec3 camera,
            double tail, double front, double width, float t, float alpha
    ) {
        double length = front - tail;
        if (length <= 0.08) {
            return;
        }
        double pillarRadius = width * 0.295;
        double endRadius = Math.min(pillarRadius, length * 0.32);

        float dx = (float) axis.x, dy = (float) axis.y, dz = (float) axis.z;
        float ux = (float) u.x, uy = (float) u.y, uz = (float) u.z;
        float vx = (float) v.x, vy = (float) v.y, vz = (float) v.z;
        float camX = (float) camera.x, camY = (float) camera.y, camZ = (float) camera.z;

        int stride = CYL_SIDES + 1;
        float[] rx = new float[CYL_RINGS * stride];
        float[] ry = new float[CYL_RINGS * stride];
        float[] rz = new float[CYL_RINGS * stride];
        float[] xs = new float[CYL_RINGS];

        for (int j = 0; j < CYL_RINGS; j++) {
            double p = Math.min(1.0, (double) j / CYL_BODY_SEGS);
            double z = tail + length * p;
            double radius = pillarRadius * (1.0 + 0.025 * (1.0F - ease((p - 0.01) / 0.14)));
            if (j > CYL_BODY_SEGS) {
                double a = (j - CYL_BODY_SEGS) * (Math.PI * 0.5) / CYL_CAP_SEGS;
                z = front + endRadius * Math.sin(a);
                radius = pillarRadius * Math.cos(a);
            }
            xs[j] = (float) ((z - tail) / Math.max(length, 0.01));

            float cx = dx * (float) z;
            float cy = dy * (float) z;
            float cz = dz * (float) z;
            float phaseZ = (float) (p * 24.0 - t * 0.22);
            int row = j * stride;

            for (int k = 0; k <= CYL_SIDES; k++) {
                float cosK = CYL36_COS[k];
                float sinK = CYL36_SIN[k];
                float ripple = 1.0F + 0.0025F * Mth.sin(phaseZ + cosK * 2.0F);
                float rf = (float) radius * ripple;
                float c = cosK * rf;
                float s = sinK * rf;
                rx[row + k] = cx + ux * c + vx * s;
                ry[row + k] = cy + uy * c + vy * s;
                rz[row + k] = cz + uz * c + vz * s;
            }
        }

        float ageNorm = Math.clamp(t / 255.0F, 0.0F, 1.0F);
        float spanNorm = Math.clamp((float) Math.sqrt(Math.max(length, 0.0) / 512.0) + (0.5F / 255.0F), 1.0F / 255.0F, 1.0F);
        float widthNorm = Math.clamp((float) width / 32.0F, 0.0F, 1.0F);
        float invSides = 1.0F / CYL_SIDES;

        for (int j = 0; j < CYL_RINGS - 1; j++) {
            int r0 = j * stride;
            int r1 = (j + 1) * stride;
            float x0 = xs[j];
            float x1 = xs[j + 1];
            for (int k = 0; k < CYL_SIDES; k++) {
                int iA = r0 + k;
                int iC = r1 + k;
                int iD = r1 + k + 1;
                int iE = r0 + k + 1;

                float ax0 = rx[iA], ay0 = ry[iA], az0 = rz[iA];
                float cx0 = rx[iC], cy0 = ry[iC], cz0 = rz[iC];
                float dx0 = rx[iD], dy0 = ry[iD], dz0 = rz[iD];
                float ex0 = rx[iE], ey0 = ry[iE], ez0 = rz[iE];

                float midX = (ax0 + cx0 + dx0 + ex0) * 0.25F;
                float midY = (ay0 + cy0 + dy0 + ey0) * 0.25F;
                float midZ = (az0 + cz0 + dz0 + ez0) * 0.25F;

                float proj = midX * dx + midY * dy + midZ * dz;
                float radX = midX - dx * proj;
                float radY = midY - dy * proj;
                float radZ = midZ - dz * proj;

                float e1x = cx0 - ax0, e1y = cy0 - ay0, e1z = cz0 - az0;
                float e2x = ex0 - ax0, e2y = ey0 - ay0, e2z = ez0 - az0;
                float nx = e1y * e2z - e1z * e2y;
                float ny = e1z * e2x - e1x * e2z;
                float nz = e1x * e2y - e1y * e2x;
                if (nx * radX + ny * radY + nz * radZ < 0.0F) {
                    nx = -nx;
                    ny = -ny;
                    nz = -nz;
                }
                if (nx * (camX - midX) + ny * (camY - midY) + nz * (camZ - midZ) <= 0.0F) {
                    continue;
                }

                float y = 2.0F + k * invSides;
                float q = 2.0F + (k + 1) * invSides;
                vertexRaw(b, m, ax0, ay0, az0, x0, y, ageNorm, spanNorm, widthNorm, alpha);
                vertexRaw(b, m, cx0, cy0, cz0, x1, y, ageNorm, spanNorm, widthNorm, alpha);
                vertexRaw(b, m, dx0, dy0, dz0, x1, q, ageNorm, spanNorm, widthNorm, alpha);
                vertexRaw(b, m, ex0, ey0, ez0, x0, q, ageNorm, spanNorm, widthNorm, alpha);
            }
        }

        if (camera.subtract(axis.scale(tail)).dot(axis) < 0.0) {
            float tcx = dx * (float) tail;
            float tcy = dy * (float) tail;
            float tcz = dz * (float) tail;
            for (int k = 0; k < CYL_SIDES; k++) {
                float yMid = 2.0F + (k + 0.5F) * invSides;
                vertexRaw(b, m, tcx, tcy, tcz, 0.0F, yMid, ageNorm, spanNorm, widthNorm, alpha);
                vertexRaw(b, m, rx[k], ry[k], rz[k], 0.0F, 2.0F + k * invSides, ageNorm, spanNorm, widthNorm, alpha);
                vertexRaw(b, m, rx[k + 1], ry[k + 1], rz[k + 1], 0.0F, 2.0F + (k + 1) * invSides, ageNorm, spanNorm, widthNorm, alpha);
                vertexRaw(b, m, tcx, tcy, tcz, 0.0F, yMid, ageNorm, spanNorm, widthNorm, alpha);
            }
        }
    }

    private static void rimBeam(VertexConsumer b, Matrix4f m, Vec3 a, Vec3 c, Vec3 side, double width, float t, float alpha, float vOffset) {
        Vec3 axis = c.subtract(a).normalize();
        float length = (float) a.distanceTo(c);
        float extent = (float) (width / Math.max(0.025, length));
        float ageNorm = Math.clamp(t / 255.0F, 0.0F, 1.0F);
        float spanNorm = Math.clamp((float) Math.sqrt(Math.max(length, 0.0F) / 512.0F) + (0.5F / 255.0F), 1.0F / 255.0F, 1.0F);
        float widthNorm = Math.clamp((float) width / 32.0F, 0.0F, 1.0F);
        Vec3 w = side.scale(width);
        Vec3 end = c.add(axis.scale(width));
        vertex(b, m, a.subtract(w), 0.0F, vOffset, ageNorm, spanNorm, widthNorm, alpha);
        vertex(b, m, end.subtract(w), 1.0F + extent, vOffset, ageNorm, spanNorm, widthNorm, alpha);
        vertex(b, m, end.add(w), 1.0F + extent, vOffset + 1.0F, ageNorm, spanNorm, widthNorm, alpha);
        vertex(b, m, a.add(w), 0.0F, vOffset + 1.0F, ageNorm, spanNorm, widthNorm, alpha);
    }

    private static float ease(double a) {
        float x = Math.clamp((float) a, 0.0F, 1.0F);
        return x * x * (3.0F - 2.0F * x);
    }

    private static Vec3 radial(Vec3 u, Vec3 v, double a, double r) {
        return u.scale(Math.cos(a) * r).add(v.scale(Math.sin(a) * r));
    }

    private static void fastRing64(
            VertexConsumer b, Matrix4f m, Vec3 c, Vec3 u, Vec3 v,
            double r, float w, float alpha, float red, float green, float blue
    ) {
        float cx = (float) c.x, cy = (float) c.y, cz = (float) c.z;
        float ux = (float) u.x, uy = (float) u.y, uz = (float) u.z;
        float vx = (float) v.x, vy = (float) v.y, vz = (float) v.z;
        float rf = (float) r;
        float rc = Math.clamp(red, 0.0F, 1.0F);
        float gc = Math.clamp(green, 0.0F, 1.0F);
        float bc = Math.clamp(blue, 0.0F, 1.0F);
        float ac = Math.clamp(alpha, 0.0F, 1.0F);
        float rIn = Math.max(0.05F, rf - w);
        float rOut = rf + w;

        for (int i = 0; i < SHOCK_RING_SEGS; i++) {
            float c0 = RING64_COS[i], s0 = RING64_SIN[i];
            float c1 = RING64_COS[i + 1], s1 = RING64_SIN[i + 1];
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

    private static void ribbon(VertexConsumer b, Matrix4f m, Vec3 a, Vec3 c, Vec3 side, float w, float alpha, float r, float g, float blue) {
        Vec3 s = side.scale(w);
        tri(b, m, a.subtract(s), a.add(s), c.add(s), r, g, blue, alpha);
        tri(b, m, a.subtract(s), c.add(s), c.subtract(s), r, g, blue, alpha);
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
        vertex(b, m, c.subtract(u).subtract(v), 0.0F, 1.0F, r, g, blue, a);
        vertex(b, m, c.add(u).subtract(v), 1.0F, 1.0F, r, g, blue, a);
        vertex(b, m, c.add(u).add(v), 1.0F, 0.0F, r, g, blue, a);
        vertex(b, m, c.subtract(u).add(v), 0.0F, 0.0F, r, g, blue, a);
    }

    private static void vertex(VertexConsumer b, Matrix4f m, Vec3 p, float u, float v, float r, float g, float blue, float a) {
        vertexRaw(b, m, (float) p.x, (float) p.y, (float) p.z, u, v, r, g, blue, a);
    }

    private static void vertexRaw(VertexConsumer b, Matrix4f m, float x, float y, float z, float u, float v, float r, float g, float blue, float a) {
        b.addVertex(m, x, y, z)
                .setUv(u, v)
                .setColor(Math.clamp(r, 0.0F, 1.0F), Math.clamp(g, 0.0F, 1.0F), Math.clamp(blue, 0.0F, 1.0F), Math.clamp(a, 0.0F, 1.0F));
    }
}
