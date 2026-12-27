// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.qa;

import java.util.Arrays;

/**
 * Pure-Java statistical helpers for the live-server QA & Stress Harness.
 * Zero Minecraft/Netty dependencies so it can be unit-tested offline.
 */
public final class QaMetrics {
    private QaMetrics() {}

    public record TickStats(int count, double avgMspt, double p50Mspt, double p95Mspt, double maxMspt) {
        public static final TickStats EMPTY = new TickStats(0, 0.0d, 0.0d, 0.0d, 0.0d);
    }

    /**
     * Computes average, p50, p95, and max MSPT (milliseconds per tick) from nanosecond tick samples.
     * Non-positive entries (e.g. uninitialized ring-buffer slots) are excluded.
     */
    public static TickStats summarizeNanos(long[] samples, int length) {
        if (samples == null || length <= 0) {
            return TickStats.EMPTY;
        }
        int limit = Math.min(samples.length, length);
        long[] valid = new long[limit];
        int n = 0;
        long sum = 0L;
        for (int i = 0; i < limit; i++) {
            long v = samples[i];
            if (v > 0L) {
                valid[n++] = v;
                sum += v;
            }
        }
        if (n == 0) {
            return TickStats.EMPTY;
        }
        Arrays.sort(valid, 0, n);
        double avgMs = (sum / (double) n) * 1.0e-6d;
        double p50Ms = percentileSorted(valid, n, 0.50d) * 1.0e-6d;
        double p95Ms = percentileSorted(valid, n, 0.95d) * 1.0e-6d;
        double maxMs = valid[n - 1] * 1.0e-6d;
        return new TickStats(n, avgMs, p50Ms, p95Ms, maxMs);
    }

    private static long percentileSorted(long[] sorted, int n, double q) {
        int idx = (int) Math.ceil(q * n) - 1;
        if (idx < 0) idx = 0;
        if (idx >= n) idx = n - 1;
        return sorted[idx];
    }

    public static double bytesToMegabytes(long deltaBytes) {
        return deltaBytes / (1024.0d * 1024.0d);
    }

    public static boolean evaluateStressPass(TickStats stats, double maxP95Mspt, int entitiesAfterCleanup) {
        if (stats == null || stats.count() <= 0) {
            return false;
        }
        if (entitiesAfterCleanup != 0) {
            return false;
        }
        return Double.isFinite(stats.p95Mspt()) && stats.p95Mspt() <= maxP95Mspt;
    }
}
