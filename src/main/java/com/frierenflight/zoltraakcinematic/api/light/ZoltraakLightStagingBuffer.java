// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.api.light;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.FloatBuffer;
import java.util.Arrays;

/**
 * Zero-GC Structure-of-Arrays (SoA) staging buffer and ABI v2.0 GPU packer supporting
 * Point, Capsule, Spot, and planar Area (Ring/Disc) lights with global priority-ranked
 * shadow & volumetric budgets. 100% pure JDK 25 (Vulkan / Renderpearl / Iris ready).
 */
public final class ZoltraakLightStagingBuffer implements ZoltraakLightEmitter {

    public static final float ABI_V20_MAGIC_VERSION = 2001.0f;
    public static final int MAX_STAGED_POINTS = 128;
    public static final int MAX_STAGED_CAPSULES = 64;
    public static final int MAX_STAGED_SPOTS = 32;
    public static final int MAX_STAGED_AREAS = 32;

    public static final int HEADER_OFFSET = 0;
    public static final int POINT_OFFSET = 2;     // max 48 * 2 = 96 vec4 -> [2..97]
    public static final int CAPSULE_OFFSET = 98;  // max 32 * 3 = 96 vec4 -> [98..193]
    public static final int SPOT_OFFSET = 194;    // max 16 * 3 = 48 vec4 -> [194..241]
    public static final int AREA_OFFSET = 242;    // max 16 * 3 = 48 vec4 -> [242..289]
    public static final int TOTAL_V20_VEC4_COUNT = 290;
    public static final int TOTAL_V20_FLOAT_COUNT = TOTAL_V20_VEC4_COUNT * 4;
    public static final int TOTAL_V20_BYTE_SIZE = TOTAL_V20_FLOAT_COUNT * 4;

    public static final int MAX_POINTS_ABI = 48;
    public static final int MAX_CAPSULES_ABI = 32;
    public static final int MAX_SPOTS_ABI = 16;
    public static final int MAX_AREAS_ABI = 16;

    public record PackConfigV20(
            int maxActivePoints,
            int maxActiveCapsules,
            int maxShadowLights,
            int maxVolumetricLights,
            int shadowSteps,
            float volumetricScale,
            float specularScale,
            float globalStrength,
            int maxActiveSpots,
            int maxActiveAreas
    ) {
        public static final PackConfigV20 DEFAULT = new PackConfigV20(
                16, 8, 3, 4, 8, 1.0f, 1.0f, 1.0f, 8, 8
        );

        public PackConfigV20 {
            maxActivePoints = clampInt(maxActivePoints, 0, MAX_POINTS_ABI);
            maxActiveCapsules = clampInt(maxActiveCapsules, 0, MAX_CAPSULES_ABI);
            maxShadowLights = clampInt(maxShadowLights, 0, 8);
            maxVolumetricLights = clampInt(maxVolumetricLights, 0, 16);
            shadowSteps = clampInt(shadowSteps, 0, 16);
            volumetricScale = clampFloat(sanitizeFinite(volumetricScale, 1.0f), 0.0f, 2.0f);
            specularScale = clampFloat(sanitizeFinite(specularScale, 1.0f), 0.0f, 2.0f);
            globalStrength = clampFloat(sanitizeFinite(globalStrength, 1.0f), 0.0f, 2.0f);
            maxActiveSpots = clampInt(maxActiveSpots, 0, MAX_SPOTS_ABI);
            maxActiveAreas = clampInt(maxActiveAreas, 0, MAX_AREAS_ABI);
        }
    }

    public record PackResultV20(
            int packedPointCount,
            int packedCapsuleCount,
            int packedSpotCount,
            int packedAreaCount,
            int shadowCasterCount,
            int volumetricLightCount
    ) {
        public static final PackResultV20 EMPTY = new PackResultV20(0, 0, 0, 0, 0, 0);
    }

    // Points SoA
    private int pointCount;
    private final double[] pX = new double[MAX_STAGED_POINTS];
    private final double[] pY = new double[MAX_STAGED_POINTS];
    private final double[] pZ = new double[MAX_STAGED_POINTS];
    private final float[] pRadius = new float[MAX_STAGED_POINTS];
    private final float[] pR = new float[MAX_STAGED_POINTS];
    private final float[] pG = new float[MAX_STAGED_POINTS];
    private final float[] pB = new float[MAX_STAGED_POINTS];
    private final float[] pIntensity = new float[MAX_STAGED_POINTS];
    private final float[] pSoftR = new float[MAX_STAGED_POINTS];
    private final boolean[] pShadow = new boolean[MAX_STAGED_POINTS];
    private final float[] pVol = new float[MAX_STAGED_POINTS];
    private final double[] pPrio = new double[MAX_STAGED_POINTS];

    // Capsules SoA
    private int capsuleCount;
    private final double[] cSX = new double[MAX_STAGED_CAPSULES];
    private final double[] cSY = new double[MAX_STAGED_CAPSULES];
    private final double[] cSZ = new double[MAX_STAGED_CAPSULES];
    private final double[] cEX = new double[MAX_STAGED_CAPSULES];
    private final double[] cEY = new double[MAX_STAGED_CAPSULES];
    private final double[] cEZ = new double[MAX_STAGED_CAPSULES];
    private final float[] cRadius = new float[MAX_STAGED_CAPSULES];
    private final float[] cCoreR = new float[MAX_STAGED_CAPSULES];
    private final float[] cR = new float[MAX_STAGED_CAPSULES];
    private final float[] cG = new float[MAX_STAGED_CAPSULES];
    private final float[] cB = new float[MAX_STAGED_CAPSULES];
    private final float[] cIntensity = new float[MAX_STAGED_CAPSULES];
    private final boolean[] cVoid = new boolean[MAX_STAGED_CAPSULES];
    private final boolean[] cShadow = new boolean[MAX_STAGED_CAPSULES];
    private final float[] cVol = new float[MAX_STAGED_CAPSULES];
    private final double[] cPrio = new double[MAX_STAGED_CAPSULES];

    // Spots SoA
    private int spotCount;
    private final double[] sX = new double[MAX_STAGED_SPOTS];
    private final double[] sY = new double[MAX_STAGED_SPOTS];
    private final double[] sZ = new double[MAX_STAGED_SPOTS];
    private final float[] sDX = new float[MAX_STAGED_SPOTS];
    private final float[] sDY = new float[MAX_STAGED_SPOTS];
    private final float[] sDZ = new float[MAX_STAGED_SPOTS];
    private final float[] sRadius = new float[MAX_STAGED_SPOTS];
    private final float[] sInnerDeg = new float[MAX_STAGED_SPOTS];
    private final float[] sOuterDeg = new float[MAX_STAGED_SPOTS];
    private final float[] sR = new float[MAX_STAGED_SPOTS];
    private final float[] sG = new float[MAX_STAGED_SPOTS];
    private final float[] sB = new float[MAX_STAGED_SPOTS];
    private final float[] sIntensity = new float[MAX_STAGED_SPOTS];
    private final float[] sSoftR = new float[MAX_STAGED_SPOTS];
    private final float[] sPenumbra = new float[MAX_STAGED_SPOTS];
    private final boolean[] sShadow = new boolean[MAX_STAGED_SPOTS];
    private final float[] sVol = new float[MAX_STAGED_SPOTS];
    private final double[] sPrio = new double[MAX_STAGED_SPOTS];

    // Areas (Ring / Disc) SoA
    private int areaCount;
    private final double[] aX = new double[MAX_STAGED_AREAS];
    private final double[] aY = new double[MAX_STAGED_AREAS];
    private final double[] aZ = new double[MAX_STAGED_AREAS];
    private final float[] aNX = new float[MAX_STAGED_AREAS];
    private final float[] aNY = new float[MAX_STAGED_AREAS];
    private final float[] aNZ = new float[MAX_STAGED_AREAS];
    private final float[] aOuterR = new float[MAX_STAGED_AREAS];
    private final float[] aInnerR = new float[MAX_STAGED_AREAS];
    private final boolean[] aDoubleSided = new boolean[MAX_STAGED_AREAS];
    private final float[] aMaxR = new float[MAX_STAGED_AREAS];
    private final float[] aR = new float[MAX_STAGED_AREAS];
    private final float[] aG = new float[MAX_STAGED_AREAS];
    private final float[] aB = new float[MAX_STAGED_AREAS];
    private final float[] aIntensity = new float[MAX_STAGED_AREAS];
    private final boolean[] aShadow = new boolean[MAX_STAGED_AREAS];
    private final float[] aVol = new float[MAX_STAGED_AREAS];
    private final double[] aPrio = new double[MAX_STAGED_AREAS];

    public static ByteBuffer allocateReusableV20DirectBuffer() {
        return ByteBuffer.allocateDirect(TOTAL_V20_BYTE_SIZE).order(ByteOrder.nativeOrder());
    }

    public void reset() {
        pointCount = 0;
        capsuleCount = 0;
        spotCount = 0;
        areaCount = 0;
    }

    public int pointCount() {
        return pointCount;
    }

    public int capsuleCount() {
        return capsuleCount;
    }

    public int spotCount() {
        return spotCount;
    }

    public int areaCount() {
        return areaCount;
    }

    @Override
    public void emitPoint(
            double x, double y, double z, float radius,
            float r, float g, float b, float intensity,
            float softRadius, boolean castShadow, float volumetricWeight, double priorityScore
    ) {
        if (pointCount >= MAX_STAGED_POINTS) return;
        if (!Double.isFinite(x) || !Double.isFinite(y) || !Double.isFinite(z)
                || !Float.isFinite(radius) || radius <= 0.05f
                || !Float.isFinite(intensity) || intensity <= 1.0e-4f) {
            return;
        }
        int i = pointCount++;
        pX[i] = x; pY[i] = y; pZ[i] = z;
        pRadius[i] = radius;
        pR[i] = sanitizeNonNeg(r); pG[i] = sanitizeNonNeg(g); pB[i] = sanitizeNonNeg(b);
        pIntensity[i] = intensity;
        pSoftR[i] = softRadius;
        pShadow[i] = castShadow;
        pVol[i] = sanitizeNonNeg(volumetricWeight);
        pPrio[i] = Double.isFinite(priorityScore) ? priorityScore : 0.0d;
    }

    @Override
    public void emitCapsule(
            double sx, double sy, double sz, double ex, double ey, double ez,
            float radius, float coreRadius, float r, float g, float b, float intensity,
            boolean voidDarkCore, boolean castShadow, float volumetricWeight, double priorityScore
    ) {
        if (capsuleCount >= MAX_STAGED_CAPSULES) return;
        if (!Double.isFinite(sx) || !Double.isFinite(sy) || !Double.isFinite(sz)
                || !Double.isFinite(ex) || !Double.isFinite(ey) || !Double.isFinite(ez)
                || !Float.isFinite(radius) || radius <= 0.05f
                || !Float.isFinite(intensity) || intensity <= 1.0e-4f) {
            return;
        }
        int i = capsuleCount++;
        cSX[i] = sx; cSY[i] = sy; cSZ[i] = sz;
        cEX[i] = ex; cEY[i] = ey; cEZ[i] = ez;
        cRadius[i] = radius;
        cCoreR[i] = coreRadius;
        cR[i] = sanitizeNonNeg(r); cG[i] = sanitizeNonNeg(g); cB[i] = sanitizeNonNeg(b);
        cIntensity[i] = intensity;
        cVoid[i] = voidDarkCore;
        cShadow[i] = castShadow;
        cVol[i] = sanitizeNonNeg(volumetricWeight);
        cPrio[i] = Double.isFinite(priorityScore) ? priorityScore : 0.0d;
    }

    @Override
    public void emitSpot(
            double x, double y, double z, float dirX, float dirY, float dirZ,
            float radius, float innerConeDeg, float outerConeDeg,
            float r, float g, float b, float intensity,
            float softRadius, float penumbraExponent, boolean castShadow,
            float volumetricWeight, double priorityScore
    ) {
        if (spotCount >= MAX_STAGED_SPOTS) return;
        double dSq = (double) dirX * dirX + (double) dirY * dirY + (double) dirZ * dirZ;
        if (!Double.isFinite(x) || !Double.isFinite(y) || !Double.isFinite(z)
                || dSq <= 1.0e-8 || !Float.isFinite(radius) || radius <= 0.05f
                || !Float.isFinite(outerConeDeg) || outerConeDeg <= 0.1f
                || !Float.isFinite(intensity) || intensity <= 1.0e-4f) {
            return;
        }
        float invD = (float) (1.0d / Math.sqrt(dSq));
        int i = spotCount++;
        sX[i] = x; sY[i] = y; sZ[i] = z;
        sDX[i] = dirX * invD; sDY[i] = dirY * invD; sDZ[i] = dirZ * invD;
        sRadius[i] = radius;
        sInnerDeg[i] = innerConeDeg;
        sOuterDeg[i] = outerConeDeg;
        sR[i] = sanitizeNonNeg(r); sG[i] = sanitizeNonNeg(g); sB[i] = sanitizeNonNeg(b);
        sIntensity[i] = intensity;
        sSoftR[i] = softRadius;
        sPenumbra[i] = penumbraExponent;
        sShadow[i] = castShadow;
        sVol[i] = sanitizeNonNeg(volumetricWeight);
        sPrio[i] = Double.isFinite(priorityScore) ? priorityScore : 0.0d;
    }

    @Override
    public void emitRing(
            double x, double y, double z, float nx, float ny, float nz,
            float outerRadius, float innerRadius, boolean doubleSided, float maxRadius,
            float r, float g, float b, float intensity,
            boolean castShadow, float volumetricWeight, double priorityScore
    ) {
        emitAreaInternal(x, y, z, nx, ny, nz, outerRadius, Math.max(0.0f, innerRadius), doubleSided, maxRadius,
                r, g, b, intensity, castShadow, volumetricWeight, priorityScore);
    }

    @Override
    public void emitDisc(
            double x, double y, double z, float nx, float ny, float nz,
            float discRadius, boolean doubleSided, float maxRadius,
            float r, float g, float b, float intensity,
            boolean castShadow, float volumetricWeight, double priorityScore
    ) {
        emitAreaInternal(x, y, z, nx, ny, nz, discRadius, 0.0f, doubleSided, maxRadius,
                r, g, b, intensity, castShadow, volumetricWeight, priorityScore);
    }

    private void emitAreaInternal(
            double x, double y, double z, float nx, float ny, float nz,
            float outerRadius, float innerRadius, boolean doubleSided, float maxRadius,
            float r, float g, float b, float intensity,
            boolean castShadow, float volumetricWeight, double priorityScore
    ) {
        if (areaCount >= MAX_STAGED_AREAS) return;
        double nSq = (double) nx * nx + (double) ny * ny + (double) nz * nz;
        if (!Double.isFinite(x) || !Double.isFinite(y) || !Double.isFinite(z)
                || nSq <= 1.0e-8 || !Float.isFinite(outerRadius) || outerRadius <= 0.02f
                || !Float.isFinite(maxRadius) || maxRadius <= 0.05f
                || !Float.isFinite(intensity) || intensity <= 1.0e-4f) {
            return;
        }
        float invN = (float) (1.0d / Math.sqrt(nSq));
        int i = areaCount++;
        aX[i] = x; aY[i] = y; aZ[i] = z;
        aNX[i] = nx * invN; aNY[i] = ny * invN; aNZ[i] = nz * invN;
        aOuterR[i] = outerRadius;
        aInnerR[i] = innerRadius;
        aDoubleSided[i] = doubleSided;
        aMaxR[i] = maxRadius;
        aR[i] = sanitizeNonNeg(r); aG[i] = sanitizeNonNeg(g); aB[i] = sanitizeNonNeg(b);
        aIntensity[i] = intensity;
        aShadow[i] = castShadow;
        aVol[i] = sanitizeNonNeg(volumetricWeight);
        aPrio[i] = Double.isFinite(priorityScore) ? priorityScore : 0.0d;
    }

    /**
     * Packs all staged ABI v2.0 primitives into a reusable {@link FloatBuffer} (min 1,160 floats = 290 vec4)
     * with camera-relative double-precision subtraction, priority sorting, and global shadow/volumetric budgets.
     */
    public PackResultV20 packSoA(
            FloatBuffer out,
            double camX, double camY, double camZ,
            int frameIndex,
            PackConfigV20 config
    ) {
        if (out == null || out.capacity() < TOTAL_V20_FLOAT_COUNT) {
            throw new IllegalArgumentException("FloatBuffer must have capacity >= " + TOTAL_V20_FLOAT_COUNT);
        }
        PackConfigV20 cfg = config != null ? config : PackConfigV20.DEFAULT;
        for (int i = 0; i < TOTAL_V20_FLOAT_COUNT; i++) {
            out.put(i, 0.0f);
        }

        int[] pOrd = sortDescending(pPrio, pointCount);
        int[] cOrd = sortDescending(cPrio, capsuleCount);
        int[] sOrd = sortDescending(sPrio, spotCount);
        int[] aOrd = sortDescending(aPrio, areaCount);

        int nP = Math.min(pointCount, cfg.maxActivePoints());
        int nC = Math.min(capsuleCount, cfg.maxActiveCapsules());
        int nS = Math.min(spotCount, cfg.maxActiveSpots());
        int nA = Math.min(areaCount, cfg.maxActiveAreas());

        int totalSlots = nP + nC + nS + nA;
        if (totalSlots == 0 || cfg.globalStrength() <= 1.0e-4f) {
            writeVec4(out, 0, ABI_V20_MAGIC_VERSION, 0.0f, 0.0f, 0.0f);
            writeVec4(out, 1, (float) cfg.shadowSteps(), cfg.volumetricScale(), cfg.specularScale(), (float) (frameIndex & 63));
            return PackResultV20.EMPTY;
        }

        // Global priority allocation for shadows and volumetrics across all 4 primitive kinds
        boolean[] pSh = new boolean[nP];
        boolean[] cSh = new boolean[nC];
        boolean[] cVolGrant = new boolean[nC];
        boolean[] sSh = new boolean[nS];
        boolean[] aSh = new boolean[nA];

        int[] slotKind = new int[totalSlots]; // 0=P, 1=C, 2=S, 3=A
        int[] slotPos = new int[totalSlots];
        double[] slotPrio = new double[totalSlots];
        boolean[] slotWantSh = new boolean[totalSlots];
        boolean[] slotWantVol = new boolean[totalSlots];
        int k = 0;
        for (int i = 0; i < nP; i++) {
            int src = pOrd[i];
            slotKind[k] = 0; slotPos[k] = i; slotPrio[k] = pPrio[src];
            slotWantSh[k] = pShadow[src]; slotWantVol[k] = pVol[src] > 1.0e-4f; k++;
        }
        for (int i = 0; i < nC; i++) {
            int src = cOrd[i];
            slotKind[k] = 1; slotPos[k] = i; slotPrio[k] = cPrio[src];
            slotWantSh[k] = cShadow[src]; slotWantVol[k] = cVol[src] > 1.0e-4f; k++;
        }
        for (int i = 0; i < nS; i++) {
            int src = sOrd[i];
            slotKind[k] = 2; slotPos[k] = i; slotPrio[k] = sPrio[src];
            slotWantSh[k] = sShadow[src]; slotWantVol[k] = sVol[src] > 1.0e-4f; k++;
        }
        for (int i = 0; i < nA; i++) {
            int src = aOrd[i];
            slotKind[k] = 3; slotPos[k] = i; slotPrio[k] = aPrio[src];
            slotWantSh[k] = aShadow[src]; slotWantVol[k] = aVol[src] > 1.0e-4f; k++;
        }

        int[] globalOrd = sortDescending(slotPrio, totalSlots);
        int shUsed = 0;
        int volUsed = 0;
        for (int i = 0; i < totalSlots; i++) {
            int idx = globalOrd[i];
            int kind = slotKind[idx];
            int pos = slotPos[idx];
            if (slotWantSh[idx] && shUsed < cfg.maxShadowLights() && cfg.shadowSteps() > 0) {
                if (kind == 0) pSh[pos] = true;
                else if (kind == 1) cSh[pos] = true;
                else if (kind == 2) sSh[pos] = true;
                else aSh[pos] = true;
                shUsed++;
            }
            if (slotWantVol[idx] && volUsed < cfg.maxVolumetricLights() && cfg.volumetricScale() > 1.0e-4f) {
                if (kind == 1) cVolGrant[pos] = true;
                volUsed++;
            }
        }

        writeVec4(out, 0, ABI_V20_MAGIC_VERSION, (float) nP, (float) nC, cfg.globalStrength());
        writeVec4(out, 1, (float) nS, (float) nA, (float) cfg.shadowSteps(), (float) (frameIndex & 63));

        for (int i = 0; i < nP; i++) {
            int src = pOrd[i];
            int base = POINT_OFFSET + i * 2;
            float inten = clampFloat(pIntensity[src], 0.0f, 32.0f);
            float soft = clampFloat(sanitizeNonNeg(pSoftR[src]), ZoltraakLightBufferPacker.MIN_SOFT_RADIUS, 32.0f);
            writeVec4(out, base, (float) (pX[src] - camX), (float) (pY[src] - camY), (float) (pZ[src] - camZ),
                    clampFloat(pRadius[src], 0.1f, 512.0f));
            writeVec4(out, base + 1,
                    clampFloat(pR[src] * inten, 0.0f, 32.0f),
                    clampFloat(pG[src] * inten, 0.0f, 32.0f),
                    clampFloat(pB[src] * inten, 0.0f, 32.0f),
                    pSh[i] ? soft : -soft);
        }

        for (int i = 0; i < nC; i++) {
            int src = cOrd[i];
            int base = CAPSULE_OFFSET + i * 3;
            float inten = clampFloat(cIntensity[src], 0.0f, 32.0f);
            float core = clampFloat(sanitizeNonNeg(cCoreR[src]), ZoltraakLightBufferPacker.MIN_CORE_RADIUS, 32.0f);
            float volW = cVolGrant[i] ? clampFloat(cVol[src], 0.0f, 8.0f) : 0.0f;
            float encVol = volW + ZoltraakLightBufferPacker.SIGN_EPSILON;
            writeVec4(out, base, (float) (cSX[src] - camX), (float) (cSY[src] - camY), (float) (cSZ[src] - camZ),
                    clampFloat(cRadius[src], 0.1f, 512.0f));
            writeVec4(out, base + 1, (float) (cEX[src] - camX), (float) (cEY[src] - camY), (float) (cEZ[src] - camZ),
                    cVoid[src] ? -core : core);
            writeVec4(out, base + 2,
                    clampFloat(cR[src] * inten, 0.0f, 32.0f),
                    clampFloat(cG[src] * inten, 0.0f, 32.0f),
                    clampFloat(cB[src] * inten, 0.0f, 32.0f),
                    cSh[i] ? encVol : -encVol);
        }

        for (int i = 0; i < nS; i++) {
            int src = sOrd[i];
            int base = SPOT_OFFSET + i * 3;
            float inten = clampFloat(sIntensity[src], 0.0f, 32.0f);
            float soft = clampFloat(sanitizeNonNeg(sSoftR[src]), ZoltraakLightBufferPacker.MIN_SOFT_RADIUS, 32.0f);
            writeVec4(out, base, (float) (sX[src] - camX), (float) (sY[src] - camY), (float) (sZ[src] - camZ),
                    clampFloat(sRadius[src], 0.1f, 512.0f));
            writeVec4(out, base + 1, sDX[src], sDY[src], sDZ[src], (float) Math.cos(Math.toRadians(sOuterDeg[src])));
            writeVec4(out, base + 2,
                    clampFloat(sR[src] * inten, 0.0f, 32.0f),
                    clampFloat(sG[src] * inten, 0.0f, 32.0f),
                    clampFloat(sB[src] * inten, 0.0f, 32.0f),
                    sSh[i] ? soft : -soft);
        }

        for (int i = 0; i < nA; i++) {
            int src = aOrd[i];
            int base = AREA_OFFSET + i * 3;
            float inten = clampFloat(aIntensity[src], 0.0f, 32.0f);
            writeVec4(out, base, (float) (aX[src] - camX), (float) (aY[src] - camY), (float) (aZ[src] - camZ),
                    clampFloat(aMaxR[src], 0.1f, 512.0f));
            writeVec4(out, base + 1, aNX[src], aNY[src], aNZ[src], aOuterR[src]);
            writeVec4(out, base + 2,
                    clampFloat(aR[src] * inten, 0.0f, 32.0f),
                    clampFloat(aG[src] * inten, 0.0f, 32.0f),
                    clampFloat(aB[src] * inten, 0.0f, 32.0f),
                    aDoubleSided[src] ? Math.max(0.001f, aInnerR[src] + 0.001f) : -Math.max(0.001f, aInnerR[src] + 0.001f));
        }

        return new PackResultV20(nP, nC, nS, nA, shUsed, volUsed);
    }

    private static int[] sortDescending(double[] scores, int count) {
        int[] ord = new int[count];
        for (int i = 0; i < count; i++) {
            ord[i] = i;
        }
        for (int i = 1; i < count; i++) {
            int key = ord[i];
            double keyScore = scores[key];
            int j = i - 1;
            while (j >= 0 && scores[ord[j]] < keyScore) {
                ord[j + 1] = ord[j];
                j--;
            }
            ord[j + 1] = key;
        }
        return ord;
    }

    private static void writeVec4(FloatBuffer buf, int vec4Index, float x, float y, float z, float w) {
        int off = vec4Index * 4;
        buf.put(off, x);
        buf.put(off + 1, y);
        buf.put(off + 2, z);
        buf.put(off + 3, w);
    }

    private static float sanitizeFinite(float v, float fallback) {
        return Float.isFinite(v) ? v : fallback;
    }

    private static float sanitizeNonNeg(float v) {
        return (Float.isFinite(v) && v > 0.0f) ? v : 0.0f;
    }

    private static float clampFloat(float v, float lo, float hi) {
        return v < lo ? lo : (v > hi ? hi : v);
    }

    private static int clampInt(int v, int lo, int hi) {
        return v < lo ? lo : (v > hi ? hi : v);
    }
}
