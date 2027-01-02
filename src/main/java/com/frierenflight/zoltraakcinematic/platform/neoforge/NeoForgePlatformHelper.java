// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.platform.neoforge;

import com.frierenflight.zoltraakcinematic.ZoltraakCinematicMod;
import com.frierenflight.zoltraakcinematic.arcane.data.ArcanePlayerData;
import com.frierenflight.zoltraakcinematic.arcane.relic.StandaloneRelicSlotProvider;
import com.frierenflight.zoltraakcinematic.config.ZoltraakCinematicConfig;
import com.frierenflight.zoltraakcinematic.network.ArcaneCastActionPayload;
import com.frierenflight.zoltraakcinematic.network.ArcaneStateSyncPayload;
import com.frierenflight.zoltraakcinematic.network.DefenseCastPayload;
import com.frierenflight.zoltraakcinematic.network.FlightTogglePayload;
import com.frierenflight.zoltraakcinematic.network.ServerConfigSyncPayload;
import com.frierenflight.zoltraakcinematic.network.ZoltraakChargeActionPayload;
import com.frierenflight.zoltraakcinematic.platform.IPlatformHelper;
import com.frierenflight.zoltraakcinematic.platform.SelfTestPlayerHandle;
import com.frierenflight.zoltraakcinematic.registry.ModCinematicAttributes;
import com.frierenflight.zoltraakcinematic.registry.ModCinematicDataComponents;
import com.mojang.authlib.GameProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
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
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.ShapelessRecipe;
import net.minecraft.world.item.crafting.display.RecipeDisplay;
import net.minecraft.world.item.crafting.display.SlotDisplay;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.ServerExplosion;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.ModList;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.entity.PartEntity;
import net.neoforged.neoforge.event.EventHooks;
import net.neoforged.neoforge.event.level.block.BreakBlockEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jspecify.annotations.Nullable;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Clean NeoForge 26.4 / MC 26.4 implementation of {@link IPlatformHelper}.
 * Zero direct client imports (client-to-server dispatch uses a dedicated lazy ClientOnly bridge
 * so dedicated-server classloading remains 100% dist-safe).
 */
public final class NeoForgePlatformHelper implements IPlatformHelper {

    private record StaffModCache(double castSpeed, double manaRegen, ItemAttributeModifiers modifiers) {}
    private static volatile StaffModCache staffModCache;

    @Override
    public String getPlatformName() {
        return "NeoForge 26.4";
    }

    @Override
    public boolean isClient() {
        return FMLEnvironment.getDist().isClient();
    }

    @Override
    public boolean isModLoaded(String modId) {
        return ModList.get().isLoaded(modId);
    }

    @Override
    @Nullable
    public Entity getPartParent(@Nullable Entity entity) {
        if (entity instanceof PartEntity<?> part) {
            return part.getParent();
        }
        return null;
    }

    @Override
    public void sendArcaneCastAction(int action, @Nullable Identifier spellId, int slotIndex) {
        if (isClient()) {
            ClientOnly.sendToServer(new ArcaneCastActionPayload(action, spellId, slotIndex));
        }
    }

    @Override
    public void sendDefenseCastToServer(int mode) {
        if (isClient()) {
            ClientOnly.sendToServer(new DefenseCastPayload(mode));
        }
    }

    @Override
    public void sendFlightToggleToServer() {
        if (isClient()) {
            ClientOnly.sendToServer(new FlightTogglePayload());
        }
    }

    @Override
    public void sendZoltraakChargeAction(int action) {
        if (isClient()) {
            ClientOnly.sendToServer(new ZoltraakChargeActionPayload(action));
        }
    }

    @Override
    public boolean isCastingImplement(@Nullable ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return false;
        }
        Boolean flag = stack.get(ModCinematicDataComponents.CASTING_IMPLEMENT.get());
        return Boolean.TRUE.equals(flag);
    }

    @Override
    public void syncPlayerMana(ServerPlayer player, ArcanePlayerData arcaneData) {
        if (player == null || arcaneData == null || player.connection == null || player instanceof FakePlayer) {
            return;
        }
        arcaneData.consumeDirty();
        PacketDistributor.sendToPlayer(player, ArcaneStateSyncPayload.fromPlayerData(arcaneData));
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

    @Override
    public Item.Properties applyStaffAttributes(Item.Properties properties) {
        // Leave default ATTRIBUTE_MODIFIERS empty so FrierenStaffItem dynamically reads live TOML config values.
        return properties;
    }

    public static ItemAttributeModifiers getStaffAttributeModifiers() {
        double castSpeed = ZoltraakCinematicConfig.getStaffCastSpeedBonus();
        double manaRegen = ZoltraakCinematicConfig.getStaffManaRegenBonus();
        StaffModCache cached = staffModCache;
        if (cached != null && Double.compare(castSpeed, cached.castSpeed()) == 0
                && Double.compare(manaRegen, cached.manaRegen()) == 0) {
            return cached.modifiers();
        }
        ItemAttributeModifiers built = ItemAttributeModifiers.builder()
                .add(Attributes.ATTACK_DAMAGE,
                        new AttributeModifier(Item.BASE_ATTACK_DAMAGE_ID, 6.0d, AttributeModifier.Operation.ADD_VALUE),
                        EquipmentSlotGroup.MAINHAND)
                .add(Attributes.ATTACK_SPEED,
                        new AttributeModifier(Item.BASE_ATTACK_SPEED_ID, -3.0d, AttributeModifier.Operation.ADD_VALUE),
                        EquipmentSlotGroup.MAINHAND)
                .add(ModCinematicAttributes.SPELL_POWER,
                        new AttributeModifier(Identifier.fromNamespaceAndPath(ZoltraakCinematicMod.MODID, "staff_spell_power"),
                                0.10d, AttributeModifier.Operation.ADD_MULTIPLIED_BASE),
                        EquipmentSlotGroup.MAINHAND)
                .add(ModCinematicAttributes.ZOLTRAAK_SPELL_POWER,
                        new AttributeModifier(Identifier.fromNamespaceAndPath(ZoltraakCinematicMod.MODID, "staff_zoltraak_power"),
                                0.15d, AttributeModifier.Operation.ADD_MULTIPLIED_BASE),
                        EquipmentSlotGroup.MAINHAND)
                .add(ModCinematicAttributes.MAX_MANA,
                        new AttributeModifier(Identifier.fromNamespaceAndPath(ZoltraakCinematicMod.MODID, "staff_max_mana"),
                                150.0d, AttributeModifier.Operation.ADD_VALUE),
                        EquipmentSlotGroup.MAINHAND)
                .add(ModCinematicAttributes.COOLDOWN_REDUCTION,
                        new AttributeModifier(Identifier.fromNamespaceAndPath(ZoltraakCinematicMod.MODID, "staff_cooldown_reduction"),
                                0.10d, AttributeModifier.Operation.ADD_MULTIPLIED_BASE),
                        EquipmentSlotGroup.MAINHAND)
                .add(ModCinematicAttributes.CAST_TIME_REDUCTION,
                        new AttributeModifier(Identifier.fromNamespaceAndPath(ZoltraakCinematicMod.MODID, "staff_cast_time_reduction"),
                                castSpeed, AttributeModifier.Operation.ADD_MULTIPLIED_BASE),
                        EquipmentSlotGroup.MAINHAND)
                .add(ModCinematicAttributes.MANA_REGEN,
                        new AttributeModifier(Identifier.fromNamespaceAndPath(ZoltraakCinematicMod.MODID, "staff_mana_regen"),
                                manaRegen, AttributeModifier.Operation.ADD_MULTIPLIED_BASE),
                        EquipmentSlotGroup.MAINHAND)
                .build();
        staffModCache = new StaffModCache(castSpeed, manaRegen, built);
        return built;
    }

    @Override
    public boolean canSpellBreakBlock(ServerLevel level, BlockPos pos, BlockState state, @Nullable LivingEntity caster) {
        if (caster instanceof ServerPlayer player) {
            if (!level.mayInteract(player, pos)) {
                return false;
            }
            BreakBlockEvent event = new BreakBlockEvent(level, pos, state, player);
            NeoForge.EVENT_BUS.post(event);
            return !event.isCanceled();
        }
        if (caster != null) {
            return EventHooks.canEntityGrief(level, caster) && EventHooks.onEntityDestroyBlock(caster, pos, state);
        }
        return Boolean.TRUE.equals(level.getGameRules().get(GameRules.MOB_GRIEFING));
    }

    @Override
    public List<BlockPos> filterExplosionAffectedBlocks(
            ServerLevel level,
            Entity explosionEntity,
            @Nullable LivingEntity caster,
            Vec3 center,
            float radius,
            List<BlockPos> candidateBlocks
    ) {
        if (candidateBlocks == null || candidateBlocks.isEmpty()) {
            return Collections.emptyList();
        }
        if (caster == null && !Boolean.TRUE.equals(level.getGameRules().get(GameRules.MOB_GRIEFING))) {
            return Collections.emptyList();
        }
        if (caster != null && !(caster instanceof Player) && !EventHooks.canEntityGrief(level, caster)) {
            return Collections.emptyList();
        }
        Entity source = (caster != null) ? caster : explosionEntity;
        List<BlockPos> allowed = new ArrayList<>(candidateBlocks);
        ServerExplosion explosion = new ServerExplosion(
                level,
                source,
                null,
                null,
                center,
                radius,
                false,
                Explosion.BlockInteraction.DESTROY
        );
        if (EventHooks.onExplosionStart(level, explosion)) {
            return Collections.emptyList();
        }
        EventHooks.onExplosionDetonate(level, explosion, new ArrayList<>(), allowed);
        if (caster instanceof ServerPlayer player) {
            allowed.removeIf(pos -> !level.mayInteract(player, pos));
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
    public boolean hasLootTable(MinecraftServer server, Identifier id) {
        if (server == null || id == null) {
            return false;
        }
        LootTable table = server.reloadableRegistries().getLootTable(ResourceKey.create(Registries.LOOT_TABLE, id));
        return table != null && table != LootTable.EMPTY;
    }

    @Override
    public ItemStack getRecipeResult(MinecraftServer server, Identifier id) {
        if (server == null || id == null) {
            return ItemStack.EMPTY;
        }
        ResourceKey<Recipe<?>> key = ResourceKey.create(Registries.RECIPE, id);
        Optional<RecipeHolder<?>> opt = server.getRecipeManager().byKey(key);
        if (opt.isEmpty()) {
            return ItemStack.EMPTY;
        }
        Recipe<?> recipe = opt.get().value();
        if (recipe instanceof ShapelessRecipe shapeless) {
            return shapeless.result().create();
        }
        for (RecipeDisplay display : recipe.display()) {
            SlotDisplay resultSlot = display.result();
            if (resultSlot instanceof SlotDisplay.ItemStackSlotDisplay stackDisplay) {
                return stackDisplay.stack().create();
            }
        }
        return ItemStack.EMPTY;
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
        return StandaloneRelicSlotProvider.INSTANCE.hasEquippedRelic(entity, item);
    }

    @Override
    public boolean tryEquipCurioForTest(@Nullable LivingEntity entity, String slotId, ItemStack stack) {
        return StandaloneRelicSlotProvider.INSTANCE.tryEquipRelic(entity, slotId, stack);
    }

    @Override
    public void setContainerLootTable(WorldGenLevel level, RandomSource random, BlockPos pos, Identifier lootTableId) {
        BlockEntity be = level.getBlockEntity(pos);
        if (be instanceof RandomizableContainerBlockEntity rc) {
            rc.setLootTable(ResourceKey.create(Registries.LOOT_TABLE, lootTableId));
            rc.setLootTableSeed(random.nextLong());
        }
    }

    /**
     * Lazy client-only packet bridge exempt from dedicated-server dist checks (only loaded when {@code isClient()}).
     */
    private static final class ClientOnly {
        private static Method cachedSendToServer;

        private static void sendToServer(CustomPacketPayload payload) {
            try {
                if (cachedSendToServer == null) {
                    Class<?> cls = Class.forName("net.neoforged.neoforge.client.network.ClientPacketDistributor");
                    cachedSendToServer = cls.getMethod("sendToServer", CustomPacketPayload.class, CustomPacketPayload[].class);
                }
                cachedSendToServer.invoke(null, payload, new CustomPacketPayload[0]);
            } catch (Throwable ignored) {
                // Safe no-op if called outside active client network session
            }
        }
    }

    private static final class QaFakePlayer extends FakePlayer {
        private static final Field SPAWN_INVULN_FIELD = resolveSpawnInvulnField();

        private final List<Component> capturedMessages;
        private boolean qaCreative = false;

        private QaFakePlayer(ServerLevel level, GameProfile profile, List<Component> capturedMessages) {
            super(level, profile);
            this.capturedMessages = capturedMessages;
            clearSpawnInvulnerableTime(this);
        }

        private static Field resolveSpawnInvulnField() {
            try {
                Field f = ServerPlayer.class.getDeclaredField("spawnInvulnerableTime");
                f.setAccessible(true);
                return f;
            } catch (ReflectiveOperationException ignored) {
                return null;
            }
        }

        private static void clearSpawnInvulnerableTime(ServerPlayer player) {
            if (SPAWN_INVULN_FIELD != null) {
                try {
                    SPAWN_INVULN_FIELD.setInt(player, 0);
                } catch (ReflectiveOperationException ignored) {
                }
            }
        }

        private void setQaCreative(boolean creative) {
            this.qaCreative = creative;
        }

        @Override
        public boolean isInvulnerableTo(ServerLevel level, DamageSource source) {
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
        public void sendOverlayMessage(Component message) {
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

        @Override
        public void sendSystemMessage(Component message, boolean overlay) {
            if (message != null) {
                this.capturedMessages.add(message);
            }
        }
    }
}
