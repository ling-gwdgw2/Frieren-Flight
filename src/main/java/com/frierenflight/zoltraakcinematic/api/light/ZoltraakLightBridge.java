// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.api.light;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Public, Graphics-API-Agnostic Light Bridge API for Zoltraak: Cinematic Edition.
 *
 * <p>Contains zero Minecraft, NeoForge, Forge, Iris, OpenGL, or Vulkan imports so it is 100%
 * Dedicated-Server safe, JPMS split-package safe, and compatible across OpenGL 3.3+ (Iris/Oculus)
 * and future Vulkan 1.3 (Blaze3D/Aperture) shader bridge mods such as {@code Arcane Light Bridge}.
 *
 * <p>When no external bridge mod is installed (or when Vanilla / an unpatched shader pack is active),
 * all handoff queries return {@code false} in a single volatile check with zero runtime overhead,
 * keeping Zoltraak's built-in Screen-Space Post-Processing lighting active as fallback.
 */
public final class ZoltraakLightBridge {

    /**
     * Implemented by an external companion mod (e.g., {@code Arcane Light Bridge}) to consume
     * per-frame Zoltraak spell lights and signal which native HDR lighting stages it handles.
     */
    public interface ExternalLightHandler {

        /**
         * Returns {@code true} ONLY when the companion mod is actively rendering Zoltraak lights
         * onto world terrain/entities inside a patched shader pack's native HDR pipeline.
         * Returning {@code true} suppresses redundant SDR screen-space terrain lighting in
         * Zoltraak's post-processors while keeping Impact Frames, Refraction, and Lensing active.
         */
        boolean isNativeTerrainLightingActive();

        /**
         * Returns {@code true} ONLY when the companion mod is actively rendering volumetric beam/spell
         * atmospheric scattering/bloom inside the shader pack. Returning {@code false} lets Zoltraak
         * preserve its anime beam volumetric bloom even while native HDR terrain lighting is active.
         */
        default boolean isNativeVolumetricBloomActive() {
            return false;
        }
    }

    /**
     * Internal client-side collector hook registered by Zoltraak during client setup.
     * Kept as an interface here so {@code api.light} never references {@code net.minecraft.client.*}.
     */
    @FunctionalInterface
    public interface LightCollector {
        ZoltraakLightSnapshot collect(double camX, double camY, double camZ, float partialTick);
    }

    /** Standardized cross-mod priority tiers aligned with Arcane Light Bridge 1.1.0 LightPriority. */
    public static final double PRIORITY_AMBIENT = 10.0;
    public static final double PRIORITY_TORCH = 25.0;
    public static final double PRIORITY_EFFECT = 60.0;
    public static final double PRIORITY_SPELL = 120.0;
    public static final double PRIORITY_BEAM = 220.0;
    public static final double PRIORITY_HERO = 400.0;

    private static final List<ExternalLightHandler> HANDLERS = new CopyOnWriteArrayList<>();
    private static volatile LightCollector activeCollector;
    private static volatile boolean directBridgeConnected;

    private ZoltraakLightBridge() {}

    /**
     * Marks whether Zoltraak has directly attached to {@code ArcaneLightApi} (Zero-GC soft-depend).
     * Companion adapters (such as {@code ZoltraakLightAdapter}) check {@link #isDirectBridgeConnected()}
     * to avoid duplicate light submission regardless of mod initialization order.
     */
    public static void setDirectBridgeConnected(boolean connected) {
        directBridgeConnected = connected;
    }

    /** Returns {@code true} when Zoltraak is actively submitting lights directly to {@code ArcaneLightApi}. */
    public static boolean isDirectBridgeConnected() {
        return directBridgeConnected;
    }

    /** Registers an external Light Bridge handler (safe to call from any client init lifecycle). */
    public static void registerHandler(ExternalLightHandler handler) {
        if (handler != null && !HANDLERS.contains(handler)) {
            HANDLERS.add(handler);
        }
    }

    /** Unregisters an external Light Bridge handler. */
    public static void unregisterHandler(ExternalLightHandler handler) {
        if (handler != null) {
            HANDLERS.remove(handler);
        }
    }

    /** Clears all external handlers (intended for unit tests and clean teardown). */
    public static void clearHandlers() {
        HANDLERS.clear();
    }

    /** Returns {@code true} if at least one external handler is registered. */
    public static boolean hasRegisteredHandler() {
        return !HANDLERS.isEmpty();
    }

    /**
     * Returns {@code true} if any registered bridge mod is currently rendering native HDR terrain
     * lighting for the active shader pack.
     */
    public static boolean isNativeTerrainLightingActive() {
        if (HANDLERS.isEmpty()) {
            return false;
        }
        for (ExternalLightHandler handler : HANDLERS) {
            try {
                if (handler.isNativeTerrainLightingActive()) {
                    return true;
                }
            } catch (Throwable ignored) {
            }
        }
        return false;
    }

    /**
     * Returns {@code true} if any registered bridge mod is currently rendering native HDR volumetric
     * scattering/bloom for active beams & spells.
     */
    public static boolean isNativeVolumetricBloomActive() {
        if (HANDLERS.isEmpty()) {
            return false;
        }
        for (ExternalLightHandler handler : HANDLERS) {
            try {
                if (handler.isNativeVolumetricBloomActive()) {
                    return true;
                }
            } catch (Throwable ignored) {
            }
        }
        return false;
    }

    /** Registers Zoltraak's client-side light collector (called once during client initialization). */
    public static void registerCollector(LightCollector collector) {
        activeCollector = collector;
    }

    /**
     * Collects the current frame's active Zoltraak lights relative to {@code (camX, camY, camZ)}
     * for priority scoring. Call from {@code RenderLevelStageEvent.AFTER_SKY} (Forward packs) or
     * {@code RenderLevelStageEvent.AFTER_BLOCK_ENTITIES} (Deferred packs), skipping shadow passes.
     *
     * @return immutable {@link ZoltraakLightSnapshot}, or {@link ZoltraakLightSnapshot#EMPTY} when idle.
     */
    public static ZoltraakLightSnapshot collectCurrentFrame(double camX, double camY, double camZ, float partialTick) {
        LightCollector collector = activeCollector;
        if (collector == null) {
            return ZoltraakLightSnapshot.EMPTY;
        }
        ZoltraakLightSnapshot snapshot = collector.collect(camX, camY, camZ, partialTick);
        return snapshot != null ? snapshot : ZoltraakLightSnapshot.EMPTY;
    }
}
