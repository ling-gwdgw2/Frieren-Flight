// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.client.cinematic;

import com.frierenflight.zoltraakcinematic.logic.MathUtil;
import com.frierenflight.zoltraakcinematic.logic.Vec3d;

/**
 * Pure-Java spatial reference rig supplying interpolated caster eye/foot coordinates,
 * horizontal look basis, focus target, and easing utilities for timeline camera sequences.
 */
public final class CameraRigFrame {

    @FunctionalInterface
    public interface PointSampler {
        Vec3d sample(float partialTick);
    }

    private static final Vec3d WORLD_UP = new Vec3d(0.0, 1.0, 0.0);

    private final PointSampler eyeSampler;
    private final PointSampler feetSampler;
    private final PointSampler forwardSampler;
    private final PointSampler targetSampler;

    private CameraRigFrame(
            PointSampler eyeSampler,
            PointSampler feetSampler,
            PointSampler forwardSampler,
            PointSampler targetSampler
    ) {
        this.eyeSampler = eyeSampler;
        this.feetSampler = feetSampler;
        this.forwardSampler = forwardSampler;
        this.targetSampler = targetSampler;
    }

    /** Builds a rig with explicit sampler lambdas for custom projectiles/beams or entity adapters. */
    public static CameraRigFrame custom(
            PointSampler eyeSampler,
            PointSampler feetSampler,
            PointSampler forwardSampler,
            PointSampler targetSampler
    ) {
        return new CameraRigFrame(eyeSampler, feetSampler, forwardSampler, targetSampler);
    }

    public Vec3d eye(float partialTick) {
        return eyeSampler.sample(partialTick);
    }

    public Vec3d feet(float partialTick) {
        return feetSampler.sample(partialTick);
    }

    public Vec3d flatForward(float partialTick) {
        Vec3d dir = forwardSampler.sample(partialTick);
        Vec3d flat = new Vec3d(dir.x(), 0.0, dir.z());
        return flat.lengthSqr() < 1.0E-4 ? new Vec3d(0.0, 0.0, 1.0) : flat.normalize();
    }

    public Vec3d flatRight(float partialTick) {
        return flatForward(partialTick).cross(WORLD_UP).normalize();
    }

    public Vec3d target(float partialTick) {
        return targetSampler.sample(partialTick);
    }

    /** Computes a world-space point offset from {@code anchor} in local (forward, up, right) axes. */
    public Vec3d offsetLocal(Vec3d anchor, float partialTick, double forwardDist, double upDist, double rightDist) {
        Vec3d fw = flatForward(partialTick);
        Vec3d rt = fw.cross(WORLD_UP);
        return anchor.add(
                fw.x() * forwardDist + rt.x() * rightDist,
                upDist,
                fw.z() * forwardDist + rt.z() * rightDist
        );
    }

    public static float smoothHermite(float x) {
        float c = MathUtil.clamp(x, 0.0f, 1.0f);
        return c * c * (3.0f - 2.0f * c);
    }
}
