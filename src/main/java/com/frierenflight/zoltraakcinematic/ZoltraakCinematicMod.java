// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic;

import com.frierenflight.zoltraakcinematic.arcane.ArcaneDamageResolver;
import com.frierenflight.zoltraakcinematic.config.ZoltraakClientConfigSpec;
import com.frierenflight.zoltraakcinematic.config.ZoltraakCommonConfigSpec;
import com.frierenflight.zoltraakcinematic.event.ArcaneCombatEvents;
import com.frierenflight.zoltraakcinematic.event.DefenseEvents;
import com.frierenflight.zoltraakcinematic.event.FlightEvents;
import com.frierenflight.zoltraakcinematic.event.KingsTombProtectionEvents;
import com.frierenflight.zoltraakcinematic.event.SpiegelEvents;
import com.frierenflight.zoltraakcinematic.event.ZoltraakChargeEvents;
import com.frierenflight.zoltraakcinematic.command.GargantuaCommands;
import com.frierenflight.zoltraakcinematic.network.ModCinematicNetworking;
import com.frierenflight.zoltraakcinematic.platform.Services;
import com.frierenflight.zoltraakcinematic.registry.ModCinematicAttachments;
import com.frierenflight.zoltraakcinematic.registry.ModCinematicAttributes;
import com.frierenflight.zoltraakcinematic.registry.ModCinematicBlocks;
import com.frierenflight.zoltraakcinematic.registry.ModCinematicCreativeTabs;
import com.frierenflight.zoltraakcinematic.registry.ModCinematicDataComponents;
import com.frierenflight.zoltraakcinematic.registry.ModCinematicEntities;
import com.frierenflight.zoltraakcinematic.registry.ModCinematicItems;
import com.frierenflight.zoltraakcinematic.registry.ModCinematicMenus;
import com.frierenflight.zoltraakcinematic.registry.ModCinematicMobEffects;
import com.frierenflight.zoltraakcinematic.registry.ModCinematicSchools;
import com.frierenflight.zoltraakcinematic.registry.ModCinematicSounds;
import com.frierenflight.zoltraakcinematic.registry.ModCinematicSpells;
import com.frierenflight.zoltraakcinematic.registry.ModCinematicWorldgen;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.event.config.ModConfigEvent;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.server.ServerLifecycleHooks;

/**
 * Root NeoForge 26.4 entrypoint for Zoltraak: Cinematic Edition v4.0 (MC 26.4 / JDK 25 / Standalone Arcane Core).
 * Zero Iron's Spells, zero GeckoLib, and zero client-only references on Dedicated Server.
 */
@Mod(ZoltraakCinematicMod.MODID)
public final class ZoltraakCinematicMod {

    public static final String MODID = "zoltraak_cinematic";
    public static final String MOD_NAME = "Zoltraak: Cinematic Edition";

    public static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(MODID, path);
    }

    public ZoltraakCinematicMod(IEventBus modEventBus, ModContainer container) {
        // 1. Register TOML config specs & bind common spec into pure-Java ZoltraakCinematicConfig facade
        ZoltraakCommonConfigSpec.bindToPureFacade();
        container.registerConfig(ModConfig.Type.LOCAL, ZoltraakCommonConfigSpec.SPEC, "zoltraak_cinematic-common.toml");
        if (FMLEnvironment.getDist() == Dist.CLIENT) {
            ZoltraakClientConfigSpec.bindToPureFacade();
            container.registerConfig(ModConfig.Type.CLIENT, ZoltraakClientConfigSpec.SPEC, "zoltraak_cinematic-client.toml");
        }

        // 2. Register Standalone Arcane Core & core registries
        ModCinematicAttachments.register(modEventBus);
        ModCinematicDataComponents.register(modEventBus);
        ModCinematicAttributes.register(modEventBus);
        ModCinematicSounds.register(modEventBus);
        ModCinematicSchools.register(modEventBus);
        ModCinematicMobEffects.register(modEventBus);
        ModCinematicMenus.register(modEventBus);

        // 3. Register content registries (Blocks, Items, Entities, Spells, Worldgen, Creative Tab)
        ModCinematicBlocks.register(modEventBus);
        ModCinematicItems.register(modEventBus);
        ModCinematicEntities.register(modEventBus);
        ModCinematicSpells.register(modEventBus);
        ModCinematicWorldgen.register(modEventBus);
        ModCinematicCreativeTabs.register(modEventBus);

        // 4. Register networking & config lifecycle listeners on Mod event bus
        modEventBus.addListener(ModCinematicNetworking::register);
        modEventBus.addListener(this::onConfigLoading);
        modEventBus.addListener(this::onConfigReloading);

        // 5. Register server gameplay/combat event handlers & commands on NeoForge Game bus
        ArcaneDamageResolver.registerEventHooks();
        ArcaneCombatEvents.register();
        DefenseEvents.register();
        FlightEvents.register();
        ZoltraakChargeEvents.register();
        SpiegelEvents.register();
        KingsTombProtectionEvents.register();
        GargantuaCommands.register();
    }

    private void onConfigLoading(ModConfigEvent.Loading event) {
        if (event.getConfig().getSpec() != ZoltraakCommonConfigSpec.SPEC) {
            return;
        }
        ZoltraakCommonConfigSpec.invalidateCaches();
    }

    private void onConfigReloading(ModConfigEvent.Reloading event) {
        if (event.getConfig().getSpec() != ZoltraakCommonConfigSpec.SPEC) {
            return;
        }
        ZoltraakCommonConfigSpec.invalidateCaches();
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        if (server != null && server.isRunning()) {
            server.executeIfPossible(() -> {
                if (server.isRunning() && server.getPlayerList() != null) {
                    Services.PLATFORM.syncServerConfigToAll(server);
                }
            });
        }
    }
}
