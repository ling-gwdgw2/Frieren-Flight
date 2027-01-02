// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.logic;

/**
 * Pure-Java mathematical helpers matching Minecraft {@code Mth} semantics
 * with zero external dependencies.
 */
public final class MathUtil {

    private MathUtil() {}

    public static int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }

    public static float clamp(float value, float min, float max) {
        return Math.max(min, Math.min(max, value));
    }

    public static double clamp(double value, double min, double max) {
        return Math.max(min, Math.min(max, value));
    }

    public static float lerp(float delta, float start, float end) {
        return start + delta * (end - start);
    }

    public static double lerp(double delta, double start, double end) {
        return start + delta * (end - start);
    }

    public static float wrapDegrees(float value) {
        float wrapped = value % 360.0f;
        if (wrapped >= 180.0f) {
            wrapped -= 360.0f;
        }
        if (wrapped < -180.0f) {
            wrapped += 360.0f;
        }
        return wrapped;
    }

    public static float rotLerp(float delta, float startDeg, float endDeg) {
        return startDeg + delta * wrapDegrees(endDeg - startDeg);
    }

    public static int floor(double value) {
        int i = (int) value;
        return value < (double) i ? i - 1 : i;
    }

    public static float smoothstep(float x) {
        float t = clamp(x, 0.0f, 1.0f);
        return t * t * (3.0f - 2.0f * t);
    }

    public static float smoothstep(float edge0, float edge1, float x) {
        if (edge0 > edge1) {
            return 1.0f - smoothstep((x - edge1) / Math.max(1.0E-5f, edge0 - edge1));
        }
        return smoothstep((x - edge0) / Math.max(1.0E-5f, edge1 - edge0));
    }
}
