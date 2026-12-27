// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.api.event;

import com.frierenflight.zoltraakcinematic.entity.ZoltraakCinematicBeamEntity;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.Event;
import net.neoforged.bus.api.ICancellableEvent;
import org.jetbrains.annotations.Nullable;

/**
 * Fired on the server right after the beam's read-only pre-raycast and before barrier absorption,
 * terrain drilling, direct piercing damage, or splash damage are applied.
 * Fired even for mid-air discharges ({@code isDidImpact() == false}) so addons and KubeJS scripts
 * can inspect, modify, or cancel any beam's damage, splash radius, and block-breaking behavior.
 */
public final class ZoltraakBeamImpactEvent extends Event implements ICancellableEvent {
    private final ServerLevel level;
    private final ZoltraakCinematicBeamEntity beam;
    @Nullable
    private final LivingEntity caster;
    private final Vec3 impactPos;
    private final boolean didImpact;
    private final boolean barrierHit;
    private final boolean corrupted;
    private final boolean greatBeam;
    private float damage;
    private double splashRadius;
    private boolean allowBlockBreaking;

    public ZoltraakBeamImpactEvent(ServerLevel level, ZoltraakCinematicBeamEntity beam, @Nullable LivingEntity caster,
                                   Vec3 impactPos, boolean didImpact, boolean barrierHit,
                                   boolean corrupted, boolean greatBeam,
                                   float damage, double splashRadius, boolean allowBlockBreaking) {
        this.level = level;
        this.beam = beam;
        this.caster = caster;
        this.impactPos = impactPos;
        this.didImpact = didImpact;
        this.barrierHit = barrierHit;
        this.corrupted = corrupted;
        this.greatBeam = greatBeam;
        this.damage = sanitizeFloat(damage);
        this.splashRadius = sanitizeDouble(splashRadius);
        this.allowBlockBreaking = allowBlockBreaking;
    }

    public ServerLevel getLevel() {
        return this.level;
    }

    public ZoltraakCinematicBeamEntity getBeam() {
        return this.beam;
    }

    @Nullable
    public LivingEntity getCaster() {
        return this.caster;
    }

    public Vec3 getImpactPos() {
        return this.impactPos;
    }

    public boolean isDidImpact() {
        return this.didImpact;
    }

    public boolean isBarrierHit() {
        return this.barrierHit;
    }

    public boolean isCorrupted() {
        return this.corrupted;
    }

    public boolean isGreatBeam() {
        return this.greatBeam;
    }

    public float getDamage() {
        return this.damage;
    }

    public void setDamage(float damage) {
        this.damage = sanitizeFloat(damage);
    }

    public double getSplashRadius() {
        return this.splashRadius;
    }

    public void setSplashRadius(double splashRadius) {
        this.splashRadius = sanitizeDouble(splashRadius);
    }

    public boolean isAllowBlockBreaking() {
        return this.allowBlockBreaking;
    }

    public void setAllowBlockBreaking(boolean allowBlockBreaking) {
        this.allowBlockBreaking = allowBlockBreaking;
    }

    private static float sanitizeFloat(float v) {
        return Float.isFinite(v) ? Math.max(0.0f, v) : 0.0f;
    }

    private static double sanitizeDouble(double v) {
        return Double.isFinite(v) ? Math.max(0.0d, v) : 0.0d;
    }
}
