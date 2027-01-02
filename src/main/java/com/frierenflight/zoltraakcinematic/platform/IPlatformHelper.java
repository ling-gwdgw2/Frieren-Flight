// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.platform;

import com.frierenflight.zoltraakcinematic.arcane.data.ArcanePlayerData;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.UUID;

/**
 * Service Provider Interface (SPI) isolating NeoForge 26.4 platform operations (networking,
 * FakePlayer QA harness, protection/explosion filtering, relic lookup, recipes, and loot).
 */
public interface IPlatformHelper {

    String getPlatformName();

    boolean isClient();

    boolean isModLoaded(String modId);

    @Nullable
    Entity getPartParent(@Nullable Entity entity);

    void sendArcaneCastAction(int action, @Nullable Identifier spellId, int slotIndex);

    void sendDefenseCastToServer(int mode);

    void sendFlightToggleToServer();

    void sendZoltraakChargeAction(int action);

    boolean isCastingImplement(@Nullable ItemStack stack);

    void syncPlayerMana(ServerPlayer player, ArcanePlayerData arcaneData);

    void syncServerConfig(ServerPlayer player);

    void syncServerConfigToAll(@Nullable MinecraftServer server);

    Item.Properties applyStaffAttributes(Item.Properties properties);

    boolean canSpellBreakBlock(ServerLevel level, BlockPos pos, BlockState state, @Nullable LivingEntity caster);

    List<BlockPos> filterExplosionAffectedBlocks(
            ServerLevel level,
            Entity explosionEntity,
            @Nullable LivingEntity caster,
            Vec3 center,
            float radius,
            List<BlockPos> candidateBlocks
    );

    SelfTestPlayerHandle createSelfTestPlayer(ServerLevel level, UUID id, String name);

    long[] getServerTickTimesNanos(@Nullable MinecraftServer server);

    boolean hasLootTable(MinecraftServer server, Identifier id);

    ItemStack getRecipeResult(MinecraftServer server, Identifier id);

    boolean canStacksMerge(ItemStack a, ItemStack b);

    boolean isFakePlayer(@Nullable Entity entity);

    boolean hasEquippedCurio(@Nullable LivingEntity entity, @Nullable Item item);

    boolean tryEquipCurioForTest(@Nullable LivingEntity entity, String slotId, ItemStack stack);

    void setContainerLootTable(WorldGenLevel level, RandomSource random, BlockPos pos, Identifier lootTableId);
}
