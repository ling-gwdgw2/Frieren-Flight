// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.logic;

import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Pure 3D geometry for the 61-cell hexagonal directional Defense Barrier and
 * 360-degree geodesic dome shell, decoupled from Minecraft Entity classloading.
 */
public final class BarrierGeometry {

    public static final double CELL_RADIUS = 0.30;
    public static final double BARRIER_RADIUS = 2.8;
    public static final double DOME_RADIUS = 3.2;

    private static final List<Vec3> CACHED_CELLS = buildDirectionalCells();

    private BarrierGeometry() {}

    private static List<Vec3> buildDirectionalCells() {
        List<Vec3> cells = new ArrayList<>();
        for (int q = -4; q <= 4; q++) {
            for (int r = -4; r <= 4; r++) {
                if (Math.abs(q + r) <= 4) {
                    cells.add(new Vec3(Math.sqrt(3.0) * CELL_RADIUS * (q + r * 0.5), 1.5 * CELL_RADIUS * r, 0.0));
                }
            }
        }
        return List.copyOf(cells);
    }

    public static List<Vec3> cells() {
        return CACHED_CELLS;
    }

    public static boolean isPerimeterCell(Vec3 cell) {
        long r = Math.round(cell.y / (1.5 * CELL_RADIUS));
        long q = Math.round(cell.x / (Math.sqrt(3.0) * CELL_RADIUS) - r * 0.5);
        long ring = Math.max(Math.abs(q), Math.max(Math.abs(r), Math.abs(q + r)));
        return ring >= 4L;
    }

    public static boolean inside(double x, double y) {
        for (Vec3 c : CACHED_CELLS) {
            double dx = Math.abs(x - c.x);
            double dy = Math.abs(y - c.y);
            if (dx <= Math.sqrt(3.0) * CELL_RADIUS * 0.5 && dy <= CELL_RADIUS && (dx / Math.sqrt(3.0) + dy) <= CELL_RADIUS) {
                return true;
            }
        }
        return false;
    }

    public static Optional<Vec3> intersectDomeSegment(Vec3 center, double radius, Vec3 from, Vec3 to) {
        Vec3 d = to.subtract(from);
        double a = d.dot(d);
        if (a < 1.0E-8) {
            return Optional.empty();
        }
        Vec3 f = from.subtract(center);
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

    public static Optional<Vec3> intersectDirectionalSegment(Vec3 center, Vec3 normal, Vec3 right, Vec3 up, Vec3 from, Vec3 to) {
        double a = from.subtract(center).dot(normal);
        double b = to.subtract(center).dot(normal);
        if (a > 1.0E-4 && b <= 0.0 && (a - b) >= 1.0E-5) {
            Vec3 p = from.lerp(to, a / (a - b));
            Vec3 local = p.subtract(center);
            return inside(local.dot(right), local.dot(up)) ? Optional.of(p) : Optional.empty();
        }
        return Optional.empty();
    }
}
