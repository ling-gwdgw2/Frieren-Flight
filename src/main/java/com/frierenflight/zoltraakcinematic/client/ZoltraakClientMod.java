// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.client;

import com.frierenflight.zoltraakcinematic.ZoltraakCinematicMod;
import com.frierenflight.zoltraakcinematic.api.light.ZoltraakLightBridge;
import com.frierenflight.zoltraakcinematic.arcane.data.ArcanePlayerData;
import com.frierenflight.zoltraakcinematic.client.compat.ZoltraakArcaneLightCompat;
import com.frierenflight.zoltraakcinematic.client.gui.ArcaneGrimoireScreen;
import com.frierenflight.zoltraakcinematic.client.gui.ZoltraakConfigScreen;
import com.frierenflight.zoltraakcinematic.client.gui.ZoltraakHudRenderer;
import com.frierenflight.zoltraakcinematic.client.gui.ZoltraakTooltipRenderer;
import com.frierenflight.zoltraakcinematic.client.item.SpellScrollSelectProperty;
import com.frierenflight.zoltraakcinematic.client.renderer.DefenseBarrierRenderer;
import com.frierenflight.zoltraakcinematic.client.renderer.ExplosionChargeRenderer;
import com.frierenflight.zoltraakcinematic.client.renderer.ExplosionMagicRenderer;
import com.frierenflight.zoltraakcinematic.client.renderer.GargantuaPreviewRenderer;
import com.frierenflight.zoltraakcinematic.client.renderer.GargantuaRenderer;
import com.frierenflight.zoltraakcinematic.client.renderer.KingsVaultDoorRenderer;
import com.frierenflight.zoltraakcinematic.client.renderer.MirrorHumanoidRenderer;
import com.frierenflight.zoltraakcinematic.client.renderer.MirrorRefractionRenderer;
import com.frierenflight.zoltraakcinematic.client.renderer.QualBossRenderer;
import com.frierenflight.zoltraakcinematic.client.renderer.QualSealingStoneRenderer;
import com.frierenflight.zoltraakcinematic.client.renderer.SpiegelCoreRenderer;
import com.frierenflight.zoltraakcinematic.client.renderer.SpiegelPedestalRenderer;
import com.frierenflight.zoltraakcinematic.client.renderer.ZoltraakBarrageArrayRenderer;
import com.frierenflight.zoltraakcinematic.client.renderer.ZoltraakBarrageProjectileRenderer;
import com.frierenflight.zoltraakcinematic.client.renderer.ZoltraakChargeCircleRenderer;
import com.frierenflight.zoltraakcinematic.client.renderer.ZoltraakClientLightCollector;
import com.frierenflight.zoltraakcinematic.client.renderer.ZoltraakRenderPass;
import com.frierenflight.zoltraakcinematic.client.renderer.ZoltraakRenderPipelines;
import com.frierenflight.zoltraakcinematic.client.renderer.ZoltraakRenderer;
import com.frierenflight.zoltraakcinematic.config.ZoltraakCinematicConfig;
import com.frierenflight.zoltraakcinematic.entity.spiegel.FrierenEchoEntity;
import com.frierenflight.zoltraakcinematic.entity.spiegel.MirrorCloneEntity;
import com.frierenflight.zoltraakcinematic.network.ArcaneStateSyncPayload;
import com.frierenflight.zoltraakcinematic.network.ServerConfigSyncPayload;
import com.frierenflight.zoltraakcinematic.registry.ModCinematicAttachments;
import com.frierenflight.zoltraakcinematic.registry.ModCinematicBlocks;
import com.frierenflight.zoltraakcinematic.registry.ModCinematicEntities;
import com.frierenflight.zoltraakcinematic.registry.ModCinematicMenus;
import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.WindowResizeEvent;
import net.neoforged.neoforge.client.event.lifecycle.ClientStoppingEvent;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;
import net.neoforged.neoforge.client.network.event.RegisterClientPayloadHandlersEvent;
import net.neoforged.neoforge.client.registries.DependentDeferredRegister;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Client-only NeoForge 26.4 entrypoint for Zoltraak: Cinematic Edition v4.0 (Renderpearl / Vulkan).
 *
 * <p>Loaded strictly on {@link Dist#CLIENT} so {@link ZoltraakCinematicMod} remains 100% dedicated-server clean.
 * Wires all 11 EntityRenderers, all 3 BlockEntityRenderers, {@link ArcaneGrimoireScreen},
 * {@link ZoltraakConfigScreen} ({@link IConfigScreenFactory}), {@link SpellScrollSelectProperty},
 * Renderpearl pipelines &amp; world-stage callbacks, HUD layers, 16-bit Tooltip themes, SDL keybinds,
 * {@link NeoForgeClientRenderHooks}, {@link QualClientHelper}, Light Bridge ABI v2.0, and S2C payload handlers.</p>
 *
 * <p>Sodium 0.9.4 integration ({@code compat/sodium/ZoltraakSodiumConfig}) is discovered solely by
 * Sodium via {@code neoforge.mods.toml} {@code modproperties} and is NEVER referenced here.</p>
 */
@Mod(value = ZoltraakCinematicMod.MODID, dist = Dist.CLIENT)
public final class ZoltraakClientMod {

    private static final DependentDeferredRegister.EntityRenderers ENTITY_RENDERERS =
            DependentDeferredRegister.createEntityRenderers(ZoltraakCinematicMod.MODID);

    private static final DependentDeferredRegister.BlockEntityRenderers BLOCK_ENTITY_RENDERERS =
            DependentDeferredRegister.createBlockEntityRenderers(ZoltraakCinematicMod.MODID);

    private static final DependentDeferredRegister.MenuScreen MENU_SCREENS =
            DependentDeferredRegister.createMenuScreens(ZoltraakCinematicMod.MODID);

    static {
        // 11 EntityRenderers (6 spell/VFX + 5 boss/Spiegel/mirror)
        ENTITY_RENDERERS.registerRenderer(ModCinematicEntities.ZOLTRAAK_BEAM, ZoltraakRenderer::new);
        ENTITY_RENDERERS.registerRenderer(ModCinematicEntities.ZOLTRAAK_CHARGE_CIRCLE, ZoltraakChargeCircleRenderer::new);
        ENTITY_RENDERERS.registerRenderer(ModCinematicEntities.ZOLTRAAK_BARRAGE_PROJECTILE, ZoltraakBarrageProjectileRenderer::new);
        ENTITY_RENDERERS.registerRenderer(ModCinematicEntities.DEFENSE_BARRIER, DefenseBarrierRenderer::new);
        ENTITY_RENDERERS.registerRenderer(ModCinematicEntities.EXPLOSION, ExplosionMagicRenderer::new);
        ENTITY_RENDERERS.registerRenderer(ModCinematicEntities.GARGANTUA, GargantuaRenderer::new);
        ENTITY_RENDERERS.registerRenderer(ModCinematicEntities.QUAL_BOSS, QualBossRenderer::new);
        ENTITY_RENDERERS.registerRenderer(ModCinematicEntities.SPIEGEL_CORE, SpiegelCoreRenderer::new);
        ENTITY_RENDERERS.registerRenderer(ModCinematicEntities.FRIEREN_ECHO, MirrorHumanoidRenderer<FrierenEchoEntity>::new);
        ENTITY_RENDERERS.registerRenderer(ModCinematicEntities.MIRROR_CLONE, MirrorHumanoidRenderer<MirrorCloneEntity>::new);
        ENTITY_RENDERERS.registerRenderer(ModCinematicEntities.MIRROR_REFRACTION, MirrorRefractionRenderer::new);

        // 3 BlockEntityRenderers
        BLOCK_ENTITY_RENDERERS.registerRenderer(ModCinematicBlocks.QUAL_SEALING_STONE_BE, QualSealingStoneRenderer::new);
        BLOCK_ENTITY_RENDERERS.registerRenderer(ModCinematicBlocks.SPIEGEL_PEDESTAL_BE, SpiegelPedestalRenderer::new);
        BLOCK_ENTITY_RENDERERS.registerRenderer(ModCinematicBlocks.KINGS_VAULT_DOOR_BE, KingsVaultDoorRenderer::new);

        // Standalone Arcane Grimoire Menu Screen
        MENU_SCREENS.registerScreen(ModCinematicMenus.ARCANE_GRIMOIRE_MENU, ArcaneGrimoireScreen::new);
    }

    public ZoltraakClientMod(IEventBus modEventBus, ModContainer container) {
        // 1. Client Registries & Mod Event Bus
        ENTITY_RENDERERS.register(modEventBus);
        BLOCK_ENTITY_RENDERERS.register(modEventBus);
        MENU_SCREENS.register(modEventBus);

        modEventBus.addListener(SpellScrollSelectProperty::register);
        modEventBus.addListener(ZoltraakRenderPipelines::onRegisterRenderPipelines);
        modEventBus.addListener(ZoltraakClientMod::onRegisterClientPayloadHandlers);
        modEventBus.addListener(ZoltraakHudRenderer::onRegisterHudLayers);
        modEventBus.addListener(ZoltraakCinematicClientEvents::onRegisterKeyMappings);
        modEventBus.addListener(NeoForgeClientRenderHooks::onRegisterRenderStateModifiers);

        // In-game Mods -> Config screen button (6-tab Studio Config UI)
        container.registerExtensionPoint(
                IConfigScreenFactory.class,
                (modContainer, parent) -> new ZoltraakConfigScreen(parent)
        );

        // 2. Game Event Bus: Renderpearl frame extraction, world stages, resize & cleanup lifecycle
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, ZoltraakRenderPass::onRenderFramePre);
        NeoForge.EVENT_BUS.addListener(ZoltraakRenderPass::onExtractLevelRenderState);
        NeoForge.EVENT_BUS.addListener(ZoltraakRenderPass::onRenderLevelStageAfterWeather);
        NeoForge.EVENT_BUS.addListener(ZoltraakRenderPass::onRenderLevelStageOitTranslucent);
        NeoForge.EVENT_BUS.addListener(ZoltraakRenderPass::onRenderLevelStageAfterLevel);
        NeoForge.EVENT_BUS.addListener(ZoltraakClientMod::onWindowResize);
        NeoForge.EVENT_BUS.addListener(ZoltraakClientMod::onClientLoggingOut);
        NeoForge.EVENT_BUS.addListener(ZoltraakClientMod::onLevelUnload);
        NeoForge.EVENT_BUS.addListener(ZoltraakClientMod::onClientStopping);

        // 3. Camera, Hand, Entity Cutscene/Impact Callbacks, SDL Input, HUD Boss Bars & 16-bit Tooltips
        NeoForgeClientRenderHooks.register();
        ZoltraakCinematicClientEvents.registerGameBusListeners();
        NeoForge.EVENT_BUS.addListener(ZoltraakHudRenderer::onRenderBossBar);
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGH, ZoltraakTooltipRenderer::onRenderTooltipPre);

        // 4. World-Stage Render Callbacks (AfterWeather Iris/Renderpearl volumetric emitters)
        ZoltraakRenderPass.registerWeatherStageCallback(ZoltraakBarrageArrayRenderer::onWeatherStage);
        ZoltraakRenderPass.registerWeatherStageCallback(ExplosionChargeRenderer::onWeatherStage);
        ZoltraakRenderPass.registerWeatherStageCallback(GargantuaPreviewRenderer::onWeatherStage);

        // 5. Single-Source-of-Truth Light Collector Providers + Qual/Spiegel Client Hooks + Arcane Light Bridge ABI v2.0
        ZoltraakClientLightCollector.setBarrageArrayProvider(ZoltraakBarrageArrayRenderer::getActiveArrayLights);
        ZoltraakClientLightCollector.setExplosionChargeProvider(ExplosionChargeRenderer::getAllActiveBridgeLights);
        ZoltraakClientLightCollector.setGargantuaPreviewProvider(GargantuaPreviewRenderer::getActiveCastingLight);
        QualClientHelper.installHooks();
        ZoltraakLightBridge.registerCollector(ZoltraakClientLightCollector::collectForBridge);
        ZoltraakArcaneLightCompat.initIfPresent();
    }

    private static void onRegisterClientPayloadHandlers(RegisterClientPayloadHandlersEvent event) {
        event.register(ArcaneStateSyncPayload.TYPE, ZoltraakClientMod::handleArcaneStateSync);
        event.register(ServerConfigSyncPayload.TYPE, ZoltraakClientMod::handleServerConfigSync);
    }

    private static void handleArcaneStateSync(ArcaneStateSyncPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            Minecraft mc = Minecraft.getInstance();
            if (mc == null || mc.player == null) {
                return;
            }
            ArcanePlayerData data = mc.player.getData(ModCinematicAttachments.ARCANE_PLAYER_DATA.get());
            if (data != null) {
                data.applyClientSync(
                        payload.mana(),
                        payload.selectedSlot(),
                        payload.castingSpellId(),
                        payload.castingSpellLevel(),
                        payload.castDuration(),
                        payload.castRemaining(),
                        payload.castContinuous(),
                        payload.cooldowns(),
                        payload.recasts()
                );
            }
        });
    }

    private static void handleServerConfigSync(ServerConfigSyncPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (payload != null && payload.snapshot() != null) {
                ZoltraakCinematicConfig.applySyncedSnapshot(payload.snapshot());
            }
        });
    }

    private static void onWindowResize(WindowResizeEvent event) {
        if (event.getWindow() != null) {
            ZoltraakRenderPass.onWindowResize(event.getWindow().getWidth(), event.getWindow().getHeight());
        }
    }

    private static void onClientLoggingOut(ClientPlayerNetworkEvent.LoggingOut event) {
        ZoltraakCinematicConfig.clearSyncedSnapshot();
        ZoltraakRenderPass.onWorldUnload();
    }

    private static void onLevelUnload(LevelEvent.Unload event) {
        if (event.getLevel() != null && event.getLevel().isClientSide()) {
            ZoltraakRenderPass.onWorldUnload();
        }
    }

    private static void onClientStopping(ClientStoppingEvent event) {
        ZoltraakRenderPass.release();
    }
}
