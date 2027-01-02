// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.test;

import com.frierenflight.zoltraakcinematic.logic.Vec3d;

import java.util.Objects;

/**
 * Lightweight, zero-dependency assertion utilities for Zoltraak pure-Java unit tests.
 */
public final class Assertions {

    private Assertions() {}

    public static void fail(String message) {
        throw new AssertionError(message);
    }

    public static void assertTrue(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError("Expected true: " + message);
        }
    }

    public static void assertFalse(boolean condition, String message) {
        if (condition) {
            throw new AssertionError("Expected false: " + message);
        }
    }

    public static void assertEquals(int expected, int actual, String message) {
        if (expected != actual) {
            throw new AssertionError(message + " (expected=" + expected + ", actual=" + actual + ")");
        }
    }

    public static void assertEquals(long expected, long actual, String message) {
        if (expected != actual) {
            throw new AssertionError(message + " (expected=" + expected + ", actual=" + actual + ")");
        }
    }

    public static void assertEquals(Object expected, Object actual, String message) {
        if (!Objects.equals(expected, actual)) {
            throw new AssertionError(message + " (expected=" + expected + ", actual=" + actual + ")");
        }
    }

    public static void assertNear(double expected, double actual, double epsilon, String message) {
        if (Double.isNaN(actual) || Double.isInfinite(actual) || Math.abs(expected - actual) > epsilon) {
            throw new AssertionError(message + " (expected=" + expected + " +/- " + epsilon + ", actual=" + actual + ")");
        }
    }

    public static void assertNear(float expected, float actual, float epsilon, String message) {
        if (Float.isNaN(actual) || Float.isInfinite(actual) || Math.abs(expected - actual) > epsilon) {
            throw new AssertionError(message + " (expected=" + expected + " +/- " + epsilon + ", actual=" + actual + ")");
        }
    }

    public static void assertFinite(double value, String message) {
        if (!Double.isFinite(value)) {
            throw new AssertionError("Expected finite value: " + message + " (actual=" + value + ")");
        }
    }

    public static void assertFinite(Vec3d vec, String message) {
        assertNotNull(vec, message + " (vec is null)");
        if (!Double.isFinite(vec.x()) || !Double.isFinite(vec.y()) || !Double.isFinite(vec.z())) {
            throw new AssertionError("Expected finite Vec3d: " + message + " (actual=" + vec + ")");
        }
    }

    public static void assertNotNull(Object value, String message) {
        if (value == null) {
            throw new AssertionError("Expected non-null: " + message);
        }
    }

    public static void assertNull(Object value, String message) {
        if (value != null) {
            throw new AssertionError("Expected null: " + message + " (actual=" + value + ")");
        }
    }
}
