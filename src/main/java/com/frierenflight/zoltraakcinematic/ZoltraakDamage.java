// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic;

import com.frierenflight.zoltraakcinematic.arcane.ArcaneDamageResolver;
import com.frierenflight.zoltraakcinematic.arcane.ArcaneSchool;
import com.frierenflight.zoltraakcinematic.config.ZoltraakCinematicConfig;
import com.frierenflight.zoltraakcinematic.logic.SpellMath;
import com.frierenflight.zoltraakcinematic.platform.Services;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.boss.enderdragon.EnderDragonPart;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Spell damage utility handling rapid invulnerability-frame bypass, multipart resolution
 * (including Ender Dragon headshot routing), reentrant geometric origin override,
 * PvP scaling, and Standalone {@link ArcaneDamageResolver} magic resistance scaling.
 */
public final class ZoltraakDamage {

    private static final ThreadLocal<Boolean> BYPASS_BARRIER = ThreadLocal.withInitial(() -> false);
    private static final ThreadLocal<Vec3> DAMAGE_ORIGIN_OVERRIDE = new ThreadLocal<>();

    private ZoltraakDamage() {}

    public static void runBypassingBarriers(Runnable action) {
        boolean prev = BYPASS_BARRIER.get();
        BYPASS_BARRIER.set(true);
        try {
            action.run();
        } finally {
            BYPASS_BARRIER.set(prev);
        }
    }

    public static boolean isBypassingBarriers() {
        return BYPASS_BARRIER.get();
    }

    /**
     * Temporarily overrides the geometric attack origin inspected by {@code DefenseBarrierInterceptor}
     * (for example, radial impact splash originating at an impact crater rather than the caster).
     */
    public static void runWithOrigin(@Nullable Vec3 origin, Runnable action) {
        Vec3 prev = DAMAGE_ORIGIN_OVERRIDE.get();
        if (origin != null) {
            DAMAGE_ORIGIN_OVERRIDE.set(origin);
        } else {
            DAMAGE_ORIGIN_OVERRIDE.remove();
        }
        try {
            action.run();
        } finally {
            if (prev != null) {
                DAMAGE_ORIGIN_OVERRIDE.set(prev);
            } else {
                DAMAGE_ORIGIN_OVERRIDE.remove();
            }
        }
    }

    @Nullable
    public static Vec3 getDamageOriginOverride() {
        return DAMAGE_ORIGIN_OVERRIDE.get();
    }

    /**
     * Resolves an entity or multipart entity segment (e.g. Ender Dragon parts) to its owning LivingEntity.
     */
    @Nullable
    public static LivingEntity resolveLivingTarget(@Nullable Entity entity) {
        if (entity instanceof LivingEntity living) {
            return living;
        }
        if (entity != null) {
            Entity parent = Services.PLATFORM.getPartParent(entity);
            if (parent instanceof LivingEntity parentLiving) {
                return parentLiving;
            }
        }
        return null;
    }

    public static boolean isPreferredPart(@Nullable Entity candidate, @Nullable Entity existing) {
        if (existing == null) {
            return true;
        }
        boolean candHead = candidate instanceof EnderDragonPart part && "head".equals(part.name);
        boolean existHead = existing instanceof EnderDragonPart part && "head".equals(part.name);
        if (candHead != existHead) {
            return candHead;
        }
        return (candidate instanceof EnderDragonPart) && !(existing instanceof EnderDragonPart);
    }

    /**
     * Resets both MC 26.4 {@link LivingEntity#damageCooldownTime} (living i-frames) and
     * {@link Entity#setInvulnerableTime(int)} so rapid multi-tick spells register every hit.
     */
    public static void resetDamageCooldown(@Nullable LivingEntity target) {
        if (target != null) {
            target.setInvulnerableTime(0);
            target.damageCooldownTime = 0;
        }
    }

    /**
     * Applies spell damage while preserving multipart hitboxes (such as Ender Dragon headshots)
     * so hitting {@link EnderDragonPart} routes through {@code parentMob.hurt(serverLevel, part, ...)}
     * instead of collapsing into a 25% body hit.
     */
    public static boolean applyToHitEntity(
            @Nullable Entity rawEntity,
            @Nullable LivingEntity resolvedTarget,
            float amount,
            @Nullable DamageSource source,
            @Nullable ArcaneSchool school,
            boolean rapid
    ) {
        return applyToHitEntity(rawEntity, resolvedTarget, amount, source, school, rapid, false);
    }

    public static boolean applyToHitEntity(
            @Nullable Entity rawEntity,
            @Nullable LivingEntity resolvedTarget,
            float amount,
            @Nullable DamageSource source,
            @Nullable ArcaneSchool school,
            boolean rapid,
            boolean castByPlayer
    ) {
        if (rawEntity instanceof EnderDragonPart part) {
            LivingEntity parent = resolvedTarget != null ? resolvedTarget : part.parentMob;
            if (!Float.isFinite(amount) || amount <= 0.0f || parent == null || source == null || parent.isDeadOrDying()) {
                return false;
            }
            if (!(part.parentMob.level() instanceof ServerLevel serverLevel)) {
                return false;
            }
            if (school != null) {
                amount *= Math.max(0.0f, ArcaneDamageResolver.getSchoolResistMultiplier(parent, school));
                if (amount <= 0.0f) {
                    return false;
                }
            }
            if (rapid) {
                resetDamageCooldown(parent);
            }
            if (source.getEntity() instanceof LivingEntity attacker) {
                attacker.setLastHurtMob(parent);
            }
            ArcaneDamageResolver.ignoreNextKnockback(parent);
            try {
                return part.parentMob.hurt(serverLevel, part, source, amount);
            } finally {
                ArcaneDamageResolver.clearKnockbackFlag(parent);
            }
        }
        return apply(resolvedTarget, amount, source, school, rapid, castByPlayer);
    }

    public static boolean apply(@Nullable LivingEntity target, float amount, @Nullable DamageSource source, boolean rapid) {
        return apply(target, amount, source, null, rapid, false);
    }

    public static boolean apply(
            @Nullable LivingEntity target,
            float amount,
            @Nullable DamageSource source,
            @Nullable ArcaneSchool school,
            boolean rapid
    ) {
        return apply(target, amount, source, school, rapid, false);
    }

    public static boolean apply(
            @Nullable LivingEntity target,
            float amount,
            @Nullable DamageSource source,
            @Nullable ArcaneSchool school,
            boolean rapid,
            boolean castByPlayer
    ) {
        if (!Float.isFinite(amount) || amount <= 0.0f || target == null || source == null || target.isDeadOrDying()) {
            return false;
        }

        // Single-spot PvP scaling (also handles offline/cross-dimension casters via castByPlayer flag)
        boolean isPvP = target instanceof Player && (castByPlayer || source.getEntity() instanceof Player);
        if (isPvP) {
            amount = SpellMath.applyPvpDamageScale(amount, true, ZoltraakCinematicConfig.getPvpDamageMultiplier());
            if (amount <= 0.0f) {
                return false;
            }
        }

        if (rapid) {
            resetDamageCooldown(target);
        }

        return ArcaneDamageResolver.applySpellDamage(target, amount, source, school);
    }
}
