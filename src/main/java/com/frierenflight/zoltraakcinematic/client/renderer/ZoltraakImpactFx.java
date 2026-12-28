// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.client.renderer;

import com.frierenflight.zoltraakcinematic.config.ZoltraakCinematicClientConfig;
import com.frierenflight.zoltraakcinematic.logic.SpellMath;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

/**
 * Unified Studio MADHOUSE 3D Sakuga Impact VFX renderer for Standard, Corrupted/Black, and Great Zoltraak.
 * Renders tapered anime kinetic shards, vitrified crater fractures & blast petals, Adaptive Sphere-Traced
 * flicker-free 3D cel-shaded pyroclast, dual supersonic Fresnel shockwave domes + ground Mach vapor collar,
 * and peak detonation anamorphic flash.
 */
public final class ZoltraakImpactFx {

    public static final float IMPACT_DURATION = 26.0F;
    public static final float LARGE_IMPACT_DURATION = 96.0F;

    private ZoltraakImpactFx() {}

    /** Renders the complete multi-layer 3D explosion using the default duration for the beam mode. */
    public static void renderImpact(
            MultiBufferSource buffers,
            Matrix4f mat,
            VertexConsumer beamLines,
            Vec3 origin,
            Vec3 hitPos,
            Vec3 rawNormal,
            Vec3 fallbackAxis,
            Vec3 camRelOrigin,
            Vec3 camRight,
            Vec3 camUp,
            float time,
            float dt,
            float scale,
            boolean black,
            boolean largeMode
    ) {
        renderImpact(
                buffers, mat, beamLines, origin, hitPos, rawNormal, fallbackAxis,
                camRelOrigin, camRight, camUp, time, dt, scale, black, largeMode,
                SpellMath.computeZoltraakImpactDuration(largeMode)
        );
    }

    /** Renders the complete multi-layer 3D explosion at the beam impact point over {@code durationTicks}. */
    public static void renderImpact(
            MultiBufferSource buffers,
            Matrix4f mat,
            VertexConsumer beamLines,
            Vec3 origin,
            Vec3 hitPos,
            Vec3 rawNormal,
            Vec3 fallbackAxis,
            Vec3 camRelOrigin,
            Vec3 camRight,
            Vec3 camUp,
            float time,
            float dt,
            float scale,
            boolean black,
            boolean largeMode,
            float durationTicks
    ) {
        float safeDuration = Math.max(1.0F, durationTicks);
        if (dt < 0.0F || dt >= safeDuration) {
            flush(buffers, ZoltraakRenderTypes.LIGHT, largeMode);
            return;
        }

        float progress = Mth.clamp(dt / safeDuration, 0.0F, 1.0F);
        float fade = 1.0F - smoothstep(progress);
        double sizeScale = scale * (largeMode ? 2.55 : 1.0);

        // Construct guaranteed right-handed orthonormal basis around impact surface normal: axX x axY == normal
        Vec3 normal = rawNormal != null && rawNormal.lengthSqr() > 1.0E-4 ? rawNormal.normalize() : new Vec3(0.0, 1.0, 0.0);
        Vec3 axX = normal.cross(new Vec3(0.0, 1.0, 0.0));
        if (axX.lengthSqr() < 0.01) {
            axX = fallbackAxis != null && fallbackAxis.lengthSqr() > 1.0E-4
                    ? fallbackAxis.normalize()
                    : normal.cross(new Vec3(0.0, 0.0, 1.0));
        }
        axX = axX.lengthSqr() < 1.0E-4 ? new Vec3(1.0, 0.0, 0.0) : axX.normalize();
        Vec3 axY = normal.cross(axX).normalize();

        Vec3 center = hitPos.subtract(origin).add(normal.scale(0.06));
        float isBlackFlag = black ? 1.0F : 0.0F;

        // 1. Tapered anime kinetic shards & sleek plasma streamers
        emitKineticShardsAndStreamers(beamLines, mat, center, axX, axY, normal, camRight, time, dt, progress, fade, sizeScale, black, largeMode);
        flush(buffers, ZoltraakRenderTypes.LIGHT, largeMode);

        // 2. Ground crater vitrified scorch, radial anime blast petals & dual supersonic shock rings
        RenderType impactType = black ? ZoltraakRenderTypes.BLACK_IMPACT : ZoltraakRenderTypes.ZOL_IMPACT;
        VertexConsumer impactVc = buffers.getBuffer(impactType);
        double surfRadius = (2.8 + Math.pow(progress, 0.52) * 7.2) * sizeScale;
        quad(impactVc, mat, center, axX.scale(surfRadius), axY.scale(surfRadius), progress, isBlackFlag, 1.0F, fade * 0.94F);
        flush(buffers, impactType, largeMode);

        // 3. Adaptive Sphere-Traced flicker-free 3D cel-shaded pyroclast fireball & rising ash crown
        float pyroFade = 1.0F - smoothstep(Mth.clamp((progress - 0.70F) / 0.30F, 0.0F, 1.0F));
        if (pyroFade > 0.006F) {
            double pyroR = (2.9 + Math.pow(progress, 0.44) * 3.4) * sizeScale;
            Vec3 pyroCenter = center.add(normal.scale((0.30 + 0.34 * progress) * pyroR));
            double camDist = camRelOrigin.distanceTo(pyroCenter);
            boolean camInside = camDist <= pyroR + 0.25;
            float flashBoost = Mth.clamp(1.0F - progress * 3.2F, 0.0F, 1.0F);

            VertexConsumer pyroVc = buffers.getBuffer(ZoltraakRenderTypes.ZOL_PYROCLAST);
            emitWorldSphere(
                    pyroVc, mat, pyroCenter, pyroR, 14, 24,
                    (float) pyroR, isBlackFlag,
                    progress, flashBoost, camInside ? 1.0F : 0.0F, pyroFade
            );
            flush(buffers, ZoltraakRenderTypes.ZOL_PYROCLAST, largeMode);
        }

        // 4. Shader-driven 3D ignition plasma shell, outer supersonic Fresnel pressure dome & ground Mach vapor collar
        RenderType domeType = black ? ZoltraakRenderTypes.BLACK_BLAST_DOME : ZoltraakRenderTypes.ZOL_BLAST_DOME;
        VertexConsumer domeVc = buffers.getBuffer(domeType);

        float innerFade = 1.0F - smoothstep(Mth.clamp(progress / 0.19F, 0.0F, 1.0F));
        if (innerFade > 0.01F) {
            double innerR = (1.7 + progress * 4.8) * sizeScale;
            emitSurfaceHemisphereDome(
                    domeVc, mat, center, axX, axY, normal, innerR, 14, 28,
                    progress, isBlackFlag, 0.5F, innerFade * 0.94F
            );
        }

        float domeAlpha = fade * (float) Math.exp(-progress * 1.85) * 0.94F;
        if (domeAlpha > 0.006F) {
            double outerR = (2.4 + Math.pow(progress, 0.48) * 10.0) * sizeScale;
            emitSurfaceHemisphereDome(
                    domeVc, mat, center, axX, axY, normal, outerR, 16, 32,
                    progress, isBlackFlag, 0.0F, domeAlpha
            );
        }

        // Ground-hugging Mach vapor condensation collar (activates shellKind = 1.0)
        double[] collarMetrics = new double[3];
        SpellMath.computeZoltraakMachCollar(progress, sizeScale, collarMetrics);
        float collarAlpha = (float) collarMetrics[2];
        if (collarAlpha > 0.008F && collarMetrics[0] > 0.1 && collarMetrics[1] > 0.05) {
            emitGroundMachCollar(
                    domeVc, mat, center, axX, axY, normal,
                    collarMetrics[0], collarMetrics[1], 8, 28,
                    progress, isBlackFlag, 1.0F, collarAlpha
            );
        }
        flush(buffers, domeType, largeMode);

        // 5. Peak detonation core flash & camera-aligned anamorphic lens flare
        float burstDecay = largeMode ? 0.15F : 0.34F;
        float burst = (float) Math.exp(-dt * burstDecay) * fade;
        if (burst > 0.015F) {
            Vec3 flashCenter = center.add(normal.scale(0.32 * sizeScale));
            boolean lensFlares = ZoltraakCinematicClientConfig.isLensFlaresEnabled();

            if (black) {
                double rOuter = (3.4 + dt * 0.14) * sizeScale;
                double rCore = (1.4 + dt * 0.05) * sizeScale;
                VertexConsumer darkVc = buffers.getBuffer(ZoltraakRenderTypes.BLACK_GLOW);
                quad(darkVc, mat, flashCenter, camRight.scale(rCore * 0.95), camUp.scale(rCore * 0.95), 0.020F, 0.012F, 0.039F, burst * 0.88F);
                flush(buffers, ZoltraakRenderTypes.BLACK_GLOW, largeMode);

                VertexConsumer addVc = buffers.getBuffer(ZoltraakRenderTypes.ZOL_GLOW);
                quad(addVc, mat, flashCenter, camRight.scale(rOuter), camUp.scale(rOuter), 0.153F, 0.310F, 0.522F, burst * 0.56F);
                quad(addVc, mat, flashCenter, camRight.scale(rCore * 1.32), camUp.scale(rCore * 1.32), 0.502F, 0.447F, 0.820F, burst * 0.84F);
                if (lensFlares) {
                    quad(addVc, mat, flashCenter, camRight.scale((5.6 + dt * 0.20) * sizeScale), camUp.scale(0.15 * sizeScale), 0.718F, 0.922F, 0.976F, burst * 0.92F);
                    quad(addVc, mat, flashCenter, camRight.scale(0.09 * sizeScale), camUp.scale(3.1 * sizeScale), 0.502F, 0.447F, 0.820F, burst * 0.76F);
                }
                flush(buffers, ZoltraakRenderTypes.ZOL_GLOW, largeMode);
            } else {
                VertexConsumer glowVc = buffers.getBuffer(ZoltraakRenderTypes.ZOL_GLOW);
                double rOuter = (3.6 + dt * 0.16) * sizeScale;
                double rCore = (1.5 + dt * 0.06) * sizeScale;
                quad(glowVc, mat, flashCenter, camRight.scale(rOuter), camUp.scale(rOuter), 0.149F, 0.212F, 0.545F, burst * 0.64F);
                quad(glowVc, mat, flashCenter, camRight.scale(rOuter * 0.62), camUp.scale(rOuter * 0.62), 0.278F, 0.384F, 0.788F, burst * 0.82F);
                quad(glowVc, mat, flashCenter, camRight.scale(rCore), camUp.scale(rCore), 1.000F, 1.000F, 1.000F, burst);
                if (lensFlares) {
                    quad(glowVc, mat, flashCenter, camRight.scale((6.0 + dt * 0.22) * sizeScale), camUp.scale(0.15 * sizeScale), 0.718F, 0.922F, 0.976F, burst);
                    quad(glowVc, mat, flashCenter, camRight.scale(0.09 * sizeScale), camUp.scale(3.3 * sizeScale), 1.000F, 1.000F, 1.000F, burst);
                }
                flush(buffers, ZoltraakRenderTypes.ZOL_GLOW, largeMode);
            }
        }
    }

    private static void emitKineticShardsAndStreamers(
            VertexConsumer lines,
            Matrix4f mat,
            Vec3 center,
            Vec3 axX,
            Vec3 axY,
            Vec3 normal,
            Vec3 camRight,
            float time,
            float dt,
            float progress,
            float fade,
            double sizeScale,
            boolean black,
            boolean largeMode
    ) {
        // A. Crisp tapered anime needle sparks with air-drag deceleration and parabolic trajectories
        final double timeScale = largeMode ? 0.36 : 1.0;
        final double effDt = dt * timeScale;
        final double drag = 0.13;
        final double grav = 0.015;
        double dragFactor = (1.0 - Math.exp(-drag * effDt)) / drag;
        double dtPrev = Math.max(0.0, effDt - 1.15);
        double dragFactorPrev = (1.0 - Math.exp(-drag * dtPrev)) / drag;

        int shardCount = largeMode ? 56 : 48;
        for (int k = 0; k < shardCount; k++) {
            double azimuth = k * 2.3999632 + (k % 3) * 0.18;
            double elev = 0.14 + ((k * 37) % 100) / 100.0 * 0.86;
            double speed = (0.50 + ((k * 19) % 10) * 0.068) * sizeScale;

            Vec3 launchDir = ring(axX, axY, azimuth, Math.cos(elev)).add(normal.scale(Math.sin(elev) + 0.18)).normalize();
            Vec3 tip = center.add(launchDir.scale(speed * dragFactor)).add(0.0, -grav * effDt * effDt * sizeScale, 0.0);
            Vec3 tail = center.add(launchDir.scale(speed * dragFactorPrev)).add(0.0, -grav * dtPrev * dtPrev * sizeScale, 0.0);

            Vec3 seg = tip.subtract(tail);
            double minLen = (0.34 + 0.52 * (1.0 - progress)) * sizeScale;
            if (seg.lengthSqr() < minLen * minLen && seg.lengthSqr() > 1.0E-8) {
                tail = tip.subtract(seg.normalize().scale(minLen));
            }

            float shardAlpha = fade * (0.65F + 0.35F * (1.0F - progress));
            float shardW = (0.017F + (k % 3) * 0.007F) * (float) sizeScale;
            boolean altTint = (k % 3 == 0);
            if (black) {
                taperedNeedle(lines, mat, tail, tip, camRight, shardW, shardAlpha * 0.86F,
                        altTint ? 0.502F : 0.412F, altTint ? 0.447F : 0.482F, altTint ? 0.820F : 0.757F);
                taperedNeedle(lines, mat, tail.lerp(tip, 0.42), tip, camRight, shardW * 0.46F, shardAlpha,
                        0.718F, 0.922F, 0.976F);
            } else {
                taperedNeedle(lines, mat, tail, tip, camRight, shardW, shardAlpha * 0.86F,
                        altTint ? 0.149F : 0.278F, altTint ? 0.212F : 0.384F, altTint ? 0.545F : 0.788F);
                taperedNeedle(lines, mat, tail.lerp(tip, 0.42), tip, camRight, shardW * 0.46F, shardAlpha,
                        0.831F, 0.969F, 1.000F);
            }
        }

        // B. 8 Sleek erupting plasma tendrils surging along the impact cone early in the blast
        float streamerLife = 1.0F - smoothstep(Mth.clamp(progress / 0.44F, 0.0F, 1.0F));
        if (streamerLife > 0.01F) {
            for (int k = 0; k < 8; k++) {
                double baseAngle = k * (Math.PI * 2.0 / 8.0) + Math.sin(k * 2.1) * 0.22;
                double reach = (1.6 + effDt * 0.54 + (k % 3) * 0.45) * sizeScale;
                Vec3 prevPt = center.add(normal.scale(0.12 * sizeScale));

                for (int s = 1; s <= 5; s++) {
                    double frac = s / 5.0;
                    double swirl = baseAngle + Math.sin(frac * 4.2 - time * 0.22 + k) * 0.22;
                    double radDist = reach * frac;
                    double coneLift = Math.pow(frac, 0.85) * reach * (0.42 + (k % 4) * 0.12);
                    Vec3 nextPt = center.add(ring(axX, axY, swirl, radDist)).add(normal.scale(coneLift));

                    float segAlpha = streamerLife * (float) Math.sin(frac * Math.PI) * 0.82F;
                    float segW = (float) ((0.056 - 0.038 * frac) * sizeScale);
                    if (black) {
                        ribbon(lines, mat, prevPt, nextPt, camRight, segW, segAlpha * 0.74F, 0.502F, 0.447F, 0.820F);
                        ribbon(lines, mat, prevPt, nextPt, camRight, segW * 0.40F, segAlpha, 0.718F, 0.922F, 0.976F);
                    } else {
                        ribbon(lines, mat, prevPt, nextPt, camRight, segW, segAlpha * 0.74F, 0.149F, 0.212F, 0.545F);
                        ribbon(lines, mat, prevPt, nextPt, camRight, segW * 0.40F, segAlpha, 0.718F, 0.922F, 0.976F);
                    }
                    prevPt = nextPt;
                }
            }
        }
    }

    /** Emits a crisp tapered anime spark needle (sharp tip, widest at 78% toward head, tapering cleanly to 0 at tail). */
    private static void taperedNeedle(
            VertexConsumer b, Matrix4f m, Vec3 tail, Vec3 tip, Vec3 side,
            float halfW, float alpha, float r, float g, float blue
    ) {
        Vec3 shoulder = tail.lerp(tip, 0.76);
        Vec3 w = side.scale(halfW);
        Vec3 sL = shoulder.subtract(w);
        Vec3 sR = shoulder.add(w);
        tri(b, m, tail, sL, sR, r, g, blue, alpha * 0.55F, alpha, alpha);
        tri(b, m, sL, tip, sR, r, g, blue, alpha, alpha, alpha);
    }

    /** Emits a low-profile curved Mach condensation collar hugging the impact plane (shellKind = 1.0). */
    private static void emitGroundMachCollar(
            VertexConsumer vc,
            Matrix4f mat,
            Vec3 center,
            Vec3 axX,
            Vec3 axY,
            Vec3 axZ,
            double radius,
            double height,
            int rings,
            int sectors,
            float r,
            float g,
            float b,
            float a
    ) {
        for (int ri = 0; ri < rings; ri++) {
            float tf1 = ri / (float) rings;
            float tf2 = (ri + 1) / (float) rings;
            // Gentle inward-curving aerodynamic vapor lip
            double r1 = radius * (1.0 - 0.16 * tf1 * tf1);
            double r2 = radius * (1.0 - 0.16 * tf2 * tf2);
            double h1 = height * tf1;
            double h2 = height * tf2;
            double tilt1 = 0.28 + 0.55 * tf1;
            double tilt2 = 0.28 + 0.55 * tf2;

            for (int si = 0; si < sectors; si++) {
                float sf1 = si / (float) sectors;
                float sf2 = (si + 1) / (float) sectors;
                double th1 = sf1 * Math.PI * 2.0;
                double th2 = sf2 * Math.PI * 2.0;
                double ct1 = Math.cos(th1), st1 = Math.sin(th1);
                double ct2 = Math.cos(th2), st2 = Math.sin(th2);

                Vec3 rad1 = axX.scale(ct1).add(axY.scale(st1));
                Vec3 rad2 = axX.scale(ct2).add(axY.scale(st2));

                Vec3 p00 = center.add(rad1.scale(r1)).add(axZ.scale(h1));
                Vec3 p10 = center.add(rad2.scale(r1)).add(axZ.scale(h1));
                Vec3 p11 = center.add(rad2.scale(r2)).add(axZ.scale(h2));
                Vec3 p01 = center.add(rad1.scale(r2)).add(axZ.scale(h2));

                Vec3 n00 = rad1.scale(Math.cos(tilt1)).add(axZ.scale(Math.sin(tilt1))).normalize();
                Vec3 n10 = rad2.scale(Math.cos(tilt1)).add(axZ.scale(Math.sin(tilt1))).normalize();
                Vec3 n11 = rad2.scale(Math.cos(tilt2)).add(axZ.scale(Math.sin(tilt2))).normalize();
                Vec3 n01 = rad1.scale(Math.cos(tilt2)).add(axZ.scale(Math.sin(tilt2))).normalize();

                emitRawPosNormal(vc, mat, p00, n00, sf1, tf1, r, g, b, a);
                emitRawPosNormal(vc, mat, p10, n10, sf2, tf1, r, g, b, a);
                emitRawPosNormal(vc, mat, p11, n11, sf2, tf2, r, g, b, a);

                emitRawPosNormal(vc, mat, p00, n00, sf1, tf1, r, g, b, a);
                emitRawPosNormal(vc, mat, p11, n11, sf2, tf2, r, g, b, a);
                emitRawPosNormal(vc, mat, p01, n01, sf1, tf2, r, g, b, a);
            }
        }
    }

    private static void emitRawPosNormal(
            VertexConsumer vc, Matrix4f mat, Vec3 pos, Vec3 n,
            float u, float v, float r, float g, float b, float a
    ) {
        vc.addVertex(mat, (float) pos.x, (float) pos.y, (float) pos.z)
                .setUv(u, v)
                .setColor(Mth.clamp(r, 0.0F, 1.0F), Mth.clamp(g, 0.0F, 1.0F), Mth.clamp(b, 0.0F, 1.0F), Mth.clamp(a, 0.0F, 1.0F))
                .setNormal((float) n.x, (float) n.y, (float) n.z);
    }

    /** Emits a full world-axis-aligned unit sphere around center for the 3D ray-marched pyroclast volume. */
    private static void emitWorldSphere(
            VertexConsumer vc,
            Matrix4f mat,
            Vec3 center,
            double radius,
            int rings,
            int sectors,
            float uCoord,
            float vCoord,
            float r,
            float g,
            float b,
            float a
    ) {
        for (int ri = 0; ri < rings; ri++) {
            double phi1 = -Math.PI * 0.5 + (ri / (double) rings) * Math.PI;
            double phi2 = -Math.PI * 0.5 + ((ri + 1) / (double) rings) * Math.PI;
            double cp1 = Math.cos(phi1), sp1 = Math.sin(phi1);
            double cp2 = Math.cos(phi2), sp2 = Math.sin(phi2);

            for (int si = 0; si < sectors; si++) {
                double th1 = (si / (double) sectors) * Math.PI * 2.0;
                double th2 = ((si + 1) / (double) sectors) * Math.PI * 2.0;
                float ct1 = (float) Math.cos(th1), st1 = (float) Math.sin(th1);
                float ct2 = (float) Math.cos(th2), st2 = (float) Math.sin(th2);

                float nx00 = (float) (cp1 * ct1), ny00 = (float) sp1, nz00 = (float) (-cp1 * st1);
                float nx10 = (float) (cp1 * ct2), ny10 = (float) sp1, nz10 = (float) (-cp1 * st2);
                float nx11 = (float) (cp2 * ct2), ny11 = (float) sp2, nz11 = (float) (-cp2 * st2);
                float nx01 = (float) (cp2 * ct1), ny01 = (float) sp2, nz01 = (float) (-cp2 * st1);

                if (ri > 0) {
                    emitSphereVertex(vc, mat, center, radius, nx00, ny00, nz00, uCoord, vCoord, r, g, b, a);
                    emitSphereVertex(vc, mat, center, radius, nx10, ny10, nz10, uCoord, vCoord, r, g, b, a);
                    emitSphereVertex(vc, mat, center, radius, nx11, ny11, nz11, uCoord, vCoord, r, g, b, a);
                }
                if (ri < rings - 1) {
                    emitSphereVertex(vc, mat, center, radius, nx00, ny00, nz00, uCoord, vCoord, r, g, b, a);
                    emitSphereVertex(vc, mat, center, radius, nx11, ny11, nz11, uCoord, vCoord, r, g, b, a);
                    emitSphereVertex(vc, mat, center, radius, nx01, ny01, nz01, uCoord, vCoord, r, g, b, a);
                }
            }
        }
    }

    /** Emits a high-resolution surface-aligned 3D hemisphere dome using guaranteed right-handed winding. */
    public static void emitSurfaceHemisphereDome(
            VertexConsumer vc,
            Matrix4f mat,
            Vec3 center,
            Vec3 axX,
            Vec3 axY,
            Vec3 axZ,
            double radius,
            int rings,
            int sectors,
            float r,
            float g,
            float b,
            float a
    ) {
        for (int ri = 0; ri < rings; ri++) {
            float tf1 = ri / (float) rings;
            float tf2 = (ri + 1) / (float) rings;
            double phi1 = tf1 * (Math.PI * 0.5);
            double phi2 = tf2 * (Math.PI * 0.5);
            double cp1 = Math.cos(phi1), sp1 = Math.sin(phi1);
            double cp2 = Math.cos(phi2), sp2 = Math.sin(phi2);

            for (int si = 0; si < sectors; si++) {
                float sf1 = si / (float) sectors;
                float sf2 = (si + 1) / (float) sectors;
                double th1 = sf1 * Math.PI * 2.0;
                double th2 = sf2 * Math.PI * 2.0;
                double ct1 = Math.cos(th1), st1 = Math.sin(th1);
                double ct2 = Math.cos(th2), st2 = Math.sin(th2);

                Vec3 n00 = axX.scale(cp1 * ct1).add(axY.scale(cp1 * st1)).add(axZ.scale(sp1));
                Vec3 n10 = axX.scale(cp1 * ct2).add(axY.scale(cp1 * st2)).add(axZ.scale(sp1));
                Vec3 n11 = axX.scale(cp2 * ct2).add(axY.scale(cp2 * st2)).add(axZ.scale(sp2));
                Vec3 n01 = axX.scale(cp2 * ct1).add(axY.scale(cp2 * st1)).add(axZ.scale(sp2));

                emitSphereVertex(vc, mat, center, radius, (float) n00.x, (float) n00.y, (float) n00.z, sf1, tf1, r, g, b, a);
                emitSphereVertex(vc, mat, center, radius, (float) n10.x, (float) n10.y, (float) n10.z, sf2, tf1, r, g, b, a);
                emitSphereVertex(vc, mat, center, radius, (float) n11.x, (float) n11.y, (float) n11.z, sf2, tf2, r, g, b, a);
                if (ri < rings - 1) {
                    emitSphereVertex(vc, mat, center, radius, (float) n00.x, (float) n00.y, (float) n00.z, sf1, tf1, r, g, b, a);
                    emitSphereVertex(vc, mat, center, radius, (float) n11.x, (float) n11.y, (float) n11.z, sf2, tf2, r, g, b, a);
                    emitSphereVertex(vc, mat, center, radius, (float) n01.x, (float) n01.y, (float) n01.z, sf1, tf2, r, g, b, a);
                }
            }
        }
    }

    private static void emitSphereVertex(
            VertexConsumer vc, Matrix4f mat, Vec3 center, double radius,
            float nx, float ny, float nz,
            float u, float v, float r, float g, float b, float a
    ) {
        float px = (float) (center.x + nx * radius);
        float py = (float) (center.y + ny * radius);
        float pz = (float) (center.z + nz * radius);
        vc.addVertex(mat, px, py, pz).setUv(u, v).setColor(Mth.clamp(r, 0.0F, 1.0F), Mth.clamp(g, 0.0F, 1.0F), Mth.clamp(b, 0.0F, 1.0F), Mth.clamp(a, 0.0F, 1.0F)).setNormal(nx, ny, nz);
    }

    private static void ribbon(VertexConsumer b, Matrix4f m, Vec3 start, Vec3 end, Vec3 side, float width, float alpha, float r, float g, float blue) {
        Vec3 w = side.scale(width);
        tri(b, m, start.subtract(w), start.add(w), end.add(w), r, g, blue, alpha, alpha, alpha);
        tri(b, m, start.subtract(w), end.add(w), end.subtract(w), r, g, blue, alpha, alpha, alpha);
    }

    private static void tri(VertexConsumer b, Matrix4f m, Vec3 a, Vec3 c, Vec3 d, float r, float g, float blue, float aa, float ac, float ad) {
        float rc = Mth.clamp(r, 0.0F, 1.0F);
        float gc = Mth.clamp(g, 0.0F, 1.0F);
        float bc = Mth.clamp(blue, 0.0F, 1.0F);
        b.addVertex(m, (float) a.x, (float) a.y, (float) a.z).setColor(rc, gc, bc, Mth.clamp(aa, 0.0F, 1.0F));
        b.addVertex(m, (float) c.x, (float) c.y, (float) c.z).setColor(rc, gc, bc, Mth.clamp(ac, 0.0F, 1.0F));
        b.addVertex(m, (float) d.x, (float) d.y, (float) d.z).setColor(rc, gc, bc, Mth.clamp(ad, 0.0F, 1.0F));
    }

    private static void quad(VertexConsumer b, Matrix4f m, Vec3 c, Vec3 u, Vec3 v, float r, float g, float blue, float a) {
        tex(b, m, c.subtract(u).subtract(v), 0.0F, 1.0F, r, g, blue, a);
        tex(b, m, c.add(u).subtract(v), 1.0F, 1.0F, r, g, blue, a);
        tex(b, m, c.add(u).add(v), 1.0F, 0.0F, r, g, blue, a);
        tex(b, m, c.subtract(u).add(v), 0.0F, 0.0F, r, g, blue, a);
    }

    private static void tex(VertexConsumer b, Matrix4f m, Vec3 p, float u, float v, float r, float g, float blue, float a) {
        b.addVertex(m, (float) p.x, (float) p.y, (float) p.z).setUv(u, v).setColor(Mth.clamp(r, 0.0F, 1.0F), Mth.clamp(g, 0.0F, 1.0F), Mth.clamp(blue, 0.0F, 1.0F), Mth.clamp(a, 0.0F, 1.0F));
    }

    private static Vec3 ring(Vec3 u, Vec3 v, double angle, double radius) {
        return u.scale(Math.cos(angle) * radius).add(v.scale(Math.sin(angle) * radius));
    }

    private static float smoothstep(float x) {
        float t = Mth.clamp(x, 0.0F, 1.0F);
        return t * t * (3.0F - 2.0F * t);
    }

    private static void flush(MultiBufferSource b, RenderType t, boolean largeMode) {
        float bloom = largeMode
                ? ZoltraakCinematicClientConfig.getGreatZoltraakGlow()
                : ZoltraakCinematicClientConfig.getZoltraakGlow();
        ZoltraakRenderPass.endBatchWithBloom(b, t, bloom);
    }
}
