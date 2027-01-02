// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.config;

import java.util.Locale;

/**
 * Pure-Java client settings defaults and option normalizers for visual effects, shaders,
 * camera motion, and audio. Zero NeoForge {@code ModConfigSpec} or Minecraft imports;
 * runtime TOML specs bind via {@link #bindClientConfigReader}.
 */
public final class ZoltraakCinematicClientConfig {

    public interface ClientConfigReader {
        boolean isScreenFlashEnabled();
        float getFlashStrength();
        boolean isCameraShakeEnabled();
        float getShakeStrength();
        boolean isFlightTiltEnabled();
        boolean isCutsceneCameraEnabled();
        String getBarrierView();
        float getBarrierOpacity();
        String getCircleView();
        float getCircleOpacity();
        String getFirstPersonBeamStyle();
        String getHoleQuality();
        float getDiskSize();
        boolean isLensFlaresEnabled();
        boolean isLightBendingEnabled();
        boolean isColorFringeEnabled();
        String getWorldGlow();
        float getModSoundVolume();
        float getZoltraakGlow();
        float getGreatZoltraakGlow();
        float getBarrageGlow();
        float getBarrierGlow();
        float getGargantuaGlow();
        float getQualGlow();
        float getExplosionGlow();
        int getExplosionGoldSparks();
        int getExplosionFourPointStars();
        int getExplosionParabolaStreams();
        int getExplosionCrossRays();
        int getExplosionSuctionLines();
        float getExplosionSkyFlareStrength();
        float getExplosionParticleScale();
        float getExplosionSkyHeight();
        float getExplosionSkyRingScale();
        float getExplosionDomeScale();
    }

    private static volatile ClientConfigReader clientReader;

    private ZoltraakCinematicClientConfig() {}

    public static void bindClientConfigReader(ClientConfigReader reader) {
        clientReader = reader;
    }

    public static boolean isScreenFlashEnabled() { ClientConfigReader r = clientReader; return r == null || r.isScreenFlashEnabled(); }
    public static float getFlashStrength() { ClientConfigReader r = clientReader; return r != null ? r.getFlashStrength() : 1.0f; }
    public static boolean isCameraShakeEnabled() { ClientConfigReader r = clientReader; return r == null || r.isCameraShakeEnabled(); }
    public static float getShakeStrength() { ClientConfigReader r = clientReader; return r != null ? r.getShakeStrength() : 1.0f; }
    public static boolean isFlightTiltEnabled() { ClientConfigReader r = clientReader; return r == null || r.isFlightTiltEnabled(); }
    public static boolean isCutsceneCameraEnabled() { ClientConfigReader r = clientReader; return r == null || r.isCutsceneCameraEnabled(); }

    public static String getBarrierView() { ClientConfigReader r = clientReader; return r != null ? normalizeViewMode(r.getBarrierView()) : "CENTER_FADE"; }
    public static float getBarrierOpacity() { ClientConfigReader r = clientReader; return r != null ? r.getBarrierOpacity() : 0.35f; }
    public static String getCircleView() { ClientConfigReader r = clientReader; return r != null ? normalizeViewMode(r.getCircleView()) : "CENTER_FADE"; }
    public static float getCircleOpacity() { ClientConfigReader r = clientReader; return r != null ? r.getCircleOpacity() : 0.45f; }
    public static String getFirstPersonBeamStyle() { ClientConfigReader r = clientReader; return r != null ? normalizeFirstPersonBeamStyle(r.getFirstPersonBeamStyle()) : "STAFF_BEAM"; }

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

    public static int holeStepsForQuality(String quality) {
        return switch (normalizeHoleQuality(quality)) {
            case "LOW" -> 32;
            case "HIGH" -> 96;
            case "ULTRA" -> 128;
            default -> 72;
        };
    }

    public static String getHoleQuality() { ClientConfigReader r = clientReader; return r != null ? normalizeHoleQuality(r.getHoleQuality()) : "MEDIUM"; }
    public static int getHoleSteps() { return holeStepsForQuality(getHoleQuality()); }
    public static float getDiskSize() { ClientConfigReader r = clientReader; return r != null ? r.getDiskSize() : 22.0f; }
    public static boolean isLensFlaresEnabled() { ClientConfigReader r = clientReader; return r == null || r.isLensFlaresEnabled(); }
    public static boolean isLightBendingEnabled() { ClientConfigReader r = clientReader; return r == null || r.isLightBendingEnabled(); }
    public static boolean isColorFringeEnabled() { ClientConfigReader r = clientReader; return r == null || r.isColorFringeEnabled(); }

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

    public static String getWorldGlow() { ClientConfigReader r = clientReader; return r != null ? normalizeWorldGlow(r.getWorldGlow()) : "SHADERS_ONLY"; }
    public static boolean isWorldGlowActive(boolean shadersActive) {
        return isWorldGlowActive(getWorldGlow(), shadersActive);
    }

    public static float getModSoundVolume() { ClientConfigReader r = clientReader; return r != null ? r.getModSoundVolume() : 1.0f; }
    public static float getZoltraakGlow() { ClientConfigReader r = clientReader; return r != null ? r.getZoltraakGlow() : 1.0f; }
    public static float getGreatZoltraakGlow() { ClientConfigReader r = clientReader; return r != null ? r.getGreatZoltraakGlow() : 1.0f; }
    public static float getBarrageGlow() { ClientConfigReader r = clientReader; return r != null ? r.getBarrageGlow() : 1.0f; }
    public static float getBarrierGlow() { ClientConfigReader r = clientReader; return r != null ? r.getBarrierGlow() : 1.0f; }
    public static float getGargantuaGlow() { ClientConfigReader r = clientReader; return r != null ? r.getGargantuaGlow() : 1.0f; }
    public static float getQualGlow() { ClientConfigReader r = clientReader; return r != null ? r.getQualGlow() : 1.0f; }
    public static float getExplosionGlow() { ClientConfigReader r = clientReader; return r != null ? r.getExplosionGlow() : 1.0f; }

    public static int getExplosionGoldSparks() { ClientConfigReader r = clientReader; return r != null ? r.getExplosionGoldSparks() : 160; }
    public static int getExplosionFourPointStars() { ClientConfigReader r = clientReader; return r != null ? r.getExplosionFourPointStars() : 64; }
    public static int getExplosionParabolaStreams() { ClientConfigReader r = clientReader; return r != null ? r.getExplosionParabolaStreams() : 64; }
    public static int getExplosionCrossRays() { ClientConfigReader r = clientReader; return r != null ? r.getExplosionCrossRays() : 6; }
    public static int getExplosionSuctionLines() { ClientConfigReader r = clientReader; return r != null ? r.getExplosionSuctionLines() : 28; }
    public static float getExplosionSkyFlareStrength() { ClientConfigReader r = clientReader; return r != null ? r.getExplosionSkyFlareStrength() : 1.35f; }
    public static float getExplosionParticleScale() { ClientConfigReader r = clientReader; return r != null ? r.getExplosionParticleScale() : 1.15f; }
    public static float getExplosionSkyHeight() { ClientConfigReader r = clientReader; return r != null ? r.getExplosionSkyHeight() : 1.0f; }
    public static float getExplosionSkyRingScale() { ClientConfigReader r = clientReader; return r != null ? r.getExplosionSkyRingScale() : 1.0f; }
    public static float getExplosionDomeScale() { ClientConfigReader r = clientReader; return r != null ? r.getExplosionDomeScale() : 1.0f; }
}
