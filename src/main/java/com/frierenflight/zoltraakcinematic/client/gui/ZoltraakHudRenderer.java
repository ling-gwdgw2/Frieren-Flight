// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.client.gui;

import com.frierenflight.zoltraakcinematic.ZoltraakCinematicMod;
import com.frierenflight.zoltraakcinematic.client.cinematic.CinematicRigController;
import com.frierenflight.zoltraakcinematic.config.ZoltraakCinematicConfig;
import com.frierenflight.zoltraakcinematic.entity.boss.QualBossEntity;
import com.frierenflight.zoltraakcinematic.event.FlightController;
import com.frierenflight.zoltraakcinematic.logic.SpellMath;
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
import java.util.Iterator;
import java.util.Locale;
import java.util.Map;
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

    private static final String QUAL_TRANSLATION_KEY = "entity.zoltraak_cinematic.qual_boss";

    private static final int ATLAS_SIZE = 256;

    // Qual Boss Bar geometry
    private static final int BOSS_FRAME_W = 228;
    private static final int BOSS_FRAME_H = 28;
    private static final int BOSS_FILL_W = 192;
    private static final int BOSS_FILL_H = 8;
    private static final int BOSS_FILL_OFF_X = 18;
    private static final int BOSS_FILL_OFF_Y = 11;
    private static final int BOSS_PILL_ATLAS_W = 64;
    private static final int BOSS_PILL_ATLAS_H = 11;
    private static final int BOSS_STACK_INCREMENT = 52;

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
        cachedFlightDim = null;
        cachedFlightSampleTick = Long.MIN_VALUE;
        cachedGroundHeight = 0.0;
        smoothedDrainPerSec = 0.0f;
        smoothedSpeedMult = 1.0f;
        wasAirborne = false;
        lastFlightHudMs = 0L;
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
    // 1. Qual Boss Health Bar (CustomizeGuiOverlayEvent.BossEventProgress)
    // -------------------------------------------------------------------------

    public static void onRenderBossBar(CustomizeGuiOverlayEvent.BossEventProgress event) {
        if (event.isCanceled()) {
            return;
        }
        LerpingBossEvent bossEvent = event.getBossEvent();
        if (bossEvent == null) {
            return;
        }

        Minecraft mc = Minecraft.getInstance();
        boolean keyMatches = isQualTranslatableName(bossEvent.getName());
        QualBossEntity tracked = findTrackedQualBoss(mc, bossEvent.getName(), keyMatches);
        if (!keyMatches && tracked == null) {
            return;
        }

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
        int titleY = Math.max(2, event.getY() - 9);
        int barX = centerX - (BOSS_FRAME_W / 2);
        int barY = titleY + 12;

        // 1. Dead-center Boss Title (full clearance above horns for Thai vowels & tone marks)
        Component titleComp = bossEvent.getName();
        int titleW = font.width(titleComp);
        int titleColor = (phase >= 4 || cataclysmic) ? 0xFFFF82B4 : 0xFFFFCCF8;
        graphics.drawString(font, titleComp, centerX - titleW / 2, titleY, titleColor, true);

        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.setShaderColor(1.0f, 1.0f, 1.0f, 1.0f);

        // 2. Ornate Curved Bone-Horn & Obsidian Frame (228x28)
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
        int pillY = barY + 23;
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

        RenderSystem.setShaderColor(1.0f, 1.0f, 1.0f, 1.0f);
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

    private static boolean isQualTranslatableName(@Nullable Component name) {
        if (name == null) {
            return false;
        }
        if (name.getContents() instanceof TranslatableContents tc && QUAL_TRANSLATION_KEY.equals(tc.getKey())) {
            return true;
        }
        for (Component sibling : name.getSiblings()) {
            if (sibling != null
                    && sibling.getContents() instanceof TranslatableContents tc
                    && QUAL_TRANSLATION_KEY.equals(tc.getKey())) {
                return true;
            }
        }
        return false;
    }

    @Nullable
    private static QualBossEntity findTrackedQualBoss(Minecraft mc, @Nullable Component barName, boolean keyMatches) {
        if (mc.level == null || mc.player == null) {
            return null;
        }
        String targetName = (barName != null) ? barName.getString() : "";
        QualBossEntity best = null;
        double bestDistSq = Double.MAX_VALUE;
        for (Entity entity : mc.level.entitiesForRendering()) {
            if (!(entity instanceof QualBossEntity qual) || qual.isRemoved()) {
                continue;
            }
            boolean nameMatch = !targetName.isEmpty() && targetName.equals(qual.getDisplayName().getString());
            if (!keyMatches && !nameMatch) {
                continue;
            }
            double distSq = qual.distanceToSqr(mc.player);
            if (nameMatch) {
                distSq *= 0.25; // Strongly prefer exact display-name match when multiple Qual bosses exist
            }
            if (distSq < bestDistSq) {
                bestDistSq = distSq;
                best = qual;
            }
        }
        return best;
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
