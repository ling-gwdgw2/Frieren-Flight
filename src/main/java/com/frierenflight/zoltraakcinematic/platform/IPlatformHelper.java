// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.platform;

import io.redspace.ironsspellbooks.api.magic.MagicData;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.UUID;

/**
 * Service Provider Interface (SPI) for loader- and version-independent operations.
 * Implemented separately for Forge (1.20.1) and NeoForge (1.21.1).
 */
public interface IPlatformHelper {

    /**
     * @return Platform identifier (e.g., "NeoForge 1.21.1" or "Forge 1.20.1")
     */
    String getPlatformName();

    /**
     * @return True if the physical environment is Client
     */
    boolean isClient();

    /**
     * @return True if the given mod id is loaded in the current runtime
     */
    boolean isModLoaded(String modId);

    /**
     * Extracts parent entity if entity is a multipart entity part.
     * Handles net.neoforged.neoforge.entity.PartEntity vs net.minecraftforge.entity.PartEntity.
     */
    Entity getPartParent(Entity entity);

    /**
     * Sends a Defense Cast packet to the server.
     */
    void sendDefenseCastToServer(int mode);

    /**
     * Sends a Flight Toggle packet to the server.
     */
    void sendFlightToggleToServer();

    /**
     * Sends a Convergent Zoltraak stance action ({@code 0 = FIRE}, {@code 1 = RELEASE}, {@code 2 = HEARTBEAT}) to the server.
     */
    void sendZoltraakChargeAction(int action);

    /**
     * Returns {@code true} if {@code stack} is an Iron's Spells casting implement (staff / wand / casting item)
     * across both NeoForge 1.21.1 ({@code ComponentRegistry.CASTING_IMPLEMENT} + {@code CastingItem})
     * and Forge 1.20.1 ({@code CastingItem}).
     */
    boolean isCastingImplement(ItemStack stack);

    /**
     * Synchronizes mana data to a specific player.
     */
    void syncPlayerMana(ServerPlayer player, MagicData magicData);

    /**
     * Synchronizes authoritative gameplay balance config values to a single player.
     */
    void syncServerConfig(ServerPlayer player);

    /**
     * Synchronizes authoritative gameplay balance config values to all connected players on the server.
     */
    void syncServerConfigToAll(@Nullable MinecraftServer server);

    /**
     * Attaches weapon attribute modifiers to Frieren's Staff item properties.
     */
    Item.Properties applyStaffAttributes(Item.Properties properties);

    /**
     * Checks whether a spell cast by {@code caster} is allowed to break/modify {@code pos}
     * under vanilla spawn protection, mobGriefing, and third-party claim/protection mods.
     */
    boolean canSpellBreakBlock(ServerLevel level, BlockPos pos, BlockState state, @Nullable LivingEntity caster);

    /**
     * Filters candidate crater/scorch block positions through loader explosion events
     * ({@code ExplosionEvent.Start} / {@code ExplosionEvent.Detonate}) and spawn protection so
     * claim mods (FTB Chunks, Cadmus, Flan, OPAC, WorldGuard) can strip protected blocks in batch.
     */
    List<BlockPos> filterExplosionAffectedBlocks(ServerLevel level, Entity explosionEntity,
                                                 @Nullable LivingEntity caster, Vec3 center,
                                                 float radius, List<BlockPos> candidateBlocks);

    /**
     * Creates a damageable, PvP-capable FakePlayer subclass for the live-server QA harness,
     * capturing chat/action-bar messages without requiring a real client connection.
     */
    SelfTestPlayerHandle createSelfTestPlayer(ServerLevel level, UUID id, String name);

    /**
     * Returns the server's recent tick durations in nanoseconds ({@code server.getTickTimesNanos()} on 1.21.1,
     * {@code server.tickTimes} on 1.20.1).
     */
    long[] getServerTickTimesNanos(@Nullable MinecraftServer server);

    /**
     * Checks whether a non-empty loot table with the given ID is loaded in the server's datapack registries.
     */
    boolean hasLootTable(MinecraftServer server, ResourceLocation id);

    /**
     * Returns a copy of the loaded recipe's result stack for the given recipe ID, or {@link ItemStack#EMPTY} if absent.
     */
    ItemStack getRecipeResult(MinecraftServer server, ResourceLocation id);

    /**
     * Returns {@code true} if two stacks share the same item and components/NBT so they can stack together
     * ({@code ItemStack.isSameItemSameComponents} on 1.21.1, {@code ItemStack.isSameItemSameTags} on 1.20.1).
     */
    boolean canStacksMerge(ItemStack a, ItemStack b);

    /**
     * Returns {@code true} if the given entity is a loader {@code FakePlayer}.
     */
    boolean isFakePlayer(@Nullable Entity entity);

    /**
     * Returns {@code true} if the given entity currently has the specified item equipped in any Curios slot.
     * Loader-isolated because NeoForge Curios returns {@code Optional} while Forge 1.20.1 returns {@code LazyOptional}.
     */
    boolean hasEquippedCurio(@Nullable LivingEntity entity, @Nullable Item item);

    /**
     * Places {@code stack} into slot index 0 of the named Curios slot handler (e.g. {@code "necklace"} or {@code "charm"})
     * for live-server QA verification.
     */
    boolean tryEquipCurioForTest(@Nullable LivingEntity entity, String slotId, ItemStack stack);

    /**
     * Assigns a loot table to a placed container BlockEntity (chest/barrel) during worldgen
     * ({@code ResourceKey<LootTable>} on 1.21.1, {@code ResourceLocation} on 1.20.1).
     */
    void setContainerLootTable(net.minecraft.world.level.WorldGenLevel level,
                               net.minecraft.util.RandomSource random,
                               BlockPos pos,
                               ResourceLocation lootTableId);

    /**
     * Returns {@code true} if {@code player} currently has creative-style flight granted by an
     * external platform attribute (e.g. {@code NeoForgeMod.CREATIVE_FLIGHT} on NeoForge 1.21.1).
     */
    default boolean hasExternalCreativeFlight(@Nullable ServerPlayer player) {
        return false;
    }
}

