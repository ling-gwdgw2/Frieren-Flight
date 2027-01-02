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
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.structure.StructureSet;

import java.util.function.Consumer;

/**
 * King's Tomb Divining Mirror ({@code kings_tomb_locator}): Tier 2 -> 2.5 exploration relic
 * that locates the single unique <b>Ruins of the King's Tomb</b> in the Overworld in O(1) time.
 */
public class KingsTombLocatorItem extends Item {

    private static final int COOLDOWN_TICKS = 80; // 4.0s

    public KingsTombLocatorItem(Item.Properties properties) {
        super(properties.stacksTo(1).rarity(Rarity.EPIC).fireResistant());
    }

    static BlockPos resolveTarget(ServerLevel serverLevel, Player player) {
        // Radius 1 (NOT 256!): UniqueRingPlacement.getPotentialStructureChunk always returns the
        // unique chunk at r=0 immediately; radius=256 would trigger 263,169 checks if disabled by datapack.
        BlockPos target = serverLevel.findNearestMapStructure(
                ModCinematicTags.KINGS_TOMB_STRUCTURE, player.blockPosition(), 1, false);
        if (target != null) {
            return target;
        }
        // Fallback: read exact UniqueRingPlacement params (min, max, salt) from the active structure set
        for (Holder<StructureSet> holder : serverLevel.getChunkSource().getGeneratorState().possibleStructureSets()) {
            StructureSet set = holder.value();
            if (set.placement() instanceof UniqueRingPlacement urp) {
                boolean matches = set.structures().stream()
                        .anyMatch(e -> e.structure().is(ModCinematicTags.KINGS_TOMB_STRUCTURE));
                if (matches) {
                    ChunkPos cp = urp.computeUniqueChunk(serverLevel.getSeed());
                    return new BlockPos(cp.getMiddleBlockX(), player.getBlockY(), cp.getMiddleBlockZ());
                }
            }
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
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (level.isClientSide()) {
            return InteractionResult.SUCCESS;
        }
        if (!(level instanceof ServerLevel serverLevel)) {
            return InteractionResult.PASS;
        }
        if (serverLevel.dimension() != Level.OVERWORLD) {
            player.sendOverlayMessage(Component.translatable("message.zoltraak_cinematic.kings_tomb_wrong_dim"));
            return InteractionResult.FAIL;
        }

        BlockPos target = resolveTarget(serverLevel, player);

        int dist = KingsTombLayout.horizontalDistance(
                player.getBlockX(), player.getBlockZ(), target.getX(), target.getZ());
        String dir = KingsTombLayout.compassDirection(
                target.getX() - player.getX(), target.getZ() - player.getZ());

        player.sendOverlayMessage(
                Component.translatable("message.zoltraak_cinematic.kings_tomb_locator_result", dist, dir));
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

        player.getCooldowns().addCooldown(stack, COOLDOWN_TICKS);
        return InteractionResult.SUCCESS;
    }

    @Override
    @SuppressWarnings("deprecation")
    public void appendHoverText(
            ItemStack stack,
            TooltipContext context,
            TooltipDisplay tooltipDisplay,
            Consumer<Component> tooltipAdder,
            TooltipFlag flag
    ) {
        super.appendHoverText(stack, context, tooltipDisplay, tooltipAdder, flag);
        tooltipAdder.accept(Component.translatable("item.zoltraak_cinematic.kings_tomb_locator.desc")
                .withStyle(ChatFormatting.ITALIC, ChatFormatting.GRAY));
        tooltipAdder.accept(Component.translatable("item.zoltraak_cinematic.kings_tomb_locator.usage")
                .withStyle(ChatFormatting.AQUA));
    }
}
