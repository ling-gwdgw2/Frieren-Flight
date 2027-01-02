// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.client.renderer;

import com.frierenflight.zoltraakcinematic.config.ZoltraakCinematicClientConfig;
import com.frierenflight.zoltraakcinematic.logic.SpellMath;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;
import org.joml.Vector4f;

/**
 * Unified Studio MADHOUSE 3D Sakuga Impact VFX renderer for Standard, Corrupted/Black, and Great Zoltraak
 * (MC 26.4 Renderpearl — zero raw OpenGL, zero live Entity references).
 *
 * <p>Submits tapered anime kinetic shards, vitrified crater fractures &amp; blast petals, Adaptive
 * Sphere-Traced 3D cel-shaded pyroclast, dual supersonic Fresnel shockwave domes + ground Mach vapor
 * collar, and peak detonation anamorphic flash via {@link ZoltraakRenderPass#submitDeferredDraw}.</p>
 */
public final class ZoltraakImpactFx {

    public static final float IMPACT_DURATION = 26.0F;
    public static final float LARGE_IMPACT_DURATION = 96.0F;

    private static final double[] SCRATCH_COLLAR_METRICS = new double[3];
    private static final int MAX_TRACKED_PYRO = 8;
    private static final double[] FRAME_PYRO_X = new double[MAX_TRACKED_PYRO];
    private static final double[] FRAME_PYRO_Y = new double[MAX_TRACKED_PYRO];
    private static final double[] FRAME_PYRO_Z = new double[MAX_TRACKED_PYRO];
    private static final double[] FRAME_PYRO_R = new double[MAX_TRACKED_PYRO];
    private static int framePyroCount = 0;
    private static long lastPyroBudgetFrame = Long.MIN_VALUE;

    private static final int SPHERE_STD_RINGS = 10;
    private static final int SPHERE_STD_SECTORS = 18;
    private static final float[] SPHERE_STD_COS_P = new float[SPHERE_STD_RINGS + 1];
    private static final float[] SPHERE_STD_SIN_P = new float[SPHERE_STD_RINGS + 1];
    private static final float[] SPHERE_STD_COS_T = new float[SPHERE_STD_SECTORS + 1];
    private static final float[] SPHERE_STD_SIN_T = new float[SPHERE_STD_SECTORS + 1];

    private static final int SPHERE_LRG_RINGS = 14;
    private static final int SPHERE_LRG_SECTORS = 24;
    private static final float[] SPHERE_LRG_COS_P = new float[SPHERE_LRG_RINGS + 1];
    private static final float[] SPHERE_LRG_SIN_P = new float[SPHERE_LRG_RINGS + 1];
    private static final float[] SPHERE_LRG_COS_T = new float[SPHERE_LRG_SECTORS + 1];
    private static final float[] SPHERE_LRG_SIN_T = new float[SPHERE_LRG_SECTORS + 1];

    private static final float[] SCRATCH_RING_COS = new float[37];
    private static final float[] SCRATCH_RING_SIN = new float[37];
    private static int cachedSectorCount = -1;

    private static final int MAX_SHARDS = 56;
    private static final double[] SHARD_DIR_X = new double[MAX_SHARDS];
    private static final double[] SHARD_DIR_Y = new double[MAX_SHARDS];
    private static final double[] SHARD_DIR_Z = new double[MAX_SHARDS];
    private static final double[] SHARD_SPEED = new double[MAX_SHARDS];

    private static final double[] STREAMER_BASE_ANGLE = new double[8];
    private static final double[] STREAMER_FRAC_POW = new double[6];
    private static final float[] STREAMER_SIN_PI = new float[6];

    static {
        for (int i = 0; i <= SPHERE_STD_RINGS; i++) {
            double phi = -Math.PI * 0.5 + (i / (double) SPHERE_STD_RINGS) * Math.PI;
            SPHERE_STD_COS_P[i] = (float) Math.cos(phi);
            SPHERE_STD_SIN_P[i] = (float) Math.sin(phi);
        }
        for (int i = 0; i <= SPHERE_STD_SECTORS; i++) {
            double th = (i / (double) SPHERE_STD_SECTORS) * Math.PI * 2.0;
            SPHERE_STD_COS_T[i] = (float) Math.cos(th);
            SPHERE_STD_SIN_T[i] = (float) Math.sin(th);
        }
        for (int i = 0; i <= SPHERE_LRG_RINGS; i++) {
            double phi = -Math.PI * 0.5 + (i / (double) SPHERE_LRG_RINGS) * Math.PI;
            SPHERE_LRG_COS_P[i] = (float) Math.cos(phi);
            SPHERE_LRG_SIN_P[i] = (float) Math.sin(phi);
        }
        for (int i = 0; i <= SPHERE_LRG_SECTORS; i++) {
            double th = (i / (double) SPHERE_LRG_SECTORS) * Math.PI * 2.0;
            SPHERE_LRG_COS_T[i] = (float) Math.cos(th);
            SPHERE_LRG_SIN_T[i] = (float) Math.sin(th);
        }
        for (int k = 0; k < MAX_SHARDS; k++) {
            double azimuth = k * 2.3999632 + (k % 3) * 0.18;
            double elev = 0.14 + ((k * 37) % 100) / 100.0 * 0.86;
            double ce = Math.cos(elev);
            double lx = Math.cos(azimuth) * ce;
            double ly = Math.sin(azimuth) * ce;
            double lz = Math.sin(elev) + 0.18;
            double invLen = 1.0 / Math.sqrt(lx * lx + ly * ly + lz * lz);
            SHARD_DIR_X[k] = lx * invLen;
            SHARD_DIR_Y[k] = ly * invLen;
            SHARD_DIR_Z[k] = lz * invLen;
            SHARD_SPEED[k] = 0.50 + ((k * 19) % 10) * 0.068;
        }
        for (int k = 0; k < 8; k++) {
            STREAMER_BASE_ANGLE[k] = k * (Math.PI * 2.0 / 8.0) + Math.sin(k * 2.1) * 0.22;
        }
        for (int s = 1; s <= 5; s++) {
            double frac = s / 5.0;
            STREAMER_FRAC_POW[s] = Math.pow(frac, 0.85);
            STREAMER_SIN_PI[s] = (float) Math.sin(frac * Math.PI);
        }
    }

    private ZoltraakImpactFx() {}

    /** Resets per-frame overlapping pyroclast overdraw tracking (called on frame start or world unload). */
    public static void resetFrameBudget() {
        framePyroCount = 0;
        lastPyroBudgetFrame = Long.MIN_VALUE;
    }

    private static void syncPyroBudgetFrame() {
        ZoltraakLevelRenderState state = ZoltraakRenderPass.getLatestState();
        long frameKey = state != null
                ? (state.gameTime() * 10000L + Math.round(state.partialTick() * 1000.0F))
                : System.nanoTime() / 4_000_000L;
        if (frameKey != lastPyroBudgetFrame) {
            lastPyroBudgetFrame = frameKey;
            framePyroCount = 0;
        }
    }

    private static boolean claimPyroclastSlot(double worldX, double worldY, double worldZ, double pyroR, float progress, boolean largeMode) {
        syncPyroBudgetFrame();
        if (largeMode) {
            recordPyroSlot(worldX, worldY, worldZ, pyroR);
            return true;
        }
        boolean fresh = progress <= 0.34F;
        if (!fresh && framePyroCount >= 2) {
            return false;
        }
        double overlapMult = fresh ? 0.45 : 0.72;
        for (int i = 0; i < framePyroCount; i++) {
            double dx = worldX - FRAME_PYRO_X[i];
            double dy = worldY - FRAME_PYRO_Y[i];
            double dz = worldZ - FRAME_PYRO_Z[i];
            double thresh = Math.max(pyroR, FRAME_PYRO_R[i]) * overlapMult;
            if ((dx * dx + dy * dy + dz * dz) < thresh * thresh) {
                if (!fresh || framePyroCount >= 3) {
                    return false;
                }
            }
        }
        if (framePyroCount >= 4) {
            return false;
        }
        recordPyroSlot(worldX, worldY, worldZ, pyroR);
        return true;
    }

    private static void recordPyroSlot(double worldX, double worldY, double worldZ, double pyroR) {
        if (framePyroCount < MAX_TRACKED_PYRO) {
            FRAME_PYRO_X[framePyroCount] = worldX;
            FRAME_PYRO_Y[framePyroCount] = worldY;
            FRAME_PYRO_Z[framePyroCount] = worldZ;
            FRAME_PYRO_R[framePyroCount] = pyroR;
            framePyroCount++;
        }
    }

    private static void ensureSectorTable(int sectors) {
        if (cachedSectorCount == sectors || sectors <= 0 || sectors > 36) {
            return;
        }
        for (int si = 0; si <= sectors; si++) {
            double th = (si / (double) sectors) * Math.PI * 2.0;
            SCRATCH_RING_COS[si] = (float) Math.cos(th);
            SCRATCH_RING_SIN[si] = (float) Math.sin(th);
        }
        cachedSectorCount = sectors;
    }

    /** Submits the complete multi-layer 3D explosion using the default duration for the beam mode. */
    public static void submitImpact(
            Matrix4fc viewRot,
            Matrix4f mat,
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
        submitImpact(
                viewRot, mat, origin, hitPos, rawNormal, fallbackAxis,
                camRelOrigin, camRight, camUp, time, dt, scale, black, largeMode,
                SpellMath.computeZoltraakImpactDuration(largeMode)
        );
    }

    /** Submits the complete multi-layer 3D explosion at the beam impact point over {@code durationTicks}. */
    public static void submitImpact(
            Matrix4fc viewRot,
            Matrix4f mat,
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
            return;
        }

        float bloom = largeMode
                ? ZoltraakCinematicClientConfig.getGreatZoltraakGlow()
                : ZoltraakCinematicClientConfig.getZoltraakGlow();
        Vector4f colorMod = ZoltraakPhotonBeamRenderer.bloomColorMod(bloom);

        float progress = Math.clamp(dt / safeDuration, 0.0F, 1.0F);
        float fade = 1.0F - smoothstep(progress);
        double sizeScale = scale * (largeMode ? 2.55 : 1.0);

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
        final Vec3 finalAxX = axX;
        final Vec3 finalAxY = axY;
        final Vec3 finalNormal = normal;

        // 1. Tapered anime kinetic shards & sleek plasma streamers
        ZoltraakPhotonBeamRenderer.submitGeometry(
                ZoltraakRenderPipelines.POSITION_COLOR_ADDITIVE,
                viewRot,
                colorMod,
                null,
                null,
                16384,
                lines -> emitKineticShardsAndStreamers(
                        lines, mat, center, finalAxX, finalAxY, finalNormal, camRight,
                        time, dt, progress, fade, sizeScale, black, largeMode
                )
        );

        // 2. Ground crater vitrified scorch, radial anime blast petals & dual supersonic shock rings
        RenderPipeline impactPipeline = black
                ? ZoltraakRenderPipelines.ZOLTRAAK_IMPACT_TRANSLUCENT
                : ZoltraakRenderPipelines.ZOLTRAAK_IMPACT_ADDITIVE;
        double surfRadius = (2.8 + Math.pow(progress, 0.52) * 7.2) * sizeScale;
        ZoltraakPhotonBeamRenderer.submitGeometry(
                impactPipeline,
                viewRot,
                colorMod,
                ZoltraakRenderTypes.TEX_GLOW,
                null,
                512,
                impactVc -> quad(impactVc, mat, center, finalAxX.scale(surfRadius), finalAxY.scale(surfRadius), progress, isBlackFlag, 1.0F, fade * 0.94F)
        );

        // 3. Adaptive Sphere-Traced flicker-free 3D cel-shaded pyroclast fireball & rising ash crown
        float pyroFade = 1.0F - smoothstep(Math.clamp((progress - 0.70F) / 0.30F, 0.0F, 1.0F));
        if (pyroFade > 0.006F) {
            double pyroR = (2.9 + Math.pow(progress, 0.44) * 3.4) * sizeScale;
            double lift = (0.30 + 0.34 * progress) * pyroR;
            double pcx = center.x + finalNormal.x * lift;
            double pcy = center.y + finalNormal.y * lift;
            double pcz = center.z + finalNormal.z * lift;
            if (claimPyroclastSlot(origin.x + pcx, origin.y + pcy, origin.z + pcz, pyroR, progress, largeMode)) {
                double dxC = camRelOrigin.x - pcx;
                double dyC = camRelOrigin.y - pcy;
                double dzC = camRelOrigin.z - pcz;
                double insideLim = pyroR + 0.25;
                boolean camInside = (dxC * dxC + dyC * dyC + dzC * dzC) <= insideLim * insideLim;
                float flashBoost = Math.clamp(1.0F - progress * 3.2F, 0.0F, 1.0F);

                ZoltraakPhotonBeamRenderer.submitGeometry(
                        ZoltraakRenderPipelines.ZOLTRAAK_PYROCLAST,
                        viewRot,
                        colorMod,
                        null,
                        null,
                        32768,
                        pyroVc -> emitWorldSphere(
                                pyroVc, mat, pcx, pcy, pcz, pyroR, largeMode, camInside,
                                (float) pyroR, isBlackFlag,
                                progress, flashBoost, camInside ? 1.0F : 0.0F, pyroFade
                        )
                );
            }
        }

        // 4. Shader-driven 3D ignition plasma shell, outer supersonic Fresnel pressure dome & ground Mach vapor collar
        float innerFade = 1.0F - smoothstep(Math.clamp(progress / 0.19F, 0.0F, 1.0F));
        float domeAlpha = fade * (float) Math.exp(-progress * 1.85) * 0.94F;
        SpellMath.computeZoltraakMachCollar(progress, sizeScale, SCRATCH_COLLAR_METRICS);
        float collarAlpha = (float) SCRATCH_COLLAR_METRICS[2];
        double collarR = SCRATCH_COLLAR_METRICS[0];
        double collarH = SCRATCH_COLLAR_METRICS[1];
        boolean hasCollar = collarAlpha > 0.008F && collarR > 0.1 && collarH > 0.05;

        if (innerFade > 0.01F || domeAlpha > 0.006F || hasCollar) {
            RenderPipeline domePipeline = black
                    ? ZoltraakRenderPipelines.ZOLTRAAK_BLAST_DOME_TRANSLUCENT
                    : ZoltraakRenderPipelines.ZOLTRAAK_BLAST_DOME_ADDITIVE;
            ZoltraakPhotonBeamRenderer.submitGeometry(
                    domePipeline,
                    viewRot,
                    colorMod,
                    null,
                    null,
                    65536,
                    domeVc -> {
                        if (innerFade > 0.01F) {
                            double innerR = (1.7 + progress * 4.8) * sizeScale;
                            emitSurfaceHemisphereDome(
                                    domeVc, mat, center, finalAxX, finalAxY, finalNormal, innerR,
                                    largeMode ? 14 : 10, largeMode ? 28 : 20,
                                    progress, isBlackFlag, 0.5F, innerFade * 0.94F
                            );
                        }
                        if (domeAlpha > 0.006F) {
                            double outerR = (2.4 + Math.pow(progress, 0.48) * 10.0) * sizeScale;
                            emitSurfaceHemisphereDome(
                                    domeVc, mat, center, finalAxX, finalAxY, finalNormal, outerR,
                                    largeMode ? 16 : 12, largeMode ? 32 : 24,
                                    progress, isBlackFlag, 0.0F, domeAlpha
                            );
                        }
                        if (hasCollar) {
                            emitGroundMachCollar(
                                    domeVc, mat, center, finalAxX, finalAxY, finalNormal,
                                    collarR, collarH,
                                    largeMode ? 8 : 6, largeMode ? 28 : 20,
                                    progress, isBlackFlag, 1.0F, collarAlpha
                            );
                        }
                    }
            );
        }

        // 5. Peak detonation core flash & camera-aligned anamorphic lens flare
        float burstDecay = largeMode ? 0.15F : 0.34F;
        float burst = (float) Math.exp(-dt * burstDecay) * fade;
        if (burst > 0.015F) {
            Vec3 flashCenter = center.add(finalNormal.scale(0.32 * sizeScale));
            boolean lensFlares = ZoltraakCinematicClientConfig.isLensFlaresEnabled();

            if (black) {
                double rOuter = (3.4 + dt * 0.14) * sizeScale;
                double rCore = (1.4 + dt * 0.05) * sizeScale;
                ZoltraakPhotonBeamRenderer.submitGeometry(
                        ZoltraakRenderPipelines.CINEMATIC_FLARE_TRANSLUCENT,
                        viewRot,
                        colorMod,
                        ZoltraakRenderTypes.TEX_GLOW,
                        null,
                        512,
                        darkVc -> quad(darkVc, mat, flashCenter, camRight.scale(rCore * 0.95), camUp.scale(rCore * 0.95), 0.020F, 0.012F, 0.039F, burst * 0.88F)
                );
                ZoltraakPhotonBeamRenderer.submitGeometry(
                        ZoltraakRenderPipelines.CINEMATIC_FLARE_ADDITIVE,
                        viewRot,
                        colorMod,
                        ZoltraakRenderTypes.TEX_GLOW,
                        null,
                        1024,
                        addVc -> {
                            quad(addVc, mat, flashCenter, camRight.scale(rOuter), camUp.scale(rOuter), 0.153F, 0.310F, 0.522F, burst * 0.56F);
                            quad(addVc, mat, flashCenter, camRight.scale(rCore * 1.32), camUp.scale(rCore * 1.32), 0.502F, 0.447F, 0.820F, burst * 0.84F);
                            if (lensFlares) {
                                quad(addVc, mat, flashCenter, camRight.scale((5.6 + dt * 0.20) * sizeScale), camUp.scale(0.15 * sizeScale), 0.718F, 0.922F, 0.976F, burst * 0.92F);
                                quad(addVc, mat, flashCenter, camRight.scale(0.09 * sizeScale), camUp.scale(3.1 * sizeScale), 0.502F, 0.447F, 0.820F, burst * 0.76F);
                            }
                        }
                );
            } else {
                double rOuter = (3.6 + dt * 0.16) * sizeScale;
                double rCore = (1.5 + dt * 0.06) * sizeScale;
                ZoltraakPhotonBeamRenderer.submitGeometry(
                        ZoltraakRenderPipelines.CINEMATIC_FLARE_ADDITIVE,
                        viewRot,
                        colorMod,
                        ZoltraakRenderTypes.TEX_GLOW,
                        null,
                        1024,
                        glowVc -> {
                            quad(glowVc, mat, flashCenter, camRight.scale(rOuter), camUp.scale(rOuter), 0.149F, 0.212F, 0.545F, burst * 0.64F);
                            quad(glowVc, mat, flashCenter, camRight.scale(rOuter * 0.62), camUp.scale(rOuter * 0.62), 0.278F, 0.384F, 0.788F, burst * 0.82F);
                            quad(glowVc, mat, flashCenter, camRight.scale(rCore), camUp.scale(rCore), 1.000F, 1.000F, 1.000F, burst);
                            if (lensFlares) {
                                quad(glowVc, mat, flashCenter, camRight.scale((6.0 + dt * 0.22) * sizeScale), camUp.scale(0.15 * sizeScale), 0.718F, 0.922F, 0.976F, burst);
                                quad(glowVc, mat, flashCenter, camRight.scale(0.09 * sizeScale), camUp.scale(3.3 * sizeScale), 1.000F, 1.000F, 1.000F, burst);
                            }
                        }
                );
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
        final double timeScale = largeMode ? 0.36 : 1.0;
        final double effDt = dt * timeScale;
        final double drag = 0.13;
        final double grav = 0.015;
        final double dragFactor = (1.0 - Math.exp(-drag * effDt)) / drag;
        final double dtPrev = Math.max(0.0, effDt - 1.15);
        final double dragFactorPrev = (1.0 - Math.exp(-drag * dtPrev)) / drag;
        final double gravTipY = -grav * effDt * effDt * sizeScale;
        final double gravTailY = -grav * dtPrev * dtPrev * sizeScale;
        final double minLen = (0.34 + 0.52 * (1.0 - progress)) * sizeScale;
        final double minLenSq = minLen * minLen;
        final float shardAlpha = fade * (0.65F + 0.35F * (1.0F - progress));

        final double cx = center.x, cy = center.y, cz = center.z;
        final double xx = axX.x, xy = axX.y, xz = axX.z;
        final double yx = axY.x, yy = axY.y, yz = axY.z;
        final double nx = normal.x, ny = normal.y, nz = normal.z;
        final double crx = camRight.x, cry = camRight.y, crz = camRight.z;

        int shardCount = largeMode ? 56 : 40;
        for (int k = 0; k < shardCount; k++) {
            double lx = SHARD_DIR_X[k], ly = SHARD_DIR_Y[k], lz = SHARD_DIR_Z[k];
            double dx = xx * lx + yx * ly + nx * lz;
            double dy = xy * lx + yy * ly + ny * lz;
            double dz = xz * lx + yz * ly + nz * lz;

            double speed = SHARD_SPEED[k] * sizeScale;
            double tipDist = speed * dragFactor;
            double tailDist = speed * dragFactorPrev;

            double tipX = cx + dx * tipDist;
            double tipY = cy + dy * tipDist + gravTipY;
            double tipZ = cz + dz * tipDist;

            double tailX = cx + dx * tailDist;
            double tailY = cy + dy * tailDist + gravTailY;
            double tailZ = cz + dz * tailDist;

            double segX = tipX - tailX;
            double segY = tipY - tailY;
            double segZ = tipZ - tailZ;
            double segLenSq = segX * segX + segY * segY + segZ * segZ;
            if (segLenSq < minLenSq && segLenSq > 1.0E-8) {
                double invScale = minLen / Math.sqrt(segLenSq);
                tailX = tipX - segX * invScale;
                tailY = tipY - segY * invScale;
                tailZ = tipZ - segZ * invScale;
            }

            float shardW = (0.017F + (k % 3) * 0.007F) * (float) sizeScale;
            boolean altTint = (k % 3 == 0);
            double midTailX = tailX + (tipX - tailX) * 0.42;
            double midTailY = tailY + (tipY - tailY) * 0.42;
            double midTailZ = tailZ + (tipZ - tailZ) * 0.42;
            if (black) {
                taperedNeedleRaw(lines, mat, tailX, tailY, tailZ, tipX, tipY, tipZ, crx, cry, crz, shardW, shardAlpha * 0.86F,
                        altTint ? 0.502F : 0.412F, altTint ? 0.447F : 0.482F, altTint ? 0.820F : 0.757F);
                taperedNeedleRaw(lines, mat, midTailX, midTailY, midTailZ, tipX, tipY, tipZ, crx, cry, crz, shardW * 0.46F, shardAlpha,
                        0.718F, 0.922F, 0.976F);
            } else {
                taperedNeedleRaw(lines, mat, tailX, tailY, tailZ, tipX, tipY, tipZ, crx, cry, crz, shardW, shardAlpha * 0.86F,
                        altTint ? 0.149F : 0.278F, altTint ? 0.212F : 0.384F, altTint ? 0.545F : 0.788F);
                taperedNeedleRaw(lines, mat, midTailX, midTailY, midTailZ, tipX, tipY, tipZ, crx, cry, crz, shardW * 0.46F, shardAlpha,
                        0.831F, 0.969F, 1.000F);
            }
        }

        float streamerLife = 1.0F - smoothstep(Math.clamp(progress / 0.44F, 0.0F, 1.0F));
        if (streamerLife > 0.01F) {
            double startX = cx + nx * (0.12 * sizeScale);
            double startY = cy + ny * (0.12 * sizeScale);
            double startZ = cz + nz * (0.12 * sizeScale);
            for (int k = 0; k < 8; k++) {
                double baseAngle = STREAMER_BASE_ANGLE[k];
                double reach = (1.6 + effDt * 0.54 + (k % 3) * 0.45) * sizeScale;
                double liftCoef = reach * (0.42 + (k % 4) * 0.12);
                double prevX = startX, prevY = startY, prevZ = startZ;

                for (int s = 1; s <= 5; s++) {
                    double frac = s * 0.2;
                    double swirl = baseAngle + Math.sin(frac * 4.2 - time * 0.22 + k) * 0.22;
                    double radDist = reach * frac;
                    double cSw = Math.cos(swirl) * radDist;
                    double sSw = Math.sin(swirl) * radDist;
                    double coneLift = STREAMER_FRAC_POW[s] * liftCoef;

                    double nextX = cx + xx * cSw + yx * sSw + nx * coneLift;
                    double nextY = cy + xy * cSw + yy * sSw + ny * coneLift;
                    double nextZ = cz + xz * cSw + yz * sSw + nz * coneLift;

                    float segAlpha = streamerLife * STREAMER_SIN_PI[s] * 0.82F;
                    float segW = (float) ((0.056 - 0.038 * frac) * sizeScale);
                    if (black) {
                        ribbonRaw(lines, mat, prevX, prevY, prevZ, nextX, nextY, nextZ, crx, cry, crz, segW, segAlpha * 0.74F, 0.502F, 0.447F, 0.820F);
                        ribbonRaw(lines, mat, prevX, prevY, prevZ, nextX, nextY, nextZ, crx, cry, crz, segW * 0.40F, segAlpha, 0.718F, 0.922F, 0.976F);
                    } else {
                        ribbonRaw(lines, mat, prevX, prevY, prevZ, nextX, nextY, nextZ, crx, cry, crz, segW, segAlpha * 0.74F, 0.149F, 0.212F, 0.545F);
                        ribbonRaw(lines, mat, prevX, prevY, prevZ, nextX, nextY, nextZ, crx, cry, crz, segW * 0.40F, segAlpha, 0.718F, 0.922F, 0.976F);
                    }
                    prevX = nextX;
                    prevY = nextY;
                    prevZ = nextZ;
                }
            }
        }
    }

    private static void taperedNeedleRaw(
            VertexConsumer b, Matrix4f m,
            double tailX, double tailY, double tailZ,
            double tipX, double tipY, double tipZ,
            double sideX, double sideY, double sideZ,
            float halfW, float alpha, float r, float g, float blue
    ) {
        double shX = tailX + (tipX - tailX) * 0.76;
        double shY = tailY + (tipY - tailY) * 0.76;
        double shZ = tailZ + (tipZ - tailZ) * 0.76;
        double wx = sideX * halfW;
        double wy = sideY * halfW;
        double wz = sideZ * halfW;
        double sLx = shX - wx, sLy = shY - wy, sLz = shZ - wz;
        double sRx = shX + wx, sRy = shY + wy, sRz = shZ + wz;
        float rc = Math.clamp(r, 0.0F, 1.0F);
        float gc = Math.clamp(g, 0.0F, 1.0F);
        float bc = Math.clamp(blue, 0.0F, 1.0F);
        float ac = Math.clamp(alpha, 0.0F, 1.0F);
        float tailA = Math.clamp(alpha * 0.55F, 0.0F, 1.0F);
        b.addVertex(m, (float) tailX, (float) tailY, (float) tailZ).setColor(rc, gc, bc, tailA);
        b.addVertex(m, (float) sLx, (float) sLy, (float) sLz).setColor(rc, gc, bc, ac);
        b.addVertex(m, (float) sRx, (float) sRy, (float) sRz).setColor(rc, gc, bc, ac);
        b.addVertex(m, (float) sLx, (float) sLy, (float) sLz).setColor(rc, gc, bc, ac);
        b.addVertex(m, (float) tipX, (float) tipY, (float) tipZ).setColor(rc, gc, bc, ac);
        b.addVertex(m, (float) sRx, (float) sRy, (float) sRz).setColor(rc, gc, bc, ac);
    }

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
        ensureSectorTable(sectors);
        final float rc = Math.clamp(r, 0.0F, 1.0F);
        final float gc = Math.clamp(g, 0.0F, 1.0F);
        final float bc = Math.clamp(b, 0.0F, 1.0F);
        final float ac = Math.clamp(a, 0.0F, 1.0F);
        final double cx = center.x, cy = center.y, cz = center.z;
        final double xx = axX.x, xy = axX.y, xz = axX.z;
        final double yx = axY.x, yy = axY.y, yz = axY.z;
        final double zx = axZ.x, zy = axZ.y, zz = axZ.z;
        final float invRings = 1.0F / rings;
        final float invSectors = 1.0F / sectors;

        for (int ri = 0; ri < rings; ri++) {
            float tf1 = ri * invRings;
            float tf2 = (ri + 1) * invRings;
            double r1 = radius * (1.0 - 0.16 * tf1 * tf1);
            double r2 = radius * (1.0 - 0.16 * tf2 * tf2);
            double h1 = height * tf1;
            double h2 = height * tf2;
            double tilt1 = 0.28 + 0.55 * tf1;
            double tilt2 = 0.28 + 0.55 * tf2;
            double ctilt1 = Math.cos(tilt1), stilt1 = Math.sin(tilt1);
            double ctilt2 = Math.cos(tilt2), stilt2 = Math.sin(tilt2);
            double hz1x = zx * h1, hz1y = zy * h1, hz1z = zz * h1;
            double hz2x = zx * h2, hz2y = zy * h2, hz2z = zz * h2;
            double nz1x = zx * stilt1, nz1y = zy * stilt1, nz1z = zz * stilt1;
            double nz2x = zx * stilt2, nz2y = zy * stilt2, nz2z = zz * stilt2;

            for (int si = 0; si < sectors; si++) {
                float sf1 = si * invSectors;
                float sf2 = (si + 1) * invSectors;
                double ct1 = SCRATCH_RING_COS[si], st1 = SCRATCH_RING_SIN[si];
                double ct2 = SCRATCH_RING_COS[si + 1], st2 = SCRATCH_RING_SIN[si + 1];

                double rad1x = xx * ct1 + yx * st1;
                double rad1y = xy * ct1 + yy * st1;
                double rad1z = xz * ct1 + yz * st1;
                double rad2x = xx * ct2 + yx * st2;
                double rad2y = xy * ct2 + yy * st2;
                double rad2z = xz * ct2 + yz * st2;

                float p00x = (float) (cx + rad1x * r1 + hz1x), p00y = (float) (cy + rad1y * r1 + hz1y), p00z = (float) (cz + rad1z * r1 + hz1z);
                float p10x = (float) (cx + rad2x * r1 + hz1x), p10y = (float) (cy + rad2y * r1 + hz1y), p10z = (float) (cz + rad2z * r1 + hz1z);
                float p11x = (float) (cx + rad2x * r2 + hz2x), p11y = (float) (cy + rad2y * r2 + hz2y), p11z = (float) (cz + rad2z * r2 + hz2z);
                float p01x = (float) (cx + rad1x * r2 + hz2x), p01y = (float) (cy + rad1y * r2 + hz2y), p01z = (float) (cz + rad1z * r2 + hz2z);

                float n00x = (float) (rad1x * ctilt1 + nz1x), n00y = (float) (rad1y * ctilt1 + nz1y), n00z = (float) (rad1z * ctilt1 + nz1z);
                float n10x = (float) (rad2x * ctilt1 + nz1x), n10y = (float) (rad2y * ctilt1 + nz1y), n10z = (float) (rad2z * ctilt1 + nz1z);
                float n11x = (float) (rad2x * ctilt2 + nz2x), n11y = (float) (rad2y * ctilt2 + nz2y), n11z = (float) (rad2z * ctilt2 + nz2z);
                float n01x = (float) (rad1x * ctilt2 + nz2x), n01y = (float) (rad1y * ctilt2 + nz2y), n01z = (float) (rad1z * ctilt2 + nz2z);

                vc.addVertex(mat, p00x, p00y, p00z).setUv(sf1, tf1).setColor(rc, gc, bc, ac).setNormal(n00x, n00y, n00z);
                vc.addVertex(mat, p10x, p10y, p10z).setUv(sf2, tf1).setColor(rc, gc, bc, ac).setNormal(n10x, n10y, n10z);
                vc.addVertex(mat, p11x, p11y, p11z).setUv(sf2, tf2).setColor(rc, gc, bc, ac).setNormal(n11x, n11y, n11z);

                vc.addVertex(mat, p00x, p00y, p00z).setUv(sf1, tf1).setColor(rc, gc, bc, ac).setNormal(n00x, n00y, n00z);
                vc.addVertex(mat, p11x, p11y, p11z).setUv(sf2, tf2).setColor(rc, gc, bc, ac).setNormal(n11x, n11y, n11z);
                vc.addVertex(mat, p01x, p01y, p01z).setUv(sf1, tf2).setColor(rc, gc, bc, ac).setNormal(n01x, n01y, n01z);
            }
        }
    }

    private static void emitWorldSphere(
            VertexConsumer vc,
            Matrix4f mat,
            double cx,
            double cy,
            double cz,
            double radius,
            boolean largeMode,
            boolean camInside,
            float uCoord,
            float vCoord,
            float r,
            float g,
            float b,
            float a
    ) {
        final int rings = largeMode ? SPHERE_LRG_RINGS : SPHERE_STD_RINGS;
        final int sectors = largeMode ? SPHERE_LRG_SECTORS : SPHERE_STD_SECTORS;
        final float[] cosP = largeMode ? SPHERE_LRG_COS_P : SPHERE_STD_COS_P;
        final float[] sinP = largeMode ? SPHERE_LRG_SIN_P : SPHERE_STD_SIN_P;
        final float[] cosT = largeMode ? SPHERE_LRG_COS_T : SPHERE_STD_COS_T;
        final float[] sinT = largeMode ? SPHERE_LRG_SIN_T : SPHERE_STD_SIN_T;
        final float rc = Math.clamp(r, 0.0F, 1.0F);
        final float gc = Math.clamp(g, 0.0F, 1.0F);
        final float bc = Math.clamp(b, 0.0F, 1.0F);
        final float ac = Math.clamp(a, 0.0F, 1.0F);

        for (int ri = 0; ri < rings; ri++) {
            float cp1 = cosP[ri], sp1 = sinP[ri];
            float cp2 = cosP[ri + 1], sp2 = sinP[ri + 1];

            for (int si = 0; si < sectors; si++) {
                float ct1 = cosT[si], st1 = sinT[si];
                float ct2 = cosT[si + 1], st2 = sinT[si + 1];

                float nx00 = cp1 * ct1, ny00 = sp1, nz00 = -cp1 * st1;
                float nx10 = cp1 * ct2, ny10 = sp1, nz10 = -cp1 * st2;
                float nx11 = cp2 * ct2, ny11 = sp2, nz11 = -cp2 * st2;
                float nx01 = cp2 * ct1, ny01 = sp2, nz01 = -cp2 * st1;

                float p00x = (float) (cx + nx00 * radius), p00y = (float) (cy + ny00 * radius), p00z = (float) (cz + nz00 * radius);
                float p10x = (float) (cx + nx10 * radius), p10y = (float) (cy + ny10 * radius), p10z = (float) (cz + nz10 * radius);
                float p11x = (float) (cx + nx11 * radius), p11y = (float) (cy + ny11 * radius), p11z = (float) (cz + nz11 * radius);
                float p01x = (float) (cx + nx01 * radius), p01y = (float) (cy + ny01 * radius), p01z = (float) (cz + nz01 * radius);

                if (camInside) {
                    if (ri > 0) {
                        vc.addVertex(mat, p00x, p00y, p00z).setUv(uCoord, vCoord).setColor(rc, gc, bc, ac).setNormal(nx00, ny00, nz00);
                        vc.addVertex(mat, p11x, p11y, p11z).setUv(uCoord, vCoord).setColor(rc, gc, bc, ac).setNormal(nx11, ny11, nz11);
                        vc.addVertex(mat, p10x, p10y, p10z).setUv(uCoord, vCoord).setColor(rc, gc, bc, ac).setNormal(nx10, ny10, nz10);
                    }
                    if (ri < rings - 1) {
                        vc.addVertex(mat, p00x, p00y, p00z).setUv(uCoord, vCoord).setColor(rc, gc, bc, ac).setNormal(nx00, ny00, nz00);
                        vc.addVertex(mat, p01x, p01y, p01z).setUv(uCoord, vCoord).setColor(rc, gc, bc, ac).setNormal(nx01, ny01, nz01);
                        vc.addVertex(mat, p11x, p11y, p11z).setUv(uCoord, vCoord).setColor(rc, gc, bc, ac).setNormal(nx11, ny11, nz11);
                    }
                } else {
                    if (ri > 0) {
                        vc.addVertex(mat, p00x, p00y, p00z).setUv(uCoord, vCoord).setColor(rc, gc, bc, ac).setNormal(nx00, ny00, nz00);
                        vc.addVertex(mat, p10x, p10y, p10z).setUv(uCoord, vCoord).setColor(rc, gc, bc, ac).setNormal(nx10, ny10, nz10);
                        vc.addVertex(mat, p11x, p11y, p11z).setUv(uCoord, vCoord).setColor(rc, gc, bc, ac).setNormal(nx11, ny11, nz11);
                    }
                    if (ri < rings - 1) {
                        vc.addVertex(mat, p00x, p00y, p00z).setUv(uCoord, vCoord).setColor(rc, gc, bc, ac).setNormal(nx00, ny00, nz00);
                        vc.addVertex(mat, p11x, p11y, p11z).setUv(uCoord, vCoord).setColor(rc, gc, bc, ac).setNormal(nx11, ny11, nz11);
                        vc.addVertex(mat, p01x, p01y, p01z).setUv(uCoord, vCoord).setColor(rc, gc, bc, ac).setNormal(nx01, ny01, nz01);
                    }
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
        ensureSectorTable(sectors);
        final float rc = Math.clamp(r, 0.0F, 1.0F);
        final float gc = Math.clamp(g, 0.0F, 1.0F);
        final float bc = Math.clamp(b, 0.0F, 1.0F);
        final float ac = Math.clamp(a, 0.0F, 1.0F);
        final double cx = center.x, cy = center.y, cz = center.z;
        final double xx = axX.x, xy = axX.y, xz = axX.z;
        final double yx = axY.x, yy = axY.y, yz = axY.z;
        final double zx = axZ.x, zy = axZ.y, zz = axZ.z;
        final float invRings = 1.0F / rings;
        final float invSectors = 1.0F / sectors;

        for (int ri = 0; ri < rings; ri++) {
            float tf1 = ri * invRings;
            float tf2 = (ri + 1) * invRings;
            double phi1 = tf1 * (Math.PI * 0.5);
            double phi2 = tf2 * (Math.PI * 0.5);
            double cp1 = Math.cos(phi1), sp1 = Math.sin(phi1);
            double cp2 = Math.cos(phi2), sp2 = Math.sin(phi2);
            double sz1x = zx * sp1, sz1y = zy * sp1, sz1z = zz * sp1;
            double sz2x = zx * sp2, sz2y = zy * sp2, sz2z = zz * sp2;

            for (int si = 0; si < sectors; si++) {
                float sf1 = si * invSectors;
                float sf2 = (si + 1) * invSectors;
                double ct1 = SCRATCH_RING_COS[si], st1 = SCRATCH_RING_SIN[si];
                double ct2 = SCRATCH_RING_COS[si + 1], st2 = SCRATCH_RING_SIN[si + 1];

                double rad1x = xx * ct1 + yx * st1;
                double rad1y = xy * ct1 + yy * st1;
                double rad1z = xz * ct1 + yz * st1;
                double rad2x = xx * ct2 + yx * st2;
                double rad2y = xy * ct2 + yy * st2;
                double rad2z = xz * ct2 + yz * st2;

                float n00x = (float) (rad1x * cp1 + sz1x), n00y = (float) (rad1y * cp1 + sz1y), n00z = (float) (rad1z * cp1 + sz1z);
                float n10x = (float) (rad2x * cp1 + sz1x), n10y = (float) (rad2y * cp1 + sz1y), n10z = (float) (rad2z * cp1 + sz1z);
                float n11x = (float) (rad2x * cp2 + sz2x), n11y = (float) (rad2y * cp2 + sz2y), n11z = (float) (rad2z * cp2 + sz2z);
                float n01x = (float) (rad1x * cp2 + sz2x), n01y = (float) (rad1y * cp2 + sz2y), n01z = (float) (rad1z * cp2 + sz2z);

                float p00x = (float) (cx + n00x * radius), p00y = (float) (cy + n00y * radius), p00z = (float) (cz + n00z * radius);
                float p10x = (float) (cx + n10x * radius), p10y = (float) (cy + n10y * radius), p10z = (float) (cz + n10z * radius);
                float p11x = (float) (cx + n11x * radius), p11y = (float) (cy + n11y * radius), p11z = (float) (cz + n11z * radius);
                float p01x = (float) (cx + n01x * radius), p01y = (float) (cy + n01y * radius), p01z = (float) (cz + n01z * radius);

                vc.addVertex(mat, p00x, p00y, p00z).setUv(sf1, tf1).setColor(rc, gc, bc, ac).setNormal(n00x, n00y, n00z);
                vc.addVertex(mat, p10x, p10y, p10z).setUv(sf2, tf1).setColor(rc, gc, bc, ac).setNormal(n10x, n10y, n10z);
                vc.addVertex(mat, p11x, p11y, p11z).setUv(sf2, tf2).setColor(rc, gc, bc, ac).setNormal(n11x, n11y, n11z);
                if (ri < rings - 1) {
                    vc.addVertex(mat, p00x, p00y, p00z).setUv(sf1, tf1).setColor(rc, gc, bc, ac).setNormal(n00x, n00y, n00z);
                    vc.addVertex(mat, p11x, p11y, p11z).setUv(sf2, tf2).setColor(rc, gc, bc, ac).setNormal(n11x, n11y, n11z);
                    vc.addVertex(mat, p01x, p01y, p01z).setUv(sf1, tf2).setColor(rc, gc, bc, ac).setNormal(n01x, n01y, n01z);
                }
            }
        }
    }

    private static void ribbonRaw(
            VertexConsumer b, Matrix4f m,
            double ax, double ay, double az,
            double cx, double cy, double cz,
            double sideX, double sideY, double sideZ,
            float width, float alpha, float r, float g, float blue
    ) {
        double wx = sideX * width, wy = sideY * width, wz = sideZ * width;
        float rc = Math.clamp(r, 0.0F, 1.0F);
        float gc = Math.clamp(g, 0.0F, 1.0F);
        float bc = Math.clamp(blue, 0.0F, 1.0F);
        float ac = Math.clamp(alpha, 0.0F, 1.0F);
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

    private static float smoothstep(float x) {
        float t = Math.clamp(x, 0.0F, 1.0F);
        return t * t * (3.0F - 2.0F * t);
    }
}
