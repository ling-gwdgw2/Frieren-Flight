// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.client.gui;

import com.frierenflight.zoltraakcinematic.ZoltraakCinematicMod;
import com.frierenflight.zoltraakcinematic.client.ZoltraakCinematicClientEvents;
import com.frierenflight.zoltraakcinematic.client.cinematic.CinematicRigController;
import com.frierenflight.zoltraakcinematic.config.ZoltraakCinematicConfig;
import com.frierenflight.zoltraakcinematic.entity.ZoltraakChargeCircleEntity;
import com.frierenflight.zoltraakcinematic.entity.boss.QualBossEntity;
import com.frierenflight.zoltraakcinematic.entity.spiegel.FrierenEchoEntity;
import com.frierenflight.zoltraakcinematic.entity.spiegel.SpiegelCoreEntity;
import com.frierenflight.zoltraakcinematic.event.FlightController;
import com.frierenflight.zoltraakcinematic.logic.SpiegelEncounterMath;
import com.frierenflight.zoltraakcinematic.logic.SpellMath;
import com.frierenflight.zoltraakcinematic.logic.ZoltraakChargeMath;
import com.frierenflight.zoltraakcinematic.registry.ModCinematicMobEffects;
import com.mojang.blaze3d.systems.RenderSystem;
import io.redspace.ironsspellbooks.api.registry.AttributeRegistry;
import io.redspace.ironsspellbooks.player.ClientMagicData;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.LerpingBossEvent;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.CustomizeGuiOverlayEvent;
import net.neoforged.neoforge.client.event.RenderGuiEvent;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Clean-room, zero-Mixin 16-bit pixel-art HUD renderer for Zoltraak: Cinematic Edition
 * (shared across NeoForge 1.21.1 and Forge 1.20.1).
 *
 * <p>Backed by the 256x256 binary-alpha GUI sprite atlas
 * {@code assets/zoltraak_cinematic/textures/gui/zoltraak_hud.png}:</p>
 * <ul>
 *   <li><b>Qual Boss Health Bar</b> ({@link CustomizeGuiOverlayEvent.BossEventProgress}):
 *       228x28 curved bone-horn &amp; obsidian-violet frame, 4 combat phases, animated Phase 4
 *       Overdrive void-plasma bar, smooth decaying white-rose delayed damage trail, rim phase
 *       pips at 75%/40%/20%, Demon-Eye crown jewels, Thai-safe top title clearance, and balanced
 *       bottom Phase Pill + live HP readout.</li>
 *   <li><b>Flight Magic Status Bar HUD</b> ({@link RenderGuiEvent.Post}):
 *       176x26 connected Frieren feathered-wing panel with golden crescent-ruby clasp, animated
 *       winged medallion (Airborne / Grounded Standby / Critical Low Mana), live arcane mana
 *       gauge with quarter ticks, and an airy 12px navy-glass telemetry tray displaying drain/s,
 *       altitude, and speed multiplier — positioned cleanly above Vanilla hearts/armor/hunger
 *       and Iron's Spellbooks Mana Bar.</li>
 * </ul>
 */
public final class ZoltraakHudRenderer {

    private static final ResourceLocation HUD_ATLAS =
            ResourceLocation.fromNamespaceAndPath(ZoltraakCinematicMod.MODID, "textures/gui/zoltraak_hud.png");
    private static final ResourceLocation SPIEGEL_HUD_ATLAS =
            ResourceLocation.fromNamespaceAndPath(ZoltraakCinematicMod.MODID, "textures/gui/spiegel_hud.png");

    private static final String QUAL_TRANSLATION_KEY = "entity.zoltraak_cinematic.qual_boss";
    private static final String FRIEREN_ECHO_TRANSLATION_KEY = "entity.zoltraak_cinematic.frieren_echo";
    private static final String SPIEGEL_CORE_TRANSLATION_KEY = "entity.zoltraak_cinematic.spiegel_core";

    private static final int ATLAS_SIZE = 256;
    private static final int SPIEGEL_ATLAS_W = 256;
    private static final int SPIEGEL_ATLAS_H = 128;
    private static final int SPIEGEL_PILL_ATLAS_W = 84;

    // Boss Bar geometry (rendered at compact SpellMath.BOSS_HUD_SCALE = 0.80f -> 182.4px Vanilla-aligned width)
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

    // Per-frame BossHealthOverlay pass tracker & unified Spiegel encounter state (100% client-side, zero ServerBossEvent impact)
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

    // Cached client-side ground raycast & smoothed flight telemetry (zero per-frame raycast cost)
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

    /**
     * Clears transient HUD animation/cache state on world unload or logout.
     */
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
    // Pure Loader-Neutral Math Helpers (delegated to SpellMath & unit-tested)
    // -------------------------------------------------------------------------

    /**
     * Advances a boss bar delayed damage trail cleanly toward {@code currentProgress}.
     */
    public static float advanceDamageTrail(float prevTrail, float currentProgress, float dtSeconds, boolean holdActive) {
        return SpellMath.advanceBossDamageTrail(prevTrail, currentProgress, dtSeconds, holdActive);
    }

    /**
     * Resolves the Qual Boss Bar phase label for the obsidian Phase Pill badge.
     */
    public static String resolveQualPhaseLabel(int phase, boolean cataclysmicCharging) {
        return SpellMath.resolveQualPhaseLabel(phase, cataclysmicCharging);
    }

    /**
     * Selects the Flight HUD mana state tier: 0 = healthy cyan, 1 = warning amber, 2 = critical crimson.
     */
    public static int resolveFlightManaTier(float manaRatio, boolean creative) {
        return SpellMath.resolveFlightManaTier(manaRatio, creative);
    }

    /**
     * Computes the vertical screen anchor for the Flight Magic Status HUD so it never collides
     * with Vanilla Hotbar/Hearts/Armor/Hunger/Air or Iron's Spellbooks Mana Bar.
     */
    public static int computeFlightHudY(int guiHeight, boolean creativeOrSpectator, boolean extraStatusRows) {
        return SpellMath.computeFlightHudY(guiHeight, creativeOrSpectator, extraStatusRows);
    }

    // -------------------------------------------------------------------------
    // 1. Compact 0.80x Boss Health Bars & Unified Spiegel Encounter HUD
    // -------------------------------------------------------------------------

    public static void onRenderBossBar(CustomizeGuiOverlayEvent.BossEventProgress event) {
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

        // Fast-path suppression for Bar 2 of the unified Spiegel encounter (zero entity lookups!)
        if (unifiedSpiegelRenderedInPass) {
            boolean echoKey = isTranslatableKey(bossEvent.getName(), FRIEREN_ECHO_TRANSLATION_KEY);
            boolean coreKey = !echoKey && isTranslatableKey(bossEvent.getName(), SPIEGEL_CORE_TRANSLATION_KEY);
            if (echoKey || coreKey) {
                long nowMs = System.currentTimeMillis();
                float prog = Mth.clamp(bossEvent.getProgress(), 0.0f, 1.0f);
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
            cachedEchoBossProgress = Mth.clamp(bossEvent.getProgress(), 0.0f, 1.0f);
            cachedEchoBossSeenMs = nowMs;
            handleUnifiedSpiegelBossBar(event, mc, bossEvent, true, trackedEcho, null, nowMs);
            return;
        }

        boolean coreKeyMatches = isTranslatableKey(bossEvent.getName(), SPIEGEL_CORE_TRANSLATION_KEY);
        SpiegelCoreEntity trackedCore = ZoltraakCinematicClientEvents.findTrackedSpiegelCore(mc, bossEvent.getName(), coreKeyMatches);
        if (coreKeyMatches || trackedCore != null) {
            cachedCoreBossId = eventId;
            cachedCoreBossName = bossEvent.getName();
            cachedCoreBossProgress = Mth.clamp(bossEvent.getProgress(), 0.0f, 1.0f);
            cachedCoreBossSeenMs = nowMs;
            handleUnifiedSpiegelBossBar(event, mc, bossEvent, false, null, trackedCore, nowMs);
        }
    }

    private static void renderQualBossBar(
            CustomizeGuiOverlayEvent.BossEventProgress event,
            Minecraft mc,
            LerpingBossEvent bossEvent,
            @Nullable QualBossEntity tracked
    ) {
        GuiGraphics graphics = event.getGuiGraphics();
        Font font = mc.font;
        if (graphics == null || font == null) {
            return;
        }

        long nowMs = System.currentTimeMillis();
        float progress = Mth.clamp(bossEvent.getProgress(), 0.0f, 1.0f);
        float trailProgress = updateBossTrail(bossEvent.getId(), progress, nowMs);

        int phase = (tracked != null)
                ? Mth.clamp(tracked.getPhase(), 1, 4)
                : QualBossEntity.computePhaseForHealthRatio(progress);
        boolean cataclysmic = (tracked != null && tracked.isCataclysmicCharging());

        int centerX = graphics.guiWidth() / 2;
        int topY = SpellMath.computeCompactBossTopY(event.getY());
        int barX = -(BOSS_FRAME_W / 2);
        int barY = 12;

        graphics.pose().pushPose();
        try {
            graphics.pose().translate((float) centerX, (float) topY, 0.0F);
            graphics.pose().scale(SpellMath.BOSS_HUD_SCALE, SpellMath.BOSS_HUD_SCALE, 1.0F);

            // 1. Dead-center Boss Title (full clearance above horns for Thai vowels & tone marks)
            Component titleComp = bossEvent.getName();
            int titleW = font.width(titleComp);
            int titleColor = (phase >= 4 || cataclysmic) ? 0xFFFF82B4 : 0xFFFFCCF8;
            graphics.drawString(font, titleComp, -titleW / 2, 0, titleColor, true);

            RenderSystem.enableBlend();
            RenderSystem.defaultBlendFunc();
            RenderSystem.setShaderColor(1.0f, 1.0f, 1.0f, 1.0f);

            // 2. Ornate Curved Bone-Horn & Obsidian Frame (228x28 scaled by 0.80x -> 182.4px)
            graphics.blit(HUD_ATLAS, barX, barY, 0, 0, BOSS_FRAME_W, BOSS_FRAME_H, ATLAS_SIZE, ATLAS_SIZE);

            int fillW = Math.round(BOSS_FILL_W * progress);
            if (progress > 0.0005f && fillW < 1) {
                fillW = 1;
            }
            int trailW = Math.round(BOSS_FILL_W * trailProgress);

            // 3. Delayed White-Rose Damage Trail
            if (trailW > fillW) {
                graphics.blit(
                        HUD_ATLAS,
                        barX + BOSS_FILL_OFF_X,
                        barY + BOSS_FILL_OFF_Y,
                        0,
                        32,
                        trailW,
                        BOSS_FILL_H,
                        ATLAS_SIZE,
                        ATLAS_SIZE
                );
            }

            // 4. Live Phase Health Fill (Phase 4 & Cataclysmic animate 32px periodic void-plasma lightning!)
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
                        HUD_ATLAS,
                        barX + BOSS_FILL_OFF_X,
                        barY + BOSS_FILL_OFF_Y,
                        fillU,
                        fillV,
                        fillW,
                        BOSS_FILL_H,
                        ATLAS_SIZE,
                        ATLAS_SIZE
                );
            }

            // 5. Rim Phase Threshold Pips (20%, 40%, 75%)
            graphics.blit(
                    HUD_ATLAS,
                    barX + BOSS_FILL_OFF_X,
                    barY + 10,
                    0,
                    74,
                    BOSS_FILL_W,
                    10,
                    ATLAS_SIZE,
                    ATLAS_SIZE
            );

            // 6. Swappable Demon-Eye Crown Jewel (12x9)
            int eyeU;
            if (phase >= 4 || cataclysmic) {
                eyeU = 224;
            } else if (phase == 3) {
                eyeU = 208;
            } else {
                eyeU = 192;
            }
            graphics.blit(HUD_ATLAS, barX + 108, barY + 3, eyeU, 74, 12, 9, ATLAS_SIZE, ATLAS_SIZE);

            // 7. Symmetrical Bottom Row: Dynamic-Width Obsidian Phase Pill (left) + Live HP (right)
            String phaseLabel = resolveQualPhaseLabel(phase, cataclysmic);
            int labelW = font.width(phaseLabel);
            int pillW = Mth.clamp(labelW + 12, 44, BOSS_PILL_ATLAS_W);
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
            graphics.drawString(font, phaseLabel, pillX + (pillW - labelW) / 2, pillY + 2, phaseTextColor, false);

            String hpText;
            if (tracked != null) {
                int curHp = Math.max(0, (int) Math.ceil(tracked.getHealth()));
                int maxHp = Math.max(1, Math.round(tracked.getMaxHealth()));
                hpText = curHp + " / " + maxHp;
            } else {
                hpText = Math.round(progress * 100.0f) + "%";
            }
            int hpW = font.width(hpText);
            graphics.drawString(font, hpText, barX + BOSS_FILL_OFF_X + BOSS_FILL_W - hpW, pillY + 2, 0xFFE0D0F0, true);
        } finally {
            graphics.pose().popPose();
            RenderSystem.setShaderColor(1.0f, 1.0f, 1.0f, 1.0f);
        }

        event.setIncrement(BOSS_STACK_INCREMENT);
        event.setCanceled(true);
    }

    private static void drawDynamicPill(GuiGraphics graphics, int x, int y, int width) {
        int clampedW = Mth.clamp(width, 16, BOSS_PILL_ATLAS_W);
        int halfL = clampedW / 2;
        int halfR = clampedW - halfL;
        graphics.blit(HUD_ATLAS, x, y, 0, 88, halfL, BOSS_PILL_ATLAS_H, ATLAS_SIZE, ATLAS_SIZE);
        graphics.blit(
                HUD_ATLAS,
                x + halfL,
                y,
                BOSS_PILL_ATLAS_W - halfR,
                88,
                halfR,
                BOSS_PILL_ATLAS_H,
                ATLAS_SIZE,
                ATLAS_SIZE
        );
    }

    private static void handleUnifiedSpiegelBossBar(
            CustomizeGuiOverlayEvent.BossEventProgress event,
            Minecraft mc,
            LerpingBossEvent currentEvent,
            boolean currentIsEcho,
            @Nullable FrierenEchoEntity matchedEcho,
            @Nullable SpiegelCoreEntity matchedCore,
            long nowMs
    ) {
        // Suppress the second Spiegel-encounter ServerBossEvent in the same HUD pass with 0 vertical increment
        if (unifiedSpiegelRenderedInPass) {
            updateBossTrail(currentEvent.getId(), Mth.clamp(currentEvent.getProgress(), 0.0f, 1.0f), nowMs);
            event.setIncrement(0);
            event.setCanceled(true);
            return;
        }

        GuiGraphics graphics = event.getGuiGraphics();
        Font font = mc.font;
        if (graphics == null || font == null) {
            return;
        }

        Entity anchor = currentIsEcho ? matchedEcho : matchedCore;
        FrierenEchoEntity echo = currentIsEcho ? matchedEcho : ZoltraakCinematicClientEvents.findNearbyTrackedFrierenEcho(mc, anchor, COUNTERPART_MAX_DIST_SQ);
        SpiegelCoreEntity core = currentIsEcho ? ZoltraakCinematicClientEvents.findNearbyTrackedSpiegelCore(mc, anchor, COUNTERPART_MAX_DIST_SQ) : matchedCore;

        boolean echoEventFresh = !currentIsEcho
                && cachedEchoBossId != null
                && (nowMs - cachedEchoBossSeenMs) <= COUNTERPART_EVENT_TTL_MS
                && (core == null || !core.isExposed());
        boolean coreEventFresh = currentIsEcho
                && cachedCoreBossId != null
                && (nowMs - cachedCoreBossSeenMs) <= COUNTERPART_EVENT_TTL_MS;

        boolean echoActive = (echo != null && echo.isAlive()) || currentIsEcho || echoEventFresh;
        boolean coreActive = (core != null && core.isAlive()) || !currentIsEcho || coreEventFresh;

        // Resolve Echo progress, trail ID, and title
        float echoProgress;
        if (currentIsEcho) {
            echoProgress = Mth.clamp(currentEvent.getProgress(), 0.0f, 1.0f);
        } else if (echo != null) {
            echoProgress = Mth.clamp(echo.getHealth() / Math.max(1.0f, echo.getMaxHealth()), 0.0f, 1.0f);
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

        // Resolve Core progress, trail ID, and title
        float coreProgress;
        if (!currentIsEcho) {
            coreProgress = Mth.clamp(currentEvent.getProgress(), 0.0f, 1.0f);
        } else if (core != null) {
            coreProgress = Mth.clamp(core.getHealth() / Math.max(1.0f, core.getMaxHealth()), 0.0f, 1.0f);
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

        // Detect stealth Blindspot Strikes landing on Spiegel Core while Echo is still alive -> spotlight Core for 2.2s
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
                coreExposed,
                echoActive,
                blindspotCoreFocus
        );

        float echoTrail = echoActive ? updateBossTrail(echoTrailId, echoProgress, nowMs) : echoProgress;
        float coreTrail = coreActive ? updateBossTrail(coreTrailId, coreProgress, nowMs) : coreProgress;

        int centerX = graphics.guiWidth() / 2;
        int topY = SpellMath.computeCompactBossTopY(event.getY());
        int barX = -(BOSS_FRAME_W / 2);
        int barY = 12;

        graphics.pose().pushPose();
        try {
            graphics.pose().translate((float) centerX, (float) topY, 0.0F);
            graphics.pose().scale(SpellMath.BOSS_HUD_SCALE, SpellMath.BOSS_HUD_SCALE, 1.0F);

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
            graphics.pose().popPose();
            RenderSystem.setShaderColor(1.0f, 1.0f, 1.0f, 1.0f);
        }

        unifiedSpiegelRenderedInPass = true;
        unifiedSpiegelPassY = event.getY();
        event.setIncrement(BOSS_STACK_INCREMENT);
        event.setCanceled(true);
    }

    private static void renderUnifiedEchoFocusContent(
            GuiGraphics graphics,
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
                ? Mth.clamp(echo.getPhase(), 1, 3)
                : SpiegelEncounterMath.computeFrierenEchoPhase(progress);
        boolean heightOfMagic = echo != null && echo.getTelegraphTicks() > 0;

        int titleW = font.width(titleComp);
        int titleColor = blindspot ? 0xFFA6F2FF : (heightOfMagic ? 0xFFFFE28A : 0xFFE6DCFF);
        graphics.drawString(font, titleComp, -titleW / 2, 0, titleColor, true);

        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.setShaderColor(1.0f, 1.0f, 1.0f, 1.0f);

        graphics.blit(SPIEGEL_HUD_ATLAS, barX, barY, 0, 0, BOSS_FRAME_W, BOSS_FRAME_H, SPIEGEL_ATLAS_W, SPIEGEL_ATLAS_H);

        int fillW = Math.round(BOSS_FILL_W * progress);
        if (progress > 0.0005f && fillW < 1) {
            fillW = 1;
        }
        int trailW = Math.round(BOSS_FILL_W * trailProgress);

        if (trailW > fillW) {
            graphics.blit(SPIEGEL_HUD_ATLAS, barX + BOSS_FILL_OFF_X, barY + BOSS_FILL_OFF_Y, 0, 32, trailW, BOSS_FILL_H, SPIEGEL_ATLAS_W, SPIEGEL_ATLAS_H);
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
            graphics.blit(SPIEGEL_HUD_ATLAS, barX + BOSS_FILL_OFF_X, barY + BOSS_FILL_OFF_Y, fillU, fillV, fillW, BOSS_FILL_H, SPIEGEL_ATLAS_W, SPIEGEL_ATLAS_H);
        }

        graphics.blit(SPIEGEL_HUD_ATLAS, barX + BOSS_FILL_OFF_X, barY + 10, 0, 94, BOSS_FILL_W, 10, SPIEGEL_ATLAS_W, SPIEGEL_ATLAS_H);

        int gemU = blindspot ? 208 : ((phase >= 3 || heightOfMagic) ? 224 : 192);
        graphics.blit(SPIEGEL_HUD_ATLAS, barX + 108, barY + 3, gemU, 94, 12, 9, SPIEGEL_ATLAS_W, SPIEGEL_ATLAS_H);

        String phaseLabel = SpellMath.resolveFrierenEchoPhaseLabel(phase, blindspot, heightOfMagic);
        int labelW = font.width(phaseLabel);
        int pillW = Mth.clamp(labelW + 12, 46, 108);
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
        graphics.drawString(font, phaseLabel, pillX + (pillW - labelW) / 2, pillY + 2, phaseTextColor, false);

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
        graphics.drawString(font, hpText, hpX, pillY + 2, 0xFFE6EEFF, true);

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
            GuiGraphics graphics,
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
        graphics.drawString(font, titleComp, -titleW / 2, 0, titleColor, true);

        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.setShaderColor(1.0f, 1.0f, 1.0f, 1.0f);

        graphics.blit(SPIEGEL_HUD_ATLAS, barX, barY, 0, 0, BOSS_FRAME_W, BOSS_FRAME_H, SPIEGEL_ATLAS_W, SPIEGEL_ATLAS_H);

        int fillW = Math.round(BOSS_FILL_W * progress);
        if (progress > 0.0005f && fillW < 1) {
            fillW = 1;
        }
        int trailW = Math.round(BOSS_FILL_W * trailProgress);

        if (trailW > fillW) {
            graphics.blit(SPIEGEL_HUD_ATLAS, barX + BOSS_FILL_OFF_X, barY + BOSS_FILL_OFF_Y, 0, 32, trailW, BOSS_FILL_H, SPIEGEL_ATLAS_W, SPIEGEL_ATLAS_H);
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
            graphics.blit(SPIEGEL_HUD_ATLAS, barX + BOSS_FILL_OFF_X, barY + BOSS_FILL_OFF_Y, fillU, fillV, fillW, BOSS_FILL_H, SPIEGEL_ATLAS_W, SPIEGEL_ATLAS_H);
        }

        int gemU = exposed ? 240 : (blindspot ? 208 : 192);
        graphics.blit(SPIEGEL_HUD_ATLAS, barX + 108, barY + 3, gemU, 94, 12, 9, SPIEGEL_ATLAS_W, SPIEGEL_ATLAS_H);

        String statusLabel = SpellMath.resolveSpiegelCoreStatusLabel(exposed, exposedSecs, blindspot);
        int labelW = font.width(statusLabel);
        int pillW = Mth.clamp(labelW + 12, 46, 108);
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
        graphics.drawString(font, statusLabel, pillX + (pillW - labelW) / 2, pillY + 2, statusColor, false);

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
        graphics.drawString(font, hpText, hpX, pillY + 2, 0xFFE6EEFF, true);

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

    /**
     * Draws a crisp 5x7 16-bit pixel-art crystal gem + secondary HP tag on the right wing
     * (strictly to the right of the center golden finial {@code x >= 10} and clear of the left Phase Pill).
     */
    private static void drawInlineSecondaryCrystalBadge(
            GuiGraphics graphics,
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
        int gemAndGapW = 8; // 5px crystal diamond + 3px gap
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

        // 5x7 faceted pixel-art crystal icon (zero Unifont dependency)
        graphics.fill(badgeX + 2, gemY, badgeX + 3, gemY + 7, spineCol);
        graphics.fill(badgeX + 1, gemY + 1, badgeX + 4, gemY + 6, bodyCol);
        graphics.fill(badgeX, gemY + 2, badgeX + 5, gemY + 5, bodyCol);
        graphics.fill(badgeX + 1, gemY + 2, badgeX + 3, gemY + 4, glintCol);

        graphics.drawString(font, chosenText, badgeX + gemAndGapW, pillY + 2, textCol, true);
    }

    private static void drawDynamicSpiegelPill(GuiGraphics graphics, int x, int y, int width) {
        int clampedW = Mth.clamp(width, 16, 128);
        if (clampedW <= SPIEGEL_PILL_ATLAS_W) {
            int halfL = clampedW / 2;
            int halfR = clampedW - halfL;
            graphics.blit(SPIEGEL_HUD_ATLAS, x, y, 0, 108, halfL, BOSS_PILL_ATLAS_H, SPIEGEL_ATLAS_W, SPIEGEL_ATLAS_H);
            graphics.blit(
                    SPIEGEL_HUD_ATLAS,
                    x + halfL,
                    y,
                    SPIEGEL_PILL_ATLAS_W - halfR,
                    108,
                    halfR,
                    BOSS_PILL_ATLAS_H,
                    SPIEGEL_ATLAS_W,
                    SPIEGEL_ATLAS_H
            );
            return;
        }
        // Seamless 2-tone pixel-art stretch beyond 84px: preserve 2px outer caps & repeat uniform halves (u=2..41, u=42..81)
        int leftHalf = clampedW / 2;
        int rightHalf = clampedW - leftHalf;
        int drawX = x;
        graphics.blit(SPIEGEL_HUD_ATLAS, drawX, y, 0, 108, 2, BOSS_PILL_ATLAS_H, SPIEGEL_ATLAS_W, SPIEGEL_ATLAS_H);
        drawX += 2;
        int remL = leftHalf - 2;
        while (remL > 0) {
            int seg = Math.min(remL, 40);
            graphics.blit(SPIEGEL_HUD_ATLAS, drawX, y, 2, 108, seg, BOSS_PILL_ATLAS_H, SPIEGEL_ATLAS_W, SPIEGEL_ATLAS_H);
            drawX += seg;
            remL -= seg;
        }
        int remR = rightHalf - 2;
        while (remR > 0) {
            int seg = Math.min(remR, 40);
            graphics.blit(SPIEGEL_HUD_ATLAS, drawX, y, 42, 108, seg, BOSS_PILL_ATLAS_H, SPIEGEL_ATLAS_W, SPIEGEL_ATLAS_H);
            drawX += seg;
            remR -= seg;
        }
        graphics.blit(SPIEGEL_HUD_ATLAS, drawX, y, 82, 108, 2, BOSS_PILL_ATLAS_H, SPIEGEL_ATLAS_W, SPIEGEL_ATLAS_H);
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
    // 2. Flight Magic Status Bar HUD (RenderGuiEvent.Post)
    // -------------------------------------------------------------------------

    public static void onRenderFlightHud(RenderGuiEvent.Post event) {
        endBossBarPass();
        if (!ZoltraakCinematicConfig.isFlightHudEnabled()) {
            lastFlightHudMs = 0L;
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null || mc.level == null || mc.options.hideGui || player.isSpectator()) {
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

        GuiGraphics graphics = event.getGuiGraphics();
        Font font = mc.font;
        if (graphics == null || font == null) {
            return;
        }

        boolean creative = player.isCreative();
        float currentMana = Math.max(0.0f, (float) ClientMagicData.getPlayerMana());
        double maxManaAttr;
        try {
            maxManaAttr = player.getAttributeValue(AttributeRegistry.MAX_MANA);
        } catch (IllegalArgumentException ignored) {
            maxManaAttr = 100.0;
        }
        float maxMana = (float) Math.max(1.0, maxManaAttr > 0.0 ? maxManaAttr : 100.0);
        float manaRatio = creative ? 1.0f : Mth.clamp(currentMana / maxMana, 0.0f, 1.0f);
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

        boolean scalingEnabled = ZoltraakCinematicConfig.isMotionCostScalingEnabled();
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
                ? Mth.clamp((nowMs - lastFlightHudMs) / 1000.0f, 0.0f, 0.25f)
                : 0.05f;
        lastFlightHudMs = nowMs;

        if (activeFlight != wasAirborne) {
            smoothedDrainPerSec = rawDrainPerSec;
            smoothedSpeedMult = rawSpeedMult;
            wasAirborne = activeFlight;
        } else {
            float smoothAlpha = Mth.clamp(dtSec * 10.0f, 0.05f, 1.0f);
            smoothedDrainPerSec = Mth.lerp(smoothAlpha, smoothedDrainPerSec, rawDrainPerSec);
            smoothedSpeedMult = Mth.lerp(smoothAlpha, smoothedSpeedMult, rawSpeedMult);
        }

        int guiW = graphics.guiWidth();
        int guiH = graphics.guiHeight();
        boolean extraStatusRows = player.getAirSupply() < player.getMaxAirSupply()
                || player.getAbsorptionAmount() > 0.0f;
        int fx = (guiW - FLIGHT_FRAME_W) / 2;
        int fy = computeFlightHudY(guiH, creative, extraStatusRows);

        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.setShaderColor(1.0f, 1.0f, 1.0f, 1.0f);

        // 1. Base Winged Frieren Frame (176x26)
        graphics.blit(HUD_ATLAS, fx, fy, 0, 112, FLIGHT_FRAME_W, FLIGHT_FRAME_H, ATLAS_SIZE, ATLAS_SIZE);

        // 2. Live Mana Gauge Fill (132x6 at fx+30, fy+4)
        int fillW = Math.round(FLIGHT_FILL_W * manaRatio);
        if (manaRatio > 0.002f && fillW < 1) {
            fillW = 1;
        }
        int fillV = (manaTier == 2) ? 162 : ((manaTier == 1) ? 154 : 146);
        if (manaTier == 2) {
            float pulse = 0.84f + 0.16f * (float) Math.sin(nowMs * 0.012);
            RenderSystem.setShaderColor(1.0f, pulse, pulse, 1.0f);
        }
        if (fillW > 0) {
            graphics.blit(
                    HUD_ATLAS,
                    fx + FLIGHT_FILL_OFF_X,
                    fy + FLIGHT_FILL_OFF_Y,
                    0,
                    fillV,
                    fillW,
                    FLIGHT_FILL_H,
                    ATLAS_SIZE,
                    ATLAS_SIZE
            );
        }
        RenderSystem.setShaderColor(1.0f, 1.0f, 1.0f, 1.0f);

        // 3. Quarter-Tick Glass Sheen Overlay
        graphics.blit(
                HUD_ATLAS,
                fx + FLIGHT_FILL_OFF_X,
                fy + FLIGHT_FILL_OFF_Y,
                0,
                172,
                FLIGHT_FILL_W,
                FLIGHT_FILL_H,
                ATLAS_SIZE,
                ATLAS_SIZE
        );

        // 3b. Frieren Crescent-Ruby Top Clasp Overlay (14x6, drawn AFTER mana fill so it is never clipped)
        graphics.blit(
                HUD_ATLAS,
                fx + FLIGHT_CREST_OFF_X,
                fy,
                FLIGHT_CREST_U,
                FLIGHT_CREST_V,
                FLIGHT_CREST_W,
                FLIGHT_CREST_H,
                ATLAS_SIZE,
                ATLAS_SIZE
        );

        // 4. Left Medallion Wing Emblem (14x13 at fx+15, fy+6 + gentle hover bob)
        int wingU;
        if (manaTier == 2) {
            wingU = 40;
        } else if (activeFlight) {
            wingU = 0;
        } else {
            wingU = 20;
        }
        int bob = activeFlight ? ((Math.sin(nowMs * 0.0055) >= 0.0) ? -1 : 0) : 0;
        graphics.blit(HUD_ATLAS, fx + 15, fy + 6 + bob, wingU, 192, 14, 13, ATLAS_SIZE, ATLAS_SIZE);

        // 5. Airy Navy-Glass Telemetry Strip (y = fy + 13)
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

        // Mana Drop Icon + Drain/s
        graphics.blit(HUD_ATLAS, fx + 35, ty + 1, dropU, 192, 7, 7, ATLAS_SIZE, ATLAS_SIZE);
        graphics.drawString(font, drainText, fx + 44, ty + 1, drainColor, false);

        // Altitude Arrow Icon + Height (m)
        int altInt = Math.max(0, (int) Math.round(heightAboveGround));
        graphics.blit(HUD_ATLAS, fx + 85, ty + 1, 90, 192, 7, 7, ATLAS_SIZE, ATLAS_SIZE);
        graphics.drawString(font, altInt + "m", fx + 94, ty + 1, 0xFFEEF6FF, false);

        // Wind Wing Icon + Speed Multiplier (x)
        int spdColor = (smoothedSpeedMult >= 1.8f) ? 0xFFFFE276 : 0xFFBCE4FF;
        String spdText = String.format(Locale.ROOT, "%.1fx", smoothedSpeedMult);
        graphics.blit(HUD_ATLAS, fx + 121, ty + 1, 98, 192, 7, 7, ATLAS_SIZE, ATLAS_SIZE);
        graphics.drawString(font, spdText, fx + 130, ty + 1, spdColor, false);

        RenderSystem.setShaderColor(1.0f, 1.0f, 1.0f, 1.0f);
    }

    // -------------------------------------------------------------------------
    // 3. Convergent Zoltraak Crosshair Charge Gauge (RenderGuiEvent.Post)
    // -------------------------------------------------------------------------

    /**
     * Renders a crisp, compact 16-bit pixel-art Convergent Charge Gauge directly below the crosshair
     * whenever the local player is actively holding Right-Click in a Convergent Zoltraak stance.
     * Displays smooth 0..5.0s fill progress, 30%/70% tier pips, dynamic mana affordability cap notch,
     * and live charge seconds + next-shot mana cost.
     */
    public static void onRenderConvergentChargeHud(RenderGuiEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null || mc.level == null || mc.options.hideGui || player.isSpectator()) {
            return;
        }
        ZoltraakChargeCircleEntity circle = ZoltraakCinematicClientEvents.findLocalActiveChargeCircle(mc);
        if (circle == null) {
            return;
        }

        GuiGraphics graphics = event.getGuiGraphics();
        Font font = mc.font;
        if (graphics == null || font == null) {
            return;
        }

        float partial = event.getPartialTick().getGameTimeDeltaPartialTick(false);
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

        // 1. Crisp 16-bit Beveled Obsidian Frame (76x8 outer shell)
        int outerBorder = corrupted ? 0xE8170E2B : 0xE80A1830;
        int innerTrim = corrupted
                ? (tier >= 2 ? 0xFFB8ECFF : 0xFF7B63D4)
                : (tier >= 2 ? 0xFFFFF2B0 : 0xFF56A8E8);
        int trackBg = 0xCC070C18;

        graphics.fill(bx - 2, by - 2, bx + barW + 2, by + barH + 2, outerBorder);
        graphics.fill(bx - 1, by - 1, bx + barW + 1, by + barH + 1, innerTrim);
        graphics.fill(bx, by, bx + barW, by + barH, trackBg);

        // 2. Mana-Capped Locked Zone (when current mana limits maximum charge below 100%)
        int affordPx = Math.round(barW * Mth.clamp(affordRatio, 0.0f, 1.0f));
        if (!creative && affordPx < barW) {
            graphics.fill(bx + affordPx, by, bx + barW, by + barH, 0x99260D1C);
        }

        // 3. Live Continuous Charge Fill Bar with 16-bit Top Highlight + Bottom Shadow Band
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

        // 4. Crisp 1px Tier Threshold Pips (30% Empowered, 70% Overcharged)
        int pip1X = bx + Math.round(barW * ZoltraakChargeMath.TIER_EMPOWERED_THRESHOLD);
        int pip2X = bx + Math.round(barW * ZoltraakChargeMath.TIER_OVERCHARGED_THRESHOLD);
        graphics.fill(pip1X, by - 1, pip1X + 1, by + barH + 1, 0xCC0A0E1A);
        graphics.fill(pip2X, by - 1, pip2X + 1, by + barH + 1, 0xCC0A0E1A);

        // 5. Mana-Affordability Cap Notch (amber/rose marker if mana caps charge below 100%)
        if (!creative && affordPx > 0 && affordPx < barW) {
            graphics.fill(bx + affordPx, by - 2, bx + affordPx + 1, by + barH + 2, 0xFFFF7A9A);
        }

        // 5b. Per-Shot 0.5s Rechamber Cooldown Sweep Line along lower bezel (charge keeps climbing uninterrupted)
        if (fireCdTicks > 0 && cdProgress > 0.01f) {
            int cdPx = Math.max(1, Math.round(barW * cdProgress));
            int cdSweepCol = corrupted ? 0xFFD9A6FF : 0xFFFFD27A;
            graphics.fill(bx, by + barH + 1, bx + cdPx, by + barH + 2, cdSweepCol);
        }

        // 6. Compact 0.75x Telemetry Line (e.g. "2.4s  78 MP" or "0.2s  56 MP  CD 0.3s")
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

        graphics.pose().pushPose();
        try {
            float txtScale = 0.75f;
            graphics.pose().translate((float) centerX, (float) (by + barH + 5), 0.0f);
            graphics.pose().scale(txtScale, txtScale, 1.0f);
            int baseW = font.width(baseLabel);
            int cdW = cdSuffix.isEmpty() ? 0 : font.width(cdSuffix);
            int tw = baseW + cdW;
            int padX = 4;
            graphics.fill(-tw / 2 - padX, -2, tw / 2 + padX, 10, 0xB8070C18);
            graphics.drawString(font, baseLabel, -tw / 2, 0, textColor, true);
            if (!cdSuffix.isEmpty()) {
                graphics.drawString(font, cdSuffix, -tw / 2 + baseW, 0, 0xFFFFD27A, true);
            }
        } finally {
            graphics.pose().popPose();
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
        Vec3 end = new Vec3(start.x, Math.max(player.level().getMinBuildHeight(), start.y - 128.0), start.z);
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
