// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic;

import com.frierenflight.zoltraakcinematic.config.ZoltraakCinematicConfig;
import com.frierenflight.zoltraakcinematic.logic.SpellMath;
import com.frierenflight.zoltraakcinematic.platform.Services;
import io.redspace.ironsspellbooks.api.spells.SchoolType;
import io.redspace.ironsspellbooks.damage.DamageSources;
import io.redspace.ironsspellbooks.damage.SpellDamageSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.boss.EnderDragonPart;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * Spell damage utility handling rapid invulnerability-frame bypass, multipart resolution, and magic resistance scaling.
 */
public final class ZoltraakDamage {

    private static final ThreadLocal<Boolean> BYPASS_BARRIER = ThreadLocal.withInitial(() -> false);
    private static final ThreadLocal<Vec3> DAMAGE_ORIGIN_OVERRIDE = new ThreadLocal<>();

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
     * (for example, radial impact splash originating at the impact crater rather than the caster).
     */
    public static void runWithOrigin(Vec3 origin, Runnable action) {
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

    public static Vec3 getDamageOriginOverride() {
        return DAMAGE_ORIGIN_OVERRIDE.get();
    }

    /**
     * Resolves an entity or multipart entity segment (e.g. Ender Dragon parts) to its owning LivingEntity.
     */
    public static LivingEntity resolveLivingTarget(Entity entity) {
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

    public static boolean isPreferredPart(Entity candidate, Entity existing) {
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
     * Applies spell damage while preserving multipart hitboxes (such as Ender Dragon headshots)
     * so hitting {@link EnderDragonPart} routes through {@code parentMob.hurt(part, ...)} instead
     * of collapsing into a 25% body hit.
     */
    public static boolean applyToHitEntity(Entity rawEntity, LivingEntity resolvedTarget, float amount,
                                           DamageSource source, SchoolType school, boolean rapid) {
        return applyToHitEntity(rawEntity, resolvedTarget, amount, source, school, rapid, false);
    }

    public static boolean applyToHitEntity(Entity rawEntity, LivingEntity resolvedTarget, float amount,
                                           DamageSource source, SchoolType school, boolean rapid, boolean castByPlayer) {
        if (rawEntity instanceof EnderDragonPart part) {
            LivingEntity parent = resolvedTarget != null ? resolvedTarget : part.parentMob;
            if (amount <= 0.0F || parent == null || parent.isDeadOrDying()) {
                return false;
            }
            if (school != null) {
                float resistMult = DamageSources.getResist(parent, school);
                amount *= Math.max(0.0f, resistMult);
                if (amount <= 0.0F) {
                    return false;
                }
            }
            if (rapid) {
                parent.invulnerableTime = 0;
            }
            if (source.getEntity() instanceof LivingEntity attacker) {
                attacker.setLastHurtMob(parent);
            }
            DamageSources.ignoreNextKnockback(parent);
            return part.parentMob.hurt(part, source, amount);
        }
        return apply(resolvedTarget, amount, source, school, rapid, castByPlayer);
    }

    public static boolean apply(LivingEntity target, float amount, DamageSource source, boolean rapid) {
        return apply(target, amount, source, null, rapid, false);
    }

    public static boolean apply(LivingEntity target, float amount, DamageSource source, SchoolType school, boolean rapid) {
        return apply(target, amount, source, school, rapid, false);
    }

    public static boolean apply(LivingEntity target, float amount, DamageSource source, SchoolType school,
                                boolean rapid, boolean castByPlayer) {
        if (amount <= 0.0F || target == null || target.isDeadOrDying()) {
            return false;
        }

        // Single-spot PvP scaling (also handles offline/cross-dimension casters via castByPlayer flag)
        boolean isPvP = target instanceof Player && (castByPlayer || (source != null && source.getEntity() instanceof Player));
        if (isPvP) {
            amount = SpellMath.applyPvpDamageScale(amount, true, ZoltraakCinematicConfig.getPvpDamageMultiplier());
            if (amount <= 0.0F) {
                return false;
            }
        }

        // ISS DamageSources.applyDamage already applies school resistance for SpellDamageSource.
        // Only compute school resist here for custom non-SpellDamageSource types (e.g. Explosion, Gargantua).
        if (school != null && !(source instanceof SpellDamageSource)) {
            float resistMult = DamageSources.getResist(target, school);
            amount *= Math.max(0.0f, resistMult);
            if (amount <= 0.0F) {
                return false;
            }
        }

        // Clear prior invulnerability only BEFORE applying so multi-hit/rapid spells register
        // without stripping post-hit i-frames from unrelated attacks on subsequent ticks.
        if (rapid) {
            target.invulnerableTime = 0;
        }

        DamageSources.ignoreNextKnockback(target);
        return DamageSources.applyDamage(target, amount, source);
    }

    private ZoltraakDamage() {}
}
