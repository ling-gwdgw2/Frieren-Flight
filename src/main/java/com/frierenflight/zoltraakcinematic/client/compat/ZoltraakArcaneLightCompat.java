// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.client.compat;

import com.frierenflight.zoltraakcinematic.api.light.ZoltraakLightBridge;
import com.frierenflight.zoltraakcinematic.client.renderer.ZoltraakClientLightCollector;
import com.frierenflight.zoltraakcinematic.platform.Services;

/**
 * Optional compile-only soft-dependency bridge connecting {@code Zoltraak: Cinematic Edition}
 * directly to {@code Arcane Light Bridge} ({@code arcanelight_bridge-api-1.1.0.jar}, GPU ABI v2.0).
 *
 * <p>Follows the two-layer isolation pattern from {@code DEVELOPER_API_GUIDE.md}:
 * <ul>
 *   <li>Outer class contains ZERO {@code com.frierenflight.arcanelight.*} imports so Zoltraak
 *       runs identically on Vanilla / unpatched Iris/Oculus / Dedicated Servers without
 *       {@code arcanelight_bridge} installed.</li>
 *   <li>Inner {@link BridgeImpl} is ONLY class-loaded when {@code Services.PLATFORM.isModLoaded("arcanelight_bridge")}
 *       is {@code true}, and guards {@link LinkageError} so legacy {@code arcanelight_bridge 1.0.0}
 *       installations cleanly fall back to {@link ZoltraakLightBridge}.</li>
 *   <li>Streams all 4 ABI v2.0 light types (Point, Capsule, Spot, Ring/Disc) directly into
 *       {@code LightCollectorSink} with zero per-frame intermediate record or list allocations,
 *       automatically downgrading Ring/Disc emitters to Point lights when an ABI v1.x pack is active.</li>
 * </ul>
 */
public final class ZoltraakArcaneLightCompat {

    private static volatile boolean directAttached;

    private ZoltraakArcaneLightCompat() {}

    /**
     * Attempts to attach Zoltraak's Zero-GC direct ABI v2.0 provider to {@code ArcaneLightApi}
     * if {@code arcanelight_bridge >= 1.1.0} is loaded. Safe to call on both NeoForge 1.21.1 and Forge 1.20.1.
     */
    public static void initIfPresent() {
        if (directAttached || !Services.PLATFORM.isModLoaded("arcanelight_bridge")) {
            return;
        }
        try {
            if (BridgeImpl.tryAttach()) {
                directAttached = true;
            }
        } catch (Throwable t) {
            // Legacy arcanelight_bridge 1.0.0 (pre-ABI v2.0) or missing optional API:
            // keep directBridgeConnected = false so ALB's legacy ZoltraakLightAdapter handles fallback cleanly.
            ZoltraakLightBridge.setDirectBridgeConnected(false);
            System.out.println("[ZoltraakCinematic] Arcane Light Bridge direct ABI v2.0 hook skipped (falling back to ZoltraakLightBridge): "
                    + t.getClass().getSimpleName() + ": " + t.getMessage());
        }
    }

    /** Detaches the direct bridge (intended for unit tests and clean teardown). */
    public static void detachIfAttached() {
        if (!directAttached) {
            ZoltraakLightBridge.setDirectBridgeConnected(false);
            return;
        }
        try {
            BridgeImpl.detach();
        } catch (Throwable ignored) {
        } finally {
            directAttached = false;
            ZoltraakLightBridge.setDirectBridgeConnected(false);
        }
    }

    /** Returns {@code true} when Zoltraak is actively streaming lights directly to {@code ArcaneLightApi}. */
    public static boolean isDirectAttached() {
        return directAttached;
    }

    /**
     * Isolated inner class — the ONLY class in Zoltraak referencing {@code com.frierenflight.arcanelight.api.*}.
     * Never class-loaded unless {@code arcanelight_bridge} is present at runtime.
     */
    public static final class BridgeImpl {

        private static com.frierenflight.arcanelight.api.LightProvider registeredProvider;
        private static ZoltraakLightBridge.ExternalLightHandler registeredHandler;

        /** Single reusable Zero-GC adapter forwarding primitive collector emissions directly into LightCollectorSink. */
        private static final SinkEmitterAdapter SINK_ADAPTER = new SinkEmitterAdapter();

        private BridgeImpl() {}

        static boolean tryAttach() {
            if (!com.frierenflight.arcanelight.api.ArcaneLightApi.isAbiV20Supported()) {
                return false;
            }
            detach();

            registeredHandler = new ZoltraakLightBridge.ExternalLightHandler() {
                @Override
                public boolean isNativeTerrainLightingActive() {
                    return com.frierenflight.arcanelight.api.ArcaneLightApi.isTerrainLightingActive();
                }

                @Override
                public boolean isNativeVolumetricBloomActive() {
                    return com.frierenflight.arcanelight.api.ArcaneLightApi.isVolumetricScatterActive();
                }
            };
            ZoltraakLightBridge.registerHandler(registeredHandler);

            registeredProvider = BridgeImpl::collectDirect;
            com.frierenflight.arcanelight.api.ArcaneLightApi.registerProvider(registeredProvider);
            ZoltraakLightBridge.setDirectBridgeConnected(true);
            return true;
        }

        static void detach() {
            ZoltraakLightBridge.setDirectBridgeConnected(false);
            if (registeredProvider != null) {
                com.frierenflight.arcanelight.api.ArcaneLightApi.unregisterProvider(registeredProvider);
                registeredProvider = null;
            }
            if (registeredHandler != null) {
                ZoltraakLightBridge.unregisterHandler(registeredHandler);
                registeredHandler = null;
            }
            SINK_ADAPTER.unbind();
        }

        private static void collectDirect(
                double camX, double camY, double camZ, float partialTick,
                com.frierenflight.arcanelight.api.LightCollectorSink sink
        ) {
            if (sink == null) {
                return;
            }
            boolean abiV20 = com.frierenflight.arcanelight.api.ArcaneLightApi.isActivePackAbiV20();
            SINK_ADAPTER.bind(sink);
            try {
                ZoltraakClientLightCollector.collectWorldLights(camX, camY, camZ, partialTick, abiV20, SINK_ADAPTER);
            } finally {
                SINK_ADAPTER.unbind();
            }
        }

        /** Pure-Java Zero-GC adapter from Zoltraak's loader-neutral LightEmitter to ArcaneLightApi's LightCollectorSink. */
        public static final class SinkEmitterAdapter implements ZoltraakClientLightCollector.LightEmitter {
            private com.frierenflight.arcanelight.api.LightCollectorSink activeSink;

            public void bind(com.frierenflight.arcanelight.api.LightCollectorSink sink) {
                this.activeSink = sink;
            }

            public void unbind() {
                this.activeSink = null;
            }

            @Override
            public void emitPoint(
                    double x, double y, double z, float radius,
                    float r, float g, float b, float intensity,
                    float softRadius, boolean castShadow, float volumetricWeight, double priorityScore
            ) {
                com.frierenflight.arcanelight.api.LightCollectorSink sink = this.activeSink;
                if (sink != null) {
                    sink.addPoint(x, y, z, radius, r, g, b, intensity, softRadius, castShadow, volumetricWeight, priorityScore);
                }
            }

            @Override
            public void emitCapsule(
                    double sx, double sy, double sz, double ex, double ey, double ez,
                    float radius, float coreRadius, float r, float g, float b, float intensity,
                    boolean voidDarkCore, boolean castShadow, float volumetricWeight, double priorityScore
            ) {
                com.frierenflight.arcanelight.api.LightCollectorSink sink = this.activeSink;
                if (sink != null) {
                    sink.addCapsule(sx, sy, sz, ex, ey, ez, radius, coreRadius, r, g, b, intensity,
                            voidDarkCore, castShadow, volumetricWeight, priorityScore);
                }
            }

            @Override
            public void emitSpot(
                    double x, double y, double z, float dirX, float dirY, float dirZ,
                    float radius, float innerConeDeg, float outerConeDeg,
                    float r, float g, float b, float intensity,
                    float softRadius, float penumbraExponent, boolean castShadow,
                    float volumetricWeight, double priorityScore
            ) {
                com.frierenflight.arcanelight.api.LightCollectorSink sink = this.activeSink;
                if (sink != null) {
                    sink.addSpot(x, y, z, dirX, dirY, dirZ, radius, innerConeDeg, outerConeDeg,
                            r, g, b, intensity, softRadius, penumbraExponent, castShadow, volumetricWeight, priorityScore);
                }
            }

            @Override
            public void emitRing(
                    double x, double y, double z, float nx, float ny, float nz,
                    float outerRadius, float innerRadius, boolean doubleSided, float maxRadius,
                    float r, float g, float b, float intensity,
                    boolean castShadow, float volumetricWeight, double priorityScore
            ) {
                com.frierenflight.arcanelight.api.LightCollectorSink sink = this.activeSink;
                if (sink != null) {
                    sink.addRing(x, y, z, nx, ny, nz, outerRadius, innerRadius, doubleSided, maxRadius,
                            r, g, b, intensity, castShadow, volumetricWeight, priorityScore);
                }
            }

            @Override
            public void emitDisc(
                    double x, double y, double z, float nx, float ny, float nz,
                    float discRadius, boolean doubleSided, float maxRadius,
                    float r, float g, float b, float intensity,
                    boolean castShadow, float volumetricWeight, double priorityScore
            ) {
                com.frierenflight.arcanelight.api.LightCollectorSink sink = this.activeSink;
                if (sink != null) {
                    sink.addDisc(x, y, z, nx, ny, nz, discRadius, doubleSided, maxRadius,
                            r, g, b, intensity, castShadow, volumetricWeight, priorityScore);
                }
            }
        }
    }
}
