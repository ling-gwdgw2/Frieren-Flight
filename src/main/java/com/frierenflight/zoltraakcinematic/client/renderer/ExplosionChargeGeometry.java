// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.client.renderer;

import com.frierenflight.zoltraakcinematic.logic.MathUtil;
import com.frierenflight.zoltraakcinematic.logic.Vec3d;

import java.util.function.Supplier;

/**
 * Pure-Java deterministic vertex emitter for Explosion Magic charging 4-point star halos,
 * parabolic spark streams, and crisp 4-point star cores.
 *
 * <p>Decoupled from Blaze3D {@code VertexConsumer} and JOML {@code Matrix4f} via {@link VertexSink}
 * so strict buffer-pass separation contracts are unit-tested on pure JDK 25 and reused directly by
 * MC 26.4 Renderpearl renderers.</p>
 */
public final class ExplosionChargeGeometry {

    public static final double SKY_RING_BASE_LIFT = 22.0;
    public static final double[] SKY_RING_HEIGHT_FACTORS = { 0.22, 0.42, 0.64, 0.88, 1.14, 1.42, 1.72, 2.15 };

    /** Backend-agnostic vertex sink matching MC VertexConsumer fluent semantics without Blaze3D imports. */
    public interface VertexSink {
        VertexSink addVertex(float x, float y, float z);
        VertexSink setUv(float u, float v);
        VertexSink setColor(int r, int g, int b, int a);

        default VertexSink setColor(float r, float g, float b, float a) {
            return setColor(
                    MathUtil.clamp(Math.round(r * 255.0f), 0, 255),
                    MathUtil.clamp(Math.round(g * 255.0f), 0, 255),
                    MathUtil.clamp(Math.round(b * 255.0f), 0, 255),
                    MathUtil.clamp(Math.round(a * 255.0f), 0, 255)
            );
        }
    }

    private ExplosionChargeGeometry() {}

    /**
     * Strictly separates the EXPLOSION_VORTEX_RING halo/spark pass from the LIGHT 4-point star pass.
     * Flushes the vortex pass BEFORE acquiring the star buffer so single-sharedBuffer builders
     * never auto-close {@code vortexVc} while vertices are still being emitted to it.
     */
    public static void emitChargeStarPasses(
            VertexSink vortexVc,
            Runnable flushVortexPass,
            Supplier<VertexSink> acquireStarBuffer,
            Runnable flushStarPass,
            Vec3d casterPos, Vec3d staffRel, Vec3d targetRel, Vec3d camRight, Vec3d camUp,
            double radius, float p, float time, float fade,
            boolean releasing, boolean firedRelease, float outroT, boolean isFpLocal,
            int casterStars, int arcParticles, float particleScale,
            float skyHeight, float skyRingScale
    ) {
        emitChargeStarsAndArcLayer(
                vortexVc, true, casterPos, staffRel, targetRel, camRight, camUp,
                radius, p, time, fade, releasing, firedRelease, outroT, isFpLocal,
                casterStars, arcParticles, particleScale, skyHeight, skyRingScale
        );
        flushVortexPass.run();

        VertexSink starVc = acquireStarBuffer.get();
        emitChargeStarsAndArcLayer(
                starVc, false, casterPos, staffRel, targetRel, camRight, camUp,
                radius, p, time, fade, releasing, firedRelease, outroT, isFpLocal,
                casterStars, arcParticles, particleScale, skyHeight, skyRingScale
        );
        flushStarPass.run();
    }

    public static void emitChargeStarsAndArcLayer(
            VertexSink vc, boolean haloPass,
            Vec3d casterPos, Vec3d staffRel, Vec3d targetRel, Vec3d camRight, Vec3d camUp,
            double radius, float p, float time, float fade,
            boolean releasing, boolean firedRelease, float outroT, boolean isFpLocal,
            int casterStars, int arcParticles, float particleScale,
            float skyHeight, float skyRingScale
    ) {
        double outroRise = releasing ? outroT * 0.14 : 0.0;
        double outroSpread = releasing ? (1.0 + outroT * 0.015) : 1.0;

        for (int i = 0; i < casterStars; i++) {
            float spSeed = hashFloat(i * 41 + 9);
            float spBand = hashFloat(i * 73 + 13);
            float cycle = (time * (0.018F + 0.014F * spSeed) + i / (float) casterStars) % 1.0F;
            double ang = i * 2.399 + time * (0.036 + 0.010 * spBand);
            double rOrbit = (isFpLocal ? 1.8 : 3.8) * (0.30 + 0.82 * (1.0 - cycle * 0.45)) * outroSpread;
            double sy = 0.20 + cycle * 5.2 + outroRise * (0.65 + 0.7 * spSeed);
            Vec3d spPos = casterPos.add(Math.cos(ang) * rOrbit, sy, Math.sin(ang) * rOrbit);
            float glintAlpha = fade * (float) Math.sin(cycle * Math.PI) * 0.95F;
            if (glintAlpha <= 0.02F) continue;
            double spSize = (0.16 + 0.16 * spSeed) * particleScale * (0.68 + 0.42 * (float) Math.sin(time * 0.25 + i));
            if (haloPass) {
                emitFourPointStarHalo(vc, spPos, camRight, camUp, spSize, i % 4, glintAlpha);
            } else {
                emitFourPointStarCore(vc, spPos, camRight, camUp, spSize, i % 4, glintAlpha);
            }
        }

        double skyApexH = (SKY_RING_BASE_LIFT + radius * SKY_RING_HEIGHT_FACTORS[SKY_RING_HEIGHT_FACTORS.length - 1]) * skyHeight;
        double skyRing0Y = (SKY_RING_BASE_LIFT + radius * SKY_RING_HEIGHT_FACTORS[0]) * skyHeight;

        // Parabolic Spark & Star Stream Arcing from Caster UP to Target Sky Funnel
        float arcEnv = releasing ? Math.max(0.0F, 1.0F - MathUtil.smoothstep(outroT / 16.0F)) : 1.0F;
        if (p > 0.16F && arcEnv > 0.02F && arcParticles > 0) {
            float arcFade = MathUtil.smoothstep((p - 0.16F) / 0.20F) * fade * arcEnv;
            Vec3d topFunnel = targetRel.add(0.0, skyApexH, 0.0);
            float arcHeightBoost = 0.70F + 0.30F * skyHeight;
            for (int i = 0; i < arcParticles; i++) {
                float h = hashFloat(i * 71 + 19);
                float hSide = hashFloat(i * 89 + 31);
                float u = (time * (0.025F + 0.010F * hSide) + i / (float) arcParticles) % 1.0F;
                Vec3d baseLine = staffRel.lerp(topFunnel, u);
                double arcLift = Math.sin(u * Math.PI) * (5.6 + 4.2 * h) * arcHeightBoost + outroRise * 0.45;
                double sideSpread = Math.sin(u * Math.PI * 2.0 + i * 0.9) * (0.9 + 1.6 * hSide);
                Vec3d arcPos = baseLine.add(camRight.scale(sideSpread)).add(0.0, arcLift, 0.0);
                float pa = arcFade * (float) Math.sin(u * Math.PI) * 0.92F;
                if (i % 3 == 0) {
                    double starSz = (0.18 + 0.14 * h) * particleScale;
                    if (haloPass) {
                        emitFourPointStarHalo(vc, arcPos, camRight, camUp, starSz, i % 4, pa);
                    } else {
                        emitFourPointStarCore(vc, arcPos, camRight, camUp, starSz, i % 4, pa);
                    }
                } else if (haloPass) {
                    double gSz = (0.16 + 0.12 * h) * particleScale;
                    emitBillboardQuad(
                            vc, arcPos, camRight, camUp, gSz, gSz,
                            0.72F + 0.10F * hSide, 0.10F, 0.98F, pa
                    );
                }
            }
        }

        // Swirling Funnel Embers & Multi-Colored 4-Point Stars Inside Target Sky Funnel
        if (p > 0.14F && (!releasing || !firedRelease)) {
            float funnelFade = MathUtil.smoothstep((p - 0.14F) / 0.22F) * fade;
            int funnelCount = Math.max(24, Math.round(arcParticles * 1.15F));
            double minH = Math.max(4.0, skyRing0Y * 0.56);
            for (int i = 0; i < funnelCount; i++) {
                float h = hashFloat(i * 59 + 17);
                float cyc = (time * (0.018F + 0.012F * h) + i / (float) funnelCount) % 1.0F;
                double fy = minH + cyc * (skyApexH - minH);
                double funnelR = radius * (0.08 + 0.64 * Math.pow(cyc, 1.32)) * (0.55 + 0.55 * h) * skyRingScale;
                double ang = i * 2.1 + time * 0.075 - cyc * 4.2;
                Vec3d fPos = targetRel.add(Math.cos(ang) * funnelR, fy, Math.sin(ang) * funnelR);
                float sa = funnelFade * (float) Math.sin(cyc * Math.PI) * 0.92F;
                double fSize = (0.22 + 0.24 * h) * particleScale;
                if (haloPass) {
                    emitFourPointStarHalo(vc, fPos, camRight, camUp, fSize, i % 5, sa);
                } else {
                    emitFourPointStarCore(vc, fPos, camRight, camUp, fSize, i % 5, sa);
                }
            }
        }
    }

    public static void emitFourPointStarHalo(
            VertexSink bloomVc,
            Vec3d center, Vec3d right, Vec3d up, double radius, int colorVariant, float alpha
    ) {
        float palTint = switch (colorVariant) {
            case 0 -> 0.37F;
            case 1 -> 0.08F;
            case 2 -> 0.26F;
            case 3 -> 0.84F;
            default -> 0.68F;
        };
        emitBillboardQuad(bloomVc, center, right, up, radius * 2.4, radius * 2.4, palTint, 0.10F, 0.98F, alpha * 0.62F);
    }

    public static void emitFourPointStarCore(
            VertexSink starVc,
            Vec3d center, Vec3d right, Vec3d up, double radius, int colorVariant, float alpha
    ) {
        float r, g, b;
        switch (colorVariant) {
            case 0 -> { r = 0.22F; g = 1.00F; b = 0.36F; }
            case 1 -> { r = 1.00F; g = 0.26F; b = 0.88F; }
            case 2 -> { r = 0.20F; g = 0.88F; b = 1.00F; }
            case 3 -> { r = 1.00F; g = 0.90F; b = 0.22F; }
            default -> { r = 1.00F; g = 0.56F; b = 0.14F; }
        }
        emitFourPointStar(starVc, center, right, up, radius, r, g, b, alpha);
    }

    public static void emitBillboardQuad(
            VertexSink vc, Vec3d center, Vec3d right, Vec3d up,
            double halfW, double halfH, float r, float g, float b, float a
    ) {
        Vec3d u = right.scale(halfW);
        Vec3d v = up.scale(halfH);
        float rc = MathUtil.clamp(r, 0.0F, 1.0F);
        float gc = MathUtil.clamp(g, 0.0F, 1.0F);
        float bc = MathUtil.clamp(b, 0.0F, 1.0F);
        float ac = MathUtil.clamp(a, 0.0F, 1.0F);

        Vec3d p0 = center.subtract(u).subtract(v);
        Vec3d p1 = center.add(u).subtract(v);
        Vec3d p2 = center.add(u).add(v);
        Vec3d p3 = center.subtract(u).add(v);

        vc.addVertex((float) p0.x(), (float) p0.y(), (float) p0.z()).setUv(0.0F, 1.0F).setColor(rc, gc, bc, ac);
        vc.addVertex((float) p1.x(), (float) p1.y(), (float) p1.z()).setUv(1.0F, 1.0F).setColor(rc, gc, bc, ac);
        vc.addVertex((float) p2.x(), (float) p2.y(), (float) p2.z()).setUv(1.0F, 0.0F).setColor(rc, gc, bc, ac);
        vc.addVertex((float) p3.x(), (float) p3.y(), (float) p3.z()).setUv(0.0F, 0.0F).setColor(rc, gc, bc, ac);
    }

    public static void emitFourPointStar(
            VertexSink vc, Vec3d center, Vec3d right, Vec3d up,
            double radius, float r, float g, float b, float a
    ) {
        float rc = MathUtil.clamp(r, 0.0F, 1.0F);
        float gc = MathUtil.clamp(g, 0.0F, 1.0F);
        float bc = MathUtil.clamp(b, 0.0F, 1.0F);
        float ac = MathUtil.clamp(a, 0.0F, 1.0F);

        double waist = radius * 0.22;
        Vec3d tipT = center.add(up.scale(radius));
        Vec3d tipB = center.subtract(up.scale(radius));
        Vec3d tipR = center.add(right.scale(radius));
        Vec3d tipL = center.subtract(right.scale(radius));

        Vec3d wTR = center.add(right.scale(waist)).add(up.scale(waist));
        Vec3d wBR = center.add(right.scale(waist)).subtract(up.scale(waist));
        Vec3d wBL = center.subtract(right.scale(waist)).subtract(up.scale(waist));
        Vec3d wTL = center.subtract(right.scale(waist)).add(up.scale(waist));

        emitTri(vc, center, tipT, wTR, rc, gc, bc, ac);
        emitTri(vc, center, wTR, tipR, rc, gc, bc, ac);
        emitTri(vc, center, tipR, wBR, rc, gc, bc, ac);
        emitTri(vc, center, wBR, tipB, rc, gc, bc, ac);
        emitTri(vc, center, tipB, wBL, rc, gc, bc, ac);
        emitTri(vc, center, wBL, tipL, rc, gc, bc, ac);
        emitTri(vc, center, tipL, wTL, rc, gc, bc, ac);
        emitTri(vc, center, wTL, tipT, rc, gc, bc, ac);
    }

    private static void emitTri(
            VertexSink vc, Vec3d a, Vec3d b, Vec3d c,
            float r, float g, float bl, float al
    ) {
        vc.addVertex((float) a.x(), (float) a.y(), (float) a.z()).setColor(r, g, bl, al);
        vc.addVertex((float) b.x(), (float) b.y(), (float) b.z()).setColor(r, g, bl, al);
        vc.addVertex((float) c.x(), (float) c.y(), (float) c.z()).setColor(r, g, bl, al);
    }

    public static float hashFloat(int n) {
        int x = (n << 13) ^ n;
        return 1.0F - ((x * (x * x * 15731 + 789221) + 1376312589) & 0x7fffffff) / 1073741824.0F * 0.5F;
    }
}
