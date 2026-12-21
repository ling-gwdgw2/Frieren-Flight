// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.event;

import com.frierenflight.zoltraakcinematic.entity.DefenseBarrierEntity;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/**
 * DefenseBarrierInterceptor
 * Shared loader-neutral logic that intercepts incoming damage against nearby DefenseBarrierEntity instances.
 */
public final class DefenseBarrierInterceptor {
    private DefenseBarrierInterceptor() {
    }

    public static float peekAbsorbableCapacity(LivingEntity target, DamageSource source) {
        Entity direct = source.getDirectEntity();
        Entity attacker = source.getEntity();

        if (direct == null && attacker == null && source.getSourcePosition() == null) {
            return 0.0F;
        }

        Vec3 from = source.getSourcePosition();
        if (from == null) {
            if (direct != null) {
                from = direct.position();
            } else if (attacker != null) {
                from = attacker.getEyePosition();
            }
        }

        if (from == null) {
            return 0.0F;
        }

        Vec3 eyeTo = target.getEyePosition();
        Vec3 centerTo = target.getBoundingBox().getCenter();
        List<DefenseBarrierEntity> barriers = target.level()
                .getEntitiesOfClass(DefenseBarrierEntity.class, new AABB(from, eyeTo).inflate(4.0));

        float absorbable = 0.0F;
        for (DefenseBarrierEntity barrier : barriers) {
            if (barrier.active() && !barrier.friendly(attacker != null ? attacker : direct)) {
                Optional<Vec3> contact = barrier.intersection(from, eyeTo);
                if (contact.isEmpty()) {
                    contact = barrier.intersection(from, centerTo);
                }
                if (contact.isPresent()) {
                    absorbable += Math.max(0.0F, barrier.capacity());
                }
            }
        }
        return absorbable;
    }

    public static float intercept(LivingEntity target, DamageSource source, float incomingAmount) {
        Entity direct = source.getDirectEntity();
        Entity attacker = source.getEntity();

        if (direct == null && attacker == null && source.getSourcePosition() == null) {
            return incomingAmount;
        }

        Vec3 from = source.getSourcePosition();
        if (from == null) {
            if (direct != null) {
                from = direct.position();
            } else if (attacker != null) {
                from = attacker.getEyePosition();
            }
        }

        if (from == null) {
            return incomingAmount;
        }

        Vec3 eyeTo = target.getEyePosition();
        Vec3 centerTo = target.getBoundingBox().getCenter();
        Vec3 origin = from;
        List<DefenseBarrierEntity> barriers = target.level()
                .getEntitiesOfClass(DefenseBarrierEntity.class, new AABB(from, eyeTo).inflate(4.0));
        barriers.sort(Comparator.comparingDouble(x -> x.position().distanceToSqr(origin)));
        float amount = incomingAmount;

        for (DefenseBarrierEntity barrier : barriers) {
            if (!barrier.friendly(attacker != null ? attacker : direct)) {
                Optional<Vec3> contact = barrier.intersection(from, eyeTo);
                if (contact.isEmpty()) {
                    contact = barrier.intersection(from, centerTo);
                }

                if (contact.isPresent()) {
                    amount -= barrier.absorb(amount, contact.get());
                }

                if (amount <= 0.0F) {
                    break;
                }
            }
        }

        return Math.max(0.0F, amount);
    }
}
