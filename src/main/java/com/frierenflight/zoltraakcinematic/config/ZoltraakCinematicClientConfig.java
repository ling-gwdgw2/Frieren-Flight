// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.config;

import java.util.Locale;
import net.neoforged.neoforge.common.ModConfigSpec;

/**
 * Client settings for visual effects, shaders, camera motion, and audio.
 */
public class ZoltraakCinematicClientConfig {
    public static final ModConfigSpec SPEC;

    // Visuals & Camera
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

    // Shaders & Effects
    public static final ModConfigSpec.ConfigValue<String> HOLE_QUALITY;
    public static final ModConfigSpec.DoubleValue DISK_SIZE;
    public static final ModConfigSpec.BooleanValue LENS_FLARES;
    public static final ModConfigSpec.BooleanValue LIGHT_BENDING;
    public static final ModConfigSpec.BooleanValue COLOR_FRINGE;
    public static final ModConfigSpec.ConfigValue<String> WORLD_GLOW;

    // Audio
    public static final ModConfigSpec.DoubleValue MOD_SOUND_VOLUME;

    // Spell Glow Brightness (0.0 = 0%, 1.0 = 100%, 2.0 = 200%)
    public static final ModConfigSpec.DoubleValue ZOLTRAAK_GLOW;
    public static final ModConfigSpec.DoubleValue GREAT_ZOLTRAAK_GLOW;
    public static final ModConfigSpec.DoubleValue BARRAGE_GLOW;
    public static final ModConfigSpec.DoubleValue BARRIER_GLOW;
    public static final ModConfigSpec.DoubleValue GARGANTUA_GLOW;
    public static final ModConfigSpec.DoubleValue QUAL_GLOW;
    public static final ModConfigSpec.DoubleValue EXPLOSION_GLOW;

    // Explosion Charging & Flare Details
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

        SCREEN_FLASH = builder
                .comment("Enable brief white flashes on huge blasts (turn off if sensitive to flashes).")
                .define("screenFlash", true);

        FLASH_STRENGTH = builder
                .comment("Screen flash brightness (0.0 = off, 1.0 = full).")
                .defineInRange("flashStrength", 1.0d, 0.0d, 1.0d);

        CAMERA_SHAKE = builder
                .comment("Shake the camera on big explosions and beams.")
                .define("cameraShake", true);

        SHAKE_STRENGTH = builder
                .comment("Camera shake strength (0.0 = off, 1.0 = normal, 3.0 = strong).")
                .defineInRange("shakeStrength", 1.0d, 0.0d, 3.0d);

        FLIGHT_TILT = builder
                .comment("Tilt the camera slightly when turning during Flight Magic.")
                .define("flightTilt", true);

        CUTSCENE_CAMERA = builder
                .comment("Play smooth zoom and orbit camera angles while casting Gargantua.",
                         "Press Jump (Space) in-game to skip the camera angle.")
                .define("cutsceneCamera", true);

        BARRIER_VIEW = builder
                .comment("How your own Defense Barrier looks in first-person view (others still see the full shield).",
                         "Values: CENTER_FADE, MINIMAL, EDGE_ONLY, FULL",
                         "  CENTER_FADE - Keeps the crosshair center clear while showing the edges.",
                         "  MINIMAL     - Faint lattice that brightens when hit.",
                         "  EDGE_ONLY   - Draws only the outer frame (center completely clear).",
                         "  FULL        - Full brightness and pattern in first-person.")
                .define("barrierView", "CENTER_FADE");

        BARRIER_OPACITY = builder
                .comment("First-person barrier opacity (0.0 = visible only when hit, 1.0 = full strength).")
                .defineInRange("barrierOpacity", 0.35d, 0.0d, 1.0d);

        CIRCLE_VIEW = builder
                .comment("How your own Zoltraak magic circle looks in first-person view (others still see the full circle).",
                         "Values: CENTER_FADE, MINIMAL, EDGE_ONLY, FULL",
                         "  CENTER_FADE - Fades center runes and bloom around the crosshair.",
                         "  MINIMAL     - Faint magic circle with minimal bloom.",
                         "  EDGE_ONLY   - Keeps only the outer rune rings (center completely clear).",
                         "  FULL        - Full brightness and bloom in first-person.")
                .define("circleView", "CENTER_FADE");

        CIRCLE_OPACITY = builder
                .comment("First-person Zoltraak magic circle opacity (0.0 = nearly hidden, 1.0 = full strength).")
                .defineInRange("circleOpacity", 0.45d, 0.0d, 1.0d);

        FIRST_PERSON_BEAM_STYLE = builder
                .comment("How your own Standard/Corrupted Zoltraak beam is framed in first-person view.",
                         "Values: STAFF_BEAM, WORLD_POV, OVER_SHOULDER",
                         "  STAFF_BEAM    - Fires from your right-hand staff with true constant-radius 3D perspective tapering cleanly to your crosshair.",
                         "  WORLD_POV     - True world-space circle and full-size beam centered in front of you with subtle near-mouth sightline clarity.",
                         "  OVER_SHOULDER - Smoothly pulls the camera over your right shoulder while firing so you see your character, full magic circle, and beam.")
                .define("firstPersonBeamStyle", "STAFF_BEAM");

        builder.pop();

        builder.comment("Shader & Effect Settings").push("shaders");

        HOLE_QUALITY = builder
                .comment("Gargantua black hole ray quality (adaptive geodesic integration in gargantua.fsh).",
                         "Values: LOW (56 adaptive steps), MEDIUM (81 adaptive steps), HIGH (96 adaptive steps), ULTRA (116 adaptive steps).")
                .define("blackHoleQuality", "MEDIUM");

        DISK_SIZE = builder
                .comment("Outer radius of Gargantua's glowing ring (default: 22.0). Larger values use more GPU.")
                .defineInRange("diskSize", 22.0d, 8.0d, 40.0d);

        LENS_FLARES = builder
                .comment("Add horizontal light streaks across bright beam cores.")
                .define("lensFlares", true);

        LIGHT_BENDING = builder
                .comment("Bend background scenery around the Gargantua black hole.")
                .define("lightBending", true);

        COLOR_FRINGE = builder
                .comment("Add subtle RGB color fringes at screen edges during big blasts.")
                .define("colorFringe", true);

        WORLD_GLOW = builder
                .comment("Controls spell glow lighting on terrain and water.",
                         "Values: SHADERS_ONLY (only when Iris/Oculus is active), ALWAYS, OFF.")
                .define("worldGlow", "SHADERS_ONLY");

        builder.pop();

        builder.comment("Sound Settings").push("audio");

        MOD_SOUND_VOLUME = builder
                .comment("Master volume for all Zoltraak spells, beams, and black hole sounds.")
                .defineInRange("modSoundVolume", 1.0d, 0.0d, 2.0d);

        builder.pop();

        builder.comment("Per-Spell Glow Brightness (0.0 = off, 1.0 = normal, 2.0 = double)").push("glow");

        ZOLTRAAK_GLOW = builder
                .comment("Glow brightness for standard and corrupted Zoltraak beams.")
                .defineInRange("zoltraak", 1.0d, 0.0d, 2.0d);

        GREAT_ZOLTRAAK_GLOW = builder
                .comment("Glow brightness for Great Zoltraak large beams.")
                .defineInRange("greatZoltraak", 1.0d, 0.0d, 2.0d);

        BARRAGE_GLOW = builder
                .comment("Glow brightness for 24-circle arrays and barrage bolts.")
                .defineInRange("barrage", 1.0d, 0.0d, 2.0d);

        BARRIER_GLOW = builder
                .comment("Glow brightness for Defense Barrier seams and sparks.")
                .defineInRange("barrier", 1.0d, 0.0d, 2.0d);

        GARGANTUA_GLOW = builder
                .comment("Glow brightness for the Gargantua black hole ring and core.")
                .defineInRange("gargantua", 1.0d, 0.0d, 2.0d);

        QUAL_GLOW = builder
                .comment("Glow brightness for Qual boss effects and sealing stone runes.")
                .defineInRange("qual", 1.0d, 0.0d, 2.0d);

        EXPLOSION_GLOW = builder
                .comment("Glow brightness for Crimson Explosion Magic rings, laser, and fireball dome.")
                .defineInRange("explosion", 1.0d, 0.0d, 2.0d);

        builder.pop();

        builder.comment("Explosion Magic Charging Particles & Flares").push("explosion");

        EXPLOSION_GOLD_SPARKS = builder
                .comment("Number of rising golden spark dots (•) orbiting the caster while charging Explosion Magic.")
                .defineInRange("goldSparkCount", 160, 20, 320);

        EXPLOSION_FOUR_POINT_STARS = builder
                .comment("Number of 4-color 4-point stars (✦) orbiting the caster while charging Explosion Magic.")
                .defineInRange("fourPointStarCount", 64, 8, 160);

        EXPLOSION_PARABOLA_STREAMS = builder
                .comment("Number of sparks & stars arcing in a parabolic stream up to the sky vortex funnel.")
                .defineInRange("parabolaStreamCount", 64, 8, 160);

        EXPLOSION_CROSS_RAYS = builder
                .comment("Number of intersecting golden cross-ray axes (*) through the rainbow ring (each axis draws 2 rays).")
                .defineInRange("crossRayCount", 6, 0, 12);

        EXPLOSION_SUCTION_LINES = builder
                .comment("Number of inward suction energy lines converging toward the rainbow ring.")
                .defineInRange("suctionLineCount", 28, 0, 60);

        EXPLOSION_SKY_FLARE_STRENGTH = builder
                .comment("Horizontal lens flare width and intensity across the sky vortex rings (0.0 = off, 1.35 = default).")
                .defineInRange("skyFlareStrength", 1.35d, 0.0d, 2.5d);

        EXPLOSION_PARTICLE_SCALE = builder
                .comment("Size scale multiplier for Explosion charging particles, stars, and suction streaks.")
                .defineInRange("particleScale", 1.15d, 0.5d, 2.0d);

        EXPLOSION_SKY_HEIGHT = builder
                .comment("Vertical altitude multiplier for the 8 stacked sky magic rings and downward beam (1.0 = ~69 blocks high at default radius).")
                .defineInRange("skyRingHeight", 1.0d, 0.5d, 2.5d);

        EXPLOSION_SKY_RING_SCALE = builder
                .comment("Horizontal radius multiplier for the 8 stacked sky magic rings above the target (1.0 = default size).")
                .defineInRange("skyRingScale", 1.0d, 0.4d, 2.5d);

        EXPLOSION_DOME_SCALE = builder
                .comment("Visual size multiplier for the fireball dome, shockwaves, and dust plumes (does not alter block crater or damage).")
                .defineInRange("blastDomeScale", 1.0d, 0.6d, 2.0d);

        builder.pop();

        SPEC = builder.build();
    }

    public static boolean isScreenFlashEnabled() {
        return !SPEC.isLoaded() || SCREEN_FLASH.get();
    }

    public static float getFlashStrength() {
        return SPEC.isLoaded() ? FLASH_STRENGTH.get().floatValue() : 1.0f;
    }

    public static boolean isCameraShakeEnabled() {
        return !SPEC.isLoaded() || CAMERA_SHAKE.get();
    }

    public static float getShakeStrength() {
        return SPEC.isLoaded() ? SHAKE_STRENGTH.get().floatValue() : 1.0f;
    }

    public static boolean isFlightTiltEnabled() {
        return !SPEC.isLoaded() || FLIGHT_TILT.get();
    }

    public static boolean isCutsceneCameraEnabled() {
        return !SPEC.isLoaded() || CUTSCENE_CAMERA.get();
    }

    /** Normalized first-person barrier view: CENTER_FADE, MINIMAL, EDGE_ONLY, or FULL. */
    public static String getBarrierView() {
        return normalizeViewMode(BARRIER_VIEW);
    }

    /** First-person Defense Barrier opacity clamped to [0.0, 1.0]. */
    public static float getBarrierOpacity() {
        return clampedUnitFloat(BARRIER_OPACITY, 0.35F);
    }

    /** Normalized first-person Zoltraak magic circle view: CENTER_FADE, MINIMAL, EDGE_ONLY, or FULL. */
    public static String getCircleView() {
        return normalizeViewMode(CIRCLE_VIEW);
    }

    /** First-person Zoltraak magic circle opacity clamped to [0.0, 1.0]. */
    public static float getCircleOpacity() {
        return clampedUnitFloat(CIRCLE_OPACITY, 0.45F);
    }

    /** Normalized first-person Zoltraak beam framing style: STAFF_BEAM, WORLD_POV, or OVER_SHOULDER. */
    public static String getFirstPersonBeamStyle() {
        return SPEC.isLoaded() ? normalizeFirstPersonBeamStyle(FIRST_PERSON_BEAM_STYLE.get()) : "STAFF_BEAM";
    }

    public static String normalizeFirstPersonBeamStyle(String raw) {
        if (raw == null) {
            return "STAFF_BEAM";
        }
        return switch (raw.trim().toUpperCase(Locale.ROOT)) {
            case "WORLD_POV", "WORLD", "CENTER" -> "WORLD_POV";
            case "OVER_SHOULDER", "SHOULDER", "THIRD_PERSON" -> "OVER_SHOULDER";
            default -> "STAFF_BEAM";
        };
    }

    public static String normalizeViewMode(String raw) {
        if (raw == null) {
            return "CENTER_FADE";
        }
        return switch (raw.trim().toUpperCase(Locale.ROOT)) {
            case "MINIMAL", "LIGHT" -> "MINIMAL";
            case "EDGE_ONLY", "PERIMETER" -> "EDGE_ONLY";
            case "FULL" -> "FULL";
            default -> "CENTER_FADE";
        };
    }

    private static String normalizeViewMode(ModConfigSpec.ConfigValue<String> specValue) {
        return SPEC.isLoaded() ? normalizeViewMode(specValue.get()) : "CENTER_FADE";
    }

    private static float clampedUnitFloat(ModConfigSpec.DoubleValue specValue, float fallback) {
        if (!SPEC.isLoaded()) {
            return fallback;
        }
        return (float) Math.max(0.0d, Math.min(1.0d, specValue.get()));
    }

    public static String normalizeHoleQuality(String raw) {
        if (raw == null) {
            return "MEDIUM";
        }
        return switch (raw.trim().toUpperCase(Locale.ROOT)) {
            case "LOW" -> "LOW";
            case "HIGH" -> "HIGH";
            case "ULTRA" -> "ULTRA";
            default -> "MEDIUM";
        };
    }

    /**
     * Returns the raw quality tier parameter (32/72/96/128) sent via {@code DiskShape.z};
     * {@code gargantua.fsh} maps this range linearly onto 56/81/96/116 adaptive geodesic steps.
     */
    public static int holeStepsForQuality(String quality) {
        return switch (normalizeHoleQuality(quality)) {
            case "LOW" -> 32;
            case "HIGH" -> 96;
            case "ULTRA" -> 128;
            default -> 72;
        };
    }

    public static String getHoleQuality() {
        return SPEC.isLoaded() ? normalizeHoleQuality(HOLE_QUALITY.get()) : "MEDIUM";
    }

    public static int getHoleSteps() {
        return holeStepsForQuality(getHoleQuality());
    }

    public static float getDiskSize() {
        return SPEC.isLoaded() ? DISK_SIZE.get().floatValue() : 22.0f;
    }

    public static boolean isLensFlaresEnabled() {
        return !SPEC.isLoaded() || LENS_FLARES.get();
    }

    public static boolean isLightBendingEnabled() {
        return !SPEC.isLoaded() || LIGHT_BENDING.get();
    }

    public static boolean isColorFringeEnabled() {
        return !SPEC.isLoaded() || COLOR_FRINGE.get();
    }

    public static String normalizeWorldGlow(String raw) {
        if (raw == null) {
            return "SHADERS_ONLY";
        }
        return switch (raw.trim().toUpperCase(Locale.ROOT)) {
            case "ALWAYS" -> "ALWAYS";
            case "OFF" -> "OFF";
            default -> "SHADERS_ONLY";
        };
    }

    public static boolean isWorldGlowActive(String mode, boolean shadersActive) {
        return switch (normalizeWorldGlow(mode)) {
            case "ALWAYS" -> true;
            case "OFF" -> false;
            default -> shadersActive;
        };
    }

    /** Normalized world glow setting: SHADERS_ONLY, ALWAYS, or OFF. */
    public static String getWorldGlow() {
        return SPEC.isLoaded() ? normalizeWorldGlow(WORLD_GLOW.get()) : "SHADERS_ONLY";
    }

    public static boolean isWorldGlowActive(boolean shadersActive) {
        return isWorldGlowActive(getWorldGlow(), shadersActive);
    }

    public static float getModSoundVolume() {
        return SPEC.isLoaded() ? MOD_SOUND_VOLUME.get().floatValue() : 1.0f;
    }

    private static float safeGlow(ModConfigSpec.DoubleValue value) {
        return SPEC.isLoaded() ? Math.max(0.0f, Math.min(2.0f, value.get().floatValue())) : 1.0f;
    }

    public static float getZoltraakGlow() {
        return safeGlow(ZOLTRAAK_GLOW);
    }

    public static float getGreatZoltraakGlow() {
        return safeGlow(GREAT_ZOLTRAAK_GLOW);
    }

    public static float getBarrageGlow() {
        return safeGlow(BARRAGE_GLOW);
    }

    public static float getBarrierGlow() {
        return safeGlow(BARRIER_GLOW);
    }

    public static float getGargantuaGlow() {
        return safeGlow(GARGANTUA_GLOW);
    }

    public static float getQualGlow() {
        return safeGlow(QUAL_GLOW);
    }

    public static float getExplosionGlow() {
        return safeGlow(EXPLOSION_GLOW);
    }

    public static int getExplosionGoldSparks() {
        return SPEC.isLoaded() ? Math.max(20, Math.min(320, EXPLOSION_GOLD_SPARKS.get())) : 160;
    }

    public static int getExplosionFourPointStars() {
        return SPEC.isLoaded() ? Math.max(8, Math.min(160, EXPLOSION_FOUR_POINT_STARS.get())) : 64;
    }

    public static int getExplosionParabolaStreams() {
        return SPEC.isLoaded() ? Math.max(8, Math.min(160, EXPLOSION_PARABOLA_STREAMS.get())) : 64;
    }

    public static int getExplosionCrossRays() {
        return SPEC.isLoaded() ? Math.max(0, Math.min(12, EXPLOSION_CROSS_RAYS.get())) : 6;
    }

    public static int getExplosionSuctionLines() {
        return SPEC.isLoaded() ? Math.max(0, Math.min(60, EXPLOSION_SUCTION_LINES.get())) : 28;
    }

    public static float getExplosionSkyFlareStrength() {
        return SPEC.isLoaded() ? Math.max(0.0f, Math.min(2.5f, EXPLOSION_SKY_FLARE_STRENGTH.get().floatValue())) : 1.35f;
    }

    public static float getExplosionParticleScale() {
        return SPEC.isLoaded() ? Math.max(0.5f, Math.min(2.0f, EXPLOSION_PARTICLE_SCALE.get().floatValue())) : 1.15f;
    }

    public static float getExplosionSkyHeight() {
        return SPEC.isLoaded() ? Math.max(0.5f, Math.min(2.5f, EXPLOSION_SKY_HEIGHT.get().floatValue())) : 1.0f;
    }

    public static float getExplosionSkyRingScale() {
        return SPEC.isLoaded() ? Math.max(0.4f, Math.min(2.5f, EXPLOSION_SKY_RING_SCALE.get().floatValue())) : 1.0f;
    }

    public static float getExplosionDomeScale() {
        return SPEC.isLoaded() ? Math.max(0.6f, Math.min(2.0f, EXPLOSION_DOME_SCALE.get().floatValue())) : 1.0f;
    }
}
