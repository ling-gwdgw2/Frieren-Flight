// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.arcane;

import com.frierenflight.zoltraakcinematic.ZoltraakCinematicMod;
import com.frierenflight.zoltraakcinematic.arcane.logic.ArcaneCoreMath;
import com.frierenflight.zoltraakcinematic.registry.ModCinematicAttributes;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingKnockBackEvent;
import org.jspecify.annotations.Nullable;

import java.util.Collections;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Standalone MC 26.4 spell damage resolver handling the 5 custom {@link DamageType} keys,
 * global + school magic resistance attributes, ally/friendly-fire checks, and zero-knockback hit flags.
 */
public final class ArcaneDamageResolver {

    public static final ResourceKey<DamageType> ZOLTRAAK = key("zoltraak");
    public static final ResourceKey<DamageType> CORRUPTED_ZOLTRAAK = key("corrupted_zoltraak");
    public static final ResourceKey<DamageType> GARGANTUA = key("gargantua");
    public static final ResourceKey<DamageType> EXPLOSION = key("explosion");
    public static final ResourceKey<DamageType> MIRROR_MAGIC = key("mirror_magic");

    private static final Set<UUID> IGNORE_NEXT_KNOCKBACK = Collections.newSetFromMap(new ConcurrentHashMap<>());
    private static volatile boolean knockbackListenerRegistered = false;

    private ArcaneDamageResolver() {}

    private static ResourceKey<DamageType> key(String path) {
        return ResourceKey.create(Registries.DAMAGE_TYPE, Identifier.fromNamespaceAndPath(ZoltraakCinematicMod.MODID, path));
    }

    public static void registerEventHooks() {
        if (knockbackListenerRegistered) {
            return;
        }
        knockbackListenerRegistered = true;
        NeoForge.EVENT_BUS.addListener(ArcaneDamageResolver::onLivingKnockBack);
    }

    private static void onLivingKnockBack(LivingKnockBackEvent event) {
        LivingEntity entity = event.getEntity();
        if (entity != null && IGNORE_NEXT_KNOCKBACK.remove(entity.getUUID())) {
            event.setCanceled(true);
        }
    }

    public static void ignoreNextKnockback(@Nullable LivingEntity target) {
        if (target != null) {
            IGNORE_NEXT_KNOCKBACK.add(target.getUUID());
        }
    }

    public static void clearKnockbackFlag(@Nullable LivingEntity target) {
        if (target != null) {
            IGNORE_NEXT_KNOCKBACK.remove(target.getUUID());
        }
    }

    public static void clearAllKnockbackFlags() {
        IGNORE_NEXT_KNOCKBACK.clear();
    }

    public static DamageSource createDamageSource(
            Level level,
            ResourceKey<DamageType> damageTypeKey,
            @Nullable Entity directEntity,
            @Nullable Entity attacker
    ) {
        Registry<DamageType> registry = level.registryAccess().lookupOrThrow(Registries.DAMAGE_TYPE);
        Holder<DamageType> holder = registry.get(damageTypeKey)
                .map(ref -> (Holder<DamageType>) ref)
                .orElseGet(() -> registry.getOrThrow(DamageTypes.MAGIC));
        return new DamageSource(holder, directEntity, attacker);
    }

    public static DamageSource createSpellDamageSource(
            Level level,
            @Nullable ArcaneSpell spell,
            @Nullable Entity directEntity,
            @Nullable Entity attacker
    ) {
        ResourceKey<DamageType> key = resolveDamageTypeKey(spell);
        return createDamageSource(level, key, directEntity, attacker);
    }

    public static ResourceKey<DamageType> resolveDamageTypeKey(@Nullable ArcaneSpell spell) {
        if (spell == null) {
            return ZOLTRAAK;
        }
        String path = spell.getSpellId().getPath();
        if (path.contains("corrupted")) {
            return CORRUPTED_ZOLTRAAK;
        }
        if (path.contains("gargantua")) {
            return GARGANTUA;
        }
        if (path.contains("explosion")) {
            return EXPLOSION;
        }
        if (path.contains("mirror")) {
            return MIRROR_MAGIC;
        }
        ArcaneSchool school = spell.getSchool();
        return school != null ? school.defaultDamageType() : ZOLTRAAK;
    }

    /**
     * Computes incoming damage multiplier from target's global {@code SPELL_RESIST} and school resist attributes.
     */
    public static float getSchoolResistMultiplier(@Nullable LivingEntity target, @Nullable ArcaneSchool school) {
        if (target == null) {
            return 1.0f;
        }
        double globalResist = 1.0d;
        if (target.getAttributes().hasAttribute(ModCinematicAttributes.SPELL_RESIST)) {
            globalResist = target.getAttributeValue(ModCinematicAttributes.SPELL_RESIST);
        }
        double schoolResist = 1.0d;
        if (school != null) {
            Holder<Attribute> schoolResistAttr = school.magicResistAttribute();
            if (schoolResistAttr != null && target.getAttributes().hasAttribute(schoolResistAttr)) {
                schoolResist = target.getAttributeValue(schoolResistAttr);
            }
        }
        return ArcaneCoreMath.computeMagicResistMultiplier(globalResist, schoolResist);
    }

    /**
     * Friendly-fire guard checking self, scoreboard teams, owned/tamed mobs, and PvP rules.
     */
    public static boolean isFriendlyFireBetween(@Nullable Entity attacker, @Nullable Entity target) {
        if (attacker == null || target == null) {
            return false;
        }
        if (attacker == target) {
            return true;
        }
        if (attacker.isAlliedTo(target) || target.isAlliedTo(attacker)) {
            return true;
        }
        if (target instanceof TamableAnimal tamable && tamable.isTame()) {
            LivingEntity owner = tamable.getOwner();
            if (owner != null && (owner == attacker || owner.isAlliedTo(attacker))) {
                return true;
            }
        }
        if (target instanceof OwnableEntity ownable) {
            LivingEntity owner = ownable.getOwner();
            if (owner != null && (owner == attacker || owner.isAlliedTo(attacker))) {
                return true;
            }
        }
        if (attacker instanceof OwnableEntity ownable) {
            LivingEntity owner = ownable.getOwner();
            if (owner != null && (owner == target || owner.isAlliedTo(target))) {
                return true;
            }
        }
        if (attacker instanceof Player pAttacker && target instanceof Player pTarget) {
            return !pAttacker.canHarmPlayer(pTarget);
        }
        return false;
    }

    /**
     * Applies spell damage on the server through MC 26.4 {@link LivingEntity#hurtServer(ServerLevel, DamageSource, float)}
     * after applying school resistance and suppressing knockback cleanly.
     */
    public static boolean applySpellDamage(
            @Nullable LivingEntity target,
            float amount,
            @Nullable DamageSource source,
            @Nullable ArcaneSchool school
    ) {
        if (target == null || source == null || !Float.isFinite(amount) || amount <= 0.0f || target.isDeadOrDying()) {
            return false;
        }
        if (!(target.level() instanceof ServerLevel serverLevel)) {
            return false;
        }
        float finalAmount = amount;
        if (school != null) {
            finalAmount *= Math.max(0.0f, getSchoolResistMultiplier(target, school));
            if (finalAmount <= 0.0f) {
                return false;
            }
        }
        ignoreNextKnockback(target);
        try {
            return target.hurtServer(serverLevel, source, finalAmount);
        } finally {
            clearKnockbackFlag(target);
        }
    }
}
