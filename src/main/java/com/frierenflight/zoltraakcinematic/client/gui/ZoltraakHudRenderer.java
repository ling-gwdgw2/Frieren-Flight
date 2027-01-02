// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.client.gui;

import com.frierenflight.zoltraakcinematic.ZoltraakCinematicMod;
import com.frierenflight.zoltraakcinematic.arcane.ArcaneRegistries;
import com.frierenflight.zoltraakcinematic.arcane.ArcaneSpell;
import com.frierenflight.zoltraakcinematic.arcane.data.ArcanePlayerData;
import com.frierenflight.zoltraakcinematic.arcane.data.SpellContainerData;
import com.frierenflight.zoltraakcinematic.arcane.data.SpellScrollData;
import com.frierenflight.zoltraakcinematic.arcane.data.SpellSlotEntry;
import com.frierenflight.zoltraakcinematic.arcane.logic.ArcaneCoreMath;
import com.frierenflight.zoltraakcinematic.arcane.logic.ArcaneRecastTracker;
import com.frierenflight.zoltraakcinematic.client.ZoltraakCinematicClientEvents;
import com.frierenflight.zoltraakcinematic.client.cinematic.CinematicRigController;
import com.frierenflight.zoltraakcinematic.client.cinematic.GargantuaScreenFx;
import com.frierenflight.zoltraakcinematic.config.ZoltraakCinematicClientConfig;
import com.frierenflight.zoltraakcinematic.config.ZoltraakCinematicConfig;
import com.frierenflight.zoltraakcinematic.entity.ZoltraakChargeCircleEntity;
import com.frierenflight.zoltraakcinematic.entity.boss.QualBossEntity;
import com.frierenflight.zoltraakcinematic.entity.spiegel.FrierenEchoEntity;
import com.frierenflight.zoltraakcinematic.entity.spiegel.SpiegelCoreEntity;
import com.frierenflight.zoltraakcinematic.event.FlightController;
import com.frierenflight.zoltraakcinematic.logic.SpiegelEncounterMath;
import com.frierenflight.zoltraakcinematic.logic.SpellMath;
import com.frierenflight.zoltraakcinematic.logic.ZoltraakChargeMath;
import com.frierenflight.zoltraakcinematic.registry.ModCinematicAttachments;
import com.frierenflight.zoltraakcinematic.registry.ModCinematicAttributes;
import com.frierenflight.zoltraakcinematic.registry.ModCinematicDataComponents;
import com.frierenflight.zoltraakcinematic.registry.ModCinematicMobEffects;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.gui.components.LerpingBossEvent;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.CustomizeHudOverlayEvent;
import net.neoforged.neoforge.client.event.RegisterHudLayersEvent;
import net.neoforged.neoforge.client.gui.VanillaHudLayers;
import org.jspecify.annotations.Nullable;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * Clean-room, zero-Mixin MC 26.4 HUD Renderer ({@link RegisterHudLayersEvent} +
 * {@link CustomizeHudOverlayEvent.BossEventProgress} + {@link GuiGraphicsExtractor} + {@link GuiPipeline#TEXTURED}).
 *
 * <p>Renders:</p>
 * <ul>
 *   <li><b>Qual Boss Health Bar</b> ({@code 0.80x} compact curved bone-horn frame, 4 combat phases,
 *       animated Phase 4 Overdrive plasma fill, decaying white-rose damage trail, Demon-Eye crown)</li>
 *   <li><b>Unified {@code 0.80x} Spiegel Boss Bar</b> (Frieren Echo + Spiegel Core crystal badge
 *       with automatic 2.2s Core blindspot spotlight)</li>
 *   <li><b>Standalone Arcane Mana / Cast / Recast / Selected Spell HUD</b> (reading synced
 *       {@link ArcanePlayerData}, zero Iron's Spells)</li>
 *   <li><b>Flight Magic Status HUD</b> (176x26 Frieren feathered-wing panel with live drain/s,
 *       altitude, and speed multiplier)</li>
 *   <li><b>Convergent Zoltraak Crosshair Charge Gauge</b> ({@code 0..5.0s} smooth fill, 30%/70% tier
 *       pips, mana affordability cap notch, and {@code 0.5s} rechamber cooldown sweep)</li>
 *   <li><b>Cinematic Screen FX Overlay</b> (blinding flash, chromatic edge fringe, pure-Java
 *       {@link GargantuaScreenFx} optical supernova glint, and third-person cutscene letterbox)</li>
 * </ul>
 */
public final class ZoltraakHudRenderer {

    private static final Identifier HUD_ATLAS = ZoltraakCinematicMod.id("textures/gui/zoltraak_hud.png");
    private static final Identifier SPIEGEL_HUD_ATLAS = ZoltraakCinematicMod.id("textures/gui/spiegel_hud.png");

    private static final String QUAL_TRANSLATION_KEY = "entity.zoltraak_cinematic.qual_boss";
    private static final String FRIEREN_ECHO_TRANSLATION_KEY = "entity.zoltraak_cinematic.frieren_echo";
    private static final String SPIEGEL_CORE_TRANSLATION_KEY = "entity.zoltraak_cinematic.spiegel_core";

    private static final int ATLAS_SIZE = 256;
    private static final int SPIEGEL_ATLAS_W = 256;
    private static final int SPIEGEL_ATLAS_H = 128;
    private static final int SPIEGEL_PILL_ATLAS_W = 84;

    // Boss Bar geometry (scaled by SpellMath.BOSS_HUD_SCALE = 0.80f -> 182.4px Vanilla-aligned width)
    private static final int BOSS_FRAME_W = 228;
    private static final int BOSS_FRAME_H = 28;
    private static final int BOSS_FILL_W = 192;
    private static final int BOSS_FILL_H = 8;
    private static final int BOSS_FILL_OFF_X = 18;
    private static final int BOSS_FILL_OFF_Y = 11;
    private static final int BOSS_PILL_ATLAS_W = 64;
    private static final int BOSS_PILL_ATLAS_H = 11;
    private static final int BOSS_PILL_OFF_Y = 22;
    private static final int BOSS_STACK_INCREMENT = SpellMath.COMPACT_BOSS_STACK_INCREMENT;
    private static final long CORE_BLINDSPOT_FOCUS_MS = 2200L;
    private static final long COUNTERPART_EVENT_TTL_MS = 250L;
    private static final double COUNTERPART_MAX_DIST_SQ = 64.0 * 64.0;

    // Flight HUD geometry
    private static final int FLIGHT_FRAME_W = 176;
    private static final int FLIGHT_FRAME_H = 26;
    private static final int FLIGHT_FILL_W = 132;
    private static final int FLIGHT_FILL_H = 6;
    private static final int FLIGHT_FILL_OFF_X = 30;
    private static final int FLIGHT_FILL_OFF_Y = 4;
    private static final int FLIGHT_CREST_U = 112;
    private static final int FLIGHT_CREST_V = 192;
    private static final int FLIGHT_CREST_W = 14;
    private static final int FLIGHT_CREST_H = 6;
    private static final int FLIGHT_CREST_OFF_X = 89;

    private static final long TRAIL_HOLD_MS = 220L;
    private static final long TRAIL_EVICT_MS = 15000L;

    private static final class BossTrailState {
        float trailingProgress;
        float lastProgress;
        long lastUpdateMs;
        long holdUntilMs;

        BossTrailState(float progress, long nowMs) {
            this.trailingProgress = progress;
            this.lastProgress = progress;
            this.lastUpdateMs = nowMs;
            this.holdUntilMs = 0L;
        }
    }

    private static final Map<UUID, BossTrailState> BOSS_TRAILS = new HashMap<>();

    // Per-frame BossHealthOverlay pass tracker & unified Spiegel encounter state
    private static final Set<UUID> SEEN_BOSS_EVENTS_IN_PASS = new HashSet<>();
    private static boolean unifiedSpiegelRenderedInPass = false;
    private static int unifiedSpiegelPassY = Integer.MAX_VALUE;
    private static int lastBossEventY = Integer.MAX_VALUE;

    @Nullable
    private static UUID cachedEchoBossId = null;
    @Nullable
    private static Component cachedEchoBossName = null;
    private static float cachedEchoBossProgress = 1.0f;
    private static long cachedEchoBossSeenMs = 0L;

    @Nullable
    private static UUID cachedCoreBossId = null;
    @Nullable
    private static Component cachedCoreBossName = null;
    private static float cachedCoreBossProgress = 1.0f;
    private static long cachedCoreBossSeenMs = 0L;

    private static float lastKnownCoreProgress = -1.0f;
    private static long coreBlindspotFocusUntilMs = 0L;

    // Cached client-side ground raycast & smoothed flight telemetry
    @Nullable
    private static ResourceKey<Level> cachedFlightDim = null;
    private static long cachedFlightSampleTick = Long.MIN_VALUE;
    private static double cachedFlightSampleX = 0.0;
    private static double cachedFlightSampleY = 0.0;
    private static double cachedFlightSampleZ = 0.0;
    private static double cachedGroundHeight = 0.0;
    private static float smoothedDrainPerSec = 0.0f;
    private static float smoothedSpeedMult = 1.0f;
    private static boolean wasAirborne = false;
    private static long lastFlightHudMs = 0L;

    private ZoltraakHudRenderer() {}

    /** Registers all custom MC 26.4 HUD layers on the Mod Event Bus. */
    public static void onRegisterHudLayers(RegisterHudLayersEvent event) {
        event.registerAbove(
                VanillaHudLayers.HOTBAR,
                ZoltraakCinematicMod.id("arcane_hud"),
                ZoltraakHudRenderer::renderArcaneManaHud
        );
        event.registerAbove(
                VanillaHudLayers.HOTBAR,
                ZoltraakCinematicMod.id("flight_hud"),
                ZoltraakHudRenderer::renderFlightHud
        );
        event.registerAbove(
                VanillaHudLayers.CROSSHAIR,
                ZoltraakCinematicMod.id("convergent_charge_hud"),
                ZoltraakHudRenderer::renderConvergentChargeHud
        );
        event.registerAboveAll(
                ZoltraakCinematicMod.id("cinematic_screen_fx"),
                ZoltraakHudRenderer::renderScreenFxOverlay
        );
    }

    /** Clears transient HUD animation/cache state on world unload or logout. */
    public static void resetState() {
        BOSS_TRAILS.clear();
        endBossBarPass();
        cachedEchoBossId = null;
        cachedEchoBossName = null;
        cachedEchoBossProgress = 1.0f;
        cachedEchoBossSeenMs = 0L;
        cachedCoreBossId = null;
        cachedCoreBossName = null;
        cachedCoreBossProgress = 1.0f;
        cachedCoreBossSeenMs = 0L;
        lastKnownCoreProgress = -1.0f;
        coreBlindspotFocusUntilMs = 0L;
        cachedFlightDim = null;
        cachedFlightSampleTick = Long.MIN_VALUE;
        cachedGroundHeight = 0.0;
        smoothedDrainPerSec = 0.0f;
        smoothedSpeedMult = 1.0f;
        wasAirborne = false;
        lastFlightHudMs = 0L;
    }

    private static void endBossBarPass() {
        SEEN_BOSS_EVENTS_IN_PASS.clear();
        unifiedSpiegelRenderedInPass = false;
        unifiedSpiegelPassY = Integer.MAX_VALUE;
        lastBossEventY = Integer.MAX_VALUE;
    }

    // -------------------------------------------------------------------------
    // Pure Loader-Neutral Math Helpers (delegated to SpellMath)
    // -------------------------------------------------------------------------

    public static float advanceDamageTrail(float prevTrail, float currentProgress, float dtSeconds, boolean holdActive) {
        return SpellMath.advanceBossDamageTrail(prevTrail, currentProgress, dtSeconds, holdActive);
    }

    public static String resolveQualPhaseLabel(int phase, boolean cataclysmicCharging) {
        return SpellMath.resolveQualPhaseLabel(phase, cataclysmicCharging);
    }

    public static int resolveFlightManaTier(float manaRatio, boolean creative) {
        return SpellMath.resolveFlightManaTier(manaRatio, creative);
    }

    public static int computeFlightHudY(int guiHeight, boolean creativeOrSpectator, boolean extraStatusRows) {
        return SpellMath.computeFlightHudY(guiHeight, creativeOrSpectator, extraStatusRows);
    }

    // -------------------------------------------------------------------------
    // 1. Compact 0.80x Boss Health Bars & Unified Spiegel Encounter HUD
    // -------------------------------------------------------------------------

    public static void onRenderBossBar(CustomizeHudOverlayEvent.BossEventProgress event) {
        if (event.isCanceled()) {
            return;
        }
        LerpingBossEvent bossEvent = event.getBossEvent();
        if (bossEvent == null) {
            return;
        }

        UUID eventId = bossEvent.getId();
        int eventY = event.getY();
        if (SEEN_BOSS_EVENTS_IN_PASS.contains(eventId)
                || eventY < lastBossEventY
                || (unifiedSpiegelRenderedInPass && eventY <= unifiedSpiegelPassY)) {
            endBossBarPass();
        }
        SEEN_BOSS_EVENTS_IN_PASS.add(eventId);
        lastBossEventY = eventY;

        // Fast-path suppression for Bar 2 of the unified Spiegel encounter
        if (unifiedSpiegelRenderedInPass) {
            boolean echoKey = isTranslatableKey(bossEvent.getName(), FRIEREN_ECHO_TRANSLATION_KEY);
            boolean coreKey = !echoKey && isTranslatableKey(bossEvent.getName(), SPIEGEL_CORE_TRANSLATION_KEY);
            if (echoKey || coreKey) {
                long nowMs = System.currentTimeMillis();
                float prog = Math.clamp(bossEvent.getProgress(), 0.0f, 1.0f);
                if (echoKey) {
                    cachedEchoBossId = eventId;
                    cachedEchoBossName = bossEvent.getName();
                    cachedEchoBossProgress = prog;
                    cachedEchoBossSeenMs = nowMs;
                } else {
                    cachedCoreBossId = eventId;
                    cachedCoreBossName = bossEvent.getName();
                    cachedCoreBossProgress = prog;
                    cachedCoreBossSeenMs = nowMs;
                }
                updateBossTrail(eventId, prog, nowMs);
                event.setIncrement(0);
                event.setCanceled(true);
                return;
            }
        }

        Minecraft mc = Minecraft.getInstance();
        boolean qualKeyMatches = isTranslatableKey(bossEvent.getName(), QUAL_TRANSLATION_KEY);
        QualBossEntity trackedQual = ZoltraakCinematicClientEvents.findTrackedQualBoss(mc, bossEvent.getName(), qualKeyMatches);
        if (qualKeyMatches || trackedQual != null) {
            renderQualBossBar(event, mc, bossEvent, trackedQual);
            return;
        }

        long nowMs = System.currentTimeMillis();
        boolean echoKeyMatches = isTranslatableKey(bossEvent.getName(), FRIEREN_ECHO_TRANSLATION_KEY);
        FrierenEchoEntity trackedEcho = ZoltraakCinematicClientEvents.findTrackedFrierenEcho(mc, bossEvent.getName(), echoKeyMatches);
        if (echoKeyMatches || trackedEcho != null) {
            cachedEchoBossId = eventId;
            cachedEchoBossName = bossEvent.getName();
            cachedEchoBossProgress = Math.clamp(bossEvent.getProgress(), 0.0f, 1.0f);
            cachedEchoBossSeenMs = nowMs;
            handleUnifiedSpiegelBossBar(event, mc, bossEvent, true, trackedEcho, null, nowMs);
            return;
        }

        boolean coreKeyMatches = isTranslatableKey(bossEvent.getName(), SPIEGEL_CORE_TRANSLATION_KEY);
        SpiegelCoreEntity trackedCore = ZoltraakCinematicClientEvents.findTrackedSpiegelCore(mc, bossEvent.getName(), coreKeyMatches);
        if (coreKeyMatches || trackedCore != null) {
            cachedCoreBossId = eventId;
            cachedCoreBossName = bossEvent.getName();
            cachedCoreBossProgress = Math.clamp(bossEvent.getProgress(), 0.0f, 1.0f);
            cachedCoreBossSeenMs = nowMs;
            handleUnifiedSpiegelBossBar(event, mc, bossEvent, false, null, trackedCore, nowMs);
        }
    }

    private static void renderQualBossBar(
            CustomizeHudOverlayEvent.BossEventProgress event,
            Minecraft mc,
            LerpingBossEvent bossEvent,
            @Nullable QualBossEntity tracked
    ) {
        GuiGraphicsExtractor graphics = event.getGuiGraphics();
        Font font = mc.font;
        if (graphics == null || font == null) {
            return;
        }

        long nowMs = System.currentTimeMillis();
        float progress = Math.clamp(bossEvent.getProgress(), 0.0f, 1.0f);
        float trailProgress = updateBossTrail(bossEvent.getId(), progress, nowMs);

        int phase = (tracked != null)
                ? Math.clamp(tracked.getPhase(), 1, 4)
                : QualBossEntity.computePhaseForHealthRatio(progress);
        boolean cataclysmic = (tracked != null && tracked.isCataclysmicCharging());

        int centerX = graphics.guiWidth() / 2;
        int topY = SpellMath.computeCompactBossTopY(event.getY());
        int barX = -(BOSS_FRAME_W / 2);
        int barY = 12;

        graphics.pose().pushMatrix();
        try {
            graphics.pose().translate((float) centerX, (float) topY);
            graphics.pose().scale(SpellMath.BOSS_HUD_SCALE, SpellMath.BOSS_HUD_SCALE);

            // 1. Dead-center Boss Title (full clearance above horns for Thai vowels & tone marks)
            Component titleComp = bossEvent.getName();
            int titleW = font.width(titleComp);
            int titleColor = (phase >= 4 || cataclysmic) ? 0xFFFF82B4 : 0xFFFFCCF8;
            graphics.text(font, titleComp, -titleW / 2, 0, titleColor, true);

            // 2. Ornate Curved Bone-Horn & Obsidian Frame (228x28 scaled by 0.80x -> 182.4px)
            graphics.blit(GuiPipeline.TEXTURED, HUD_ATLAS, barX, barY, 0.0f, 0.0f, BOSS_FRAME_W, BOSS_FRAME_H, ATLAS_SIZE, ATLAS_SIZE);

            int fillW = Math.round(BOSS_FILL_W * progress);
            if (progress > 0.0005f && fillW < 1) {
                fillW = 1;
            }
            int trailW = Math.round(BOSS_FILL_W * trailProgress);

            // 3. Delayed White-Rose Damage Trail
            if (trailW > fillW) {
                graphics.blit(
                        GuiPipeline.TEXTURED, HUD_ATLAS,
                        barX + BOSS_FILL_OFF_X, barY + BOSS_FILL_OFF_Y,
                        0.0f, 32.0f, trailW, BOSS_FILL_H, ATLAS_SIZE, ATLAS_SIZE
                );
            }

            // 4. Live Phase Health Fill (Phase 4 & Cataclysmic animate 32px periodic void-plasma lightning)
            if (fillW > 0) {
                int fillU = 0;
                int fillV;
                if (phase >= 4 || cataclysmic) {
                    fillU = (int) ((nowMs / 45L) % 32L);
                    fillV = 62;
                } else if (phase == 3) {
                    fillV = 52;
                } else {
                    fillV = 42;
                }
                graphics.blit(
                        GuiPipeline.TEXTURED, HUD_ATLAS,
                        barX + BOSS_FILL_OFF_X, barY + BOSS_FILL_OFF_Y,
                        (float) fillU, (float) fillV, fillW, BOSS_FILL_H, ATLAS_SIZE, ATLAS_SIZE
                );
            }

            // 5. Rim Phase Threshold Pips (20%, 40%, 75%)
            graphics.blit(
                    GuiPipeline.TEXTURED, HUD_ATLAS,
                    barX + BOSS_FILL_OFF_X, barY + 10,
                    0.0f, 74.0f, BOSS_FILL_W, 10, ATLAS_SIZE, ATLAS_SIZE
            );

            // 6. Swappable Demon-Eye Crown Jewel (12x9)
            int eyeU = (phase >= 4 || cataclysmic) ? 224 : (phase == 3 ? 208 : 192);
            graphics.blit(GuiPipeline.TEXTURED, HUD_ATLAS, barX + 108, barY + 3, (float) eyeU, 74.0f, 12, 9, ATLAS_SIZE, ATLAS_SIZE);

            // 7. Symmetrical Bottom Row: Dynamic-Width Obsidian Phase Pill (left) + Live HP (right)
            String phaseLabel = resolveQualPhaseLabel(phase, cataclysmic);
            int labelW = font.width(phaseLabel);
            int pillW = Math.clamp(labelW + 12, 44, BOSS_PILL_ATLAS_W);
            int pillX = barX + BOSS_FILL_OFF_X;
            int pillY = barY + BOSS_PILL_OFF_Y;
            drawDynamicPill(graphics, pillX, pillY, pillW);

            int phaseTextColor;
            if (phase >= 4 || cataclysmic) {
                boolean flash = ((nowMs / 240L) & 1L) == 0L;
                phaseTextColor = flash ? 0xFFFF698A : 0xFFFFB8CC;
            } else if (phase == 3) {
                phaseTextColor = 0xFFFF98DC;
            } else {
                phaseTextColor = 0xFFDAB9FF;
            }
            graphics.text(font, phaseLabel, pillX + (pillW - labelW) / 2, pillY + 2, phaseTextColor, false);

            String hpText;
            if (tracked != null) {
                int curHp = Math.max(0, (int) Math.ceil(tracked.getHealth()));
                int maxHp = Math.max(1, Math.round(tracked.getMaxHealth()));
                hpText = curHp + " / " + maxHp;
            } else {
                hpText = Math.round(progress * 100.0f) + "%";
            }
            int hpW = font.width(hpText);
            graphics.text(font, hpText, barX + BOSS_FILL_OFF_X + BOSS_FILL_W - hpW, pillY + 2, 0xFFE0D0F0, true);
        } finally {
            graphics.pose().popMatrix();
        }

        event.setIncrement(BOSS_STACK_INCREMENT);
        event.setCanceled(true);
    }

    private static void drawDynamicPill(GuiGraphicsExtractor graphics, int x, int y, int width) {
        int clampedW = Math.clamp(width, 16, BOSS_PILL_ATLAS_W);
        int halfL = clampedW / 2;
        int halfR = clampedW - halfL;
        graphics.blit(GuiPipeline.TEXTURED, HUD_ATLAS, x, y, 0.0f, 88.0f, halfL, BOSS_PILL_ATLAS_H, ATLAS_SIZE, ATLAS_SIZE);
        graphics.blit(
                GuiPipeline.TEXTURED, HUD_ATLAS,
                x + halfL, y,
                (float) (BOSS_PILL_ATLAS_W - halfR), 88.0f, halfR, BOSS_PILL_ATLAS_H, ATLAS_SIZE, ATLAS_SIZE
        );
    }

    private static void handleUnifiedSpiegelBossBar(
            CustomizeHudOverlayEvent.BossEventProgress event,
            Minecraft mc,
            LerpingBossEvent currentEvent,
            boolean currentIsEcho,
            @Nullable FrierenEchoEntity matchedEcho,
            @Nullable SpiegelCoreEntity matchedCore,
            long nowMs
    ) {
        if (unifiedSpiegelRenderedInPass) {
            updateBossTrail(currentEvent.getId(), Math.clamp(currentEvent.getProgress(), 0.0f, 1.0f), nowMs);
            event.setIncrement(0);
            event.setCanceled(true);
            return;
        }

        GuiGraphicsExtractor graphics = event.getGuiGraphics();
        Font font = mc.font;
        if (graphics == null || font == null) {
            return;
        }

        Entity anchor = currentIsEcho ? matchedEcho : matchedCore;
        FrierenEchoEntity echo = currentIsEcho
                ? matchedEcho
                : ZoltraakCinematicClientEvents.findNearbyTrackedFrierenEcho(mc, anchor, COUNTERPART_MAX_DIST_SQ);
        SpiegelCoreEntity core = currentIsEcho
                ? ZoltraakCinematicClientEvents.findNearbyTrackedSpiegelCore(mc, anchor, COUNTERPART_MAX_DIST_SQ)
                : matchedCore;

        boolean echoEventFresh = !currentIsEcho
                && cachedEchoBossId != null
                && (nowMs - cachedEchoBossSeenMs) <= COUNTERPART_EVENT_TTL_MS
                && (core == null || !core.isExposed());
        boolean coreEventFresh = currentIsEcho
                && cachedCoreBossId != null
                && (nowMs - cachedCoreBossSeenMs) <= COUNTERPART_EVENT_TTL_MS;

        boolean echoActive = (echo != null && echo.isAlive()) || currentIsEcho || echoEventFresh;
        boolean coreActive = (core != null && core.isAlive()) || !currentIsEcho || coreEventFresh;

        float echoProgress;
        if (currentIsEcho) {
            echoProgress = Math.clamp(currentEvent.getProgress(), 0.0f, 1.0f);
        } else if (echo != null) {
            echoProgress = Math.clamp(echo.getHealth() / Math.max(1.0f, echo.getMaxHealth()), 0.0f, 1.0f);
            if (echoEventFresh) {
                echoProgress = cachedEchoBossProgress;
            }
        } else {
            echoProgress = echoEventFresh ? cachedEchoBossProgress : 0.0f;
        }
        UUID echoTrailId = currentIsEcho
                ? currentEvent.getId()
                : (cachedEchoBossId != null ? cachedEchoBossId : (echo != null ? echo.getUUID() : currentEvent.getId()));
        Component echoTitle = currentIsEcho
                ? currentEvent.getName()
                : (cachedEchoBossName != null ? cachedEchoBossName
                : (echo != null ? echo.getDisplayName() : Component.translatable(FRIEREN_ECHO_TRANSLATION_KEY)));

        float coreProgress;
        if (!currentIsEcho) {
            coreProgress = Math.clamp(currentEvent.getProgress(), 0.0f, 1.0f);
        } else if (core != null) {
            coreProgress = Math.clamp(core.getHealth() / Math.max(1.0f, core.getMaxHealth()), 0.0f, 1.0f);
            if (coreEventFresh) {
                coreProgress = cachedCoreBossProgress;
            }
        } else {
            coreProgress = coreEventFresh ? cachedCoreBossProgress : 1.0f;
        }
        UUID coreTrailId = !currentIsEcho
                ? currentEvent.getId()
                : (cachedCoreBossId != null ? cachedCoreBossId : (core != null ? core.getUUID() : currentEvent.getId()));
        Component coreTitle = !currentIsEcho
                ? currentEvent.getName()
                : (cachedCoreBossName != null ? cachedCoreBossName
                : (core != null ? core.getDisplayName() : Component.translatable(SPIEGEL_CORE_TRANSLATION_KEY)));

        boolean coreExposed = core != null && core.isExposed();
        int exposedSecs = core != null ? Math.max(1, (core.getExposedTicks() + 19) / 20) : 0;
        boolean coreDeflecting = core != null && core.getDeflectFlashTicks() > 0;
        boolean blindspot = (echo != null && echo.isInBlindspot())
                || (core != null && core.isBlindspotActive() && !coreExposed);

        if (coreActive) {
            if (lastKnownCoreProgress >= 0.0f
                    && !coreExposed
                    && echoActive
                    && coreProgress < lastKnownCoreProgress - 0.002f) {
                coreBlindspotFocusUntilMs = nowMs + CORE_BLINDSPOT_FOCUS_MS;
            }
            lastKnownCoreProgress = coreProgress;
        }

        boolean blindspotCoreFocus = coreActive && nowMs < coreBlindspotFocusUntilMs;
        boolean focusCore = coreActive && SpellMath.shouldFocusSpiegelCoreInUnifiedBar(
                coreExposed, echoActive, blindspotCoreFocus
        );

        float echoTrail = echoActive ? updateBossTrail(echoTrailId, echoProgress, nowMs) : echoProgress;
        float coreTrail = coreActive ? updateBossTrail(coreTrailId, coreProgress, nowMs) : coreProgress;

        int centerX = graphics.guiWidth() / 2;
        int topY = SpellMath.computeCompactBossTopY(event.getY());
        int barX = -(BOSS_FRAME_W / 2);
        int barY = 12;

        graphics.pose().pushMatrix();
        try {
            graphics.pose().translate((float) centerX, (float) topY);
            graphics.pose().scale(SpellMath.BOSS_HUD_SCALE, SpellMath.BOSS_HUD_SCALE);

            if (focusCore) {
                renderUnifiedCoreFocusContent(
                        graphics, font, nowMs, barX, barY,
                        coreTitle, coreProgress, coreTrail, core,
                        coreExposed, exposedSecs, blindspot,
                        echoActive, echo, echoProgress
                );
            } else {
                renderUnifiedEchoFocusContent(
                        graphics, font, nowMs, barX, barY,
                        echoTitle, echoProgress, echoTrail, echo,
                        blindspot, coreActive, core, coreProgress, coreDeflecting
                );
            }
        } finally {
            graphics.pose().popMatrix();
        }

        unifiedSpiegelRenderedInPass = true;
        unifiedSpiegelPassY = event.getY();
        event.setIncrement(BOSS_STACK_INCREMENT);
        event.setCanceled(true);
    }

    private static void renderUnifiedEchoFocusContent(
            GuiGraphicsExtractor graphics,
            Font font,
            long nowMs,
            int barX,
            int barY,
            Component titleComp,
            float progress,
            float trailProgress,
            @Nullable FrierenEchoEntity echo,
            boolean blindspot,
            boolean showCoreBadge,
            @Nullable SpiegelCoreEntity core,
            float coreProgress,
            boolean coreDeflecting
    ) {
        int phase = (echo != null)
                ? Math.clamp(echo.getPhase(), 1, 3)
                : SpiegelEncounterMath.computeFrierenEchoPhase(progress);
        boolean heightOfMagic = echo != null && echo.getTelegraphTicks() > 0;

        int titleW = font.width(titleComp);
        int titleColor = blindspot ? 0xFFA6F2FF : (heightOfMagic ? 0xFFFFE28A : 0xFFE6DCFF);
        graphics.text(font, titleComp, -titleW / 2, 0, titleColor, true);

        graphics.blit(GuiPipeline.TEXTURED, SPIEGEL_HUD_ATLAS, barX, barY, 0.0f, 0.0f, BOSS_FRAME_W, BOSS_FRAME_H, SPIEGEL_ATLAS_W, SPIEGEL_ATLAS_H);

        int fillW = Math.round(BOSS_FILL_W * progress);
        if (progress > 0.0005f && fillW < 1) {
            fillW = 1;
        }
        int trailW = Math.round(BOSS_FILL_W * trailProgress);

        if (trailW > fillW) {
            graphics.blit(GuiPipeline.TEXTURED, SPIEGEL_HUD_ATLAS, barX + BOSS_FILL_OFF_X, barY + BOSS_FILL_OFF_Y, 0.0f, 32.0f, trailW, BOSS_FILL_H, SPIEGEL_ATLAS_W, SPIEGEL_ATLAS_H);
        }

        if (fillW > 0) {
            int fillU = 0;
            int fillV;
            if (blindspot) {
                fillU = (int) ((nowMs / 35L) % 32L);
                fillV = 82;
            } else if (phase >= 3 || heightOfMagic) {
                fillU = (int) ((nowMs / 45L) % 32L);
                fillV = 62;
            } else if (phase == 2) {
                fillV = 52;
            } else {
                fillV = 42;
            }
            graphics.blit(GuiPipeline.TEXTURED, SPIEGEL_HUD_ATLAS, barX + BOSS_FILL_OFF_X, barY + BOSS_FILL_OFF_Y, (float) fillU, (float) fillV, fillW, BOSS_FILL_H, SPIEGEL_ATLAS_W, SPIEGEL_ATLAS_H);
        }

        graphics.blit(GuiPipeline.TEXTURED, SPIEGEL_HUD_ATLAS, barX + BOSS_FILL_OFF_X, barY + 10, 0.0f, 94.0f, BOSS_FILL_W, 10, SPIEGEL_ATLAS_W, SPIEGEL_ATLAS_H);

        int gemU = blindspot ? 208 : ((phase >= 3 || heightOfMagic) ? 224 : 192);
        graphics.blit(GuiPipeline.TEXTURED, SPIEGEL_HUD_ATLAS, barX + 108, barY + 3, (float) gemU, 94.0f, 12, 9, SPIEGEL_ATLAS_W, SPIEGEL_ATLAS_H);

        String phaseLabel = SpellMath.resolveFrierenEchoPhaseLabel(phase, blindspot, heightOfMagic);
        int labelW = font.width(phaseLabel);
        int pillW = Math.clamp(labelW + 12, 46, 108);
        int pillX = barX + BOSS_FILL_OFF_X;
        int pillY = barY + BOSS_PILL_OFF_Y;
        drawDynamicSpiegelPill(graphics, pillX, pillY, pillW);

        int phaseTextColor;
        if (blindspot) {
            phaseTextColor = ((nowMs / 180L) & 1L) == 0L ? 0xFFA6F5FF : 0xFFFFFFFF;
        } else if (heightOfMagic || phase >= 3) {
            phaseTextColor = 0xFFFFE28A;
        } else if (phase == 2) {
            phaseTextColor = 0xFF9EEBFF;
        } else {
            phaseTextColor = 0xFFE2C8FF;
        }
        graphics.text(font, phaseLabel, pillX + (pillW - labelW) / 2, pillY + 2, phaseTextColor, false);

        String hpText;
        if (echo != null) {
            int curHp = Math.max(0, (int) Math.ceil(echo.getHealth()));
            int maxHp = Math.max(1, Math.round(echo.getMaxHealth()));
            hpText = showCoreBadge ? (curHp + "/" + maxHp) : (curHp + " / " + maxHp);
        } else {
            hpText = Math.round(progress * 100.0f) + "%";
        }
        int rightEdgeX = barX + BOSS_FILL_OFF_X + BOSS_FILL_W;
        int hpW = font.width(hpText);
        int hpX = rightEdgeX - hpW;
        graphics.text(font, hpText, hpX, pillY + 2, 0xFFE6EEFF, true);

        if (showCoreBadge) {
            int coreCur = (core != null) ? Math.max(0, (int) Math.ceil(core.getHealth())) : -1;
            int coreMax = (core != null) ? Math.max(1, Math.round(core.getMaxHealth())) : -1;
            int corePct = Math.round(coreProgress * 100.0f);
            drawInlineSecondaryCrystalBadge(
                    graphics, font, nowMs,
                    pillX + pillW, hpX, pillY,
                    coreCur, coreMax, corePct,
                    true, blindspot, coreDeflecting
            );
        }
    }

    private static void renderUnifiedCoreFocusContent(
            GuiGraphicsExtractor graphics,
            Font font,
            long nowMs,
            int barX,
            int barY,
            Component titleComp,
            float progress,
            float trailProgress,
            @Nullable SpiegelCoreEntity core,
            boolean exposed,
            int exposedSecs,
            boolean blindspot,
            boolean showEchoBadge,
            @Nullable FrierenEchoEntity echo,
            float echoProgress
    ) {
        int titleW = font.width(titleComp);
        int titleColor = exposed ? 0xFFFFB4C8 : (blindspot ? 0xFFA6F5FF : 0xFFDCC4FF);
        graphics.text(font, titleComp, -titleW / 2, 0, titleColor, true);

        graphics.blit(GuiPipeline.TEXTURED, SPIEGEL_HUD_ATLAS, barX, barY, 0.0f, 0.0f, BOSS_FRAME_W, BOSS_FRAME_H, SPIEGEL_ATLAS_W, SPIEGEL_ATLAS_H);

        int fillW = Math.round(BOSS_FILL_W * progress);
        if (progress > 0.0005f && fillW < 1) {
            fillW = 1;
        }
        int trailW = Math.round(BOSS_FILL_W * trailProgress);

        if (trailW > fillW) {
            graphics.blit(GuiPipeline.TEXTURED, SPIEGEL_HUD_ATLAS, barX + BOSS_FILL_OFF_X, barY + BOSS_FILL_OFF_Y, 0.0f, 32.0f, trailW, BOSS_FILL_H, SPIEGEL_ATLAS_W, SPIEGEL_ATLAS_H);
        }

        if (fillW > 0) {
            int fillU = 0;
            int fillV;
            if (exposed) {
                fillV = 72;
            } else if (blindspot) {
                fillU = (int) ((nowMs / 35L) % 32L);
                fillV = 82;
            } else {
                fillV = 42;
            }
            graphics.blit(GuiPipeline.TEXTURED, SPIEGEL_HUD_ATLAS, barX + BOSS_FILL_OFF_X, barY + BOSS_FILL_OFF_Y, (float) fillU, (float) fillV, fillW, BOSS_FILL_H, SPIEGEL_ATLAS_W, SPIEGEL_ATLAS_H);
        }

        int gemU = exposed ? 240 : (blindspot ? 208 : 192);
        graphics.blit(GuiPipeline.TEXTURED, SPIEGEL_HUD_ATLAS, barX + 108, barY + 3, (float) gemU, 94.0f, 12, 9, SPIEGEL_ATLAS_W, SPIEGEL_ATLAS_H);

        String statusLabel = SpellMath.resolveSpiegelCoreStatusLabel(exposed, exposedSecs, blindspot);
        int labelW = font.width(statusLabel);
        int pillW = Math.clamp(labelW + 12, 46, 108);
        int pillX = barX + BOSS_FILL_OFF_X;
        int pillY = barY + BOSS_PILL_OFF_Y;
        drawDynamicSpiegelPill(graphics, pillX, pillY, pillW);

        int statusColor;
        if (exposed) {
            statusColor = ((nowMs / 220L) & 1L) == 0L ? 0xFFFF96B4 : 0xFFFFE0A0;
        } else if (blindspot) {
            statusColor = ((nowMs / 180L) & 1L) == 0L ? 0xFFA6F5FF : 0xFFFFFFFF;
        } else {
            statusColor = 0xFFCDE2F7;
        }
        graphics.text(font, statusLabel, pillX + (pillW - labelW) / 2, pillY + 2, statusColor, false);

        boolean includeEchoTag = showEchoBadge && !exposed;
        String hpText;
        if (core != null) {
            int curHp = Math.max(0, (int) Math.ceil(core.getHealth()));
            int maxHp = Math.max(1, Math.round(core.getMaxHealth()));
            hpText = includeEchoTag ? (curHp + "/" + maxHp) : (curHp + " / " + maxHp);
        } else {
            hpText = Math.round(progress * 100.0f) + "%";
        }
        int rightEdgeX = barX + BOSS_FILL_OFF_X + BOSS_FILL_W;
        int hpW = font.width(hpText);
        int hpX = rightEdgeX - hpW;
        graphics.text(font, hpText, hpX, pillY + 2, 0xFFE6EEFF, true);

        if (includeEchoTag) {
            int echoCur = (echo != null) ? Math.max(0, (int) Math.ceil(echo.getHealth())) : -1;
            int echoMax = (echo != null) ? Math.max(1, Math.round(echo.getMaxHealth())) : -1;
            int echoPct = Math.round(echoProgress * 100.0f);
            drawInlineSecondaryCrystalBadge(
                    graphics, font, nowMs,
                    pillX + pillW, hpX, pillY,
                    echoCur, echoMax, echoPct,
                    false, false, false
            );
        }
    }

    private static void drawInlineSecondaryCrystalBadge(
            GuiGraphicsExtractor graphics,
            Font font,
            long nowMs,
            int pillEndX,
            int primaryHpX,
            int pillY,
            int secCurHp,
            int secMaxHp,
            int fallbackPct,
            boolean isCoreCrystal,
            boolean blindspot,
            boolean deflectFlash
    ) {
        int minSafeX = Math.max(10, pillEndX + 6);
        int rightLimitX = primaryHpX - 6;
        if (rightLimitX - minSafeX < 18) {
            return;
        }

        String fullText = SpellMath.formatUnifiedSpiegelSecondaryHp(secCurHp, secMaxHp, fallbackPct, false);
        int gemAndGapW = 8;
        int badgeW = gemAndGapW + font.width(fullText);
        String chosenText = fullText;
        if (rightLimitX - badgeW < minSafeX) {
            chosenText = SpellMath.formatUnifiedSpiegelSecondaryHp(secCurHp, secMaxHp, fallbackPct, true);
            badgeW = gemAndGapW + font.width(chosenText);
            if (rightLimitX - badgeW < minSafeX) {
                return;
            }
        }

        int badgeX = rightLimitX - badgeW;
        int gemY = pillY + 2;
        int spineCol;
        int bodyCol;
        int glintCol;
        int textCol;

        if (!isCoreCrystal) {
            spineCol = 0xFF6B5B95;
            bodyCol = 0xFFD8C8FF;
            glintCol = 0xFFFFFFFF;
            textCol = 0xFFD6CEEE;
        } else if (deflectFlash) {
            spineCol = 0xFFD6B8FF;
            bodyCol = 0xFFFFFFFF;
            glintCol = 0xFFFFFFFF;
            textCol = 0xFFFFFFFF;
        } else if (blindspot) {
            boolean flash = ((nowMs / 180L) & 1L) == 0L;
            spineCol = 0xFF1E7E9E;
            bodyCol = flash ? 0xFF7AF6FF : 0xFF3FD4F7;
            glintCol = 0xFFFFFFFF;
            textCol = flash ? 0xFFA6F8FF : 0xFFFFFFFF;
        } else {
            spineCol = 0xFF4B1E78;
            bodyCol = 0xFFB56EFF;
            glintCol = 0xFFF7E8FF;
            textCol = 0xFFD6BAFF;
        }

        graphics.fill(badgeX + 2, gemY, badgeX + 3, gemY + 7, spineCol);
        graphics.fill(badgeX + 1, gemY + 1, badgeX + 4, gemY + 6, bodyCol);
        graphics.fill(badgeX, gemY + 2, badgeX + 5, gemY + 5, bodyCol);
        graphics.fill(badgeX + 1, gemY + 2, badgeX + 3, gemY + 4, glintCol);

        graphics.text(font, chosenText, badgeX + gemAndGapW, pillY + 2, textCol, true);
    }

    private static void drawDynamicSpiegelPill(GuiGraphicsExtractor graphics, int x, int y, int width) {
        int clampedW = Math.clamp(width, 16, 128);
        if (clampedW <= SPIEGEL_PILL_ATLAS_W) {
            int halfL = clampedW / 2;
            int halfR = clampedW - halfL;
            graphics.blit(GuiPipeline.TEXTURED, SPIEGEL_HUD_ATLAS, x, y, 0.0f, 108.0f, halfL, BOSS_PILL_ATLAS_H, SPIEGEL_ATLAS_W, SPIEGEL_ATLAS_H);
            graphics.blit(
                    GuiPipeline.TEXTURED, SPIEGEL_HUD_ATLAS,
                    x + halfL, y,
                    (float) (SPIEGEL_PILL_ATLAS_W - halfR), 108.0f, halfR, BOSS_PILL_ATLAS_H, SPIEGEL_ATLAS_W, SPIEGEL_ATLAS_H
            );
            return;
        }
        int leftHalf = clampedW / 2;
        int rightHalf = clampedW - leftHalf;
        int drawX = x;
        graphics.blit(GuiPipeline.TEXTURED, SPIEGEL_HUD_ATLAS, drawX, y, 0.0f, 108.0f, 2, BOSS_PILL_ATLAS_H, SPIEGEL_ATLAS_W, SPIEGEL_ATLAS_H);
        drawX += 2;
        int remL = leftHalf - 2;
        while (remL > 0) {
            int seg = Math.min(remL, 40);
            graphics.blit(GuiPipeline.TEXTURED, SPIEGEL_HUD_ATLAS, drawX, y, 2.0f, 108.0f, seg, BOSS_PILL_ATLAS_H, SPIEGEL_ATLAS_W, SPIEGEL_ATLAS_H);
            drawX += seg;
            remL -= seg;
        }
        int remR = rightHalf - 2;
        while (remR > 0) {
            int seg = Math.min(remR, 40);
            graphics.blit(GuiPipeline.TEXTURED, SPIEGEL_HUD_ATLAS, drawX, y, 42.0f, 108.0f, seg, BOSS_PILL_ATLAS_H, SPIEGEL_ATLAS_W, SPIEGEL_ATLAS_H);
            drawX += seg;
            remR -= seg;
        }
        graphics.blit(GuiPipeline.TEXTURED, SPIEGEL_HUD_ATLAS, drawX, y, 82.0f, 108.0f, 2, BOSS_PILL_ATLAS_H, SPIEGEL_ATLAS_W, SPIEGEL_ATLAS_H);
    }

    private static boolean isTranslatableKey(@Nullable Component name, String key) {
        if (name == null) {
            return false;
        }
        if (name.getContents() instanceof TranslatableContents tc && key.equals(tc.getKey())) {
            return true;
        }
        for (Component sibling : name.getSiblings()) {
            if (sibling != null
                    && sibling.getContents() instanceof TranslatableContents tc
                    && key.equals(tc.getKey())) {
                return true;
            }
        }
        return false;
    }

    private static float updateBossTrail(UUID bossId, float currentProgress, long nowMs) {
        BossTrailState state = BOSS_TRAILS.get(bossId);
        if (state == null) {
            state = new BossTrailState(currentProgress, nowMs);
            BOSS_TRAILS.put(bossId, state);
            pruneStaleBossTrails(nowMs);
            return currentProgress;
        }

        if (currentProgress < state.lastProgress - 0.002f) {
            state.holdUntilMs = nowMs + TRAIL_HOLD_MS;
        }
        float dtSec = Math.max(0.0f, (nowMs - state.lastUpdateMs) / 1000.0f);
        boolean holdActive = nowMs < state.holdUntilMs;
        state.trailingProgress = advanceDamageTrail(state.trailingProgress, currentProgress, dtSec, holdActive);
        state.lastProgress = currentProgress;
        state.lastUpdateMs = nowMs;

        if (BOSS_TRAILS.size() > 8) {
            pruneStaleBossTrails(nowMs);
        }
        return state.trailingProgress;
    }

    private static void pruneStaleBossTrails(long nowMs) {
        Iterator<Map.Entry<UUID, BossTrailState>> it = BOSS_TRAILS.entrySet().iterator();
        while (it.hasNext()) {
            if (nowMs - it.next().getValue().lastUpdateMs > TRAIL_EVICT_MS) {
                it.remove();
            }
        }
    }

    // -------------------------------------------------------------------------
    // 2. Standalone Arcane Mana / Cast / Recast / Selected Spell HUD
    // -------------------------------------------------------------------------

    public static void renderArcaneManaHud(GuiGraphicsExtractor graphics) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null || mc.level == null || mc.gui.hud.isHidden() || player.isSpectator()) {
            return;
        }
        if (CinematicRigController.requiresThirdPersonCamera()) {
            return;
        }

        Font font = mc.font;
        if (font == null) {
            return;
        }

        ArcanePlayerData data = player.getData(ModCinematicAttachments.ARCANE_PLAYER_DATA.get());
        if (data == null) {
            return;
        }

        float currentMana = Math.max(0.0f, data.getMana());
        float maxMana = resolvePlayerMaxMana(player);
        boolean creative = player.isCreative();
        float manaRatio = creative ? 1.0f : Math.clamp(currentMana / maxMana, 0.0f, 1.0f);

        // Resolve held Grimoire/Staff container or Spell Scroll
        SpellSlotEntry activeSlot = resolveActiveSelectedSpell(player);
        boolean holdingArcaneItem = isHoldingArcaneItem(player);
        boolean casting = data.isCasting();
        boolean hasRecast = !data.getRecasts().isEmpty();
        boolean hasCooldowns = !data.getCooldowns().snapshotRemaining().isEmpty();
        boolean manaDepleted = !creative && currentMana < maxMana - 0.5f;

        if (!holdingArcaneItem && !casting && !hasRecast && !hasCooldowns && !manaDepleted) {
            return;
        }

        int guiW = graphics.guiWidth();
        int guiH = graphics.guiHeight();

        // Bottom-left compact Frieren Arcane HUD panel (zero overlap with Hotbar / Flight HUD / Boss Bars)
        int panelX = 8;
        int panelW = 136;
        int panelH = (activeSlot != null) ? 40 : 20;
        int panelY = Math.max(8, guiH - panelH - 8);

        graphics.fill(panelX - 1, panelY - 1, panelX + panelW + 1, panelY + panelH + 1, 0xD8050814);
        graphics.fillGradient(panelX, panelY, panelX + panelW, panelY + panelH, 0xCC0D1326, 0xDD070A16);
        graphics.outline(panelX, panelY, panelW, panelH, 0xAA47B8E8);

        // Mana Bar strip
        int barX = panelX + 5;
        int barY = panelY + 5;
        int barW = panelW - 10;
        int barH = 8;
        graphics.fill(barX, barY, barX + barW, barY + barH, 0xCC050914);
        int fillW = Math.round(barW * manaRatio);
        if (manaRatio > 0.004f && fillW < 1) {
            fillW = 1;
        }
        if (fillW > 0) {
            int topCol = (manaRatio < 0.2f && !creative) ? 0xFFFF7A98 : 0xFF7BF2FF;
            int botCol = (manaRatio < 0.2f && !creative) ? 0xFFAA1E44 : 0xFF2378D8;
            graphics.fillGradient(barX, barY, barX + fillW, barY + barH, topCol, botCol);
        }
        graphics.outline(barX, barY, barW, barH, 0x8876D8FF);

        String manaLabel = creative
                ? "MP \u221E"
                : Math.round(currentMana) + " / " + Math.round(maxMana) + " MP";
        graphics.centeredText(font, manaLabel, barX + barW / 2, barY, 0xFFFFFFFF);

        // Selected Spell Card (below Mana Bar)
        if (activeSlot != null) {
            int rowY = panelY + 18;
            Identifier spellId = activeSlot.spellId();
            ArcaneSpell spell = ArcaneRegistries.getSpell(spellId);
            Identifier iconTex = ZoltraakCinematicMod.id("textures/gui/spell_icons/" + spellId.getPath() + ".png");

            graphics.fill(panelX + 5, rowY - 1, panelX + 23, rowY + 17, 0xCC080D1C);
            graphics.blit(GuiPipeline.TEXTURED, iconTex, panelX + 6, rowY, 0.0f, 0.0f, 16, 16, 16, 16);

            int remCd = data.getRemainingCooldown(spellId);
            if (remCd > 0) {
                graphics.fill(panelX + 6, rowY, panelX + 22, rowY + 16, 0x990A0D1E);
                String cdTxt = String.format(Locale.ROOT, "%.1f", remCd / 20.0f);
                graphics.centeredText(font, cdTxt, panelX + 14, rowY + 4, 0xFFFFB4C4);
            }
            graphics.outline(panelX + 5, rowY - 1, 18, 18, remCd > 0 ? 0xAAFF7A98 : 0xAAD4A23A);

            String spellName = (spell != null) ? spell.getDisplayName().getString() : spellId.getPath();
            String trimmedName = font.plainSubstrByWidth(spellName, panelW - 32);
            graphics.text(font, trimmedName, panelX + 26, rowY, 0xFFEAF6FF, true);

            String costStr = (spell != null)
                    ? (creative ? "Lv." + activeSlot.level() + " FREE" : "Lv." + activeSlot.level() + " \u00B7 " + spell.getManaCost(activeSlot.level()) + " MP")
                    : "Lv." + activeSlot.level();
            int subColor = (remCd > 0) ? 0xFFFFA8B8 : 0xFFF2D078;
            graphics.text(font, costStr, panelX + 26, rowY + 9, subColor, false);
        }

        // Active Recast Pill (stacked cleanly right above the Arcane Mana panel)
        if (hasRecast) {
            int recastY = panelY - 18;
            for (ArcaneRecastTracker.RecastEntry entry : data.getRecasts().snapshot().values()) {
                ArcaneSpell rSpell = ArcaneRegistries.getSpell(entry.spellId());
                String rName = rSpell != null ? rSpell.getDisplayName().getString() : entry.spellId();
                String rText = font.plainSubstrByWidth(rName, 80) + " "
                        + String.format(Locale.ROOT, "%.1fs", entry.remainingTicks() / 20.0f);
                float frac = entry.remainingFraction();

                graphics.fill(panelX, recastY, panelX + panelW, recastY + 14, 0xCC160E2B);
                int rFill = Math.round((panelW - 2) * frac);
                if (rFill > 0) {
                    graphics.fillGradient(panelX + 1, recastY + 11, panelX + 1 + rFill, recastY + 13, 0xFF8EF4FF, 0xFF9C66FF);
                }
                graphics.outline(panelX, recastY, panelW, 14, 0xCC9C66FF);
                graphics.text(font, "\u2726 " + rText, panelX + 4, recastY + 2, 0xFFD8F4FF, true);
                recastY -= 16;
                if (recastY < 16) {
                    break;
                }
            }
        }

        // Active Cast / Channel Progress Bar (centered neatly below crosshair / above hotbar)
        if (casting) {
            int total = Math.max(1, data.getCastDuration());
            float partial = graphics.partialTicks();
            float progress = Math.clamp((data.getCastElapsed() + partial) / (float) total, 0.0f, 1.0f);
            ArcaneSpell cSpell = ArcaneRegistries.getSpell(data.getCastingSpellId());
            String castTitle = cSpell != null ? cSpell.getDisplayName().getString() : data.getCastingSpellId();

            int cw = 112;
            int ch = 6;
            int cx = (guiW - cw) / 2;
            int cy = guiH / 2 + 28;
            graphics.fill(cx - 2, cy - 11, cx + cw + 2, cy + ch + 3, 0xBB070B18);
            graphics.outline(cx - 2, cy - 11, cw + 4, ch + 14, 0xAA47C3FF);
            graphics.centeredText(font, font.plainSubstrByWidth(castTitle, cw), guiW / 2, cy - 9, 0xFFCCF6FF);
            graphics.fill(cx, cy, cx + cw, cy + ch, 0xCC0A1020);
            int cFill = Math.round(cw * progress);
            if (cFill > 0) {
                graphics.fillGradient(cx, cy, cx + cFill, cy + ch, 0xFFFFE28A, 0xFF47C3FF);
            }
        }
    }

    @Nullable
    private static SpellSlotEntry resolveActiveSelectedSpell(LocalPlayer player) {
        SpellSlotEntry fromMain = extractSelectedFromStack(player.getMainHandItem());
        if (fromMain != null) {
            return fromMain;
        }
        return extractSelectedFromStack(player.getOffhandItem());
    }

    @Nullable
    private static SpellSlotEntry extractSelectedFromStack(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return null;
        }
        SpellContainerData container = stack.get(ModCinematicDataComponents.SPELL_CONTAINER.get());
        if (container != null && !container.isEmpty()) {
            Optional<SpellSlotEntry> sel = container.getSelectedSpell();
            if (sel.isPresent()) {
                return sel.get();
            }
        }
        SpellScrollData scroll = stack.get(ModCinematicDataComponents.SPELL_SCROLL.get());
        if (scroll != null && scroll.spellId() != null) {
            return new SpellSlotEntry(scroll.spellId(), scroll.level(), scroll.locked());
        }
        return null;
    }

    private static boolean isHoldingArcaneItem(LocalPlayer player) {
        return isArcaneFocusStack(player.getMainHandItem()) || isArcaneFocusStack(player.getOffhandItem());
    }

    private static boolean isArcaneFocusStack(ItemStack stack) {
        return stack != null && !stack.isEmpty()
                && (stack.has(ModCinematicDataComponents.SPELL_CONTAINER.get())
                || stack.has(ModCinematicDataComponents.SPELL_SCROLL.get())
                || stack.has(ModCinematicDataComponents.CASTING_IMPLEMENT.get()));
    }

    private static float resolvePlayerMaxMana(LocalPlayer player) {
        double maxManaAttr = ArcaneCoreMath.DEFAULT_MAX_MANA;
        try {
            if (player.getAttributes().hasAttribute(ModCinematicAttributes.MAX_MANA)) {
                maxManaAttr = player.getAttributeValue(ModCinematicAttributes.MAX_MANA);
            }
        } catch (IllegalArgumentException ignored) {
            maxManaAttr = ArcaneCoreMath.DEFAULT_MAX_MANA;
        }
        return (float) Math.max(1.0d, maxManaAttr > 0.0d ? maxManaAttr : ArcaneCoreMath.DEFAULT_MAX_MANA);
    }

    // -------------------------------------------------------------------------
    // 3. Flight Magic Status Bar HUD (RegisterHudLayersEvent)
    // -------------------------------------------------------------------------

    public static void renderFlightHud(GuiGraphicsExtractor graphics) {
        endBossBarPass();
        if (!ZoltraakCinematicConfig.isFlightHudEnabled()) {
            lastFlightHudMs = 0L;
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null || mc.level == null || mc.gui.hud.isHidden() || player.isSpectator()) {
            return;
        }
        if (CinematicRigController.requiresThirdPersonCamera()) {
            return;
        }

        MobEffectInstance flightEffect = player.getEffect(ModCinematicMobEffects.FLIGHT);
        if (flightEffect == null) {
            wasAirborne = false;
            lastFlightHudMs = 0L;
            return;
        }

        Font font = mc.font;
        if (font == null) {
            return;
        }

        boolean creative = player.isCreative();
        ArcanePlayerData arcaneData = player.getData(ModCinematicAttachments.ARCANE_PLAYER_DATA.get());
        float currentMana = arcaneData != null ? Math.max(0.0f, arcaneData.getMana()) : 0.0f;
        float maxMana = resolvePlayerMaxMana(player);
        float manaRatio = creative ? 1.0f : Math.clamp(currentMana / maxMana, 0.0f, 1.0f);
        int manaTier = resolveFlightManaTier(manaRatio, creative);

        boolean isAirborne = FlightController.isAirborneForAutoFlight(
                player.onGround(),
                player.isInWater(),
                player.isInLava(),
                player.isPassenger(),
                player.isFallFlying(),
                player.onClimbable()
        );
        boolean activeFlight = player.getAbilities().flying || isAirborne;

        double heightAboveGround = sampleClientGroundHeight(player);
        int spellLevel = Math.max(1, flightEffect.getAmplifier() + 1);

        double dx = player.getX() - player.xOld;
        double dy = player.getY() - player.yOld;
        double dz = player.getZ() - player.zOld;
        double dispSpeed = Math.sqrt(dx * dx + dy * dy + dz * dz);
        Vec3 vel = player.getDeltaMovement();
        double speed = Math.max(vel.length(), dispSpeed);
        double verticalClimb = Math.max(vel.y, dy);

        boolean scalingEnabled = ZoltraakCinematicConfig.isScaleCostWithMotion();
        float rawSpeedMult = activeFlight
                ? FlightController.computeSpeedMultiplier(
                        speed,
                        player.isSprinting(),
                        scalingEnabled,
                        ZoltraakCinematicConfig.getSpeedCostPower(),
                        ZoltraakCinematicConfig.getMaxSpeedScale())
                : 1.0f;

        float rawDrainPerSec = (activeFlight && !creative)
                ? FlightController.computeFlightDrainPerTick(
                        spellLevel,
                        speed,
                        verticalClimb,
                        player.isSprinting(),
                        heightAboveGround,
                        scalingEnabled,
                        ZoltraakCinematicConfig.getBaseManaPerSec(),
                        ZoltraakCinematicConfig.getManaSavePerLevel(),
                        ZoltraakCinematicConfig.getSpeedCostPower(),
                        ZoltraakCinematicConfig.getMaxSpeedScale(),
                        ZoltraakCinematicConfig.getHeightCostPower(),
                        ZoltraakCinematicConfig.getMaxHeightScale()) * 20.0f
                : 0.0f;

        long nowMs = System.currentTimeMillis();
        float dtSec = (lastFlightHudMs > 0L)
                ? Math.clamp((nowMs - lastFlightHudMs) / 1000.0f, 0.0f, 0.25f)
                : 0.05f;
        lastFlightHudMs = nowMs;

        if (activeFlight != wasAirborne) {
            smoothedDrainPerSec = rawDrainPerSec;
            smoothedSpeedMult = rawSpeedMult;
            wasAirborne = activeFlight;
        } else {
            float smoothAlpha = Math.clamp(dtSec * 10.0f, 0.05f, 1.0f);
            smoothedDrainPerSec = Mth.lerp(smoothAlpha, smoothedDrainPerSec, rawDrainPerSec);
            smoothedSpeedMult = Mth.lerp(smoothAlpha, smoothedSpeedMult, rawSpeedMult);
        }

        int guiW = graphics.guiWidth();
        int guiH = graphics.guiHeight();
        boolean extraStatusRows = player.getAirSupply() < player.getMaxAirSupply()
                || player.getAbsorptionAmount() > 0.0f;
        int fx = (guiW - FLIGHT_FRAME_W) / 2;
        int fy = computeFlightHudY(guiH, creative, extraStatusRows);

        // 1. Base Winged Frieren Frame (176x26)
        graphics.blit(GuiPipeline.TEXTURED, HUD_ATLAS, fx, fy, 0.0f, 112.0f, FLIGHT_FRAME_W, FLIGHT_FRAME_H, ATLAS_SIZE, ATLAS_SIZE);

        // 2. Live Mana Gauge Fill (132x6 at fx+30, fy+4)
        int fillW = Math.round(FLIGHT_FILL_W * manaRatio);
        if (manaRatio > 0.002f && fillW < 1) {
            fillW = 1;
        }
        int fillV = (manaTier == 2) ? 162 : ((manaTier == 1) ? 154 : 146);
        int fillTint = 0xFFFFFFFF;
        if (manaTier == 2) {
            int ch = Math.clamp(Math.round((0.84f + 0.16f * (float) Math.sin(nowMs * 0.012)) * 255.0f), 0, 255);
            fillTint = 0xFFFF0000 | (ch << 8) | ch;
        }
        if (fillW > 0) {
            graphics.blit(
                    GuiPipeline.TEXTURED, HUD_ATLAS,
                    fx + FLIGHT_FILL_OFF_X, fy + FLIGHT_FILL_OFF_Y,
                    0.0f, (float) fillV, fillW, FLIGHT_FILL_H, ATLAS_SIZE, ATLAS_SIZE, fillTint
            );
        }

        // 3. Quarter-Tick Glass Sheen Overlay
        graphics.blit(
                GuiPipeline.TEXTURED, HUD_ATLAS,
                fx + FLIGHT_FILL_OFF_X, fy + FLIGHT_FILL_OFF_Y,
                0.0f, 172.0f, FLIGHT_FILL_W, FLIGHT_FILL_H, ATLAS_SIZE, ATLAS_SIZE
        );

        // 3b. Frieren Crescent-Ruby Top Clasp Overlay
        graphics.blit(
                GuiPipeline.TEXTURED, HUD_ATLAS,
                fx + FLIGHT_CREST_OFF_X, fy,
                (float) FLIGHT_CREST_U, (float) FLIGHT_CREST_V, FLIGHT_CREST_W, FLIGHT_CREST_H, ATLAS_SIZE, ATLAS_SIZE
        );

        // 4. Left Medallion Wing Emblem
        int wingU = (manaTier == 2) ? 40 : (activeFlight ? 0 : 20);
        int bob = activeFlight ? ((Math.sin(nowMs * 0.0055) >= 0.0) ? -1 : 0) : 0;
        graphics.blit(GuiPipeline.TEXTURED, HUD_ATLAS, fx + 15, fy + 6 + bob, (float) wingU, 192.0f, 14, 13, ATLAS_SIZE, ATLAS_SIZE);

        // 5. Airy Navy-Glass Telemetry Strip
        int ty = fy + 13;
        int drainInt = Math.round(smoothedDrainPerSec);
        int dropU;
        int drainColor;
        String drainText;
        String formattedDrain = formatDrainPerSec(drainInt);
        if (creative) {
            dropU = 64;
            drainColor = 0xFF8BF2FF;
            drainText = "FREE";
        } else if (!activeFlight) {
            dropU = 64;
            drainColor = 0xFFA0BADE;
            drainText = "IDLE";
        } else if (manaTier == 2 || drainInt > 80) {
            dropU = 80;
            drainColor = 0xFFFF7D96;
            drainText = formattedDrain;
        } else if (manaTier == 1 || drainInt > 45) {
            dropU = 72;
            drainColor = 0xFFFFD76E;
            drainText = formattedDrain;
        } else {
            dropU = 64;
            drainColor = 0xFF8CF2FF;
            drainText = formattedDrain;
        }

        graphics.blit(GuiPipeline.TEXTURED, HUD_ATLAS, fx + 35, ty + 1, (float) dropU, 192.0f, 7, 7, ATLAS_SIZE, ATLAS_SIZE);
        graphics.text(font, drainText, fx + 44, ty + 1, drainColor, false);

        int altInt = Math.max(0, (int) Math.round(heightAboveGround));
        graphics.blit(GuiPipeline.TEXTURED, HUD_ATLAS, fx + 85, ty + 1, 90.0f, 192.0f, 7, 7, ATLAS_SIZE, ATLAS_SIZE);
        graphics.text(font, altInt + "m", fx + 94, ty + 1, 0xFFEEF6FF, false);

        int spdColor = (smoothedSpeedMult >= 1.8f) ? 0xFFFFE276 : 0xFFBCE4FF;
        String spdText = String.format(Locale.ROOT, "%.1fx", smoothedSpeedMult);
        graphics.blit(GuiPipeline.TEXTURED, HUD_ATLAS, fx + 121, ty + 1, 98.0f, 192.0f, 7, 7, ATLAS_SIZE, ATLAS_SIZE);
        graphics.text(font, spdText, fx + 130, ty + 1, spdColor, false);
    }

    // -------------------------------------------------------------------------
    // 4. Convergent Zoltraak Crosshair Charge Gauge (RegisterHudLayersEvent)
    // -------------------------------------------------------------------------

    public static void renderConvergentChargeHud(GuiGraphicsExtractor graphics) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null || mc.level == null || mc.gui.hud.isHidden() || player.isSpectator()) {
            return;
        }
        ZoltraakChargeCircleEntity circle = ZoltraakCinematicClientEvents.findLocalActiveChargeCircle(mc);
        if (circle == null) {
            return;
        }

        Font font = mc.font;
        if (font == null) {
            return;
        }

        float partial = graphics.partialTicks();
        float chargeRatio = circle.getSmoothedChargeRatio(partial);
        float affordRatio = circle.getAffordableRatio();
        boolean corrupted = circle.isCorrupted();
        int maxTicks = Math.max(1, circle.getMaxChargeTicks());
        float heldSec = (chargeRatio * maxTicks) / 20.0f;
        int tier = ZoltraakChargeMath.computeChargeTier(chargeRatio);
        boolean creative = player.isCreative();
        int nextMana = circle.getNextShotMana();
        int fireCdTicks = circle.getFireCooldownTicks();
        int minFireInterval = circle.getMinFireIntervalTicks();
        float smoothedCdTicks = fireCdTicks > 0 ? Math.max(0.0f, (float) fireCdTicks - partial) : 0.0f;
        float cdProgress = ZoltraakChargeMath.computeFireCooldownProgress(smoothedCdTicks, minFireInterval);
        long nowMs = System.currentTimeMillis();

        int centerX = graphics.guiWidth() / 2;
        int centerY = graphics.guiHeight() / 2;
        int barW = 72;
        int barH = 4;
        int bx = centerX - (barW / 2);
        int by = centerY + 15;

        int outerBorder = corrupted ? 0xE8170E2B : 0xE80A1830;
        int innerTrim = corrupted
                ? (tier >= 2 ? 0xFFB8ECFF : 0xFF7B63D4)
                : (tier >= 2 ? 0xFFFFF2B0 : 0xFF56A8E8);
        int trackBg = 0xCC070C18;

        graphics.fill(bx - 2, by - 2, bx + barW + 2, by + barH + 2, outerBorder);
        graphics.fill(bx - 1, by - 1, bx + barW + 1, by + barH + 1, innerTrim);
        graphics.fill(bx, by, bx + barW, by + barH, trackBg);

        int affordPx = Math.round(barW * Math.clamp(affordRatio, 0.0f, 1.0f));
        if (!creative && affordPx < barW) {
            graphics.fill(bx + affordPx, by, bx + barW, by + barH, 0x99260D1C);
        }

        int fillPx = Math.round(barW * chargeRatio);
        if (chargeRatio > 0.005f && fillPx < 1) {
            fillPx = 1;
        }
        if (fillPx > 0) {
            int bodyCol;
            int topCol;
            int botCol;
            boolean peakPulse = chargeRatio >= 0.99f && (((nowMs / 150L) & 1L) == 0L);
            if (corrupted) {
                if (tier >= 2) {
                    bodyCol = peakPulse ? 0xFFE6FAFF : 0xFFB4EBFF;
                    topCol = 0xFFFFFFFF;
                    botCol = 0xFF6B7CE0;
                } else if (tier == 1) {
                    bodyCol = 0xFFB86BFF;
                    topCol = 0xFFE5C4FF;
                    botCol = 0xFF5F32A8;
                } else {
                    bodyCol = 0xFF7B86E8;
                    topCol = 0xFFB4C2FF;
                    botCol = 0xFF3A3F8E;
                }
            } else {
                if (tier >= 2) {
                    bodyCol = peakPulse ? 0xFFFFFFFF : 0xFFFFF4C8;
                    topCol = 0xFFFFFFFF;
                    botCol = 0xFFFFC857;
                } else if (tier == 1) {
                    bodyCol = 0xFFFFD86B;
                    topCol = 0xFFFFF5C2;
                    botCol = 0xFFD99526;
                } else {
                    bodyCol = 0xFF5EE8FF;
                    topCol = 0xFFC2FAFF;
                    botCol = 0xFF287FD6;
                }
            }
            graphics.fill(bx, by, bx + fillPx, by + 1, topCol);
            graphics.fill(bx, by + 1, bx + fillPx, by + barH - 1, bodyCol);
            graphics.fill(bx, by + barH - 1, bx + fillPx, by + barH, botCol);
        }

        int pip1X = bx + Math.round(barW * ZoltraakChargeMath.TIER_EMPOWERED_THRESHOLD);
        int pip2X = bx + Math.round(barW * ZoltraakChargeMath.TIER_OVERCHARGED_THRESHOLD);
        graphics.fill(pip1X, by - 1, pip1X + 1, by + barH + 1, 0xCC0A0E1A);
        graphics.fill(pip2X, by - 1, pip2X + 1, by + barH + 1, 0xCC0A0E1A);

        if (!creative && affordPx > 0 && affordPx < barW) {
            graphics.fill(bx + affordPx, by - 2, bx + affordPx + 1, by + barH + 2, 0xFFFF7A9A);
        }

        if (fireCdTicks > 0 && cdProgress > 0.01f) {
            int cdPx = Math.max(1, Math.round(barW * cdProgress));
            int cdSweepCol = corrupted ? 0xFFD9A6FF : 0xFFFFD27A;
            graphics.fill(bx, by + barH + 1, bx + cdPx, by + barH + 2, cdSweepCol);
        }

        String timeStr = chargeRatio >= 0.995f
                ? "MAX"
                : String.format(Locale.ROOT, "%.1fs", heldSec);
        String manaStr = creative ? "FREE" : (nextMana + " MP");
        String baseLabel = timeStr + "  " + manaStr;
        String cdSuffix = fireCdTicks > 0
                ? String.format(Locale.ROOT, "  CD %.1fs", Math.max(0.1f, smoothedCdTicks / 20.0f))
                : "";

        int textColor;
        if (chargeRatio >= 0.995f) {
            textColor = corrupted ? 0xFFC7F6FF : 0xFFFFF4B8;
        } else if (!creative && chargeRatio >= affordRatio - 0.01f && affordRatio < 0.99f) {
            textColor = 0xFFFFA6B8;
        } else {
            textColor = corrupted ? 0xFFD9CCFF : 0xFFCCF2FF;
        }

        graphics.pose().pushMatrix();
        try {
            float txtScale = 0.75f;
            graphics.pose().translate((float) centerX, (float) (by + barH + 5));
            graphics.pose().scale(txtScale, txtScale);
            int baseW = font.width(baseLabel);
            int cdW = cdSuffix.isEmpty() ? 0 : font.width(cdSuffix);
            int tw = baseW + cdW;
            int padX = 4;
            graphics.fill(-tw / 2 - padX, -2, tw / 2 + padX, 10, 0xB8070C18);
            graphics.text(font, baseLabel, -tw / 2, 0, textColor, true);
            if (!cdSuffix.isEmpty()) {
                graphics.text(font, cdSuffix, -tw / 2 + baseW, 0, 0xFFFFD27A, true);
            }
        } finally {
            graphics.pose().popMatrix();
        }
    }

    // -------------------------------------------------------------------------
    // 5. Screen Flash, Chromatic Edge Fringe, GargantuaScreenFx & Cutscene Letterbox
    // -------------------------------------------------------------------------

    public static void renderScreenFxOverlay(GuiGraphicsExtractor graphics) {
        Minecraft mc = Minecraft.getInstance();
        if (mc == null || mc.level == null) {
            return;
        }
        int w = graphics.guiWidth();
        int h = graphics.guiHeight();
        float partial = graphics.partialTicks();

        // 1. Subtle widescreen letterbox bars during full third-person cinematic cutscenes
        if (CinematicRigController.requiresThirdPersonCamera()) {
            float rigW = CinematicRigController.rigWeight();
            int barH = Math.round(h * 0.085f * Math.clamp(rigW, 0.0f, 1.0f));
            if (barH > 0) {
                graphics.fill(0, 0, w, barH, 0xE604050B);
                graphics.fill(0, h - barH, w, h, 0xE604050B);
            }
        }

        // 2. High-exposure blinding flash + chromatic edge fringe from Zoltraak/Explosion shocks
        float flashProgress = ZoltraakCinematicClientEvents.computeScreenFlashProgress(partial);
        if (flashProgress > 0.001f) {
            int alpha = Math.clamp(Math.round(flashProgress * 230.0f), 0, 230);
            if (alpha > 0) {
                int flashColor = (alpha << 24) | (ZoltraakCinematicClientEvents.getScreenFlashColorRgb() & 0xFFFFFF);
                graphics.fill(0, 0, w, h, flashColor);

                if (ZoltraakCinematicClientConfig.isColorFringeEnabled()) {
                    int borderAlpha = Math.clamp(Math.round(flashProgress * 90.0f), 0, 90);
                    if (borderAlpha > 0) {
                        graphics.fill(0, 0, 8, h, (borderAlpha << 24) | 0x00E5FF);
                        graphics.fill(w - 8, 0, w, h, (borderAlpha << 24) | 0xC040FF);
                    }
                }
            }
        }

        // 3. Pure-Java GargantuaScreenFx supernova optical impact accent
        float gargAlpha = Math.clamp(GargantuaScreenFx.computeFlashAlpha(partial), 0.0f, 0.35f);
        if (gargAlpha > 0.002f) {
            int alphaInt = Math.clamp(Math.round(gargAlpha * 255.0f), 0, 90);
            if (alphaInt > 0) {
                graphics.fill(0, 0, w, h, (alphaInt << 24) | 0xFFF4E6);
            }
        }
    }

    private static String formatDrainPerSec(int drainInt) {
        if (drainInt >= 9950) {
            return "-" + Math.round(drainInt / 1000.0f) + "k/s";
        }
        if (drainInt >= 1000) {
            return String.format(Locale.ROOT, "-%.1fk/s", drainInt / 1000.0f);
        }
        return "-" + drainInt + "/s";
    }

    private static double sampleClientGroundHeight(LocalPlayer player) {
        if (player.onGround()) {
            cachedGroundHeight = 0.0;
            cachedFlightSampleTick = player.level().getGameTime();
            cachedFlightDim = player.level().dimension();
            cachedFlightSampleX = player.getX();
            cachedFlightSampleY = player.getY();
            cachedFlightSampleZ = player.getZ();
            return 0.0;
        }
        ResourceKey<Level> dim = player.level().dimension();
        long nowTick = player.level().getGameTime();
        Vec3 start = player.position();
        boolean sameDim = dim.equals(cachedFlightDim);
        if (!FlightController.shouldRefreshGroundHeight(
                sameDim,
                nowTick,
                cachedFlightSampleTick,
                start.x,
                start.y,
                start.z,
                cachedFlightSampleX,
                cachedFlightSampleY,
                cachedFlightSampleZ)) {
            return cachedGroundHeight;
        }
        Vec3 end = new Vec3(start.x, Math.max(player.level().getMinY(), start.y - 128.0), start.z);
        BlockHitResult hit = player.level().clip(
                new ClipContext(start, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.ANY, player)
        );
        cachedGroundHeight = (hit.getType() == HitResult.Type.BLOCK)
                ? Math.max(0.0, start.y - hit.getLocation().y)
                : 128.0;
        cachedFlightDim = dim;
        cachedFlightSampleTick = nowTick;
        cachedFlightSampleX = start.x;
        cachedFlightSampleY = start.y;
        cachedFlightSampleZ = start.z;
        return cachedGroundHeight;
    }
}
