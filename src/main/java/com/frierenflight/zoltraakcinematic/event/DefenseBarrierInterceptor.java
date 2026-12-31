// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.event;

import com.frierenflight.zoltraakcinematic.ZoltraakDamage;
import com.frierenflight.zoltraakcinematic.config.ZoltraakCinematicConfig;
import com.frierenflight.zoltraakcinematic.entity.DefenseBarrierEntity;
import com.frierenflight.zoltraakcinematic.entity.ExplosionMagicEntity;
import com.frierenflight.zoltraakcinematic.entity.GargantuaEntity;
import com.frierenflight.zoltraakcinematic.entity.ZoltraakBarrageProjectileEntity;
import com.frierenflight.zoltraakcinematic.entity.ZoltraakCinematicBeamEntity;
import io.redspace.ironsspellbooks.damage.SpellDamageSource;
import io.redspace.ironsspellbooks.entity.spells.AbstractMagicProjectile;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayDeque;
import java.util.Comparator;
import java.util.Iterator;
import java.util.List;
import java.util.Optional;

/**
 * DefenseBarrierInterceptor
 * Shared loader-neutral logic that intercepts incoming damage against nearby DefenseBarrierEntity instances.
 */
public final class DefenseBarrierInterceptor {
    private DefenseBarrierInterceptor() {
    }

    /**
     * Reentrant-safe per-thread handoff stack used on Forge 1.20.1 to bridge {@code LivingAttackEvent}
     * and {@code LivingHurtEvent} when a {@code DefenseBarrierAbsorbEvent} listener cancels or reduces
     * absorption. Nested/reentrant damage (e.g. Thorns, shield reflect) never wipes an outer hit's handoff.
     */
    public static final class AttackHandoffStack {
        public record Entry(int entityId, Object sourceIdentity, float absorbedDelta, long gameTime) {
        }

        private static final int MAX_DEPTH = 32;
        private final ArrayDeque<Entry> stack = new ArrayDeque<>();

        public void push(int entityId, Object sourceIdentity, float absorbedDelta, long gameTime) {
            pruneStale(gameTime);
            while (stack.size() >= MAX_DEPTH) {
                stack.removeLast();
            }
            stack.addFirst(new Entry(entityId, sourceIdentity, absorbedDelta, gameTime));
        }

        public Entry consumeMatch(int entityId, Object sourceIdentity, long gameTime) {
            pruneStale(gameTime);
            Iterator<Entry> it = stack.iterator();
            while (it.hasNext()) {
                Entry entry = it.next();
                if (entry.entityId() == entityId
                        && entry.sourceIdentity() == sourceIdentity
                        && entry.gameTime() == gameTime) {
                    it.remove();
                    return entry;
                }
            }
            return null;
        }

        public void pruneStale(long currentGameTime) {
            stack.removeIf(e -> e.gameTime() != currentGameTime);
        }

        public void clear() {
            stack.clear();
        }

        public int size() {
            return stack.size();
        }
    }

    /**
     * Pure rule check determining whether a barrier should intercept a classified damage source.
     * Magic classification takes precedence over physical projectile classification.
     */
    public static boolean shouldInterceptDamageSource(boolean isArrow, boolean isMagic,
                                                      boolean blockArrows, boolean blockMagic) {
        if (isMagic && !blockMagic) {
            return false;
        }
        if (!isMagic && isArrow && !blockArrows) {
            return false;
        }
        return true;
    }

    private static boolean shouldIntercept(DamageSource source) {
        if (source == null) {
            return false;
        }
        Entity direct = source.getDirectEntity();
        boolean isMagic = (direct instanceof AbstractMagicProjectile)
                || (direct instanceof ZoltraakBarrageProjectileEntity)
                || (direct instanceof ZoltraakCinematicBeamEntity)
                || (direct instanceof ExplosionMagicEntity)
                || (direct instanceof GargantuaEntity)
                || (source instanceof SpellDamageSource)
                || source.is(DamageTypeTags.WITCH_RESISTANT_TO);
        boolean isArrow = !isMagic && (direct instanceof AbstractArrow || source.is(DamageTypeTags.IS_PROJECTILE));
        return shouldInterceptDamageSource(
                isArrow, isMagic,
                ZoltraakCinematicConfig.isBarrierBlockArrows(),
                ZoltraakCinematicConfig.isBarrierBlockMagic()
        );
    }

    private static Vec3 resolveAttackOrigin(DamageSource source) {
        Vec3 overrideOrigin = ZoltraakDamage.getDamageOriginOverride();
        if (overrideOrigin != null) {
            return overrideOrigin;
        }
        Vec3 from = source.getSourcePosition();
        if (from != null) {
            return from;
        }
        Entity direct = source.getDirectEntity();
        if (direct != null) {
            return direct.position();
        }
        Entity attacker = source.getEntity();
        return attacker != null ? attacker.getEyePosition() : null;
    }

    private static float resolveBarrierDamageMultiplier(DamageSource source) {
        Entity direct = source.getDirectEntity();
        if (direct instanceof ZoltraakCinematicBeamEntity beam && beam.black()) {
            return Math.max(0.001F, (float) ZoltraakCinematicConfig.getCorruptedBarrierMultiplier());
        }
        return 1.0F;
    }

    public static float peekAbsorbableCapacity(LivingEntity target, DamageSource source) {
        if (target == null || !DefenseBarrierEntity.hasActiveBarriers(target.level()) || !shouldIntercept(source)) {
            return 0.0F;
        }

        Entity direct = source.getDirectEntity();
        Entity attacker = source.getEntity();
        Vec3 from = resolveAttackOrigin(source);
        if (from == null) {
            return 0.0F;
        }

        Vec3 eyeTo = target.getEyePosition();
        Vec3 centerTo = target.getBoundingBox().getCenter();
        List<DefenseBarrierEntity> barriers = target.level()
                .getEntitiesOfClass(DefenseBarrierEntity.class, new AABB(from, eyeTo).inflate(4.0));
        float barrierMult = resolveBarrierDamageMultiplier(source);

        float absorbable = 0.0F;
        for (DefenseBarrierEntity barrier : barriers) {
            if (barrier.active() && !barrier.friendly(attacker != null ? attacker : direct)) {
                Optional<Vec3> contact = barrier.intersection(from, eyeTo);
                if (contact.isEmpty()) {
                    contact = barrier.intersection(from, centerTo);
                }
                if (contact.isPresent()) {
                    absorbable += Math.max(0.0F, barrier.capacity()) / barrierMult;
                }
            }
        }
        return absorbable;
    }

    public static float intercept(LivingEntity target, DamageSource source, float incomingAmount) {
        if (target == null || incomingAmount <= 0.0F) {
            return incomingAmount;
        }
        float parriedAmount = com.frierenflight.zoltraakcinematic.entity.spiegel.MirrorRefractionEntity.tryParryMelee(
                target, source, incomingAmount);
        if (parriedAmount <= 0.0F || !DefenseBarrierEntity.hasActiveBarriers(target.level()) || !shouldIntercept(source)) {
            return Math.max(0.0F, parriedAmount);
        }

        Entity direct = source.getDirectEntity();
        Entity attacker = source.getEntity();
        Vec3 from = resolveAttackOrigin(source);
        if (from == null) {
            return parriedAmount;
        }

        Vec3 eyeTo = target.getEyePosition();
        Vec3 centerTo = target.getBoundingBox().getCenter();
        Vec3 origin = from;
        List<DefenseBarrierEntity> barriers = target.level()
                .getEntitiesOfClass(DefenseBarrierEntity.class, new AABB(from, eyeTo).inflate(4.0));
        barriers.sort(Comparator.comparingDouble(x -> x.position().distanceToSqr(origin)));
        float barrierMult = resolveBarrierDamageMultiplier(source);
        float amount = parriedAmount;

        for (DefenseBarrierEntity barrier : barriers) {
            if (!barrier.friendly(attacker != null ? attacker : direct)) {
                Optional<Vec3> contact = barrier.intersection(from, eyeTo);
                if (contact.isEmpty()) {
                    contact = barrier.intersection(from, centerTo);
                }

                if (contact.isPresent()) {
                    float taken = barrier.absorb(amount * barrierMult, contact.get());
                    amount -= taken / barrierMult;
                }

                if (amount <= 0.0F) {
                    break;
                }
            }
        }

        return Math.max(0.0F, amount);
    }
}
