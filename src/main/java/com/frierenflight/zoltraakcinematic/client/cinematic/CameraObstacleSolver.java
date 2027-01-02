// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.client.cinematic;

import com.frierenflight.zoltraakcinematic.logic.MathUtil;
import com.frierenflight.zoltraakcinematic.logic.Vec3d;

/**
 * Pure-Java spatial collision and terrain clearance solver for cinematic camera positions.
 * Decoupled from Minecraft {@code ClientLevel} via {@link WorldQuery}.
 */
public final class CameraObstacleSolver {

    private static final double OUTDOOR_GROUND_MARGIN = 1.2;
    private static final double WALL_BACKOFF = 0.55;
    private static final double MIN_SAFE_DIST = 0.35;

    /** Lightweight world collision query interface implemented by runtime level adapters. */
    public interface WorldQuery {
        int surfaceHeight(int blockX, int blockZ);
        int minBuildHeight();
        /** Returns the collision hit location along {@code from -> to}, or {@code null} on miss. */
        Vec3d clipSegment(Vec3d from, Vec3d to);
        boolean isOpaqueSolid(int blockX, int blockY, int blockZ);
    }

    private CameraObstacleSolver() {}

    public static Vec3d solve(WorldQuery world, Vec3d playerEye, Vec3d desiredPos, Vec3d focalTarget) {
        if (world == null) {
            return desiredPos;
        }
        Vec3d eye = playerEye != null ? playerEye : focalTarget;
        boolean closeToPlayer = desiredPos.distanceToSqr(eye) <= 256.0;
        Vec3d rayOrigin = closeToPlayer ? eye : focalTarget;

        boolean openSky = isAboveMotionSurface(world, rayOrigin, 2.0)
                && isAboveMotionSurface(world, eye, 2.0);

        Vec3d resolved = desiredPos;
        if (openSky) {
            resolved = liftAboveSurface(world, resolved, OUTDOOR_GROUND_MARGIN);
        } else {
            Vec3d hit = world.clipSegment(rayOrigin, resolved);
            if (hit != null) {
                Vec3d span = resolved.subtract(rayOrigin);
                double len = span.length();
                if (len > 1.0E-4) {
                    double safeLen = Math.max(MIN_SAFE_DIST, hit.distanceTo(rayOrigin) - WALL_BACKOFF);
                    resolved = rayOrigin.add(span.scale(safeLen / len));
                }
            }
        }

        return escapeSolidBlock(world, resolved);
    }

    private static boolean isAboveMotionSurface(WorldQuery world, Vec3d point, double tolerance) {
        int surfaceY = world.surfaceHeight(MathUtil.floor(point.x()), MathUtil.floor(point.z()));
        return point.y() >= (double) surfaceY - tolerance;
    }

    private static Vec3d liftAboveSurface(WorldQuery world, Vec3d point, double margin) {
        int surfaceY = world.surfaceHeight(MathUtil.floor(point.x()), MathUtil.floor(point.z()));
        if (surfaceY <= world.minBuildHeight() + 1) {
            return point;
        }
        double minY = (double) surfaceY + margin;
        return point.y() < minY ? new Vec3d(point.x(), minY, point.z()) : point;
    }

    private static Vec3d escapeSolidBlock(WorldQuery world, Vec3d pos) {
        if (!isOpaqueSolid(world, pos)) {
            return pos;
        }
        for (int dy = 1; dy <= 8; dy++) {
            Vec3d downCandidate = pos.subtract(0.0, dy, 0.0);
            if (!isOpaqueSolid(world, downCandidate)) {
                return downCandidate;
            }
            Vec3d upCandidate = pos.add(0.0, dy, 0.0);
            if (!isOpaqueSolid(world, upCandidate)) {
                return upCandidate;
            }
        }
        return pos;
    }

    private static boolean isOpaqueSolid(WorldQuery world, Vec3d pos) {
        return world.isOpaqueSolid(MathUtil.floor(pos.x()), MathUtil.floor(pos.y()), MathUtil.floor(pos.z()));
    }
}
