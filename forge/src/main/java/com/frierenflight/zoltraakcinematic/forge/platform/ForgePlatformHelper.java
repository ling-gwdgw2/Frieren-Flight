// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.forge.platform;

import com.frierenflight.zoltraakcinematic.config.ZoltraakCinematicConfig;
import com.frierenflight.zoltraakcinematic.forge.network.ForgeDefenseCastPacket;
import com.frierenflight.zoltraakcinematic.forge.network.ForgeFlightTogglePacket;
import com.frierenflight.zoltraakcinematic.forge.network.ForgeNetworkHandler;
import com.frierenflight.zoltraakcinematic.forge.network.ForgeServerConfigSyncPacket;
import com.frierenflight.zoltraakcinematic.forge.network.ForgeZoltraakChargeActionPacket;
import com.frierenflight.zoltraakcinematic.platform.IPlatformHelper;
import com.frierenflight.zoltraakcinematic.platform.SelfTestPlayerHandle;
import com.mojang.authlib.GameProfile;
import io.redspace.ironsspellbooks.api.magic.MagicData;
import io.redspace.ironsspellbooks.network.SyncManaPacket;
import io.redspace.ironsspellbooks.setup.Messages;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.entity.PartEntity;
import net.minecraftforge.event.ForgeEventFactory;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.loading.FMLEnvironment;
import net.minecraftforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

public class ForgePlatformHelper implements IPlatformHelper {

    @Override
    public String getPlatformName() {
        return "Forge 1.20.1";
    }

    @Override
    public boolean isClient() {
        return FMLEnvironment.dist.isClient();
    }

    @Override
    public boolean isModLoaded(String modId) {
        return ModList.get().isLoaded(modId);
    }

    @Override
    public Entity getPartParent(Entity entity) {
        if (entity instanceof PartEntity<?> part) {
            return part.getParent();
        }
        return null;
    }

    @Override
    public void sendDefenseCastToServer(int mode) {
        ForgeNetworkHandler.CHANNEL.sendToServer(new ForgeDefenseCastPacket(mode));
    }

    @Override
    public void sendFlightToggleToServer() {
        ForgeNetworkHandler.CHANNEL.sendToServer(new ForgeFlightTogglePacket());
    }

    @Override
    public void sendZoltraakChargeAction(int action) {
        ForgeNetworkHandler.CHANNEL.sendToServer(new ForgeZoltraakChargeActionPacket(action));
    }

    @Override
    public boolean isCastingImplement(ItemStack stack) {
        return stack != null && !stack.isEmpty()
                && stack.getItem() instanceof io.redspace.ironsspellbooks.item.CastingItem;
    }

    @Override
    public void syncPlayerMana(ServerPlayer player, MagicData magicData) {
        if (player == null || player.connection == null || player instanceof FakePlayer) {
            return;
        }
        Messages.sendToPlayer(new SyncManaPacket(magicData), player);
    }

    @Override
    public void syncServerConfig(ServerPlayer player) {
        if (player == null || player.connection == null || player instanceof FakePlayer) {
            return;
        }
        ForgeNetworkHandler.CHANNEL.send(
                PacketDistributor.PLAYER.with(() -> player),
                new ForgeServerConfigSyncPacket(ZoltraakCinematicConfig.captureSnapshot())
        );
    }

    @Override
    public void syncServerConfigToAll(@Nullable MinecraftServer server) {
        if (server == null || server.getPlayerList() == null) {
            return;
        }
        ForgeServerConfigSyncPacket packet = new ForgeServerConfigSyncPacket(ZoltraakCinematicConfig.captureSnapshot());
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            if (player != null && player.connection != null && !(player instanceof FakePlayer)) {
                ForgeNetworkHandler.CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), packet);
            }
        }
    }

    @Override
    public Item.Properties applyStaffAttributes(Item.Properties properties) {
        // In Forge 1.20.1, Item.Properties does not take attributes;
        // StaffItem assigns attributes in its own constructor / getDefaultAttributeModifiers.
        return properties;
    }

    private static boolean isInsideVanillaSpawnProtection(ServerLevel level, BlockPos pos) {
        MinecraftServer server = level.getServer();
        if (server == null || level.dimension() != Level.OVERWORLD) {
            return false;
        }
        int spawnRadius = server.getSpawnProtectionRadius();
        if (spawnRadius <= 0 || server.getPlayerList().getOps().isEmpty()) {
            return false;
        }
        BlockPos spawn = level.getSharedSpawnPos();
        int dx = Math.abs(pos.getX() - spawn.getX());
        int dz = Math.abs(pos.getZ() - spawn.getZ());
        return Math.max(dx, dz) <= spawnRadius;
    }

    @Override
    public boolean canSpellBreakBlock(ServerLevel level, BlockPos pos, BlockState state, @Nullable LivingEntity caster) {
        if (caster instanceof ServerPlayer player) {
            if (!level.mayInteract(player, pos)) {
                return false;
            }
            BlockEvent.BreakEvent event = new BlockEvent.BreakEvent(level, pos, state, player);
            MinecraftForge.EVENT_BUS.post(event);
            return !event.isCanceled();
        }
        if (caster != null) {
            return ForgeEventFactory.getMobGriefingEvent(level, caster) && ForgeEventFactory.onEntityDestroyBlock(caster, pos, state);
        }
        return level.getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING)
                && !isInsideVanillaSpawnProtection(level, pos);
    }

    @Override
    public List<BlockPos> filterExplosionAffectedBlocks(ServerLevel level, Entity explosionEntity,
                                                        @Nullable LivingEntity caster, Vec3 center,
                                                        float radius, List<BlockPos> candidateBlocks) {
        if (candidateBlocks == null || candidateBlocks.isEmpty()) {
            return Collections.emptyList();
        }
        if (caster == null && !level.getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING)) {
            return Collections.emptyList();
        }
        if (caster != null && !(caster instanceof Player) && !ForgeEventFactory.getMobGriefingEvent(level, caster)) {
            return Collections.emptyList();
        }
        Entity source = (caster != null) ? caster : explosionEntity;
        List<BlockPos> mutableBlocks = new ArrayList<>(candidateBlocks);
        Explosion explosion = new Explosion(
                level, source,
                center.x, center.y, center.z,
                radius, false, Explosion.BlockInteraction.DESTROY,
                mutableBlocks
        );
        if (ForgeEventFactory.onExplosionStart(level, explosion)) {
            return Collections.emptyList();
        }
        ForgeEventFactory.onExplosionDetonate(level, explosion, new ArrayList<>(), (double) radius * 2.0d);
        List<BlockPos> allowed = explosion.getToBlow();
        if (caster instanceof ServerPlayer player) {
            allowed.removeIf(pos -> !level.mayInteract(player, pos));
        } else if (caster == null) {
            allowed.removeIf(pos -> isInsideVanillaSpawnProtection(level, pos));
        }
        return allowed;
    }

    @Override
    public SelfTestPlayerHandle createSelfTestPlayer(ServerLevel level, UUID id, String name) {
        List<Component> captured = new ArrayList<>();
        QaFakePlayer fp = new QaFakePlayer(level, new GameProfile(id, name), captured);
        return new SelfTestPlayerHandle(fp, captured, fp::setQaCreative);
    }

    @Override
    public long[] getServerTickTimesNanos(@Nullable MinecraftServer server) {
        return server != null ? server.tickTimes : new long[0];
    }

    @Override
    public boolean hasLootTable(MinecraftServer server, ResourceLocation id) {
        if (server == null || id == null) {
            return false;
        }
        LootTable table = server.getLootData().getLootTable(id);
        return table != null && table != LootTable.EMPTY;
    }

    @Override
    public ItemStack getRecipeResult(MinecraftServer server, ResourceLocation id) {
        if (server == null || id == null) {
            return ItemStack.EMPTY;
        }
        return server.getRecipeManager().byKey(id)
                .map(recipe -> recipe.getResultItem(server.registryAccess()).copy())
                .orElse(ItemStack.EMPTY);
    }

    @Override
    public boolean canStacksMerge(ItemStack a, ItemStack b) {
        return ItemStack.isSameItemSameTags(a, b);
    }

    @Override
    public boolean isFakePlayer(@Nullable Entity entity) {
        return entity instanceof FakePlayer;
    }

    @Override
    public boolean hasEquippedCurio(@Nullable LivingEntity entity, @Nullable Item item) {
        if (entity == null || item == null || !isModLoaded("curios")) {
            return false;
        }
        try {
            return top.theillusivec4.curios.api.CuriosApi.getCuriosInventory(entity)
                    .map(inv -> inv.findFirstCurio(stack -> stack != null && stack.is(item)).isPresent())
                    .orElse(false);
        } catch (Throwable ignored) {
            return false;
        }
    }

    @Override
    public boolean tryEquipCurioForTest(@Nullable LivingEntity entity, String slotId, ItemStack stack) {
        if (entity == null || slotId == null || slotId.isBlank() || stack == null || !isModLoaded("curios")) {
            return false;
        }
        try {
            return top.theillusivec4.curios.api.CuriosApi.getCuriosInventory(entity)
                    .map(inv -> inv.getStacksHandler(slotId)
                            .map(handler -> {
                                if (handler.getStacks().getSlots() <= 0) {
                                    return false;
                                }
                                handler.getStacks().setStackInSlot(0, stack.copy());
                                return true;
                            })
                            .orElse(false))
                    .orElse(false);
        } catch (Throwable ignored) {
            return false;
        }
    }

    @Override
    public void setContainerLootTable(net.minecraft.world.level.WorldGenLevel level,
                                      net.minecraft.util.RandomSource random,
                                      BlockPos pos,
                                      ResourceLocation lootTableId) {
        net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity.setLootTable(level, random, pos, lootTableId);
    }

    private static final class QaFakePlayer extends FakePlayer {
        private static final java.lang.reflect.Field SPAWN_INVULN_FIELD = resolveSpawnInvulnField();
        private static volatile boolean loggedReflectionWarning = false;

        private final List<Component> capturedMessages;
        private boolean qaCreative = false;

        private QaFakePlayer(ServerLevel level, GameProfile profile, List<Component> capturedMessages) {
            super(level, profile);
            this.capturedMessages = capturedMessages;
            clearSpawnInvulnerableTime(this);
        }

        private static java.lang.reflect.Field resolveSpawnInvulnField() {
            for (String fieldName : new String[]{"f_8921_", "spawnInvulnerableTime"}) {
                try {
                    java.lang.reflect.Field f = ServerPlayer.class.getDeclaredField(fieldName);
                    f.setAccessible(true);
                    return f;
                } catch (ReflectiveOperationException ignored) {
                }
            }
            return null;
        }

        private static void clearSpawnInvulnerableTime(ServerPlayer player) {
            if (SPAWN_INVULN_FIELD != null) {
                try {
                    SPAWN_INVULN_FIELD.setInt(player, 0);
                    return;
                } catch (ReflectiveOperationException ignored) {
                }
            }
            if (!loggedReflectionWarning) {
                loggedReflectionWarning = true;
                System.err.println("[ZoltraakCinematic] Failed to clear ServerPlayer.spawnInvulnerableTime on QaFakePlayer");
            }
        }

        private void setQaCreative(boolean creative) {
            this.qaCreative = creative;
        }

        @Override
        public boolean isInvulnerableTo(DamageSource source) {
            return false;
        }

        @Override
        public boolean canHarmPlayer(Player other) {
            return true;
        }

        @Override
        public boolean isCreative() {
            return this.qaCreative;
        }

        @Override
        public boolean isSpectator() {
            return false;
        }

        @Override
        public void onUpdateAbilities() {
            // No-op in headless QA harness
        }

        @Override
        public void displayClientMessage(Component message, boolean actionBar) {
            if (message != null) {
                this.capturedMessages.add(message);
            }
        }

        @Override
        public void sendSystemMessage(Component message) {
            if (message != null) {
                this.capturedMessages.add(message);
            }
        }
    }
}

