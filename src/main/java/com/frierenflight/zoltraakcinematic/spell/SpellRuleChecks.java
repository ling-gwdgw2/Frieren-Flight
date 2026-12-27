// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.spell;

import com.frierenflight.zoltraakcinematic.config.ZoltraakCinematicConfig;
import com.frierenflight.zoltraakcinematic.entity.ExplosionMagicEntity;
import com.frierenflight.zoltraakcinematic.entity.GargantuaEntity;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

/**
 * Shared server-gameplay rule checks for dimension blacklists and per-dimension active Ultimate caps.
 *
 * Policy:
 * - Dimension blacklists apply strictly to non-Creative {@link Player} casters (Qual Boss & mobs are unaffected).
 * - Active Ultimate caps ({@code maxActiveGargantuasPerLevel}, {@code maxActiveExplosionsPerLevel}) apply to both
 *   Survival and Creative spell casters to prevent SMP entity spam.
 */
public final class SpellRuleChecks {
    private SpellRuleChecks() {}

    public static boolean canCastGeneralSpell(Level level, LivingEntity caster) {
        if (level == null || !(caster instanceof Player player) || player.isCreative()) {
            return true;
        }
        ResourceLocation dimId = level.dimension().location();
        if (ZoltraakCinematicConfig.isSpellDimensionDisabled(dimId)) {
            notifyDenied(player, Component.translatable("ui.zoltraak_cinematic.dimension_spell_disabled"));
            return false;
        }
        return true;
    }

    public static boolean canCastUltimateSpell(Level level, LivingEntity caster) {
        if (!canCastGeneralSpell(level, caster)) {
            return false;
        }
        if (level == null || !(caster instanceof Player player) || player.isCreative()) {
            return true;
        }
        ResourceLocation dimId = level.dimension().location();
        if (ZoltraakCinematicConfig.isUltimateDimensionDisabled(dimId)) {
            notifyDenied(player, Component.translatable("ui.zoltraak_cinematic.dimension_ultimate_disabled"));
            return false;
        }
        return true;
    }

    public static boolean canEnableFlight(Level level, LivingEntity caster) {
        if (level == null || !(caster instanceof Player player) || player.isCreative()) {
            return true;
        }
        ResourceLocation dimId = level.dimension().location();
        if (ZoltraakCinematicConfig.isFlightDimensionDisabled(dimId)) {
            notifyDenied(player, Component.translatable("ui.zoltraak_cinematic.dimension_flight_disabled"));
            return false;
        }
        if (ZoltraakCinematicConfig.isSpellDimensionDisabled(dimId)) {
            notifyDenied(player, Component.translatable("ui.zoltraak_cinematic.dimension_spell_disabled"));
            return false;
        }
        return true;
    }

    public static boolean isFlightDimensionRestricted(ServerPlayer player) {
        if (player == null || player.isCreative()) {
            return false;
        }
        ResourceLocation dimId = player.level().dimension().location();
        return ZoltraakCinematicConfig.isFlightDimensionDisabled(dimId)
                || ZoltraakCinematicConfig.isSpellDimensionDisabled(dimId);
    }

    public static boolean canSpawnGargantuaInLevel(Level level, LivingEntity caster) {
        int cap = ZoltraakCinematicConfig.getMaxActiveGargantuasPerLevel();
        if (cap <= 0 || !(level instanceof ServerLevel serverLevel)) {
            return true;
        }
        if (GargantuaEntity.countActiveInLevel(serverLevel) >= cap) {
            if (caster instanceof Player player) {
                notifyDenied(player, Component.translatable("ui.zoltraak_cinematic.limit_gargantua_reached", cap));
            }
            return false;
        }
        return true;
    }

    public static boolean canSpawnExplosionInLevel(Level level, LivingEntity caster) {
        int cap = ZoltraakCinematicConfig.getMaxActiveExplosionsPerLevel();
        if (cap <= 0 || !(level instanceof ServerLevel serverLevel)) {
            return true;
        }
        if (ExplosionMagicEntity.countActiveInLevel(serverLevel) >= cap) {
            if (caster instanceof Player player) {
                notifyDenied(player, Component.translatable("ui.zoltraak_cinematic.limit_explosion_reached", cap));
            }
            return false;
        }
        return true;
    }

    private static void notifyDenied(Player player, Component msg) {
        if (player instanceof ServerPlayer serverPlayer) {
            serverPlayer.displayClientMessage(msg.copy().withStyle(ChatFormatting.RED), true);
        }
    }

    /**
     * Pure-Java thread-safe per-dimension active entity ID tracker with automatic stale-ID pruning.
     * Shared across {@link DefenseBarrierEntity}, {@link GargantuaEntity}, and {@link ExplosionMagicEntity}
     * so chunk unloads ({@code UNLOADED_TO_CHUNK}) or canceled joins can never leak active caps or O(1) skips.
     */
    public static final class ActiveIdRegistry<K> {
        private final java.util.Map<K, java.util.Set<Integer>> byKey = new java.util.concurrent.ConcurrentHashMap<>();

        public void register(K key, int entityId) {
            if (key != null) {
                byKey.computeIfAbsent(key, k -> java.util.concurrent.ConcurrentHashMap.newKeySet()).add(entityId);
            }
        }

        public void unregister(K key, int entityId) {
            if (key == null) {
                return;
            }
            java.util.Set<Integer> ids = byKey.get(key);
            if (ids != null) {
                ids.remove(entityId);
                if (ids.isEmpty()) {
                    byKey.remove(key, ids);
                }
            }
        }

        public int countAlive(K key, java.util.function.IntPredicate isAlive) {
            if (key == null) {
                return 0;
            }
            java.util.Set<Integer> ids = byKey.get(key);
            if (ids == null || ids.isEmpty()) {
                return 0;
            }
            if (isAlive != null) {
                ids.removeIf(id -> !isAlive.test(id));
                if (ids.isEmpty()) {
                    byKey.remove(key, ids);
                    return 0;
                }
            }
            return ids.size();
        }

        public boolean hasAnyAlive(K key, java.util.function.IntPredicate isAlive) {
            return countAlive(key, isAlive) > 0;
        }

        public void clearKey(K key) {
            if (key != null) {
                byKey.remove(key);
            }
        }

        public void clearAll() {
            byKey.clear();
        }
    }
}
