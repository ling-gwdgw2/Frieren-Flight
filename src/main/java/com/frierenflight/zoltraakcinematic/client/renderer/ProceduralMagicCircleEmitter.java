// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.client.renderer;

import com.frierenflight.zoltraakcinematic.client.renderer.ZoltraakPhotonBeamRenderer.FirstPersonCircleView;
import com.frierenflight.zoltraakcinematic.logic.SpellMath;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;
import org.joml.Vector4f;
import org.jspecify.annotations.Nullable;

/**
 * Shared 100% Procedural SDF Magic Circle emitter for all Zoltraak spell modes (MC 26.4 Renderpearl).
 * Emits coplanar architectural SDF quads into a single batched {@link VertexConsumer} (1 draw call),
 * plus floating ignition sparks / mana motes and fast Unified LOD for 24-circle Barrage &amp; Rapid Zoltraak.
 */
public final class ProceduralMagicCircleEmitter {

    // Base layer codes packed into vColor.b (8-bit quantization safe):
    // [0.00..0.48] = First-Person EDGE_ONLY innerCut enabled
    // [0.50..1.00] = Full View (legacy b=1.0 maps cleanly into Unified LOD Full View)
    public static final float LAYER_BACK    = 0.06F;
    public static final float LAYER_CORE    = 0.18F;
    public static final float LAYER_FRONT   = 0.30F;
    public static final float LAYER_UNIFIED = 0.42F;

    private ProceduralMagicCircleEmitter() {}

    public static float encodeLayerMode(float baseLayer, boolean fpEdgeOnly) {
        return fpEdgeOnly ? baseLayer : (baseLayer + 0.50F);
    }

    private static float smoothstep(float edge0, float edge1, float x) {
        float t = Math.clamp((x - edge0) / Math.max(edge1 - edge0, 1.0E-5F), 0.0F, 1.0F);
        return t * t * (3.0F - 2.0F * t);
    }

    /**
     * Maps standard Zoltraak / Black Zoltraak timeline using real-time 0.20s Snap-In
     * (0..4.2t -> 0..0.48) + Anticipation Hold (4.2..chargeTicks -> 0.48..0.75) + Residual Dissolve
     * (shot 19.0..26.8 -> 0.86..1.00).
     */
    public static float singleStageT(float rawAgeTicks, float chargeTicks, float shotTicks) {
        if (shotTicks < 0.0F) {
            float snapEnd = Math.min(4.2F, Math.max(2.0F, chargeTicks * 0.45F));
            if (rawAgeTicks < snapEnd) {
                return Math.clamp(rawAgeTicks / snapEnd, 0.0F, 1.0F) * 0.48F;
            }
            float holdSpan = Math.max(1.0F, chargeTicks - snapEnd);
            return 0.48F + Math.clamp((rawAgeTicks - snapEnd) / holdSpan, 0.0F, 1.0F) * 0.27F;
        }
        if (shotTicks < 19.0F) {
            return 0.75F + Math.clamp(shotTicks / 8.0F, 0.0F, 1.0F) * 0.11F;
        }
        return 0.86F + Math.clamp((shotTicks - 19.0F) / 7.8F, 0.0F, 1.0F) * 0.14F;
    }

    public static float singleStageT(float ageTicks, float shotTicks) {
        return singleStageT(ageTicks, 14.0F, shotTicks);
    }

    /** Maps Great Zoltraak timeline (0..5t Snap-In -> 5..20t Hold -> 20..100t Sustain -> 100..126t Dissolve) to stageT [0..1]. */
    public static float greatStageT(float rawAgeTicks, float releaseTicks) {
        if (releaseTicks < 0.0F) {
            if (rawAgeTicks < 5.0F) {
                return Math.clamp(rawAgeTicks / 5.0F, 0.0F, 1.0F) * 0.48F;
            }
            return 0.48F + Math.clamp((rawAgeTicks - 5.0F) / 15.0F, 0.0F, 1.0F) * 0.27F;
        }
        if (rawAgeTicks < 100.0F) {
            float fireKick = Math.clamp(releaseTicks / 12.0F, 0.0F, 1.0F);
            return 0.75F + fireKick * 0.11F;
        }
        return 0.86F + Math.clamp((rawAgeTicks - 100.0F) / 26.0F, 0.0F, 1.0F) * 0.14F;
    }

    /** Maps Rapid Zoltraak timeline (fast 0..4t snap assembly -> discharge/fade) to master stageT [0..1]. */
    public static float rapidStageT(float rawAgeTicks) {
        if (rawAgeTicks < 4.0F) {
            return 0.22F + Math.clamp(rawAgeTicks / 4.0F, 0.0F, 1.0F) * 0.53F;
        }
        if (rawAgeTicks < 13.0F) {
            return 0.75F + Math.clamp((rawAgeTicks - 4.0F) / 9.0F, 0.0F, 1.0F) * 0.11F;
        }
        return 0.86F + Math.clamp((rawAgeTicks - 13.0F) / 10.0F, 0.0F, 1.0F) * 0.14F;
    }

    /**
     * Maps Pop-In-On-Fire Barrage circle age [0..8t] + instant discharge progress into master stageT [0..1]
     * for {@link #LAYER_UNIFIED}.
     */
    public static float barragePopInStageT(float ageTicks, float fireProg) {
        if (fireProg >= 0.0F) {
            return 0.75F + Math.clamp(fireProg, 0.0F, 1.0F) * 0.11F;
        }
        if (ageTicks < 1.2F) {
            return 0.50F + Math.clamp(ageTicks / 1.2F, 0.0F, 1.0F) * 0.22F;
        }
        if (ageTicks <= 4.2F) {
            return 0.72F;
        }
        float dissolveSpan = Math.max(0.5F, SpellMath.BARRAGE_MINI_SIGIL_LIFE_TICKS - 4.2F);
        return 0.86F + Math.clamp((ageTicks - 4.2F) / dissolveSpan, 0.0F, 1.0F) * 0.14F;
    }

    /** Maps Fern / Corrupted Barrage individual circle bloom, muzzle fire recoil, and closing dissolve to stageT [0..1]. */
    public static float barrageStageT(float circleBloom, float muzzleFrac, boolean closing) {
        if (muzzleFrac > 0.001F) {
            return 0.75F + (1.0F - Math.clamp(muzzleFrac, 0.0F, 1.0F)) * 0.11F;
        }
        float b = Math.clamp(circleBloom, 0.0F, 1.0F);
        if (closing) {
            return 0.86F + (1.0F - b) * 0.14F;
        }
        return b * 0.65F;
    }

    /** Submits a single coplanar 3D procedural SDF magic circle via {@link ZoltraakRenderPass}. */
    public static void submit3DStack(
            Matrix4fc viewRot,
            Matrix4f mat,
            Vec3 center,
            Vec3 dir,
            Vec3 u,
            Vec3 v,
            double radius,
            double baseRot,
            float stageT,
            float alpha,
            boolean black,
            boolean firstPerson,
            boolean megaStack,
            @Nullable FirstPersonCircleView fpCircle,
            boolean viewedFromBehind,
            float bloomScale
    ) {
        if (alpha <= 0.001F || radius <= 0.001) {
            return;
        }
        RenderPipeline pipeline = black
                ? ZoltraakRenderPipelines.BLACK_MAGIC_CIRCLE
                : ZoltraakRenderPipelines.MAGIC_CIRCLE;
        Vector4f colorMod = ZoltraakPhotonBeamRenderer.bloomColorMod(bloomScale);
        ZoltraakPhotonBeamRenderer.submitGeometry(
                pipeline,
                viewRot,
                colorMod,
                null,
                null,
                512,
                vc -> emit3DStack(vc, mat, center, dir, u, v, radius, baseRot, stageT, alpha, black, firstPerson, megaStack, fpCircle, viewedFromBehind)
        );
    }

    /**
     * Emits a single razor-crisp coplanar procedural SDF magic circle ({@link #LAYER_UNIFIED}) into
     * an open {@link VertexConsumer}.
     */
    public static void emit3DStack(
            VertexConsumer vc,
            Matrix4f mat,
            Vec3 center,
            Vec3 dir,
            Vec3 u,
            Vec3 v,
            double radius,
            double baseRot,
            float stageT,
            float alpha,
            boolean black,
            boolean firstPerson,
            boolean megaStack,
            @Nullable FirstPersonCircleView fpCircle
    ) {
        emit3DStack(vc, mat, center, dir, u, v, radius, baseRot, stageT, alpha, black, firstPerson, megaStack, fpCircle, firstPerson);
    }

    public static void emit3DStack(
            VertexConsumer vc,
            Matrix4f mat,
            Vec3 center,
            Vec3 dir,
            Vec3 u,
            Vec3 v,
            double radius,
            double baseRot,
            float stageT,
            float alpha,
            boolean black,
            boolean firstPerson,
            boolean megaStack,
            @Nullable FirstPersonCircleView fpCircle,
            boolean viewedFromBehind
    ) {
        if (alpha <= 0.001F || radius <= 0.001) {
            return;
        }
        float safeStage = Math.clamp(stageT, 0.0F, 1.0F);
        double dirSign = black ? -1.0 : 1.0;
        double rotCore = baseRot * 0.38 * dirSign;

        boolean fpEdgeOnly = fpCircle != null && fpCircle.shaderInnerCut() < 0.96F;
        float centerKeep = fpCircle != null ? fpCircle.shaderCenterKeep() : 1.0F;
        float unifiedMode = encodeLayerMode(LAYER_UNIFIED, fpEdgeOnly);

        double cosR = Math.cos(rotCore) * radius;
        double sinR = Math.sin(rotCore) * radius;
        double rux = u.x * cosR + v.x * sinR;
        double ruy = u.y * cosR + v.y * sinR;
        double ruz = u.z * cosR + v.z * sinR;
        double rvx = v.x * cosR - u.x * sinR;
        double rvy = v.y * cosR - u.y * sinR;
        double rvz = v.z * cosR - u.z * sinR;

        emitQuadRaw(
                vc, mat, center.x, center.y, center.z,
                rux, ruy, ruz, rvx, rvy, rvz,
                safeStage, centerKeep, unifiedMode, alpha
        );
    }

    /**
     * Emits 3D ignition spark bursts (stageT < 0.34) and slow drifting mana motes off the magic circle
     * plane directly into an already-open {@code POSITION_COLOR_ADDITIVE} {@link VertexConsumer}.
     */
    public static void emitFloatingSparks(
            VertexConsumer lines,
            Matrix4f mat,
            Vec3 center,
            Vec3 dir,
            Vec3 u,
            Vec3 v,
            Vec3 side,
            double radius,
            float ageTicks,
            float stageT,
            float alpha,
            boolean black,
            @Nullable FirstPersonCircleView fpCircle
    ) {
        if (alpha <= 0.015F || radius <= 0.05) {
            return;
        }
        boolean reduceFp = fpCircle != null && fpCircle.reduceVisuals();
        boolean fpEdgeOnly = fpCircle != null && fpCircle.shaderInnerCut() < 0.96F;
        float fpZScale = reduceFp ? 0.40F : 1.0F;
        double zRadius = Math.min(radius, 2.2);

        float rPri = 0.718F;
        float gPri = 0.922F;
        float bPri = 0.976F;
        float rAlt = black ? 0.502F : 1.000F;
        float gAlt = black ? 0.447F : 0.992F;
        float bAlt = black ? 0.820F : 0.941F;

        double cx = center.x, cy = center.y, cz = center.z;
        double dx = dir.x, dy = dir.y, dz = dir.z;
        double ux = u.x, uy = u.y, uz = u.z;
        double vx = v.x, vy = v.y, vz = v.z;
        double sx = side.x, sy = side.y, sz = side.z;

        // 1. Explosive radial ignition sparks bursting off the circle rim during opening
        if (stageT < 0.34F) {
            float burstT = Math.clamp(stageT / 0.30F, 0.0F, 1.0F);
            float burstFade = (1.0F - burstT) * (1.0F - burstT) * alpha;
            if (burstFade > 0.015F) {
                int sparkCount = reduceFp ? 8 : 14;
                double zStep = zRadius * 0.05 * fpZScale;
                float sparkW = (float) Math.max(0.010, Math.min(radius, 3.0) * 0.012);
                float sparkA = burstFade * 0.92F;
                for (int k = 0; k < sparkCount; k++) {
                    double ang = k * (Math.PI * 2.0 / sparkCount) + (k % 3) * 0.17;
                    double rStart;
                    if (fpEdgeOnly) {
                        rStart = radius * (0.74 + 0.32 * burstT + (k % 3) * 0.06);
                    } else if (reduceFp) {
                        rStart = radius * (0.62 + 0.42 * burstT + (k % 3) * 0.08);
                    } else {
                        rStart = radius * (0.35 + 0.62 * burstT + (k % 3) * 0.09);
                    }
                    double rLen = radius * (0.14 + 0.12 * (1.0 - burstT));
                    double zSign = reduceFp ? 1.0 : ((k & 1) == 0 ? 1.0 : -0.55);
                    double zDrift = zRadius * (0.04 + 0.20 * burstT) * zSign * fpZScale;
                    double ca = Math.cos(ang), sa = Math.sin(ang);
                    double rdx = ux * ca + vx * sa;
                    double rdy = uy * ca + vy * sa;
                    double rdz = uz * ca + vz * sa;
                    double p0x = cx + rdx * rStart + dx * zDrift;
                    double p0y = cy + rdy * rStart + dy * zDrift;
                    double p0z = cz + rdz * rStart + dz * zDrift;
                    double p1x = p0x + rdx * rLen + dx * zStep;
                    double p1y = p0y + rdy * rLen + dy * zStep;
                    double p1z = p0z + rdz * rLen + dz * zStep;

                    double ssx = rdy * dz - rdz * dy;
                    double ssy = rdz * dx - rdx * dz;
                    double ssz = rdx * dy - rdy * dx;
                    double ssLenSq = ssx * ssx + ssy * ssy + ssz * ssz;
                    if (ssLenSq > 1.0E-5) {
                        double inv = 1.0 / Math.sqrt(ssLenSq);
                        ssx *= inv;
                        ssy *= inv;
                        ssz *= inv;
                    } else {
                        ssx = sx;
                        ssy = sy;
                        ssz = sz;
                    }
                    boolean useAlt = (k % 3 == 0);
                    emitSparkRibbonRaw(
                            lines, mat, p0x, p0y, p0z, p1x, p1y, p1z, ssx, ssy, ssz, sparkW, sparkA,
                            useAlt ? rAlt : rPri, useAlt ? gAlt : gPri, useAlt ? bAlt : bPri
                    );
                }
            }
        }

        // 2. Slow drifting 3D mana motes floating continuously off the circle face during hold
        float moteFade = smoothstep(0.08F, 0.26F, stageT) * (1.0F - smoothstep(0.84F, 1.00F, stageT)) * alpha;
        if (moteFade > 0.015F) {
            int moteCount = reduceFp ? 6 : 12;
            double driftX = dx * (zRadius * 0.040 * fpZScale) + vx * (zRadius * 0.028);
            double driftY = dy * (zRadius * 0.040 * fpZScale) + vy * (zRadius * 0.028);
            double driftZ = dz * (zRadius * 0.040 * fpZScale) + vz * (zRadius * 0.028);
            double driftLenSq = driftX * driftX + driftY * driftY + driftZ * driftZ;
            double ddx = dx, ddy = dy, ddz = dz;
            if (driftLenSq > 1.0E-8) {
                double invD = 1.0 / Math.sqrt(driftLenSq);
                ddx = driftX * invD;
                ddy = driftY * invD;
                ddz = driftZ * invD;
            }
            double dotSD = sx * ddx + sy * ddy + sz * ddz;
            double msx = sx - ddx * dotSD;
            double msy = sy - ddy * dotSD;
            double msz = sz - ddz * dotSD;
            double msLenSq = msx * msx + msy * msy + msz * msz;
            if (msLenSq < 0.04) {
                msx = ddy * uz - ddz * uy;
                msy = ddz * ux - ddx * uz;
                msz = ddx * uy - ddy * ux;
                msLenSq = msx * msx + msy * msy + msz * msz;
                if (msLenSq > 1.0E-5) {
                    double invM = 1.0 / Math.sqrt(msLenSq);
                    msx *= invM;
                    msy *= invM;
                    msz *= invM;
                } else {
                    msx = ux;
                    msy = uy;
                    msz = uz;
                }
            } else {
                double invM = 1.0 / Math.sqrt(msLenSq);
                msx *= invM;
                msy *= invM;
                msz *= invM;
            }
            float moteW = (float) Math.max(0.008, Math.min(radius, 3.0) * 0.010);
            for (int k = 0; k < moteCount; k++) {
                float phase = ((ageTicks * 0.022F + k * 0.6180339F) % 1.0F);
                float env = (float) Math.sin(phase * Math.PI) * moteFade;
                if (env <= 0.012F) continue;
                double ang = k * 2.39996 + ageTicks * 0.015;
                double rMote;
                if (fpEdgeOnly) {
                    rMote = radius * (0.78 + 0.28 * phase);
                } else if (reduceFp) {
                    rMote = radius * (0.72 + 0.34 * phase);
                } else {
                    rMote = radius * (0.32 + 0.72 * ((k * 0.37) % 1.0) + 0.10 * phase);
                }
                double zSign = reduceFp ? 1.0 : ((k % 3 == 0) ? -0.65 : 1.0);
                double zOff = zRadius * (0.04 + 0.24 * phase) * zSign * fpZScale;
                double ca = Math.cos(ang) * rMote, sa = Math.sin(ang) * rMote;
                double p0x = cx + ux * ca + vx * sa + dx * zOff;
                double p0y = cy + uy * ca + vy * sa + dy * zOff;
                double p0z = cz + uz * ca + vz * sa + dz * zOff;
                boolean useAlt = (k % 3 == 0);
                emitSparkRibbonRaw(
                        lines, mat, p0x, p0y, p0z, p0x + driftX, p0y + driftY, p0z + driftZ,
                        msx, msy, msz, moteW, env * 0.82F,
                        useAlt ? rAlt : rPri, useAlt ? gAlt : gPri, useAlt ? bAlt : bPri
                );
            }
        }
    }

    private static void emitSparkRibbonRaw(
            VertexConsumer b, Matrix4f m,
            double p0x, double p0y, double p0z,
            double p1x, double p1y, double p1z,
            double sideX, double sideY, double sideZ,
            float halfW, float alpha, float r, float g, float blue
    ) {
        double sx = sideX * halfW, sy = sideY * halfW, sz = sideZ * halfW;
        float rc = Math.clamp(r, 0.0F, 1.0F);
        float gc = Math.clamp(g, 0.0F, 1.0F);
        float bc = Math.clamp(blue, 0.0F, 1.0F);
        float ac = Math.clamp(alpha, 0.0F, 1.0F);
        float a0x = (float) (p0x - sx), a0y = (float) (p0y - sy), a0z = (float) (p0z - sz);
        float a1x = (float) (p0x + sx), a1y = (float) (p0y + sy), a1z = (float) (p0z + sz);
        float b1x = (float) (p1x + sx), b1y = (float) (p1y + sy), b1z = (float) (p1z + sz);
        float b0x = (float) (p1x - sx), b0y = (float) (p1y - sy), b0z = (float) (p1z - sz);
        b.addVertex(m, a0x, a0y, a0z).setColor(rc, gc, bc, ac);
        b.addVertex(m, a1x, a1y, a1z).setColor(rc, gc, bc, ac);
        b.addVertex(m, b1x, b1y, b1z).setColor(rc, gc, bc, ac * 0.25F);
        b.addVertex(m, a0x, a0y, a0z).setColor(rc, gc, bc, ac);
        b.addVertex(m, b1x, b1y, b1z).setColor(rc, gc, bc, ac * 0.25F);
        b.addVertex(m, b0x, b0y, b0z).setColor(rc, gc, bc, ac * 0.25F);
    }

    /** Emits a single fast Unified LOD procedural SDF quad (used by Rapid Zoltraak and 24-circle Barrage). */
    public static void emitUnified(
            VertexConsumer vc,
            Matrix4f mat,
            Vec3 center,
            Vec3 ru,
            Vec3 rv,
            float stageT,
            float alpha,
            @Nullable FirstPersonCircleView fpCircle
    ) {
        if (alpha <= 0.001F) {
            return;
        }
        boolean fpEdgeOnly = fpCircle != null && fpCircle.shaderInnerCut() < 0.96F;
        float centerKeep = fpCircle != null ? fpCircle.shaderCenterKeep() : 1.0F;
        emitQuadRaw(
                vc, mat, center.x, center.y, center.z,
                ru.x, ru.y, ru.z, rv.x, rv.y, rv.z,
                Math.clamp(stageT, 0.0F, 1.0F), centerKeep, encodeLayerMode(LAYER_UNIFIED, fpEdgeOnly), alpha
        );
    }

    private static void emitQuadRaw(
            VertexConsumer b, Matrix4f m,
            double cx, double cy, double cz,
            double ux, double uy, double uz,
            double vx, double vy, double vz,
            float r, float g, float blue, float a
    ) {
        float rc = Math.clamp(r, 0.0F, 1.0F);
        float gc = Math.clamp(g, 0.0F, 1.0F);
        float bc = Math.clamp(blue, 0.0F, 1.0F);
        float ac = Math.clamp(a, 0.0F, 1.0F);
        b.addVertex(m, (float) (cx - ux - vx), (float) (cy - uy - vy), (float) (cz - uz - vz)).setUv(0.0F, 1.0F).setColor(rc, gc, bc, ac);
        b.addVertex(m, (float) (cx + ux - vx), (float) (cy + uy - vy), (float) (cz + uz - vz)).setUv(1.0F, 1.0F).setColor(rc, gc, bc, ac);
        b.addVertex(m, (float) (cx + ux + vx), (float) (cy + uy + vy), (float) (cz + uz + vz)).setUv(1.0F, 0.0F).setColor(rc, gc, bc, ac);
        b.addVertex(m, (float) (cx - ux + vx), (float) (cy - uy + vy), (float) (cz - uz + vz)).setUv(0.0F, 0.0F).setColor(rc, gc, bc, ac);
    }
}
