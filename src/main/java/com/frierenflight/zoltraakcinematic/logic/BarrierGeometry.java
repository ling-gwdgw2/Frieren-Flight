// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.logic;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Pure 3D geometry for the 61-cell hexagonal directional Defense Barrier and
 * 360-degree geodesic dome shell, decoupled from Minecraft Entity classloading.
 */
public final class BarrierGeometry {

    public static final double CELL_RADIUS = 0.30;
    public static final double BARRIER_RADIUS = 2.8;
    public static final double DOME_RADIUS = 3.2;

    public record DirectionalEdge(double x1, double y1, double x2, double y2, boolean outerRim, float ringNorm) {}

    private static final List<Vec3d> CACHED_CELLS = buildDirectionalCells();
    private static final float[] CELL_RING_NORM = buildCellRingNorms(CACHED_CELLS);
    private static final float[] CELL_HASH = buildCellHashes(CACHED_CELLS.size());
    private static final List<DirectionalEdge> UNIQUE_EDGES = buildUniqueDirectionalEdges(CACHED_CELLS);

    private BarrierGeometry() {}

    private static List<Vec3d> buildDirectionalCells() {
        List<Vec3d> cells = new ArrayList<>();
        for (int q = -4; q <= 4; q++) {
            for (int r = -4; r <= 4; r++) {
                if (Math.abs(q + r) <= 4) {
                    cells.add(new Vec3d(Math.sqrt(3.0) * CELL_RADIUS * (q + r * 0.5), 1.5 * CELL_RADIUS * r, 0.0));
                }
            }
        }
        return List.copyOf(cells);
    }

    private static float[] buildCellRingNorms(List<Vec3d> cells) {
        float[] norms = new float[cells.size()];
        for (int i = 0; i < cells.size(); i++) {
            Vec3d cell = cells.get(i);
            long r = Math.round(cell.y() / (1.5 * CELL_RADIUS));
            long q = Math.round(cell.x() / (Math.sqrt(3.0) * CELL_RADIUS) - r * 0.5);
            long ring = Math.max(Math.abs(q), Math.max(Math.abs(r), Math.abs(q + r)));
            norms[i] = Math.min(1.0f, ring / 4.0f);
        }
        return norms;
    }

    private static float[] buildCellHashes(int count) {
        float[] hashes = new float[count];
        for (int i = 0; i < count; i++) {
            double h = (i * 0.61803398875d + 0.137d) % 1.0d;
            hashes[i] = (float) (h < 0.0d ? h + 1.0d : h);
        }
        return hashes;
    }

    private static List<DirectionalEdge> buildUniqueDirectionalEdges(List<Vec3d> cells) {
        double[] hexCos = new double[7];
        double[] hexSin = new double[7];
        for (int k = 0; k <= 6; k++) {
            double a = (Math.PI / 6.0) + k * Math.PI / 3.0;
            hexCos[k] = Math.cos(a) * CELL_RADIUS;
            hexSin[k] = Math.sin(a) * CELL_RADIUS;
        }
        Map<String, double[]> edgeCoords = new LinkedHashMap<>();
        Map<String, Integer> edgeCounts = new LinkedHashMap<>();
        Map<String, Float> edgeRing = new LinkedHashMap<>();

        for (int i = 0; i < cells.size(); i++) {
            Vec3d c = cells.get(i);
            float rn = CELL_RING_NORM[i];
            for (int k = 0; k < 6; k++) {
                double x1 = c.x() + hexCos[k];
                double y1 = c.y() + hexSin[k];
                double x2 = c.x() + hexCos[k + 1];
                double y2 = c.y() + hexSin[k + 1];
                long qx1 = Math.round(x1 * 10000.0);
                long qy1 = Math.round(y1 * 10000.0);
                long qx2 = Math.round(x2 * 10000.0);
                long qy2 = Math.round(y2 * 10000.0);
                boolean swap = (qx1 > qx2) || (qx1 == qx2 && qy1 > qy2);
                String key = swap
                        ? (qx2 + "," + qy2 + ":" + qx1 + "," + qy1)
                        : (qx1 + "," + qy1 + ":" + qx2 + "," + qy2);
                edgeCounts.merge(key, 1, Integer::sum);
                edgeCoords.putIfAbsent(key, new double[]{x1, y1, x2, y2});
                Float prevRing = edgeRing.get(key);
                if (prevRing == null || rn < prevRing) {
                    edgeRing.put(key, rn);
                }
            }
        }

        List<DirectionalEdge> result = new ArrayList<>(edgeCoords.size());
        for (Map.Entry<String, double[]> entry : edgeCoords.entrySet()) {
            String key = entry.getKey();
            double[] xy = entry.getValue();
            boolean outerRim = edgeCounts.getOrDefault(key, 0) == 1;
            float rn = edgeRing.getOrDefault(key, 0.0f);
            result.add(new DirectionalEdge(xy[0], xy[1], xy[2], xy[3], outerRim, rn));
        }
        return List.copyOf(result);
    }

    public static List<Vec3d> cells() {
        return CACHED_CELLS;
    }

    public static float cellRingNorm(int index) {
        return (index >= 0 && index < CELL_RING_NORM.length) ? CELL_RING_NORM[index] : 0.0f;
    }

    public static float cellHash(int index) {
        return (index >= 0 && index < CELL_HASH.length) ? CELL_HASH[index] : 0.0f;
    }

    public static List<DirectionalEdge> uniqueEdges() {
        return UNIQUE_EDGES;
    }

    public static boolean isPerimeterCell(Vec3d cell) {
        long r = Math.round(cell.y() / (1.5 * CELL_RADIUS));
        long q = Math.round(cell.x() / (Math.sqrt(3.0) * CELL_RADIUS) - r * 0.5);
        long ring = Math.max(Math.abs(q), Math.max(Math.abs(r), Math.abs(q + r)));
        return ring >= 4L;
    }

    public static boolean inside(double x, double y) {
        for (Vec3d c : CACHED_CELLS) {
            double dx = Math.abs(x - c.x());
            double dy = Math.abs(y - c.y());
            if (dx <= Math.sqrt(3.0) * CELL_RADIUS * 0.5 && dy <= CELL_RADIUS && (dx / Math.sqrt(3.0) + dy) <= CELL_RADIUS) {
                return true;
            }
        }
        return false;
    }

    public static Optional<Vec3d> intersectDomeSegment(Vec3d center, double radius, Vec3d from, Vec3d to) {
        Vec3d d = to.subtract(from);
        double a = d.dot(d);
        if (a < 1.0E-8) {
            return Optional.empty();
        }
        Vec3d f = from.subtract(center);
        double b = 2.0 * f.dot(d);
        double c = f.dot(f) - radius * radius;
        double discriminant = b * b - 4.0 * a * c;

        if (discriminant >= 0.0) {
            discriminant = Math.sqrt(discriminant);
            double t1 = (-b - discriminant) / (2.0 * a);
            if (t1 >= 0.0 && t1 <= 1.0) {
                return Optional.of(from.add(d.scale(t1)));
            }
            double t2 = (-b + discriminant) / (2.0 * a);
            if (t2 >= 0.0 && t2 <= 1.0) {
                return Optional.of(from.add(d.scale(t2)));
            }
        }
        return Optional.empty();
    }

    public static Optional<Vec3d> intersectDirectionalSegment(Vec3d center, Vec3d normal, Vec3d right, Vec3d up, Vec3d from, Vec3d to) {
        double a = from.subtract(center).dot(normal);
        double b = to.subtract(center).dot(normal);
        if (a > 1.0E-4 && b <= 0.0 && (a - b) >= 1.0E-5) {
            Vec3d p = from.lerp(to, a / (a - b));
            Vec3d local = p.subtract(center);
            return inside(local.dot(right), local.dot(up)) ? Optional.of(p) : Optional.empty();
        }
        return Optional.empty();
    }
}
