// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.compat.sodium;

import com.frierenflight.zoltraakcinematic.ZoltraakCinematicMod;
import com.frierenflight.zoltraakcinematic.client.gui.ZoltraakConfigScreen;
import com.frierenflight.zoltraakcinematic.config.ZoltraakCinematicClientConfig;
import com.frierenflight.zoltraakcinematic.config.ZoltraakClientConfigSpec;
import net.caffeinemc.mods.sodium.api.config.ConfigEntryPoint;
import net.caffeinemc.mods.sodium.api.config.StorageEventHandler;
import net.caffeinemc.mods.sodium.api.config.option.OptionImpact;
import net.caffeinemc.mods.sodium.api.config.structure.ConfigBuilder;
import net.caffeinemc.mods.sodium.api.config.structure.ModOptionsBuilder;
import net.caffeinemc.mods.sodium.api.config.structure.OptionGroupBuilder;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.neoforged.neoforge.common.ModConfigSpec;

import java.util.Locale;
import java.util.function.DoubleSupplier;
import java.util.function.IntConsumer;
import java.util.function.IntFunction;
import java.util.function.IntSupplier;

/**
 * Official Sodium 0.9.4+mc26.4 Config API integration for Zoltraak visual, shader, glow, and audio settings.
 *
 * <p>Loaded strictly on demand by Sodium via {@code [modproperties.zoltraak_cinematic]}
 * {@code "sodium:config_api_user"} in {@code neoforge.mods.toml}. Never referenced unconditionally
 * by {@code ZoltraakClientMod} so the mod runs cleanly with or without Sodium installed.</p>
 */
public class ZoltraakSodiumConfig implements ConfigEntryPoint {

    private static final int ZOLTRAAK_CYAN = 0x33C0FF;
    private static final Identifier LOGO = id("textures/gui/logo.png");

    private static final StorageEventHandler STORAGE = () -> {
        if (ZoltraakClientConfigSpec.SPEC.isLoaded()) {
            try {
                ZoltraakClientConfigSpec.SPEC.save();
            } catch (Exception ignored) {
            }
        }
    };

    public enum BarrierView {
        CENTER_FADE("center_fade"),
        MINIMAL("minimal"),
        EDGE_ONLY("edge_only"),
        FULL("full");

        private final String key;

        BarrierView(String key) {
            this.key = key;
        }

        public Component label() {
            return Component.translatable("config.zoltraak_cinematic.barrier_view." + this.key);
        }

        public Component description() {
            return Component.translatable("config.zoltraak_cinematic.barrier_view." + this.key + ".desc");
        }

        public static BarrierView fromConfig(String raw) {
            return BarrierView.valueOf(ZoltraakCinematicClientConfig.normalizeViewMode(raw));
        }
    }

    public enum CircleView {
        CENTER_FADE("center_fade"),
        MINIMAL("minimal"),
        EDGE_ONLY("edge_only"),
        FULL("full");

        private final String key;

        CircleView(String key) {
            this.key = key;
        }

        public Component label() {
            return Component.translatable("config.zoltraak_cinematic.circle_view." + this.key);
        }

        public Component description() {
            return Component.translatable("config.zoltraak_cinematic.circle_view." + this.key + ".desc");
        }

        public static CircleView fromConfig(String raw) {
            return CircleView.valueOf(ZoltraakCinematicClientConfig.normalizeViewMode(raw));
        }
    }

    public enum FirstPersonBeamStyle {
        STAFF_BEAM("staff_beam"),
        WORLD_POV("world_pov"),
        OVER_SHOULDER("over_shoulder");

        private final String key;

        FirstPersonBeamStyle(String key) {
            this.key = key;
        }

        public Component label() {
            return Component.translatable("config.zoltraak_cinematic.fp_beam_style." + this.key);
        }

        public Component description() {
            return Component.translatable("config.zoltraak_cinematic.fp_beam_style." + this.key + ".desc");
        }

        public static FirstPersonBeamStyle fromConfig(String raw) {
            return FirstPersonBeamStyle.valueOf(ZoltraakCinematicClientConfig.normalizeFirstPersonBeamStyle(raw));
        }
    }

    public enum HoleQuality {
        LOW("low"),
        MEDIUM("medium"),
        HIGH("high"),
        ULTRA("ultra");

        private final String key;

        HoleQuality(String key) {
            this.key = key;
        }

        public Component label() {
            return Component.translatable("config.zoltraak_cinematic.hole_quality." + this.key);
        }

        public Component description() {
            return Component.translatable("config.zoltraak_cinematic.hole_quality." + this.key + ".desc");
        }

        public static HoleQuality fromConfig(String raw) {
            return HoleQuality.valueOf(ZoltraakCinematicClientConfig.normalizeHoleQuality(raw));
        }
    }

    public enum WorldGlowMode {
        SHADERS_ONLY("shaders_only"),
        ALWAYS("always"),
        OFF("off");

        private final String key;

        WorldGlowMode(String key) {
            this.key = key;
        }

        public Component label() {
            return Component.translatable("config.zoltraak_cinematic.world_glow." + this.key);
        }

        public Component description() {
            return Component.translatable("config.zoltraak_cinematic.world_glow." + this.key + ".desc");
        }

        public static WorldGlowMode fromConfig(String raw) {
            return WorldGlowMode.valueOf(ZoltraakCinematicClientConfig.normalizeWorldGlow(raw));
        }
    }

    @Override
    public void registerConfigLate(ConfigBuilder builder) {
        ModOptionsBuilder mod = builder.registerOwnModOptions()
                .setName("Zoltraak")
                .setNonTintedIcon(LOGO)
                .setColorTheme(builder.createColorTheme().setBaseThemeRGB(ZOLTRAAK_CYAN));

        // External button launching Zoltraak's 6-tab Studio Config UI
        mod.addPage(builder.createExternalPage()
                .setName(Component.translatable("config.zoltraak_cinematic.sodium_page"))
                .setScreenConsumer(parent -> Minecraft.getInstance().gui.setScreen(new ZoltraakConfigScreen(parent))));

        // Page 1: Barrier & Camera
        mod.addPage(builder.createOptionPage()
                .setName(Component.translatable("config.zoltraak_cinematic.page.barrier_camera"))
                .addOptionGroup(builder.createOptionGroup()
                        .setName(Component.translatable("config.zoltraak_cinematic.group.barrier"))
                        .addOption(builder.createEnumOption(id("barrier_view"), BarrierView.class)
                                .setName(Component.translatable("config.zoltraak_cinematic.option.barrier_view"))
                                .setTooltip(BarrierView::description)
                                .setElementNameProvider(BarrierView::label)
                                .setImpact(OptionImpact.LOW)
                                .setStorageHandler(STORAGE)
                                .setDefaultValue(BarrierView.CENTER_FADE)
                                .setBinding(
                                        val -> safeSetString(ZoltraakClientConfigSpec.BARRIER_VIEW, val.name()),
                                        () -> BarrierView.fromConfig(ZoltraakCinematicClientConfig.getBarrierView())))
                        .addOption(builder.createIntegerOption(id("barrier_opacity"))
                                .setName(Component.translatable("config.zoltraak_cinematic.option.barrier_opacity"))
                                .setTooltip(Component.translatable("config.zoltraak_cinematic.option.barrier_opacity.tooltip"))
                                .setRange(0, 100, 5)
                                .setValueFormatter(v -> Component.literal(v + "%"))
                                .setImpact(OptionImpact.LOW)
                                .setStorageHandler(STORAGE)
                                .setDefaultValue(35)
                                .setBinding(
                                        val -> safeSetDouble(ZoltraakClientConfigSpec.BARRIER_OPACITY, val / 100.0d),
                                        () -> snapToRange(ZoltraakCinematicClientConfig.getBarrierOpacity() * 100.0f, 0, 100, 5))))
                .addOptionGroup(builder.createOptionGroup()
                        .setName(Component.translatable("config.zoltraak_cinematic.group.magic_circle"))
                        .addOption(builder.createEnumOption(id("circle_view"), CircleView.class)
                                .setName(Component.translatable("config.zoltraak_cinematic.option.circle_view"))
                                .setTooltip(CircleView::description)
                                .setElementNameProvider(CircleView::label)
                                .setImpact(OptionImpact.LOW)
                                .setStorageHandler(STORAGE)
                                .setDefaultValue(CircleView.CENTER_FADE)
                                .setBinding(
                                        val -> safeSetString(ZoltraakClientConfigSpec.CIRCLE_VIEW, val.name()),
                                        () -> CircleView.fromConfig(ZoltraakCinematicClientConfig.getCircleView())))
                        .addOption(builder.createIntegerOption(id("circle_opacity"))
                                .setName(Component.translatable("config.zoltraak_cinematic.option.circle_opacity"))
                                .setTooltip(Component.translatable("config.zoltraak_cinematic.option.circle_opacity.tooltip"))
                                .setRange(0, 100, 5)
                                .setValueFormatter(v -> Component.literal(v + "%"))
                                .setImpact(OptionImpact.LOW)
                                .setStorageHandler(STORAGE)
                                .setDefaultValue(45)
                                .setBinding(
                                        val -> safeSetDouble(ZoltraakClientConfigSpec.CIRCLE_OPACITY, val / 100.0d),
                                        () -> snapToRange(ZoltraakCinematicClientConfig.getCircleOpacity() * 100.0f, 0, 100, 5)))
                        .addOption(builder.createEnumOption(id("fp_beam_style"), FirstPersonBeamStyle.class)
                                .setName(Component.translatable("config.zoltraak_cinematic.option.fp_beam_style"))
                                .setTooltip(FirstPersonBeamStyle::description)
                                .setElementNameProvider(FirstPersonBeamStyle::label)
                                .setImpact(OptionImpact.LOW)
                                .setStorageHandler(STORAGE)
                                .setDefaultValue(FirstPersonBeamStyle.STAFF_BEAM)
                                .setBinding(
                                        val -> safeSetString(ZoltraakClientConfigSpec.FIRST_PERSON_BEAM_STYLE, val.name()),
                                        () -> FirstPersonBeamStyle.fromConfig(ZoltraakCinematicClientConfig.getFirstPersonBeamStyle()))))
                .addOptionGroup(builder.createOptionGroup()
                        .setName(Component.translatable("config.zoltraak_cinematic.group.camera"))
                        .addOption(builder.createBooleanOption(id("camera_shake"))
                                .setName(Component.translatable("config.zoltraak_cinematic.option.camera_shake"))
                                .setTooltip(Component.translatable("config.zoltraak_cinematic.option.camera_shake.tooltip"))
                                .setImpact(OptionImpact.LOW)
                                .setStorageHandler(STORAGE)
                                .setDefaultValue(true)
                                .setBinding(
                                        val -> safeSetBoolean(ZoltraakClientConfigSpec.CAMERA_SHAKE, val),
                                        ZoltraakCinematicClientConfig::isCameraShakeEnabled))
                        .addOption(builder.createIntegerOption(id("shake_strength"))
                                .setName(Component.translatable("config.zoltraak_cinematic.option.shake_strength"))
                                .setTooltip(Component.translatable("config.zoltraak_cinematic.option.shake_strength.tooltip"))
                                .setRange(0, 30, 1)
                                .setValueFormatter(v -> Component.literal(String.format(Locale.ROOT, "%.1fx", v / 10.0d)))
                                .setImpact(OptionImpact.LOW)
                                .setStorageHandler(STORAGE)
                                .setDefaultValue(10)
                                .setBinding(
                                        val -> safeSetDouble(ZoltraakClientConfigSpec.SHAKE_STRENGTH, val / 10.0d),
                                        () -> snapToRange(ZoltraakCinematicClientConfig.getShakeStrength() * 10.0f, 0, 30, 1)))
                        .addOption(builder.createBooleanOption(id("screen_flash"))
                                .setName(Component.translatable("config.zoltraak_cinematic.option.screen_flash"))
                                .setTooltip(Component.translatable("config.zoltraak_cinematic.option.screen_flash.tooltip"))
                                .setImpact(OptionImpact.LOW)
                                .setStorageHandler(STORAGE)
                                .setDefaultValue(true)
                                .setBinding(
                                        val -> safeSetBoolean(ZoltraakClientConfigSpec.SCREEN_FLASH, val),
                                        ZoltraakCinematicClientConfig::isScreenFlashEnabled))
                        .addOption(builder.createIntegerOption(id("flash_strength"))
                                .setName(Component.translatable("config.zoltraak_cinematic.option.flash_strength"))
                                .setTooltip(Component.translatable("config.zoltraak_cinematic.option.flash_strength.tooltip"))
                                .setRange(0, 100, 5)
                                .setValueFormatter(v -> Component.literal(v + "%"))
                                .setImpact(OptionImpact.LOW)
                                .setStorageHandler(STORAGE)
                                .setDefaultValue(100)
                                .setBinding(
                                        val -> safeSetDouble(ZoltraakClientConfigSpec.FLASH_STRENGTH, val / 100.0d),
                                        () -> snapToRange(ZoltraakCinematicClientConfig.getFlashStrength() * 100.0f, 0, 100, 5)))
                        .addOption(builder.createBooleanOption(id("flight_tilt"))
                                .setName(Component.translatable("config.zoltraak_cinematic.option.flight_tilt"))
                                .setTooltip(Component.translatable("config.zoltraak_cinematic.option.flight_tilt.tooltip"))
                                .setImpact(OptionImpact.LOW)
                                .setStorageHandler(STORAGE)
                                .setDefaultValue(true)
                                .setBinding(
                                        val -> safeSetBoolean(ZoltraakClientConfigSpec.FLIGHT_TILT, val),
                                        ZoltraakCinematicClientConfig::isFlightTiltEnabled))
                        .addOption(builder.createBooleanOption(id("cutscene_camera"))
                                .setName(Component.translatable("config.zoltraak_cinematic.option.cinematic_camera"))
                                .setTooltip(Component.translatable("config.zoltraak_cinematic.option.cinematic_camera.tooltip"))
                                .setImpact(OptionImpact.LOW)
                                .setStorageHandler(STORAGE)
                                .setDefaultValue(true)
                                .setBinding(
                                        val -> safeSetBoolean(ZoltraakClientConfigSpec.CUTSCENE_CAMERA, val),
                                        ZoltraakCinematicClientConfig::isCutsceneCameraEnabled))));

        // Page 2: Shaders & FX
        mod.addPage(builder.createOptionPage()
                .setName(Component.translatable("config.zoltraak_cinematic.page.shaders"))
                .addOptionGroup(builder.createOptionGroup()
                        .setName(Component.translatable("config.zoltraak_cinematic.group.black_hole"))
                        .addOption(builder.createEnumOption(id("black_hole_quality"), HoleQuality.class)
                                .setName(Component.translatable("config.zoltraak_cinematic.option.hole_quality"))
                                .setTooltip(HoleQuality::description)
                                .setElementNameProvider(HoleQuality::label)
                                .setImpact(OptionImpact.HIGH)
                                .setStorageHandler(STORAGE)
                                .setDefaultValue(HoleQuality.MEDIUM)
                                .setBinding(
                                        val -> safeSetString(ZoltraakClientConfigSpec.HOLE_QUALITY, val.name()),
                                        () -> HoleQuality.fromConfig(ZoltraakCinematicClientConfig.getHoleQuality())))
                        .addOption(builder.createIntegerOption(id("disk_size"))
                                .setName(Component.translatable("config.zoltraak_cinematic.option.disk_size"))
                                .setTooltip(Component.translatable("config.zoltraak_cinematic.option.disk_size.tooltip"))
                                .setRange(8, 40, 1)
                                .setValueFormatter(v -> Component.literal(String.valueOf(v)))
                                .setImpact(OptionImpact.MEDIUM)
                                .setStorageHandler(STORAGE)
                                .setDefaultValue(22)
                                .setBinding(
                                        val -> safeSetDouble(ZoltraakClientConfigSpec.DISK_SIZE, (double) val),
                                        () -> snapToRange(ZoltraakCinematicClientConfig.getDiskSize(), 8, 40, 1)))
                        .addOption(builder.createBooleanOption(id("light_bending"))
                                .setName(Component.translatable("config.zoltraak_cinematic.option.light_bending"))
                                .setTooltip(Component.translatable("config.zoltraak_cinematic.option.light_bending.tooltip"))
                                .setImpact(OptionImpact.LOW)
                                .setStorageHandler(STORAGE)
                                .setDefaultValue(true)
                                .setBinding(
                                        val -> safeSetBoolean(ZoltraakClientConfigSpec.LIGHT_BENDING, val),
                                        ZoltraakCinematicClientConfig::isLightBendingEnabled)))
                .addOptionGroup(builder.createOptionGroup()
                        .setName(Component.translatable("config.zoltraak_cinematic.group.effects"))
                        .addOption(builder.createBooleanOption(id("lens_flares"))
                                .setName(Component.translatable("config.zoltraak_cinematic.option.lens_flares"))
                                .setTooltip(Component.translatable("config.zoltraak_cinematic.option.lens_flares.tooltip"))
                                .setImpact(OptionImpact.LOW)
                                .setStorageHandler(STORAGE)
                                .setDefaultValue(true)
                                .setBinding(
                                        val -> safeSetBoolean(ZoltraakClientConfigSpec.LENS_FLARES, val),
                                        ZoltraakCinematicClientConfig::isLensFlaresEnabled))
                        .addOption(builder.createBooleanOption(id("color_fringe"))
                                .setName(Component.translatable("config.zoltraak_cinematic.option.color_fringe"))
                                .setTooltip(Component.translatable("config.zoltraak_cinematic.option.color_fringe.tooltip"))
                                .setImpact(OptionImpact.LOW)
                                .setStorageHandler(STORAGE)
                                .setDefaultValue(true)
                                .setBinding(
                                        val -> safeSetBoolean(ZoltraakClientConfigSpec.COLOR_FRINGE, val),
                                        ZoltraakCinematicClientConfig::isColorFringeEnabled))
                        .addOption(builder.createEnumOption(id("world_glow"), WorldGlowMode.class)
                                .setName(Component.translatable("config.zoltraak_cinematic.option.world_glow"))
                                .setTooltip(WorldGlowMode::description)
                                .setElementNameProvider(WorldGlowMode::label)
                                .setImpact(OptionImpact.MEDIUM)
                                .setStorageHandler(STORAGE)
                                .setDefaultValue(WorldGlowMode.SHADERS_ONLY)
                                .setBinding(
                                        val -> safeSetString(ZoltraakClientConfigSpec.WORLD_GLOW, val.name()),
                                        () -> WorldGlowMode.fromConfig(ZoltraakCinematicClientConfig.getWorldGlow())))));

        // Page 3: Spell Glow
        OptionGroupBuilder glowGroup = builder.createOptionGroup()
                .setName(Component.translatable("config.zoltraak_cinematic.bloom_header"));
        addGlowOption(builder, glowGroup, "glow_zoltraak", "bloom_zoltraak",
                ZoltraakClientConfigSpec.ZOLTRAAK_GLOW,
                ZoltraakCinematicClientConfig::getZoltraakGlow);
        addGlowOption(builder, glowGroup, "glow_great", "bloom_great",
                ZoltraakClientConfigSpec.GREAT_ZOLTRAAK_GLOW,
                ZoltraakCinematicClientConfig::getGreatZoltraakGlow);
        addGlowOption(builder, glowGroup, "glow_barrage", "bloom_barrage",
                ZoltraakClientConfigSpec.BARRAGE_GLOW,
                ZoltraakCinematicClientConfig::getBarrageGlow);
        addGlowOption(builder, glowGroup, "glow_barrier", "bloom_barrier",
                ZoltraakClientConfigSpec.BARRIER_GLOW,
                ZoltraakCinematicClientConfig::getBarrierGlow);
        addGlowOption(builder, glowGroup, "glow_gargantua", "bloom_gargantua",
                ZoltraakClientConfigSpec.GARGANTUA_GLOW,
                ZoltraakCinematicClientConfig::getGargantuaGlow);
        addGlowOption(builder, glowGroup, "glow_qual", "bloom_qual",
                ZoltraakClientConfigSpec.QUAL_GLOW,
                ZoltraakCinematicClientConfig::getQualGlow);
        addGlowOption(builder, glowGroup, "glow_explosion", "bloom_explosion",
                ZoltraakClientConfigSpec.EXPLOSION_GLOW,
                ZoltraakCinematicClientConfig::getExplosionGlow);

        mod.addPage(builder.createOptionPage()
                .setName(Component.translatable("config.zoltraak_cinematic.page.bloom"))
                .addOptionGroup(glowGroup));

        // Page 4: Explosion Charge Particles & Flares (scaled inside IntegerCache -128..127)
        OptionGroupBuilder expParticleGroup = builder.createOptionGroup()
                .setName(Component.translatable("config.zoltraak_cinematic.group.explosion_particles"));
        addScaledIntOption(builder, expParticleGroup, "explosion_gold_sparks", "explosion_gold_sparks",
                2, 32, 16,
                v -> Component.literal(String.valueOf(v * 10)),
                v -> safeSetInt(ZoltraakClientConfigSpec.EXPLOSION_GOLD_SPARKS, v * 10),
                () -> snapToRange(ZoltraakCinematicClientConfig.getExplosionGoldSparks() / 10.0f, 2, 32, 1));
        addScaledIntOption(builder, expParticleGroup, "explosion_stars", "explosion_stars",
                2, 40, 16,
                v -> Component.literal(String.valueOf(v * 4)),
                v -> safeSetInt(ZoltraakClientConfigSpec.EXPLOSION_FOUR_POINT_STARS, v * 4),
                () -> snapToRange(ZoltraakCinematicClientConfig.getExplosionFourPointStars() / 4.0f, 2, 40, 1));
        addScaledIntOption(builder, expParticleGroup, "explosion_parabola", "explosion_parabola",
                2, 40, 16,
                v -> Component.literal(String.valueOf(v * 4)),
                v -> safeSetInt(ZoltraakClientConfigSpec.EXPLOSION_PARABOLA_STREAMS, v * 4),
                () -> snapToRange(ZoltraakCinematicClientConfig.getExplosionParabolaStreams() / 4.0f, 2, 40, 1));
        addScaledIntOption(builder, expParticleGroup, "explosion_particle_scale", "explosion_particle_scale",
                10, 40, 23,
                v -> Component.literal((v * 5) + "%"),
                v -> safeSetDouble(ZoltraakClientConfigSpec.EXPLOSION_PARTICLE_SCALE, (v * 5) / 100.0d),
                () -> snapToRange(ZoltraakCinematicClientConfig.getExplosionParticleScale() * 20.0f, 10, 40, 1));

        OptionGroupBuilder expFlareGroup = builder.createOptionGroup()
                .setName(Component.translatable("config.zoltraak_cinematic.group.explosion_flares"));
        addScaledIntOption(builder, expFlareGroup, "explosion_cross_rays", "explosion_cross_rays",
                0, 12, 6,
                v -> v <= 0
                        ? Component.translatable("config.zoltraak_cinematic.world_glow.off")
                        : Component.literal(String.valueOf(v * 2)),
                v -> safeSetInt(ZoltraakClientConfigSpec.EXPLOSION_CROSS_RAYS, v),
                () -> snapToRange(ZoltraakCinematicClientConfig.getExplosionCrossRays(), 0, 12, 1));
        addScaledIntOption(builder, expFlareGroup, "explosion_suction", "explosion_suction",
                0, 30, 14,
                v -> Component.literal(String.valueOf(v * 2)),
                v -> safeSetInt(ZoltraakClientConfigSpec.EXPLOSION_SUCTION_LINES, v * 2),
                () -> snapToRange(ZoltraakCinematicClientConfig.getExplosionSuctionLines() / 2.0f, 0, 30, 1));
        addScaledIntOption(builder, expFlareGroup, "explosion_sky_flare", "explosion_sky_flare",
                0, 50, 27,
                v -> Component.literal((v * 5) + "%"),
                v -> safeSetDouble(ZoltraakClientConfigSpec.EXPLOSION_SKY_FLARE_STRENGTH, (v * 5) / 100.0d),
                () -> snapToRange(ZoltraakCinematicClientConfig.getExplosionSkyFlareStrength() * 20.0f, 0, 50, 1));
        addScaledIntOption(builder, expFlareGroup, "explosion_sky_height", "explosion_sky_height",
                10, 50, 20,
                v -> Component.literal((v * 5) + "%"),
                v -> safeSetDouble(ZoltraakClientConfigSpec.EXPLOSION_SKY_HEIGHT, (v * 5) / 100.0d),
                () -> snapToRange(ZoltraakCinematicClientConfig.getExplosionSkyHeight() * 20.0f, 10, 50, 1));
        addScaledIntOption(builder, expFlareGroup, "explosion_sky_ring_scale", "explosion_sky_ring_scale",
                8, 50, 20,
                v -> Component.literal((v * 5) + "%"),
                v -> safeSetDouble(ZoltraakClientConfigSpec.EXPLOSION_SKY_RING_SCALE, (v * 5) / 100.0d),
                () -> snapToRange(ZoltraakCinematicClientConfig.getExplosionSkyRingScale() * 20.0f, 8, 50, 1));
        addScaledIntOption(builder, expFlareGroup, "explosion_dome_scale", "explosion_dome_scale",
                12, 40, 20,
                v -> Component.literal((v * 5) + "%"),
                v -> safeSetDouble(ZoltraakClientConfigSpec.EXPLOSION_DOME_SCALE, (v * 5) / 100.0d),
                () -> snapToRange(ZoltraakCinematicClientConfig.getExplosionDomeScale() * 20.0f, 12, 40, 1));

        mod.addPage(builder.createOptionPage()
                .setName(Component.translatable("config.zoltraak_cinematic.page.explosion"))
                .addOptionGroup(expParticleGroup)
                .addOptionGroup(expFlareGroup));

        // Page 5: Audio
        mod.addPage(builder.createOptionPage()
                .setName(Component.translatable("config.zoltraak_cinematic.page.audio"))
                .addOptionGroup(builder.createOptionGroup()
                        .setName(Component.translatable("config.zoltraak_cinematic.group.audio"))
                        .addOption(builder.createIntegerOption(id("mod_sound_volume"))
                                .setName(Component.translatable("config.zoltraak_cinematic.option.mod_audio_volume"))
                                .setTooltip(Component.translatable("config.zoltraak_cinematic.option.mod_audio_volume.tooltip"))
                                .setRange(0, 40, 1)
                                .setValueFormatter(v -> Component.literal((v * 5) + "%"))
                                .setImpact(OptionImpact.LOW)
                                .setStorageHandler(STORAGE)
                                .setDefaultValue(20)
                                .setBinding(
                                        val -> safeSetDouble(ZoltraakClientConfigSpec.MOD_SOUND_VOLUME, (val * 5) / 100.0d),
                                        () -> snapToRange(ZoltraakCinematicClientConfig.getModSoundVolume() * 20.0f, 0, 40, 1)))));
    }

    private static void addGlowOption(
            ConfigBuilder builder,
            OptionGroupBuilder group,
            String idPath,
            String optionKey,
            ModConfigSpec.DoubleValue configValue,
            DoubleSupplier getter
    ) {
        String keyPrefix = "config.zoltraak_cinematic.option." + optionKey;
        group.addOption(builder.createIntegerOption(id(idPath))
                .setName(Component.translatable(keyPrefix))
                .setTooltip(Component.translatable(keyPrefix + ".tooltip"))
                .setRange(0, 40, 1)
                .setValueFormatter(v -> Component.literal((v * 5) + "%"))
                .setImpact(OptionImpact.LOW)
                .setStorageHandler(STORAGE)
                .setDefaultValue(20)
                .setBinding(
                        val -> safeSetDouble(configValue, (val * 5) / 100.0d),
                        () -> snapToRange((float) (getter.getAsDouble() * 20.0d), 0, 40, 1)));
    }

    private static void addScaledIntOption(
            ConfigBuilder builder,
            OptionGroupBuilder group,
            String idPath,
            String optionKey,
            int min,
            int max,
            int defVal,
            IntFunction<Component> formatter,
            IntConsumer setter,
            IntSupplier getter
    ) {
        String keyPrefix = "config.zoltraak_cinematic.option." + optionKey;
        group.addOption(builder.createIntegerOption(id(idPath))
                .setName(Component.translatable(keyPrefix))
                .setTooltip(Component.translatable(keyPrefix + ".tooltip"))
                .setRange(min, max, 1)
                .setValueFormatter(formatter::apply)
                .setImpact(OptionImpact.LOW)
                .setStorageHandler(STORAGE)
                .setDefaultValue(defVal)
                .setBinding(setter::accept, getter::getAsInt));
    }

    private static void safeSetBoolean(ModConfigSpec.BooleanValue spec, boolean val) {
        if (ZoltraakClientConfigSpec.SPEC.isLoaded()) {
            spec.set(val);
        }
    }

    private static void safeSetString(ModConfigSpec.ConfigValue<String> spec, String val) {
        if (ZoltraakClientConfigSpec.SPEC.isLoaded()) {
            spec.set(val);
        }
    }

    private static void safeSetInt(ModConfigSpec.IntValue spec, int val) {
        if (ZoltraakClientConfigSpec.SPEC.isLoaded()) {
            spec.set(val);
        }
    }

    private static void safeSetDouble(ModConfigSpec.DoubleValue spec, double val) {
        if (ZoltraakClientConfigSpec.SPEC.isLoaded()) {
            spec.set(val);
        }
    }

    private static int snapToRange(float raw, int min, int max, int step) {
        int clamped = Math.clamp(Math.round(raw), min, max);
        return min + Math.round((float) (clamped - min) / step) * step;
    }

    private static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(ZoltraakCinematicMod.MODID, path);
    }
}
