// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.config;

import net.neoforged.neoforge.common.ModConfigSpec;

/**
 * NeoForge 26.4 {@link ModConfigSpec} defining all 35 client visual, shader, glow, and audio keys.
 * Lives alongside pure-Java {@link ZoltraakCinematicClientConfig} (zero client/Renderpearl imports so
 * dedicated servers can load config classes safely).
 */
public final class ZoltraakClientConfigSpec {

    public static final ModConfigSpec SPEC;

    // Visuals & Camera (11)
    public static final ModConfigSpec.BooleanValue SCREEN_FLASH;
    public static final ModConfigSpec.DoubleValue FLASH_STRENGTH;
    public static final ModConfigSpec.BooleanValue CAMERA_SHAKE;
    public static final ModConfigSpec.DoubleValue SHAKE_STRENGTH;
    public static final ModConfigSpec.BooleanValue FLIGHT_TILT;
    public static final ModConfigSpec.BooleanValue CUTSCENE_CAMERA;
    public static final ModConfigSpec.ConfigValue<String> BARRIER_VIEW;
    public static final ModConfigSpec.DoubleValue BARRIER_OPACITY;
    public static final ModConfigSpec.ConfigValue<String> CIRCLE_VIEW;
    public static final ModConfigSpec.DoubleValue CIRCLE_OPACITY;
    public static final ModConfigSpec.ConfigValue<String> FIRST_PERSON_BEAM_STYLE;

    // Shaders & Effects (6)
    public static final ModConfigSpec.ConfigValue<String> HOLE_QUALITY;
    public static final ModConfigSpec.DoubleValue DISK_SIZE;
    public static final ModConfigSpec.BooleanValue LENS_FLARES;
    public static final ModConfigSpec.BooleanValue LIGHT_BENDING;
    public static final ModConfigSpec.BooleanValue COLOR_FRINGE;
    public static final ModConfigSpec.ConfigValue<String> WORLD_GLOW;

    // Audio (1)
    public static final ModConfigSpec.DoubleValue MOD_SOUND_VOLUME;

    // Spell Glow Brightness (7)
    public static final ModConfigSpec.DoubleValue ZOLTRAAK_GLOW;
    public static final ModConfigSpec.DoubleValue GREAT_ZOLTRAAK_GLOW;
    public static final ModConfigSpec.DoubleValue BARRAGE_GLOW;
    public static final ModConfigSpec.DoubleValue BARRIER_GLOW;
    public static final ModConfigSpec.DoubleValue GARGANTUA_GLOW;
    public static final ModConfigSpec.DoubleValue QUAL_GLOW;
    public static final ModConfigSpec.DoubleValue EXPLOSION_GLOW;

    // Explosion Charging & Flare Details (10) -> Total: 11+6+1+7+10 = 35 keys
    public static final ModConfigSpec.IntValue EXPLOSION_GOLD_SPARKS;
    public static final ModConfigSpec.IntValue EXPLOSION_FOUR_POINT_STARS;
    public static final ModConfigSpec.IntValue EXPLOSION_PARABOLA_STREAMS;
    public static final ModConfigSpec.IntValue EXPLOSION_CROSS_RAYS;
    public static final ModConfigSpec.IntValue EXPLOSION_SUCTION_LINES;
    public static final ModConfigSpec.DoubleValue EXPLOSION_SKY_FLARE_STRENGTH;
    public static final ModConfigSpec.DoubleValue EXPLOSION_PARTICLE_SCALE;
    public static final ModConfigSpec.DoubleValue EXPLOSION_SKY_HEIGHT;
    public static final ModConfigSpec.DoubleValue EXPLOSION_SKY_RING_SCALE;
    public static final ModConfigSpec.DoubleValue EXPLOSION_DOME_SCALE;

    static {
        ModConfigSpec.Builder builder = new ModConfigSpec.Builder();

        builder.comment("Visual & Camera Settings").push("visuals");
        SCREEN_FLASH = builder.comment("Enable brief white flashes on huge blasts.").define("screenFlash", true);
        FLASH_STRENGTH = builder.comment("Screen flash brightness (0.0 = off, 1.0 = full).").defineInRange("flashStrength", 1.0d, 0.0d, 1.0d);
        CAMERA_SHAKE = builder.comment("Shake the camera on big explosions and beams.").define("cameraShake", true);
        SHAKE_STRENGTH = builder.comment("Camera shake strength (0.0 = off, 1.0 = normal, 3.0 = strong).").defineInRange("shakeStrength", 1.0d, 0.0d, 3.0d);
        FLIGHT_TILT = builder.comment("Tilt the camera slightly when turning during Flight Magic.").define("flightTilt", true);
        CUTSCENE_CAMERA = builder.comment("Play smooth zoom and orbit camera angles while casting Gargantua.").define("cutsceneCamera", true);
        BARRIER_VIEW = builder.comment("First-person Defense Barrier view: CENTER_FADE, MINIMAL, EDGE_ONLY, FULL.").define("barrierView", "CENTER_FADE");
        BARRIER_OPACITY = builder.comment("First-person barrier opacity (0.0 = visible only when hit, 1.0 = full).").defineInRange("barrierOpacity", 0.35d, 0.0d, 1.0d);
        CIRCLE_VIEW = builder.comment("First-person Zoltraak magic circle view: CENTER_FADE, MINIMAL, EDGE_ONLY, FULL.").define("circleView", "CENTER_FADE");
        CIRCLE_OPACITY = builder.comment("First-person Zoltraak magic circle opacity.").defineInRange("circleOpacity", 0.45d, 0.0d, 1.0d);
        FIRST_PERSON_BEAM_STYLE = builder.comment("First-person beam framing: STAFF_BEAM, WORLD_POV, OVER_SHOULDER.").define("firstPersonBeamStyle", "STAFF_BEAM");
        builder.pop();

        builder.comment("Shader & Effect Settings").push("shaders");
        HOLE_QUALITY = builder.comment("Gargantua black hole ray quality: LOW, MEDIUM, HIGH, ULTRA.").define("blackHoleQuality", "MEDIUM");
        DISK_SIZE = builder.comment("Outer radius of Gargantua's glowing accretion disk.").defineInRange("diskSize", 22.0d, 8.0d, 40.0d);
        LENS_FLARES = builder.comment("Add horizontal light streaks across bright beam cores.").define("lensFlares", true);
        LIGHT_BENDING = builder.comment("Bend background scenery around the Gargantua black hole.").define("lightBending", true);
        COLOR_FRINGE = builder.comment("Add subtle RGB color fringes at screen edges during big blasts.").define("colorFringe", true);
        WORLD_GLOW = builder.comment("Controls spell glow lighting: SHADERS_ONLY, ALWAYS, OFF.").define("worldGlow", "SHADERS_ONLY");
        builder.pop();

        builder.comment("Sound Settings").push("audio");
        MOD_SOUND_VOLUME = builder.comment("Master volume for all Zoltraak spells, beams, and black hole sounds.").defineInRange("modSoundVolume", 1.0d, 0.0d, 2.0d);
        builder.pop();

        builder.comment("Per-Spell Glow Brightness (0.0 = off, 1.0 = normal, 2.0 = double)").push("glow");
        ZOLTRAAK_GLOW = builder.comment("Glow brightness for standard and corrupted Zoltraak beams.").defineInRange("zoltraak", 1.0d, 0.0d, 2.0d);
        GREAT_ZOLTRAAK_GLOW = builder.comment("Glow brightness for Great Zoltraak large beams.").defineInRange("greatZoltraak", 1.0d, 0.0d, 2.0d);
        BARRAGE_GLOW = builder.comment("Glow brightness for 24-circle arrays and barrage bolts.").defineInRange("barrage", 1.0d, 0.0d, 2.0d);
        BARRIER_GLOW = builder.comment("Glow brightness for Defense Barrier seams and sparks.").defineInRange("barrier", 1.0d, 0.0d, 2.0d);
        GARGANTUA_GLOW = builder.comment("Glow brightness for the Gargantua black hole ring and core.").defineInRange("gargantua", 1.0d, 0.0d, 2.0d);
        QUAL_GLOW = builder.comment("Glow brightness for Qual boss effects and sealing stone runes.").defineInRange("qual", 1.0d, 0.0d, 2.0d);
        EXPLOSION_GLOW = builder.comment("Glow brightness for Crimson Explosion Magic VFX.").defineInRange("explosion", 1.0d, 0.0d, 2.0d);
        builder.pop();

        builder.comment("Explosion Magic Charging Particles & Flares").push("explosion");
        EXPLOSION_GOLD_SPARKS = builder.comment("Number of rising golden spark dots orbiting the caster.").defineInRange("goldSparkCount", 160, 20, 320);
        EXPLOSION_FOUR_POINT_STARS = builder.comment("Number of 4-point stars orbiting the caster.").defineInRange("fourPointStarCount", 64, 8, 160);
        EXPLOSION_PARABOLA_STREAMS = builder.comment("Number of sparks arcing up to the sky vortex funnel.").defineInRange("parabolaStreamCount", 64, 8, 160);
        EXPLOSION_CROSS_RAYS = builder.comment("Number of intersecting golden cross-ray axes.").defineInRange("crossRayCount", 6, 0, 12);
        EXPLOSION_SUCTION_LINES = builder.comment("Number of inward suction energy lines.").defineInRange("suctionLineCount", 28, 0, 60);
        EXPLOSION_SKY_FLARE_STRENGTH = builder.comment("Horizontal lens flare intensity across sky vortex rings.").defineInRange("skyFlareStrength", 1.35d, 0.0d, 2.5d);
        EXPLOSION_PARTICLE_SCALE = builder.comment("Size scale multiplier for Explosion charging particles.").defineInRange("particleScale", 1.15d, 0.5d, 2.0d);
        EXPLOSION_SKY_HEIGHT = builder.comment("Vertical altitude multiplier for the 8 stacked sky magic rings.").defineInRange("skyRingHeight", 1.0d, 0.5d, 2.5d);
        EXPLOSION_SKY_RING_SCALE = builder.comment("Horizontal radius multiplier for the 8 stacked sky magic rings.").defineInRange("skyRingScale", 1.0d, 0.4d, 2.5d);
        EXPLOSION_DOME_SCALE = builder.comment("Visual size multiplier for the fireball dome and shockwaves.").defineInRange("blastDomeScale", 1.0d, 0.6d, 2.0d);
        builder.pop();

        SPEC = builder.build();
    }

    private ZoltraakClientConfigSpec() {}

    public static void bindToPureFacade() {
        ZoltraakCinematicClientConfig.bindClientConfigReader(new ZoltraakCinematicClientConfig.ClientConfigReader() {
            @Override public boolean isScreenFlashEnabled() { return ZoltraakClientConfigSpec.isScreenFlashEnabled(); }
            @Override public float getFlashStrength() { return ZoltraakClientConfigSpec.getFlashStrength(); }
            @Override public boolean isCameraShakeEnabled() { return ZoltraakClientConfigSpec.isCameraShakeEnabled(); }
            @Override public float getShakeStrength() { return ZoltraakClientConfigSpec.getShakeStrength(); }
            @Override public boolean isFlightTiltEnabled() { return ZoltraakClientConfigSpec.isFlightTiltEnabled(); }
            @Override public boolean isCutsceneCameraEnabled() { return ZoltraakClientConfigSpec.isCutsceneCameraEnabled(); }
            @Override public String getBarrierView() { return ZoltraakClientConfigSpec.getBarrierView(); }
            @Override public float getBarrierOpacity() { return ZoltraakClientConfigSpec.getBarrierOpacity(); }
            @Override public String getCircleView() { return ZoltraakClientConfigSpec.getCircleView(); }
            @Override public float getCircleOpacity() { return ZoltraakClientConfigSpec.getCircleOpacity(); }
            @Override public String getFirstPersonBeamStyle() { return ZoltraakClientConfigSpec.getFirstPersonBeamStyle(); }
            @Override public String getHoleQuality() { return ZoltraakClientConfigSpec.getHoleQuality(); }
            @Override public float getDiskSize() { return ZoltraakClientConfigSpec.getDiskSize(); }
            @Override public boolean isLensFlaresEnabled() { return ZoltraakClientConfigSpec.isLensFlaresEnabled(); }
            @Override public boolean isLightBendingEnabled() { return ZoltraakClientConfigSpec.isLightBendingEnabled(); }
            @Override public boolean isColorFringeEnabled() { return ZoltraakClientConfigSpec.isColorFringeEnabled(); }
            @Override public String getWorldGlow() { return ZoltraakClientConfigSpec.getWorldGlow(); }
            @Override public float getModSoundVolume() { return ZoltraakClientConfigSpec.getModSoundVolume(); }
            @Override public float getZoltraakGlow() { return ZoltraakClientConfigSpec.getZoltraakGlow(); }
            @Override public float getGreatZoltraakGlow() { return ZoltraakClientConfigSpec.getGreatZoltraakGlow(); }
            @Override public float getBarrageGlow() { return ZoltraakClientConfigSpec.getBarrageGlow(); }
            @Override public float getBarrierGlow() { return ZoltraakClientConfigSpec.getBarrierGlow(); }
            @Override public float getGargantuaGlow() { return ZoltraakClientConfigSpec.getGargantuaGlow(); }
            @Override public float getQualGlow() { return ZoltraakClientConfigSpec.getQualGlow(); }
            @Override public float getExplosionGlow() { return ZoltraakClientConfigSpec.getExplosionGlow(); }
            @Override public int getExplosionGoldSparks() { return ZoltraakClientConfigSpec.getExplosionGoldSparks(); }
            @Override public int getExplosionFourPointStars() { return ZoltraakClientConfigSpec.getExplosionFourPointStars(); }
            @Override public int getExplosionParabolaStreams() { return ZoltraakClientConfigSpec.getExplosionParabolaStreams(); }
            @Override public int getExplosionCrossRays() { return ZoltraakClientConfigSpec.getExplosionCrossRays(); }
            @Override public int getExplosionSuctionLines() { return ZoltraakClientConfigSpec.getExplosionSuctionLines(); }
            @Override public float getExplosionSkyFlareStrength() { return ZoltraakClientConfigSpec.getExplosionSkyFlareStrength(); }
            @Override public float getExplosionParticleScale() { return ZoltraakClientConfigSpec.getExplosionParticleScale(); }
            @Override public float getExplosionSkyHeight() { return ZoltraakClientConfigSpec.getExplosionSkyHeight(); }
            @Override public float getExplosionSkyRingScale() { return ZoltraakClientConfigSpec.getExplosionSkyRingScale(); }
            @Override public float getExplosionDomeScale() { return ZoltraakClientConfigSpec.getExplosionDomeScale(); }
        });
    }

    public static boolean isScreenFlashEnabled() { return !SPEC.isLoaded() || SCREEN_FLASH.get(); }
    public static float getFlashStrength() { return SPEC.isLoaded() ? FLASH_STRENGTH.get().floatValue() : 1.0f; }
    public static boolean isCameraShakeEnabled() { return !SPEC.isLoaded() || CAMERA_SHAKE.get(); }
    public static float getShakeStrength() { return SPEC.isLoaded() ? SHAKE_STRENGTH.get().floatValue() : 1.0f; }
    public static boolean isFlightTiltEnabled() { return !SPEC.isLoaded() || FLIGHT_TILT.get(); }
    public static boolean isCutsceneCameraEnabled() { return !SPEC.isLoaded() || CUTSCENE_CAMERA.get(); }
    public static String getBarrierView() { return SPEC.isLoaded() ? ZoltraakCinematicClientConfig.normalizeViewMode(BARRIER_VIEW.get()) : "CENTER_FADE"; }
    public static float getBarrierOpacity() { return SPEC.isLoaded() ? (float) Math.max(0.0d, Math.min(1.0d, BARRIER_OPACITY.get())) : 0.35f; }
    public static String getCircleView() { return SPEC.isLoaded() ? ZoltraakCinematicClientConfig.normalizeViewMode(CIRCLE_VIEW.get()) : "CENTER_FADE"; }
    public static float getCircleOpacity() { return SPEC.isLoaded() ? (float) Math.max(0.0d, Math.min(1.0d, CIRCLE_OPACITY.get())) : 0.45f; }
    public static String getFirstPersonBeamStyle() { return SPEC.isLoaded() ? ZoltraakCinematicClientConfig.normalizeFirstPersonBeamStyle(FIRST_PERSON_BEAM_STYLE.get()) : "STAFF_BEAM"; }
    public static String getHoleQuality() { return SPEC.isLoaded() ? ZoltraakCinematicClientConfig.normalizeHoleQuality(HOLE_QUALITY.get()) : "MEDIUM"; }
    public static int getHoleSteps() { return ZoltraakCinematicClientConfig.holeStepsForQuality(getHoleQuality()); }
    public static float getDiskSize() { return SPEC.isLoaded() ? DISK_SIZE.get().floatValue() : 22.0f; }
    public static boolean isLensFlaresEnabled() { return !SPEC.isLoaded() || LENS_FLARES.get(); }
    public static boolean isLightBendingEnabled() { return !SPEC.isLoaded() || LIGHT_BENDING.get(); }
    public static boolean isColorFringeEnabled() { return !SPEC.isLoaded() || COLOR_FRINGE.get(); }
    public static String getWorldGlow() { return SPEC.isLoaded() ? ZoltraakCinematicClientConfig.normalizeWorldGlow(WORLD_GLOW.get()) : "SHADERS_ONLY"; }
    public static float getModSoundVolume() { return SPEC.isLoaded() ? MOD_SOUND_VOLUME.get().floatValue() : 1.0f; }
    public static float getZoltraakGlow() { return SPEC.isLoaded() ? ZOLTRAAK_GLOW.get().floatValue() : 1.0f; }
    public static float getGreatZoltraakGlow() { return SPEC.isLoaded() ? GREAT_ZOLTRAAK_GLOW.get().floatValue() : 1.0f; }
    public static float getBarrageGlow() { return SPEC.isLoaded() ? BARRAGE_GLOW.get().floatValue() : 1.0f; }
    public static float getBarrierGlow() { return SPEC.isLoaded() ? BARRIER_GLOW.get().floatValue() : 1.0f; }
    public static float getGargantuaGlow() { return SPEC.isLoaded() ? GARGANTUA_GLOW.get().floatValue() : 1.0f; }
    public static float getQualGlow() { return SPEC.isLoaded() ? QUAL_GLOW.get().floatValue() : 1.0f; }
    public static float getExplosionGlow() { return SPEC.isLoaded() ? EXPLOSION_GLOW.get().floatValue() : 1.0f; }
    public static int getExplosionGoldSparks() { return SPEC.isLoaded() ? EXPLOSION_GOLD_SPARKS.get() : 160; }
    public static int getExplosionFourPointStars() { return SPEC.isLoaded() ? EXPLOSION_FOUR_POINT_STARS.get() : 64; }
    public static int getExplosionParabolaStreams() { return SPEC.isLoaded() ? EXPLOSION_PARABOLA_STREAMS.get() : 64; }
    public static int getExplosionCrossRays() { return SPEC.isLoaded() ? EXPLOSION_CROSS_RAYS.get() : 6; }
    public static int getExplosionSuctionLines() { return SPEC.isLoaded() ? EXPLOSION_SUCTION_LINES.get() : 28; }
    public static float getExplosionSkyFlareStrength() { return SPEC.isLoaded() ? EXPLOSION_SKY_FLARE_STRENGTH.get().floatValue() : 1.35f; }
    public static float getExplosionParticleScale() { return SPEC.isLoaded() ? EXPLOSION_PARTICLE_SCALE.get().floatValue() : 1.15f; }
    public static float getExplosionSkyHeight() { return SPEC.isLoaded() ? EXPLOSION_SKY_HEIGHT.get().floatValue() : 1.0f; }
    public static float getExplosionSkyRingScale() { return SPEC.isLoaded() ? EXPLOSION_SKY_RING_SCALE.get().floatValue() : 1.0f; }
    public static float getExplosionDomeScale() { return SPEC.isLoaded() ? EXPLOSION_DOME_SCALE.get().floatValue() : 1.0f; }
}
