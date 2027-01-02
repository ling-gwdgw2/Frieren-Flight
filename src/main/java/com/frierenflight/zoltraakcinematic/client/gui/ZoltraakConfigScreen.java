// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.client.gui;

import com.frierenflight.zoltraakcinematic.config.ZoltraakCinematicClientConfig;
import com.frierenflight.zoltraakcinematic.config.ZoltraakClientConfigSpec;
import com.frierenflight.zoltraakcinematic.logic.SpellMath;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.neoforged.neoforge.common.ModConfigSpec;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;
import java.util.function.Function;

/**
 * 6-tab Studio Visual &amp; Audio Configuration Screen on MC 26.4 {@link Screen}
 * ({@link GuiGraphicsExtractor}, real-time editing of {@link ZoltraakClientConfigSpec}).
 */
public class ZoltraakConfigScreen extends Screen {

    @Nullable
    private final Screen parent;
    private int currentTab = 0; // 0: Barrier, 1: Camera, 2: Shaders, 3: Glow, 4: Explosion, 5: Audio

    public ZoltraakConfigScreen(@Nullable Screen parent) {
        super(Component.translatable("config.zoltraak_cinematic.title"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        super.init();
        this.rebuildAllWidgets();
    }

    private void rebuildAllWidgets() {
        this.clearWidgets();
        int centerX = this.width / 2;

        // --- 6 Category Tabs ---
        int tabY = 36;
        String[] tabKeys = {"barrier", "camera", "shaders", "bloom", "explosion", "audio"};
        String[] tabIcons = {"\u25C8 ", "\u25CE ", "\u2726 ", "\u2605 ", "\u2739 ", "\u266A "};
        int tabCount = tabKeys.length;
        int tabSpacing = Math.min(64, Math.max(48, (this.width - 20) / tabCount));
        int tabWidth = tabSpacing - 3;
        int tabStartX = centerX - (tabSpacing * tabCount - (tabSpacing - tabWidth)) / 2;

        for (int i = 0; i < tabCount; i++) {
            final int tabIndex = i;
            boolean active = (this.currentTab == tabIndex);
            MutableComponent label = Component.literal(tabIcons[i])
                    .append(Component.translatable("config.zoltraak_cinematic.tab." + tabKeys[i]));
            if (active) {
                label.withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD);
            } else {
                label.withStyle(ChatFormatting.GRAY);
            }
            Button tabBtn = Button.builder(label, btn -> {
                this.currentTab = tabIndex;
                this.rebuildAllWidgets();
            }).bounds(tabStartX + i * tabSpacing, tabY, tabWidth, 20).build();
            this.addRenderableWidget(tabBtn);
        }

        // --- Content Area by Tab ---
        int contentY = 66;
        int col1X = centerX - 180;
        int col2X = centerX + 6;
        int btnW = 174;
        int btnH = 20;

        switch (this.currentTab) {
            case 0 -> buildBarrierTab(col1X, col2X, contentY, btnW, btnH);
            case 1 -> buildCameraTab(col1X, col2X, contentY, btnW, btnH);
            case 2 -> buildShaderTab(col1X, col2X, contentY, btnW, btnH);
            case 3 -> buildBloomTab(col1X, col2X, contentY, btnW, btnH);
            case 4 -> buildExplosionTab(col1X, col2X, contentY, btnW, btnH);
            case 5 -> buildAudioTab(col1X, col2X, contentY, btnW, btnH);
            default -> { }
        }

        // --- Footer Controls ---
        int footerY = getFooterY();

        Button resetBtn = Button.builder(Component.translatable("config.zoltraak_cinematic.reset"), btn -> {
            this.resetDefaults();
            this.rebuildAllWidgets();
        }).bounds(col1X, footerY, btnW, btnH)
                .tooltip(Tooltip.create(Component.translatable("config.zoltraak_cinematic.reset.tooltip")))
                .build();
        this.addRenderableWidget(resetBtn);

        Button doneBtn = Button.builder(Component.translatable("config.zoltraak_cinematic.done"), btn -> this.onClose())
                .bounds(col2X, footerY, btnW, btnH)
                .tooltip(Tooltip.create(Component.translatable("config.zoltraak_cinematic.done.tooltip")))
                .build();
        this.addRenderableWidget(doneBtn);
    }

    public static int computeFooterY(int screenHeight) {
        return SpellMath.computeConfigFooterY(screenHeight);
    }

    public static int[] computeExplosionTabMetrics(int contentY, int footerY, int defaultBtnH) {
        return SpellMath.computeExplosionTabMetrics(contentY, footerY, defaultBtnH);
    }

    private int getFooterY() {
        return computeFooterY(this.height);
    }

    // Tab 0: Barrier
    private void buildBarrierTab(int c1, int c2, int y, int w, int h) {
        addFirstPersonViewRow(
                c1, c2, y, w, h,
                "barrier_view", "option.barrier_view", "option.barrier_opacity",
                ZoltraakCinematicClientConfig.getBarrierView(),
                ZoltraakCinematicClientConfig.getBarrierOpacity(),
                ZoltraakClientConfigSpec.BARRIER_VIEW,
                ZoltraakClientConfigSpec.BARRIER_OPACITY);
    }

    private void addFirstPersonViewRow(
            int c1, int c2, int y, int w, int h,
            String viewPrefix, String optionViewKey, String optionOpacityKey,
            String currentView, float currentOpacity,
            ModConfigSpec.ConfigValue<String> viewSpec,
            ModConfigSpec.DoubleValue opacitySpec
    ) {
        String basePrefix = "config.zoltraak_cinematic.";
        CycleButton<String> viewBtn = CycleButton.<String>builder(
                        val -> Component.translatable(basePrefix + viewPrefix + "." + val.toLowerCase(Locale.ROOT)),
                        currentView)
                .withValues(List.of("CENTER_FADE", "MINIMAL", "EDGE_ONLY", "FULL"))
                .withTooltip(val -> Tooltip.create(
                        Component.translatable(basePrefix + viewPrefix + "." + val.toLowerCase(Locale.ROOT) + ".desc")))
                .create(c1, y, w, h, Component.translatable(basePrefix + optionViewKey),
                        (btn, val) -> safeSet(viewSpec, val));
        this.addRenderableWidget(viewBtn);

        ConfigSlider opacitySlider = new ConfigSlider(c2, y, w, h, 0.0, 1.0, currentOpacity,
                val -> Component.translatable(basePrefix + optionOpacityKey + ".value", Math.round(val * 100.0)),
                val -> safeSet(opacitySpec, roundToStep(val, 100.0)));
        opacitySlider.setTooltip(Tooltip.create(Component.translatable(basePrefix + optionOpacityKey + ".tooltip")));
        this.addRenderableWidget(opacitySlider);
    }

    // Tab 1: Camera & Motion
    private void buildCameraTab(int c1, int c2, int y, int w, int h) {
        int step = (getFooterY() - y < 132) ? 22 : 26;
        int rowH = (step < 26) ? 18 : h;
        int fullW = (c2 + w) - c1;

        boolean shake = ZoltraakCinematicClientConfig.isCameraShakeEnabled();
        CycleButton<Boolean> shakeBtn = CycleButton.onOffBuilder(shake)
                .withTooltip(val -> Tooltip.create(Component.translatable("config.zoltraak_cinematic.option.camera_shake.tooltip")))
                .create(c1, y, w, rowH, Component.translatable("config.zoltraak_cinematic.option.camera_shake"),
                        (btn, val) -> safeSet(ZoltraakClientConfigSpec.CAMERA_SHAKE, val));
        this.addRenderableWidget(shakeBtn);

        float shakeStrength = ZoltraakCinematicClientConfig.getShakeStrength();
        ConfigSlider shakeSlider = new ConfigSlider(c2, y, w, rowH, 0.0, 3.0, shakeStrength,
                val -> Component.translatable("config.zoltraak_cinematic.option.shake_strength.value",
                        String.format(Locale.ROOT, "%.1f", val)),
                val -> safeSet(ZoltraakClientConfigSpec.SHAKE_STRENGTH, roundToStep(val, 10.0)));
        shakeSlider.setTooltip(Tooltip.create(Component.translatable("config.zoltraak_cinematic.option.shake_strength.tooltip")));
        this.addRenderableWidget(shakeSlider);

        boolean flash = ZoltraakCinematicClientConfig.isScreenFlashEnabled();
        CycleButton<Boolean> flashBtn = CycleButton.onOffBuilder(flash)
                .withTooltip(val -> Tooltip.create(Component.translatable("config.zoltraak_cinematic.option.screen_flash.tooltip")))
                .create(c1, y + step, w, rowH, Component.translatable("config.zoltraak_cinematic.option.screen_flash"),
                        (btn, val) -> safeSet(ZoltraakClientConfigSpec.SCREEN_FLASH, val));
        this.addRenderableWidget(flashBtn);

        float flashStrength = ZoltraakCinematicClientConfig.getFlashStrength();
        ConfigSlider flashSlider = new ConfigSlider(c2, y + step, w, rowH, 0.0, 1.0, flashStrength,
                val -> Component.translatable("config.zoltraak_cinematic.option.flash_strength.value", Math.round(val * 100.0)),
                val -> safeSet(ZoltraakClientConfigSpec.FLASH_STRENGTH, roundToStep(val, 100.0)));
        flashSlider.setTooltip(Tooltip.create(Component.translatable("config.zoltraak_cinematic.option.flash_strength.tooltip")));
        this.addRenderableWidget(flashSlider);

        boolean cineCam = ZoltraakCinematicClientConfig.isCutsceneCameraEnabled();
        CycleButton<Boolean> cineBtn = CycleButton.onOffBuilder(cineCam)
                .withTooltip(val -> Tooltip.create(Component.translatable("config.zoltraak_cinematic.option.cinematic_camera.tooltip")))
                .create(c1, y + step * 2, w, rowH, Component.translatable("config.zoltraak_cinematic.option.cinematic_camera"),
                        (btn, val) -> safeSet(ZoltraakClientConfigSpec.CUTSCENE_CAMERA, val));
        this.addRenderableWidget(cineBtn);

        boolean tilt = ZoltraakCinematicClientConfig.isFlightTiltEnabled();
        CycleButton<Boolean> tiltBtn = CycleButton.onOffBuilder(tilt)
                .withTooltip(val -> Tooltip.create(Component.translatable("config.zoltraak_cinematic.option.flight_tilt.tooltip")))
                .create(c2, y + step * 2, w, rowH, Component.translatable("config.zoltraak_cinematic.option.flight_tilt"),
                        (btn, val) -> safeSet(ZoltraakClientConfigSpec.FLIGHT_TILT, val));
        this.addRenderableWidget(tiltBtn);

        addFirstPersonViewRow(
                c1, c2, y + step * 3, w, rowH,
                "circle_view", "option.circle_view", "option.circle_opacity",
                ZoltraakCinematicClientConfig.getCircleView(),
                ZoltraakCinematicClientConfig.getCircleOpacity(),
                ZoltraakClientConfigSpec.CIRCLE_VIEW,
                ZoltraakClientConfigSpec.CIRCLE_OPACITY);

        String beamStyle = ZoltraakCinematicClientConfig.getFirstPersonBeamStyle();
        CycleButton<String> beamStyleBtn = CycleButton.<String>builder(
                        val -> Component.translatable("config.zoltraak_cinematic.fp_beam_style." + val.toLowerCase(Locale.ROOT)),
                        beamStyle)
                .withValues(List.of("STAFF_BEAM", "WORLD_POV", "OVER_SHOULDER"))
                .withTooltip(val -> Tooltip.create(
                        Component.translatable("config.zoltraak_cinematic.fp_beam_style." + val.toLowerCase(Locale.ROOT) + ".desc")))
                .create(c1, y + step * 4, fullW, rowH, Component.translatable("config.zoltraak_cinematic.option.fp_beam_style"),
                        (btn, val) -> safeSet(ZoltraakClientConfigSpec.FIRST_PERSON_BEAM_STYLE, val));
        this.addRenderableWidget(beamStyleBtn);
    }

    // Tab 2: Shaders & FX
    private void buildShaderTab(int c1, int c2, int y, int w, int h) {
        String quality = ZoltraakCinematicClientConfig.getHoleQuality();
        CycleButton<String> qualityBtn = CycleButton.<String>builder(
                        val -> Component.translatable("config.zoltraak_cinematic.hole_quality." + val.toLowerCase(Locale.ROOT)),
                        quality)
                .withValues(List.of("LOW", "MEDIUM", "HIGH", "ULTRA"))
                .withTooltip(val -> Tooltip.create(
                        Component.translatable("config.zoltraak_cinematic.hole_quality." + val.toLowerCase(Locale.ROOT) + ".desc")))
                .create(c1, y, w, h, Component.translatable("config.zoltraak_cinematic.option.hole_quality"),
                        (btn, val) -> safeSet(ZoltraakClientConfigSpec.HOLE_QUALITY, val));
        this.addRenderableWidget(qualityBtn);

        double diskSize = ZoltraakCinematicClientConfig.getDiskSize();
        ConfigSlider diskSlider = new ConfigSlider(c2, y, w, h, 8.0, 40.0, diskSize,
                val -> Component.translatable("config.zoltraak_cinematic.option.disk_size.value",
                        String.format(Locale.ROOT, "%.1f", val)),
                val -> safeSet(ZoltraakClientConfigSpec.DISK_SIZE, roundToStep(val, 10.0)));
        diskSlider.setTooltip(Tooltip.create(Component.translatable("config.zoltraak_cinematic.option.disk_size.tooltip")));
        this.addRenderableWidget(diskSlider);

        boolean flares = ZoltraakCinematicClientConfig.isLensFlaresEnabled();
        CycleButton<Boolean> flareBtn = CycleButton.onOffBuilder(flares)
                .withTooltip(val -> Tooltip.create(Component.translatable("config.zoltraak_cinematic.option.lens_flares.tooltip")))
                .create(c1, y + 26, w, h, Component.translatable("config.zoltraak_cinematic.option.lens_flares"),
                        (btn, val) -> safeSet(ZoltraakClientConfigSpec.LENS_FLARES, val));
        this.addRenderableWidget(flareBtn);

        boolean bending = ZoltraakCinematicClientConfig.isLightBendingEnabled();
        CycleButton<Boolean> bendBtn = CycleButton.onOffBuilder(bending)
                .withTooltip(val -> Tooltip.create(Component.translatable("config.zoltraak_cinematic.option.light_bending.tooltip")))
                .create(c2, y + 26, w, h, Component.translatable("config.zoltraak_cinematic.option.light_bending"),
                        (btn, val) -> safeSet(ZoltraakClientConfigSpec.LIGHT_BENDING, val));
        this.addRenderableWidget(bendBtn);

        boolean fringe = ZoltraakCinematicClientConfig.isColorFringeEnabled();
        CycleButton<Boolean> fringeBtn = CycleButton.onOffBuilder(fringe)
                .withTooltip(val -> Tooltip.create(Component.translatable("config.zoltraak_cinematic.option.color_fringe.tooltip")))
                .create(c1, y + 52, w, h, Component.translatable("config.zoltraak_cinematic.option.color_fringe"),
                        (btn, val) -> safeSet(ZoltraakClientConfigSpec.COLOR_FRINGE, val));
        this.addRenderableWidget(fringeBtn);

        String worldGlow = ZoltraakCinematicClientConfig.getWorldGlow();
        CycleButton<String> glowBtn = CycleButton.<String>builder(
                        val -> Component.translatable("config.zoltraak_cinematic.world_glow." + val.toLowerCase(Locale.ROOT)),
                        worldGlow)
                .withValues(List.of("SHADERS_ONLY", "ALWAYS", "OFF"))
                .withTooltip(val -> Tooltip.create(
                        Component.translatable("config.zoltraak_cinematic.world_glow." + val.toLowerCase(Locale.ROOT) + ".desc")))
                .create(c2, y + 52, w, h, Component.translatable("config.zoltraak_cinematic.option.world_glow"),
                        (btn, val) -> safeSet(ZoltraakClientConfigSpec.WORLD_GLOW, val));
        this.addRenderableWidget(glowBtn);
    }

    // Tab 3: Spell Glow
    private void buildBloomTab(int c1, int c2, int y, int w, int h) {
        addGlowSlider(c1, y, w, h, "bloom_zoltraak",
                ZoltraakClientConfigSpec.ZOLTRAAK_GLOW,
                ZoltraakCinematicClientConfig.getZoltraakGlow());
        addGlowSlider(c2, y, w, h, "bloom_great",
                ZoltraakClientConfigSpec.GREAT_ZOLTRAAK_GLOW,
                ZoltraakCinematicClientConfig.getGreatZoltraakGlow());

        addGlowSlider(c1, y + 26, w, h, "bloom_barrage",
                ZoltraakClientConfigSpec.BARRAGE_GLOW,
                ZoltraakCinematicClientConfig.getBarrageGlow());
        addGlowSlider(c2, y + 26, w, h, "bloom_barrier",
                ZoltraakClientConfigSpec.BARRIER_GLOW,
                ZoltraakCinematicClientConfig.getBarrierGlow());

        addGlowSlider(c1, y + 52, w, h, "bloom_gargantua",
                ZoltraakClientConfigSpec.GARGANTUA_GLOW,
                ZoltraakCinematicClientConfig.getGargantuaGlow());
        addGlowSlider(c2, y + 52, w, h, "bloom_qual",
                ZoltraakClientConfigSpec.QUAL_GLOW,
                ZoltraakCinematicClientConfig.getQualGlow());
        addGlowSlider(c1, y + 78, w, h, "bloom_explosion",
                ZoltraakClientConfigSpec.EXPLOSION_GLOW,
                ZoltraakCinematicClientConfig.getExplosionGlow());
    }

    private void addGlowSlider(int x, int y, int w, int h, String optionKey,
                               ModConfigSpec.DoubleValue configValue, float current) {
        String keyPrefix = "config.zoltraak_cinematic.option." + optionKey;
        ConfigSlider slider = new ConfigSlider(x, y, w, h, 0.0, 2.0, current,
                val -> Component.translatable(keyPrefix + ".value", Math.round(val * 100.0)),
                val -> safeSet(configValue, roundToStep(val, 100.0)));
        slider.setTooltip(Tooltip.create(Component.translatable(keyPrefix + ".tooltip")));
        this.addRenderableWidget(slider);
    }

    // Tab 4: Explosion Charge Particles & Flares
    private void buildExplosionTab(int c1, int c2, int y, int w, int h) {
        int[] metrics = computeExplosionTabMetrics(y, getFooterY(), h);
        int rowY = metrics[0];
        int rowStep = metrics[1];
        int rowH = metrics[2];

        addIntSlider(c1, rowY, w, rowH, "explosion_gold_sparks",
                ZoltraakClientConfigSpec.EXPLOSION_GOLD_SPARKS, 20, 320, 10,
                ZoltraakCinematicClientConfig.getExplosionGoldSparks(),
                v -> Component.translatable("config.zoltraak_cinematic.option.explosion_gold_sparks.value", v));
        addIntSlider(c2, rowY, w, rowH, "explosion_stars",
                ZoltraakClientConfigSpec.EXPLOSION_FOUR_POINT_STARS, 8, 160, 4,
                ZoltraakCinematicClientConfig.getExplosionFourPointStars(),
                v -> Component.translatable("config.zoltraak_cinematic.option.explosion_stars.value", v));

        addIntSlider(c1, rowY + rowStep, w, rowH, "explosion_parabola",
                ZoltraakClientConfigSpec.EXPLOSION_PARABOLA_STREAMS, 8, 160, 4,
                ZoltraakCinematicClientConfig.getExplosionParabolaStreams(),
                v -> Component.translatable("config.zoltraak_cinematic.option.explosion_parabola.value", v));
        addIntSlider(c2, rowY + rowStep, w, rowH, "explosion_cross_rays",
                ZoltraakClientConfigSpec.EXPLOSION_CROSS_RAYS, 0, 12, 1,
                ZoltraakCinematicClientConfig.getExplosionCrossRays(),
                v -> v <= 0
                        ? Component.translatable("config.zoltraak_cinematic.option.explosion_cross_rays.off")
                        : Component.translatable("config.zoltraak_cinematic.option.explosion_cross_rays.value", v * 2));

        addIntSlider(c1, rowY + rowStep * 2, w, rowH, "explosion_suction",
                ZoltraakClientConfigSpec.EXPLOSION_SUCTION_LINES, 0, 60, 2,
                ZoltraakCinematicClientConfig.getExplosionSuctionLines(),
                v -> Component.translatable("config.zoltraak_cinematic.option.explosion_suction.value", v));
        addPercentSlider(c2, rowY + rowStep * 2, w, rowH, "explosion_sky_flare",
                ZoltraakClientConfigSpec.EXPLOSION_SKY_FLARE_STRENGTH, 0.0, 2.5,
                ZoltraakCinematicClientConfig.getExplosionSkyFlareStrength());

        addPercentSlider(c1, rowY + rowStep * 3, w, rowH, "explosion_particle_scale",
                ZoltraakClientConfigSpec.EXPLOSION_PARTICLE_SCALE, 0.5, 2.0,
                ZoltraakCinematicClientConfig.getExplosionParticleScale());
        addGlowSlider(c2, rowY + rowStep * 3, w, rowH, "bloom_explosion",
                ZoltraakClientConfigSpec.EXPLOSION_GLOW,
                ZoltraakCinematicClientConfig.getExplosionGlow());

        addPercentSlider(c1, rowY + rowStep * 4, w, rowH, "explosion_sky_height",
                ZoltraakClientConfigSpec.EXPLOSION_SKY_HEIGHT, 0.5, 2.5,
                ZoltraakCinematicClientConfig.getExplosionSkyHeight());
        addPercentSlider(c2, rowY + rowStep * 4, w, rowH, "explosion_sky_ring_scale",
                ZoltraakClientConfigSpec.EXPLOSION_SKY_RING_SCALE, 0.4, 2.5,
                ZoltraakCinematicClientConfig.getExplosionSkyRingScale());

        addPercentSlider(c1, rowY + rowStep * 5, w, rowH, "explosion_dome_scale",
                ZoltraakClientConfigSpec.EXPLOSION_DOME_SCALE, 0.6, 2.0,
                ZoltraakCinematicClientConfig.getExplosionDomeScale());
    }

    private void addIntSlider(int x, int y, int w, int h, String optionKey,
                              ModConfigSpec.IntValue configValue, int min, int max, int step,
                              int current, Function<Integer, Component> formatter) {
        String keyPrefix = "config.zoltraak_cinematic.option." + optionKey;
        ConfigSlider slider = new ConfigSlider(x, y, w, h, min, max, current,
                val -> formatter.apply(snapInt(val, min, max, step)),
                val -> safeSet(configValue, snapInt(val, min, max, step)));
        slider.setTooltip(Tooltip.create(Component.translatable(keyPrefix + ".tooltip")));
        this.addRenderableWidget(slider);
    }

    private void addPercentSlider(int x, int y, int w, int h, String optionKey,
                                  ModConfigSpec.DoubleValue configValue, double min, double max, float current) {
        String keyPrefix = "config.zoltraak_cinematic.option." + optionKey;
        ConfigSlider slider = new ConfigSlider(x, y, w, h, min, max, current,
                val -> Component.translatable(keyPrefix + ".value", Math.round(roundToStep(val, 20.0) * 100.0)),
                val -> safeSet(configValue, Math.clamp(roundToStep(val, 20.0), min, max)));
        slider.setTooltip(Tooltip.create(Component.translatable(keyPrefix + ".tooltip")));
        this.addRenderableWidget(slider);
    }

    private static int snapInt(double raw, int min, int max, int step) {
        int snapped = (int) (Math.round(raw / step) * (long) step);
        return Math.clamp(snapped, min, max);
    }

    // Tab 5: Audio
    private void buildAudioTab(int c1, int c2, int y, int w, int h) {
        float modVol = ZoltraakCinematicClientConfig.getModSoundVolume();
        ConfigSlider modSlider = new ConfigSlider(c1, y, w, h, 0.0, 2.0, modVol,
                val -> Component.translatable("config.zoltraak_cinematic.option.mod_audio_volume.value", Math.round(val * 100.0)),
                val -> safeSet(ZoltraakClientConfigSpec.MOD_SOUND_VOLUME, roundToStep(val, 100.0)));
        modSlider.setTooltip(Tooltip.create(Component.translatable("config.zoltraak_cinematic.option.mod_audio_volume.tooltip")));
        this.addRenderableWidget(modSlider);
    }

    private void resetDefaults() {
        if (!ZoltraakClientConfigSpec.SPEC.isLoaded()) {
            return;
        }
        ZoltraakClientConfigSpec.BARRIER_VIEW.set("CENTER_FADE");
        ZoltraakClientConfigSpec.BARRIER_OPACITY.set(0.35d);
        ZoltraakClientConfigSpec.CIRCLE_VIEW.set("CENTER_FADE");
        ZoltraakClientConfigSpec.CIRCLE_OPACITY.set(0.45d);
        ZoltraakClientConfigSpec.FIRST_PERSON_BEAM_STYLE.set("STAFF_BEAM");
        ZoltraakClientConfigSpec.FLIGHT_TILT.set(true);

        ZoltraakClientConfigSpec.CAMERA_SHAKE.set(true);
        ZoltraakClientConfigSpec.SHAKE_STRENGTH.set(1.0d);
        ZoltraakClientConfigSpec.SCREEN_FLASH.set(true);
        ZoltraakClientConfigSpec.FLASH_STRENGTH.set(1.0d);
        ZoltraakClientConfigSpec.CUTSCENE_CAMERA.set(true);

        ZoltraakClientConfigSpec.HOLE_QUALITY.set("MEDIUM");
        ZoltraakClientConfigSpec.DISK_SIZE.set(22.0d);
        ZoltraakClientConfigSpec.LENS_FLARES.set(true);
        ZoltraakClientConfigSpec.LIGHT_BENDING.set(true);
        ZoltraakClientConfigSpec.COLOR_FRINGE.set(true);
        ZoltraakClientConfigSpec.WORLD_GLOW.set("SHADERS_ONLY");

        ZoltraakClientConfigSpec.MOD_SOUND_VOLUME.set(1.0d);
        ZoltraakClientConfigSpec.ZOLTRAAK_GLOW.set(1.0d);
        ZoltraakClientConfigSpec.GREAT_ZOLTRAAK_GLOW.set(1.0d);
        ZoltraakClientConfigSpec.BARRAGE_GLOW.set(1.0d);
        ZoltraakClientConfigSpec.BARRIER_GLOW.set(1.0d);
        ZoltraakClientConfigSpec.GARGANTUA_GLOW.set(1.0d);
        ZoltraakClientConfigSpec.QUAL_GLOW.set(1.0d);
        ZoltraakClientConfigSpec.EXPLOSION_GLOW.set(1.0d);
        ZoltraakClientConfigSpec.EXPLOSION_GOLD_SPARKS.set(160);
        ZoltraakClientConfigSpec.EXPLOSION_FOUR_POINT_STARS.set(64);
        ZoltraakClientConfigSpec.EXPLOSION_PARABOLA_STREAMS.set(64);
        ZoltraakClientConfigSpec.EXPLOSION_CROSS_RAYS.set(6);
        ZoltraakClientConfigSpec.EXPLOSION_SUCTION_LINES.set(28);
        ZoltraakClientConfigSpec.EXPLOSION_SKY_FLARE_STRENGTH.set(1.35d);
        ZoltraakClientConfigSpec.EXPLOSION_PARTICLE_SCALE.set(1.15d);
        ZoltraakClientConfigSpec.EXPLOSION_SKY_HEIGHT.set(1.0d);
        ZoltraakClientConfigSpec.EXPLOSION_SKY_RING_SCALE.set(1.0d);
        ZoltraakClientConfigSpec.EXPLOSION_DOME_SCALE.set(1.0d);
        saveConfig();
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics) {
        graphics.fillGradient(0, 0, this.width, this.height, 0xF2060912, 0xFC020408);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics) {
        super.extractRenderState(graphics);

        int centerX = this.width / 2;
        Component titleText = Component.translatable("config.zoltraak_cinematic.title")
                .withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD);
        Component subtitleText = Component.translatable("config.zoltraak_cinematic.subtitle")
                .withStyle(ChatFormatting.GRAY);
        graphics.centeredText(this.font, titleText, centerX, 10, 0xFFFFFFFF);
        graphics.centeredText(this.font, subtitleText, centerX, 22, 0xFFAAAAAA);

        graphics.fill(centerX - 185, 59, centerX + 185, 60, 0x5533C0FF);
        int footerLineY = getFooterY() - 6;
        graphics.fill(centerX - 185, footerLineY, centerX + 185, footerLineY + 1, 0x5533C0FF);
    }

    @Override
    public void onClose() {
        saveConfig();
        if (this.parent != null
                && "net.caffeinemc.mods.sodium.client.gui.VideoSettingsScreen".equals(this.parent.getClass().getName())) {
            refreshSodiumOptions();
        }
        if (this.minecraft != null) {
            this.minecraft.gui.setScreen(this.parent);
        }
    }

    private static <T> void safeSet(ModConfigSpec.ConfigValue<T> specValue, T value) {
        if (ZoltraakClientConfigSpec.SPEC.isLoaded()) {
            specValue.set(value);
        }
    }

    private static double roundToStep(double value, double scale) {
        return Math.round(value * scale) / scale;
    }

    private static void saveConfig() {
        if (!ZoltraakClientConfigSpec.SPEC.isLoaded()) {
            return;
        }
        try {
            ZoltraakClientConfigSpec.SPEC.save();
        } catch (Exception ignored) {
        }
    }

    private static void refreshSodiumOptions() {
        try {
            Class<?> configManagerClass = Class.forName("net.caffeinemc.mods.sodium.client.config.ConfigManager");
            Object config = configManagerClass.getField("CONFIG").get(null);
            if (config != null) {
                config.getClass().getMethod("resetAllOptionsFromBindings").invoke(config);
            }
        } catch (Throwable ignored) {
        }
    }

    /** Generic range slider bound to a client config value. */
    public static class ConfigSlider extends AbstractSliderButton {
        private final double min;
        private final double max;
        private final Function<Double, Component> messageProvider;
        private final Consumer<Double> onChange;

        public ConfigSlider(
                int x, int y, int width, int height, double min, double max, double current,
                Function<Double, Component> messageProvider, Consumer<Double> onChange
        ) {
            super(x, y, width, height, Component.empty(),
                    (Math.clamp(current, min, max) - min) / Math.max(1.0e-6, max - min));
            this.min = min;
            this.max = max;
            this.messageProvider = messageProvider;
            this.onChange = onChange;
            this.updateMessage();
        }

        @Override
        protected void updateMessage() {
            double actual = this.min + this.value * (this.max - this.min);
            this.setMessage(this.messageProvider.apply(actual));
        }

        @Override
        protected void applyValue() {
            double actual = this.min + this.value * (this.max - this.min);
            this.onChange.accept(actual);
        }
    }
}
