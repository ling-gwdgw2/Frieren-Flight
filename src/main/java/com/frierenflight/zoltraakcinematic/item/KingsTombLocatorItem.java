// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.item;

import com.frierenflight.zoltraakcinematic.config.ZoltraakCinematicConfig;
import com.frierenflight.zoltraakcinematic.logic.KingsTombLayout;
import com.frierenflight.zoltraakcinematic.registry.ModCinematicSounds;
import com.frierenflight.zoltraakcinematic.registry.ModCinematicTags;
import com.frierenflight.zoltraakcinematic.worldgen.UniqueRingPlacement;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.structure.StructureSet;

import java.util.List;

/**
 * King's Tomb Divining Mirror ({@code kings_tomb_locator}): Tier 2 -> 2.5 exploration relic
 * that locates the single unique <b>Ruins of the King's Tomb</b> in the Overworld in O(1) time.
 */
public class KingsTombLocatorItem extends Item {

    private static final int COOLDOWN_TICKS = 80; // 4.0s

    public KingsTombLocatorItem() {
        super(new Item.Properties().stacksTo(1).rarity(Rarity.EPIC).fireResistant());
    }

    static BlockPos resolveTarget(ServerLevel serverLevel, Player player) {
        // Pre-warm/resolve the land-seeking unique chunk first so findNearestMapStructure hits in O(1)
        // on r=0, while radius=3 guarantees full 5x5 residue coverage even if uncached.
        var generatorState = serverLevel.getChunkSource().getGeneratorState();
        UniqueRingPlacement matchedPlacement = null;
        for (Holder<StructureSet> holder : generatorState.possibleStructureSets()) {
            StructureSet set = holder.value();
            if (set.placement() instanceof UniqueRingPlacement urp
                    && set.structures().stream().anyMatch(e -> e.structure().is(ModCinematicTags.Structures.KINGS_TOMB))) {
                matchedPlacement = urp;
                urp.resolveUniqueChunk(generatorState);
                break;
            }
        }
        BlockPos target = serverLevel.findNearestMapStructure(
                ModCinematicTags.Structures.KINGS_TOMB, player.blockPosition(), 3, false);
        if (target != null) {
            return target;
        }
        if (matchedPlacement != null) {
            ChunkPos cp = matchedPlacement.resolveUniqueChunk(generatorState);
            return new BlockPos(cp.getMiddleBlockX(), player.getBlockY(), cp.getMiddleBlockZ());
        }
        KingsTombLayout.ChunkCoord cc = KingsTombLayout.computeUniqueTombChunk(
                serverLevel.getSeed(),
                ZoltraakCinematicConfig.getKingsTombMinSpawnDistance(),
                ZoltraakCinematicConfig.getKingsTombMaxSpawnDistance(),
                KingsTombLayout.DEFAULT_PLACEMENT_SALT
        );
        return new BlockPos(cc.chunkX() * 16 + 8, player.getBlockY(), cc.chunkZ() * 16 + 8);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (level.isClientSide()) {
            return InteractionResultHolder.success(stack);
        }
        if (!(level instanceof ServerLevel serverLevel)) {
            return InteractionResultHolder.pass(stack);
        }
        if (serverLevel.dimension() != Level.OVERWORLD) {
            player.displayClientMessage(Component.translatable("message.zoltraak_cinematic.kings_tomb_wrong_dim"), true);
            return InteractionResultHolder.fail(stack);
        }

        BlockPos target = resolveTarget(serverLevel, player);

        int dist = KingsTombLayout.horizontalDistance(
                player.getBlockX(), player.getBlockZ(), target.getX(), target.getZ());
        String dir = KingsTombLayout.compassDirection(
                target.getX() - player.getX(), target.getZ() - player.getZ());

        player.displayClientMessage(
                Component.translatable("message.zoltraak_cinematic.kings_tomb_locator_result", dist, dir), true);
        serverLevel.playSound(null, player.blockPosition(),
                ModCinematicSounds.SPIEGEL_BLINDSPOT_CHIME.get(), SoundSource.PLAYERS, 1.2f, 1.35f);

        double dx = target.getX() - player.getX();
        double dz = target.getZ() - player.getZ();
        double len = Math.max(1.0d, Math.hypot(dx, dz));
        double ux = dx / len;
        double uz = dz / len;
        double sx = player.getX();
        double sy = player.getEyeY() - 0.15d;
        double sz = player.getZ();
        for (int i = 1; i <= 10; i++) {
            double t = i * 0.65d;
            serverLevel.sendParticles(ParticleTypes.END_ROD, sx + ux * t, sy + 0.05d * i, sz + uz * t, 1, 0.03, 0.03, 0.03, 0.01);
        }

        player.getCooldowns().addCooldown(this, COOLDOWN_TICKS);
        return InteractionResultHolder.success(stack);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("item.zoltraak_cinematic.kings_tomb_locator.desc")
                .withStyle(ChatFormatting.ITALIC, ChatFormatting.GRAY));
        tooltip.add(Component.translatable("item.zoltraak_cinematic.kings_tomb_locator.usage")
                .withStyle(ChatFormatting.AQUA));
    }
}
