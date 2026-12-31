// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic;

import com.frierenflight.zoltraakcinematic.registry.ModCinematicEntities;
import com.frierenflight.zoltraakcinematic.registry.ModCinematicItems;
import com.frierenflight.zoltraakcinematic.registry.ModCinematicSounds;
import com.frierenflight.zoltraakcinematic.registry.ModCinematicSpells;
import io.redspace.ironsspellbooks.registries.CreativeTabRegistry;
import net.minecraft.world.item.CreativeModeTabs;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;

import com.frierenflight.zoltraakcinematic.platform.Services;
import net.minecraft.server.MinecraftServer;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.event.config.ModConfigEvent;
import net.neoforged.neoforge.server.ServerLifecycleHooks;
import com.frierenflight.zoltraakcinematic.config.ZoltraakCinematicConfig;

@Mod(ZoltraakCinematicMod.MODID)
public class ZoltraakCinematicMod {
    public static final String MODID = "zoltraak_cinematic";
    public static final String MOD_NAME = "Zoltraak: Cinematic Edition";

    public ZoltraakCinematicMod(IEventBus modEventBus, ModContainer container) {
        container.registerConfig(ModConfig.Type.COMMON, ZoltraakCinematicConfig.SPEC, "zoltraak_cinematic-common.toml");
        if (FMLEnvironment.dist == Dist.CLIENT) {
            container.registerConfig(ModConfig.Type.CLIENT, com.frierenflight.zoltraakcinematic.config.ZoltraakCinematicClientConfig.SPEC, "zoltraak_cinematic-client.toml");
            ClientSetup.registerConfigScreen(container);
        }

        com.frierenflight.zoltraakcinematic.registry.ModCinematicAttributes.register(modEventBus);
        com.frierenflight.zoltraakcinematic.registry.ModCinematicSchools.register(modEventBus);
        com.frierenflight.zoltraakcinematic.registry.ModCinematicBlocks.register(modEventBus);
        ModCinematicItems.register(modEventBus);
        ModCinematicSounds.register(modEventBus);
        com.frierenflight.zoltraakcinematic.registry.ModCinematicMobEffects.register(modEventBus);
        ModCinematicEntities.register(modEventBus);
        ModCinematicSpells.register(modEventBus);
        com.frierenflight.zoltraakcinematic.registry.ModCinematicWorldgen.register(modEventBus);
        com.frierenflight.zoltraakcinematic.event.DefenseEvents.register();
        com.frierenflight.zoltraakcinematic.event.FlightEvents.register();
        com.frierenflight.zoltraakcinematic.event.ZoltraakChargeEvents.register();
        com.frierenflight.zoltraakcinematic.event.SpiegelEvents.register();
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.register(com.frierenflight.zoltraakcinematic.event.KingsTombProtectionEvents.class);
        com.frierenflight.zoltraakcinematic.command.GargantuaCommands.register();
        modEventBus.addListener(com.frierenflight.zoltraakcinematic.network.ModCinematicNetworking::register);
        modEventBus.addListener(this::onConfigLoading);
        modEventBus.addListener(this::onConfigReloading);

        modEventBus.addListener(this::buildCreativeModeTabContents);

        if (FMLEnvironment.dist == Dist.CLIENT) {
            ClientSetup.registerClientEvents(modEventBus);
        }
    }

    private void onConfigLoading(ModConfigEvent.Loading event) {
        if (event.getConfig().getSpec() != ZoltraakCinematicConfig.SPEC) {
            return;
        }
        ZoltraakCinematicConfig.invalidateCaches();
    }

    private void onConfigReloading(ModConfigEvent.Reloading event) {
        if (event.getConfig().getSpec() != ZoltraakCinematicConfig.SPEC) {
            return;
        }
        ZoltraakCinematicConfig.invalidateCaches();
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        if (server != null && server.isRunning()) {
            server.execute(() -> {
                if (server.isRunning() && server.getPlayerList() != null) {
                    Services.PLATFORM.syncServerConfigToAll(server);
                }
            });
        }
    }

    private void buildCreativeModeTabContents(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == CreativeTabRegistry.EQUIPMENT_TAB.getKey()) {
            event.accept(ModCinematicItems.FRIEREN_STAFF.get());
            event.accept(ModCinematicItems.MIRROR_LOTUS_RING.get());
            event.accept(ModCinematicItems.MANA_CONCEALMENT_PENDANT.get());
            event.accept(ModCinematicItems.ORDINARY_GRIMOIRE.get());
            event.accept(ModCinematicItems.ELDER_SAGE_GRIMOIRE.get());
            event.accept(ModCinematicItems.HORN_OF_CORRUPTION.get());
            event.accept(ModCinematicItems.CORRUPTION_CORE.get());
            event.accept(ModCinematicItems.CHRONOS_DILATATION_WATCH.get());
            event.accept(ModCinematicItems.ARCANE_MANA_CRYSTAL.get());
            event.accept(ModCinematicItems.SINGULARITY_SHARD.get());
            event.accept(com.frierenflight.zoltraakcinematic.item.BoundSpellScrollItem.createVanillaScrollStack(ModCinematicSpells.CORRUPTED_ZOLTRAAK.get(), 1, 1));
            event.accept(com.frierenflight.zoltraakcinematic.item.BoundSpellScrollItem.createVanillaScrollStack(ModCinematicSpells.CONVERGENT_ZOLTRAAK.get(), 1, 1));
            event.accept(com.frierenflight.zoltraakcinematic.item.BoundSpellScrollItem.createVanillaScrollStack(ModCinematicSpells.CORRUPTED_CONVERGENT_ZOLTRAAK.get(), 1, 1));
            event.accept(com.frierenflight.zoltraakcinematic.item.BoundSpellScrollItem.createVanillaScrollStack(ModCinematicSpells.CORRUPTED_BARRAGE.get(), 1, 1));
            event.accept(com.frierenflight.zoltraakcinematic.item.BoundSpellScrollItem.createVanillaScrollStack(ModCinematicSpells.EXPLOSION.get(), 1, 1));
            event.accept(com.frierenflight.zoltraakcinematic.item.BoundSpellScrollItem.createVanillaScrollStack(ModCinematicSpells.GARGANTUA.get(), 1, 1));
            event.accept(ModCinematicItems.QUAL_SEALING_STONE.get());
            event.accept(ModCinematicItems.QUAL_SPAWN_EGG.get());
            event.accept(ModCinematicItems.SPIEGEL_PEDESTAL.get());
            event.accept(ModCinematicItems.SPIEGEL_SHARD.get());
            event.accept(ModCinematicItems.FIRST_CLASS_PRIVILEGE.get());
            event.accept(ModCinematicItems.TOMB_WARDED_STONE.get());
            event.accept(ModCinematicItems.KINGS_VAULT_DOOR.get());
            event.accept(ModCinematicItems.KINGS_TOMB_LOCATOR.get());
            event.accept(com.frierenflight.zoltraakcinematic.item.BoundSpellScrollItem.createVanillaScrollStack(ModCinematicSpells.MIRROR_REFRACTION.get(), 1, 1));
            event.accept(com.frierenflight.zoltraakcinematic.item.BoundSpellScrollItem.createVanillaScrollStack(ModCinematicSpells.MIRROR_CLONE.get(), 1, 1));
            event.accept(ModCinematicItems.SPIEGEL_SPAWN_EGG.get());
        }
    }

    private static final class ClientSetup {
        private static void registerConfigScreen(ModContainer container) {
            container.registerExtensionPoint(net.neoforged.neoforge.client.gui.IConfigScreenFactory.class,
                    (modContainer, parentScreen) -> new com.frierenflight.zoltraakcinematic.client.gui.ZoltraakConfigScreen(parentScreen));
        }

        private static void registerClientEvents(IEventBus modEventBus) {
            com.frierenflight.zoltraakcinematic.client.ZoltraakCinematicClientEvents.register(modEventBus);
            com.frierenflight.zoltraakcinematic.client.NeoForgeClientRenderHooks.register();
        }
    }
}
