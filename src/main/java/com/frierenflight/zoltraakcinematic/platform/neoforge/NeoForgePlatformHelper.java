// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.platform.neoforge;

import com.frierenflight.zoltraakcinematic.ZoltraakCinematicMod;
import com.frierenflight.zoltraakcinematic.config.ZoltraakCinematicConfig;
import com.frierenflight.zoltraakcinematic.network.DefenseCastPayload;
import com.frierenflight.zoltraakcinematic.network.FlightTogglePayload;
import com.frierenflight.zoltraakcinematic.network.ServerConfigSyncPayload;
import com.frierenflight.zoltraakcinematic.network.ZoltraakChargeActionPayload;
import com.frierenflight.zoltraakcinematic.platform.IPlatformHelper;
import com.frierenflight.zoltraakcinematic.platform.SelfTestPlayerHandle;
import com.mojang.authlib.GameProfile;
import io.redspace.ironsspellbooks.api.magic.MagicData;
import io.redspace.ironsspellbooks.api.registry.AttributeRegistry;
import io.redspace.ironsspellbooks.item.weapons.StaffItem;
import io.redspace.ironsspellbooks.network.SyncManaPacket;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.ModList;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.entity.PartEntity;
import net.neoforged.neoforge.event.EventHooks;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

public class NeoForgePlatformHelper implements IPlatformHelper {

    @Override
    public String getPlatformName() {
        return "NeoForge 1.21.1";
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
        PacketDistributor.sendToServer(new DefenseCastPayload(mode));
    }

    @Override
    public void sendFlightToggleToServer() {
        PacketDistributor.sendToServer(new FlightTogglePayload());
    }

    @Override
    public void sendZoltraakChargeAction(int action) {
        PacketDistributor.sendToServer(new ZoltraakChargeActionPayload(action));
    }

    @Override
    public boolean isCastingImplement(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return false;
        }
        return stack.getItem() instanceof io.redspace.ironsspellbooks.item.CastingItem
                || stack.has(io.redspace.ironsspellbooks.registries.ComponentRegistry.CASTING_IMPLEMENT);
    }

    @Override
    public void syncPlayerMana(ServerPlayer player, MagicData magicData) {
        if (player == null || player.connection == null || player instanceof FakePlayer) {
            return;
        }
        PacketDistributor.sendToPlayer(player, new SyncManaPacket(magicData));
    }

    @Override
    public void syncServerConfig(ServerPlayer player) {
        if (player == null || player.connection == null || player instanceof FakePlayer) {
            return;
        }
        PacketDistributor.sendToPlayer(player, new ServerConfigSyncPayload(ZoltraakCinematicConfig.captureSnapshot()));
    }

    @Override
    public void syncServerConfigToAll(@Nullable MinecraftServer server) {
        if (server == null || server.getPlayerList() == null) {
            return;
        }
        ServerConfigSyncPayload payload = new ServerConfigSyncPayload(ZoltraakCinematicConfig.captureSnapshot());
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            if (player != null && player.connection != null && !(player instanceof FakePlayer)) {
                PacketDistributor.sendToPlayer(player, payload);
            }
        }
    }

    private record StaffModCache(double castSpeed, double manaRegen, ItemAttributeModifiers modifiers) {}
    private static volatile StaffModCache staffModCache;

    @Override
    public Item.Properties applyStaffAttributes(Item.Properties properties) {
        // Leave DataComponents.ATTRIBUTE_MODIFIERS empty on default properties so
        // FrierenStaffItem#getDefaultAttributeModifiers(ItemStack) dynamically reflects live TOML config values.
        return properties;
    }

    public static ItemAttributeModifiers getStaffAttributeModifiers() {
        double castSpeed = com.frierenflight.zoltraakcinematic.config.ZoltraakCinematicConfig.getStaffCastSpeedBonus();
        double manaRegen = com.frierenflight.zoltraakcinematic.config.ZoltraakCinematicConfig.getStaffManaRegenBonus();
        StaffModCache cached = staffModCache;
        if (cached != null && Double.compare(castSpeed, cached.castSpeed()) == 0
                && Double.compare(manaRegen, cached.manaRegen()) == 0) {
            return cached.modifiers();
        }
        ItemAttributeModifiers built = ItemAttributeModifiers.builder()
                .add(Attributes.ATTACK_DAMAGE,
                        new AttributeModifier(StaffItem.BASE_ATTACK_DAMAGE_ID, 6.0, AttributeModifier.Operation.ADD_VALUE),
                        EquipmentSlotGroup.MAINHAND)
                .add(Attributes.ATTACK_SPEED,
                        new AttributeModifier(StaffItem.BASE_ATTACK_SPEED_ID, -3.0, AttributeModifier.Operation.ADD_VALUE),
                        EquipmentSlotGroup.MAINHAND)
                .add(AttributeRegistry.SPELL_POWER,
                        new AttributeModifier(ResourceLocation.fromNamespaceAndPath(ZoltraakCinematicMod.MODID, "staff_spell_power"),
                                0.10, AttributeModifier.Operation.ADD_MULTIPLIED_BASE),
                        EquipmentSlotGroup.MAINHAND)
                .add(com.frierenflight.zoltraakcinematic.registry.ModCinematicAttributes.ZOLTRAAK_SPELL_POWER,
                        new AttributeModifier(ResourceLocation.fromNamespaceAndPath(ZoltraakCinematicMod.MODID, "staff_zoltraak_power"),
                                0.15, AttributeModifier.Operation.ADD_MULTIPLIED_BASE),
                        EquipmentSlotGroup.MAINHAND)
                .add(AttributeRegistry.MAX_MANA,
                        new AttributeModifier(ResourceLocation.fromNamespaceAndPath(ZoltraakCinematicMod.MODID, "staff_max_mana"),
                                150.0, AttributeModifier.Operation.ADD_VALUE),
                        EquipmentSlotGroup.MAINHAND)
                .add(AttributeRegistry.COOLDOWN_REDUCTION,
                        new AttributeModifier(ResourceLocation.fromNamespaceAndPath(ZoltraakCinematicMod.MODID, "staff_cooldown_reduction"),
                                0.10, AttributeModifier.Operation.ADD_MULTIPLIED_BASE),
                        EquipmentSlotGroup.MAINHAND)
                .add(AttributeRegistry.CAST_TIME_REDUCTION,
                        new AttributeModifier(ResourceLocation.fromNamespaceAndPath(ZoltraakCinematicMod.MODID, "staff_cast_time_reduction"),
                                castSpeed, AttributeModifier.Operation.ADD_MULTIPLIED_BASE),
                        EquipmentSlotGroup.MAINHAND)
                .add(AttributeRegistry.MANA_REGEN,
                        new AttributeModifier(ResourceLocation.fromNamespaceAndPath(ZoltraakCinematicMod.MODID, "staff_mana_regen"),
                                manaRegen, AttributeModifier.Operation.ADD_MULTIPLIED_BASE),
                        EquipmentSlotGroup.MAINHAND)
                .build();
        staffModCache = new StaffModCache(castSpeed, manaRegen, built);
        return built;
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
            NeoForge.EVENT_BUS.post(event);
            return !event.isCanceled();
        }
        if (caster != null) {
            return EventHooks.canEntityGrief(level, caster) && EventHooks.onEntityDestroyBlock(caster, pos, state);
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
        if (caster != null && !(caster instanceof Player) && !EventHooks.canEntityGrief(level, caster)) {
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
        if (EventHooks.onExplosionStart(level, explosion)) {
            return Collections.emptyList();
        }
        EventHooks.onExplosionDetonate(level, explosion, new ArrayList<>(), (double) radius * 2.0d);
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
        return server != null ? server.getTickTimesNanos() : new long[0];
    }

    @Override
    public boolean hasLootTable(MinecraftServer server, ResourceLocation id) {
        if (server == null || id == null) {
            return false;
        }
        LootTable table = server.reloadableRegistries().getLootTable(ResourceKey.create(Registries.LOOT_TABLE, id));
        return table != null && table != LootTable.EMPTY;
    }

    @Override
    public ItemStack getRecipeResult(MinecraftServer server, ResourceLocation id) {
        if (server == null || id == null) {
            return ItemStack.EMPTY;
        }
        return server.getRecipeManager().byKey(id)
                .map(holder -> holder.value().getResultItem(server.registryAccess()).copy())
                .orElse(ItemStack.EMPTY);
    }

    @Override
    public boolean canStacksMerge(ItemStack a, ItemStack b) {
        return ItemStack.isSameItemSameComponents(a, b);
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
            // Use Predicate overload (empty cache key) to bypass Curios 9.5's stale same-tick firstCurioCache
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
        net.minecraft.world.level.block.entity.BlockEntity be = level.getBlockEntity(pos);
        if (be instanceof net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity rc) {
            rc.setLootTable(ResourceKey.create(Registries.LOOT_TABLE, lootTableId), random.nextLong());
        }
    }

    @Override
    public boolean hasExternalCreativeFlight(@Nullable ServerPlayer player) {
        if (player == null) {
            return false;
        }
        var attr = player.getAttribute(net.neoforged.neoforge.common.NeoForgeMod.CREATIVE_FLIGHT);
        return attr != null && attr.getValue() > 0.0d;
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
            for (String fieldName : new String[]{"spawnInvulnerableTime", "f_8921_"}) {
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

