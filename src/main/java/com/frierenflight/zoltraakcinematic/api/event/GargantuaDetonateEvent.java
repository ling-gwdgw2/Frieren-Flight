// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.api.event;

import com.frierenflight.zoltraakcinematic.entity.GargantuaEntity;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.Event;
import net.neoforged.bus.api.ICancellableEvent;
import org.jetbrains.annotations.Nullable;

/**
 * Fired on the server right before a {@link GargantuaEntity} resolves its final Supernova detonation.
 * Canceling prevents the Supernova damage resolution while allowing the entity to fade out cleanly.
 */
public final class GargantuaDetonateEvent extends Event implements ICancellableEvent {
    public static final double MAX_BLAST_RADIUS = 256.0d;

    private final ServerLevel level;
    private final GargantuaEntity gargantua;
    @Nullable
    private final LivingEntity caster;
    private final Vec3 center;
    private final int swallowedCount;
    private float blastDamage;
    private double blastRadius;

    public GargantuaDetonateEvent(ServerLevel level, GargantuaEntity gargantua, @Nullable LivingEntity caster,
                                  Vec3 center, int swallowedCount, float blastDamage, double blastRadius) {
        this.level = level;
        this.gargantua = gargantua;
        this.caster = caster;
        this.center = center;
        this.swallowedCount = Math.max(0, swallowedCount);
        this.blastDamage = Float.isFinite(blastDamage) ? Math.max(0.0f, blastDamage) : 0.0f;
        this.blastRadius = sanitizeBlastRadius(blastRadius);
    }

    private static double sanitizeBlastRadius(double radius) {
        if (!Double.isFinite(radius) || radius <= 0.0d) {
            return 0.0d;
        }
        return Math.min(MAX_BLAST_RADIUS, radius);
    }

    public ServerLevel getLevel() {
        return this.level;
    }

    public GargantuaEntity getGargantua() {
        return this.gargantua;
    }

    @Nullable
    public LivingEntity getCaster() {
        return this.caster;
    }

    public Vec3 getCenter() {
        return this.center;
    }

    public int getSwallowedCount() {
        return this.swallowedCount;
    }

    public float getBlastDamage() {
        return this.blastDamage;
    }

    public void setBlastDamage(float blastDamage) {
        this.blastDamage = Float.isFinite(blastDamage) ? Math.max(0.0f, blastDamage) : 0.0f;
    }

    public double getBlastRadius() {
        return this.blastRadius;
    }

    public void setBlastRadius(double blastRadius) {
        this.blastRadius = sanitizeBlastRadius(blastRadius);
    }
}
