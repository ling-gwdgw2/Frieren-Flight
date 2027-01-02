// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.spell;

import com.frierenflight.zoltraakcinematic.config.ZoltraakCinematicConfig;
import com.frierenflight.zoltraakcinematic.config.ZoltraakCommonConfigSpec;
import com.frierenflight.zoltraakcinematic.entity.ExplosionMagicEntity;
import com.frierenflight.zoltraakcinematic.entity.GargantuaEntity;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.IntPredicate;

/**
 * Shared server-gameplay rule checks for dimension blacklists and per-dimension active Ultimate caps.
 *
 * <p>Policy:
 * <ul>
 *   <li>Dimension blacklists apply strictly to non-Creative {@link Player} casters (Qual Boss &amp; mobs are unaffected).</li>
 *   <li>Active Ultimate caps ({@code maxActiveGargantuasPerLevel}, {@code maxActiveExplosionsPerLevel}) apply to both
 *       Survival and Creative spell casters to prevent SMP entity spam.</li>
 * </ul>
 */
public final class SpellRuleChecks {
    private SpellRuleChecks() {}

    public static boolean canCastGeneralSpell(Level level, LivingEntity caster) {
        if (level == null || !(caster instanceof Player player) || player.isCreative()) {
            return true;
        }
        Identifier dimId = level.dimension().identifier();
        if (ZoltraakCommonConfigSpec.isSpellDimensionDisabled(dimId)
                || ZoltraakCinematicConfig.isSpellDimensionDisabled(dimId.toString())) {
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
        Identifier dimId = level.dimension().identifier();
        if (ZoltraakCommonConfigSpec.isUltimateDimensionDisabled(dimId)
                || ZoltraakCinematicConfig.isUltimateDimensionDisabled(dimId.toString())) {
            notifyDenied(player, Component.translatable("ui.zoltraak_cinematic.dimension_ultimate_disabled"));
            return false;
        }
        return true;
    }

    public static boolean canEnableFlight(Level level, LivingEntity caster) {
        if (level == null || !(caster instanceof Player player) || player.isCreative()) {
            return true;
        }
        Identifier dimId = level.dimension().identifier();
        if (ZoltraakCommonConfigSpec.isFlightDimensionDisabled(dimId)
                || ZoltraakCinematicConfig.isFlightDimensionDisabled(dimId.toString())) {
            notifyDenied(player, Component.translatable("ui.zoltraak_cinematic.dimension_flight_disabled"));
            return false;
        }
        if (ZoltraakCommonConfigSpec.isSpellDimensionDisabled(dimId)
                || ZoltraakCinematicConfig.isSpellDimensionDisabled(dimId.toString())) {
            notifyDenied(player, Component.translatable("ui.zoltraak_cinematic.dimension_spell_disabled"));
            return false;
        }
        return true;
    }

    public static boolean isFlightDimensionRestricted(ServerPlayer player) {
        if (player == null || player.isCreative()) {
            return false;
        }
        Identifier dimId = player.level().dimension().identifier();
        return ZoltraakCommonConfigSpec.isFlightDimensionDisabled(dimId)
                || ZoltraakCommonConfigSpec.isSpellDimensionDisabled(dimId)
                || ZoltraakCinematicConfig.isFlightDimensionDisabled(dimId.toString())
                || ZoltraakCinematicConfig.isSpellDimensionDisabled(dimId.toString());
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
            serverPlayer.sendOverlayMessage(msg.copy().withStyle(ChatFormatting.RED));
        }
    }

    /**
     * Thread-safe per-dimension active entity ID tracker with automatic stale-ID pruning.
     * Retained as a compatibility wrapper alongside {@link com.frierenflight.zoltraakcinematic.logic.ActiveIdRegistry}.
     */
    public static final class ActiveIdRegistry<K> {
        private final Map<K, Set<Integer>> byKey = new ConcurrentHashMap<>();

        public void register(K key, int entityId) {
            if (key != null) {
                byKey.computeIfAbsent(key, k -> ConcurrentHashMap.newKeySet()).add(entityId);
            }
        }

        public void unregister(K key, int entityId) {
            if (key == null) {
                return;
            }
            Set<Integer> ids = byKey.get(key);
            if (ids != null) {
                ids.remove(entityId);
                if (ids.isEmpty()) {
                    byKey.remove(key, ids);
                }
            }
        }

        public int countAlive(K key, IntPredicate isAlive) {
            if (key == null) {
                return 0;
            }
            Set<Integer> ids = byKey.get(key);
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

        public boolean hasAnyAlive(K key, IntPredicate isAlive) {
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
