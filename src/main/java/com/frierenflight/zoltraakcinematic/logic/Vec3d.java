// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.logic;

/**
 * Immutable pure-Java 3D double-precision vector with Minecraft right-handed rotation conventions.
 * Zero Minecraft, NeoForge, JOML, or LWJGL dependencies.
 */
public record Vec3d(double x, double y, double z) {

    public static final Vec3d ZERO = new Vec3d(0.0d, 0.0d, 0.0d);

    public Vec3d add(double dx, double dy, double dz) {
        return new Vec3d(this.x + dx, this.y + dy, this.z + dz);
    }

    public Vec3d add(Vec3d other) {
        return new Vec3d(this.x + other.x, this.y + other.y, this.z + other.z);
    }

    public Vec3d subtract(double dx, double dy, double dz) {
        return new Vec3d(this.x - dx, this.y - dy, this.z - dz);
    }

    public Vec3d subtract(Vec3d other) {
        return new Vec3d(this.x - other.x, this.y - other.y, this.z - other.z);
    }

    public Vec3d scale(double factor) {
        return new Vec3d(this.x * factor, this.y * factor, this.z * factor);
    }

    public double dot(Vec3d other) {
        return this.x * other.x + this.y * other.y + this.z * other.z;
    }

    public Vec3d cross(Vec3d other) {
        return new Vec3d(
                this.y * other.z - this.z * other.y,
                this.z * other.x - this.x * other.z,
                this.x * other.y - this.y * other.x
        );
    }

    public double lengthSqr() {
        return this.x * this.x + this.y * this.y + this.z * this.z;
    }

    public double length() {
        return Math.sqrt(lengthSqr());
    }

    public Vec3d normalize() {
        double len = length();
        return len < 1.0E-4d ? ZERO : new Vec3d(this.x / len, this.y / len, this.z / len);
    }

    public double distanceToSqr(Vec3d other) {
        double dx = other.x - this.x;
        double dy = other.y - this.y;
        double dz = other.z - this.z;
        return dx * dx + dy * dy + dz * dz;
    }

    public double distanceTo(Vec3d other) {
        return Math.sqrt(distanceToSqr(other));
    }

    public Vec3d lerp(Vec3d target, double t) {
        return new Vec3d(
                this.x + (target.x - this.x) * t,
                this.y + (target.y - this.y) * t,
                this.z + (target.z - this.z) * t
        );
    }

    /**
     * Computes a unit direction vector from Minecraft Euler angles (pitch xRot, yaw yRot in degrees).
     * Yaw 0 faces +Z (South), yaw 90 faces -X (West), positive pitch looks downward (-Y).
     */
    public static Vec3d directionFromRotation(float pitchDeg, float yawDeg) {
        double yawRad = Math.toRadians(yawDeg);
        double pitchRad = Math.toRadians(pitchDeg);
        double cosPitch = Math.cos(pitchRad);
        return new Vec3d(
                -Math.sin(yawRad) * cosPitch,
                -Math.sin(pitchRad),
                Math.cos(yawRad) * cosPitch
        );
    }
}
