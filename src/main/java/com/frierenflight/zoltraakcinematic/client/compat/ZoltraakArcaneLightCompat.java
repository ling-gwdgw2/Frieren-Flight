// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.client.compat;

import com.frierenflight.zoltraakcinematic.api.light.ZoltraakLightBridge;
import com.frierenflight.zoltraakcinematic.client.renderer.ZoltraakClientLightCollector;
import net.neoforged.fml.ModList;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.lang.reflect.Proxy;

/**
 * Isolated zero-GC soft-dependency bridge connecting {@code Zoltraak: Cinematic Edition v4.0}
 * directly to {@code Arcane Light Bridge} ({@code arcanelight_bridge >= 1.1.0}, GPU ABI v2.0)
 * when installed at runtime.
 *
 * <p>Holds ZERO compile-time imports or bytecode references to {@code com.frierenflight.arcanelight.*}
 * so pure NeoForge 26.4 installations and strict offline bytecode verification remain 100% clean.
 * When {@code arcanelight_bridge} is present, binds {@link MethodHandle}s once at startup and
 * streams all 4 ABI v2.0 light types (Point, Capsule, Spot, Ring/Disc) via a single reusable
 * {@link SinkEmitterAdapter} with zero per-frame record or list allocations.</p>
 */
public final class ZoltraakArcaneLightCompat {

    private static final String MOD_ID_ALB = "arcanelight_bridge";
    private static final String CLS_API = "com.frierenflight.arcanelight.api.ArcaneLightApi";
    private static final String CLS_PROVIDER = "com.frierenflight.arcanelight.api.LightProvider";
    private static final String CLS_SINK = "com.frierenflight.arcanelight.api.LightCollectorSink";

    private static volatile boolean directAttached;

    private ZoltraakArcaneLightCompat() {}

    /**
     * Attempts to attach Zoltraak's Zero-GC direct ABI v2.0 provider to {@code ArcaneLightApi}
     * if {@code arcanelight_bridge >= 1.1.0} is loaded.
     */
    public static void initIfPresent() {
        ModList modList = ModList.get();
        if (directAttached || modList == null || !modList.isLoaded(MOD_ID_ALB)) {
            return;
        }
        try {
            if (BridgeImpl.tryAttach()) {
                directAttached = true;
            }
        } catch (Throwable t) {
            ZoltraakLightBridge.setDirectBridgeConnected(false);
            System.out.println("[ZoltraakCinematic] Arcane Light Bridge direct ABI v2.0 hook skipped (falling back to ZoltraakLightBridge): "
                    + t.getClass().getSimpleName() + ": " + t.getMessage());
        }
    }

    /** Detaches the direct bridge (intended for clean client shutdown and tests). */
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

    private static final class BridgeImpl {
        private static MethodHandle mhIsAbiV20Supported;
        private static MethodHandle mhIsTerrainActive;
        private static MethodHandle mhIsVolumetricActive;
        private static MethodHandle mhIsActivePackAbiV20;
        private static MethodHandle mhRegisterProvider;
        private static MethodHandle mhUnregisterProvider;

        private static Object registeredProviderProxy;
        private static ZoltraakLightBridge.ExternalLightHandler registeredHandler;
        private static final SinkEmitterAdapter SINK_ADAPTER = new SinkEmitterAdapter();

        private BridgeImpl() {}

        static boolean tryAttach() throws Throwable {
            ClassLoader cl = ZoltraakArcaneLightCompat.class.getClassLoader();
            Class<?> apiClass = Class.forName(CLS_API, false, cl);
            Class<?> providerClass = Class.forName(CLS_PROVIDER, false, cl);
            Class<?> sinkClass = Class.forName(CLS_SINK, false, cl);

            MethodHandles.Lookup lookup = MethodHandles.publicLookup();
            mhIsAbiV20Supported = lookup.findStatic(apiClass, "isAbiV20Supported", MethodType.methodType(boolean.class));
            if (!(boolean) mhIsAbiV20Supported.invokeExact()) {
                return false;
            }

            mhIsTerrainActive = lookup.findStatic(apiClass, "isTerrainLightingActive", MethodType.methodType(boolean.class));
            mhIsVolumetricActive = lookup.findStatic(apiClass, "isVolumetricScatterActive", MethodType.methodType(boolean.class));
            mhIsActivePackAbiV20 = lookup.findStatic(apiClass, "isActivePackAbiV20", MethodType.methodType(boolean.class));
            mhRegisterProvider = lookup.findStatic(apiClass, "registerProvider", MethodType.methodType(void.class, providerClass));
            mhUnregisterProvider = lookup.findStatic(apiClass, "unregisterProvider", MethodType.methodType(void.class, providerClass));

            SINK_ADAPTER.bindHandles(lookup, sinkClass);
            detach();

            registeredHandler = new ZoltraakLightBridge.ExternalLightHandler() {
                @Override
                public boolean isNativeTerrainLightingActive() {
                    try {
                        return mhIsTerrainActive != null && (boolean) mhIsTerrainActive.invokeExact();
                    } catch (Throwable ignored) {
                        return false;
                    }
                }

                @Override
                public boolean isNativeVolumetricBloomActive() {
                    try {
                        return mhIsVolumetricActive != null && (boolean) mhIsVolumetricActive.invokeExact();
                    } catch (Throwable ignored) {
                        return false;
                    }
                }
            };
            ZoltraakLightBridge.registerHandler(registeredHandler);

            registeredProviderProxy = Proxy.newProxyInstance(
                    cl,
                    new Class<?>[]{providerClass},
                    (proxy, method, args) -> {
                        if ("collect".equals(method.getName()) && args != null && args.length == 5) {
                            collectDirect(
                                    ((Number) args[0]).doubleValue(),
                                    ((Number) args[1]).doubleValue(),
                                    ((Number) args[2]).doubleValue(),
                                    ((Number) args[3]).floatValue(),
                                    args[4]
                            );
                            return null;
                        }
                        if ("toString".equals(method.getName())) {
                            return "ZoltraakArcaneLightCompat.DirectProvider";
                        }
                        if ("hashCode".equals(method.getName())) {
                            return System.identityHashCode(proxy);
                        }
                        if ("equals".equals(method.getName())) {
                            return args != null && args.length == 1 && proxy == args[0];
                        }
                        return null;
                    }
            );

            mhRegisterProvider.invoke(registeredProviderProxy);
            ZoltraakLightBridge.setDirectBridgeConnected(true);
            return true;
        }

        static void detach() {
            ZoltraakLightBridge.setDirectBridgeConnected(false);
            if (registeredProviderProxy != null && mhUnregisterProvider != null) {
                try {
                    mhUnregisterProvider.invoke(registeredProviderProxy);
                } catch (Throwable ignored) {
                }
                registeredProviderProxy = null;
            }
            if (registeredHandler != null) {
                ZoltraakLightBridge.unregisterHandler(registeredHandler);
                registeredHandler = null;
            }
            SINK_ADAPTER.unbind();
        }

        private static void collectDirect(double camX, double camY, double camZ, float partialTick, Object sink) {
            if (sink == null) {
                return;
            }
            boolean abiV20 = true;
            try {
                if (mhIsActivePackAbiV20 != null) {
                    abiV20 = (boolean) mhIsActivePackAbiV20.invokeExact();
                }
            } catch (Throwable ignored) {
            }
            SINK_ADAPTER.bind(sink);
            try {
                ZoltraakClientLightCollector.collectWorldLights(camX, camY, camZ, partialTick, abiV20, SINK_ADAPTER);
            } finally {
                SINK_ADAPTER.unbind();
            }
        }
    }

    /** Reusable Zero-GC MethodHandle adapter forwarding primitive emissions into LightCollectorSink. */
    private static final class SinkEmitterAdapter implements ZoltraakClientLightCollector.LightEmitter {
        private Object activeSink;
        private MethodHandle mhAddPoint;
        private MethodHandle mhAddCapsule;
        private MethodHandle mhAddSpot;
        private MethodHandle mhAddRing;
        private MethodHandle mhAddDisc;

        void bindHandles(MethodHandles.Lookup lookup, Class<?> sinkClass) throws ReflectiveOperationException {
            mhAddPoint = lookup.findVirtual(sinkClass, "addPoint", MethodType.methodType(
                    void.class,
                    double.class, double.class, double.class, float.class,
                    float.class, float.class, float.class, float.class,
                    float.class, boolean.class, float.class, double.class
            )).asType(MethodType.methodType(
                    void.class, Object.class,
                    double.class, double.class, double.class, float.class,
                    float.class, float.class, float.class, float.class,
                    float.class, boolean.class, float.class, double.class
            ));
            mhAddCapsule = lookup.findVirtual(sinkClass, "addCapsule", MethodType.methodType(
                    void.class,
                    double.class, double.class, double.class, double.class, double.class, double.class,
                    float.class, float.class, float.class, float.class, float.class, float.class,
                    boolean.class, boolean.class, float.class, double.class
            )).asType(MethodType.methodType(
                    void.class, Object.class,
                    double.class, double.class, double.class, double.class, double.class, double.class,
                    float.class, float.class, float.class, float.class, float.class, float.class,
                    boolean.class, boolean.class, float.class, double.class
            ));
            mhAddSpot = lookup.findVirtual(sinkClass, "addSpot", MethodType.methodType(
                    void.class,
                    double.class, double.class, double.class, float.class, float.class, float.class,
                    float.class, float.class, float.class,
                    float.class, float.class, float.class, float.class,
                    float.class, float.class, boolean.class, float.class, double.class
            )).asType(MethodType.methodType(
                    void.class, Object.class,
                    double.class, double.class, double.class, float.class, float.class, float.class,
                    float.class, float.class, float.class,
                    float.class, float.class, float.class, float.class,
                    float.class, float.class, boolean.class, float.class, double.class
            ));
            mhAddRing = lookup.findVirtual(sinkClass, "addRing", MethodType.methodType(
                    void.class,
                    double.class, double.class, double.class, float.class, float.class, float.class,
                    float.class, float.class, boolean.class, float.class,
                    float.class, float.class, float.class, float.class,
                    boolean.class, float.class, double.class
            )).asType(MethodType.methodType(
                    void.class, Object.class,
                    double.class, double.class, double.class, float.class, float.class, float.class,
                    float.class, float.class, boolean.class, float.class,
                    float.class, float.class, float.class, float.class,
                    boolean.class, float.class, double.class
            ));
            mhAddDisc = lookup.findVirtual(sinkClass, "addDisc", MethodType.methodType(
                    void.class,
                    double.class, double.class, double.class, float.class, float.class, float.class,
                    float.class, boolean.class, float.class,
                    float.class, float.class, float.class, float.class,
                    boolean.class, float.class, double.class
            )).asType(MethodType.methodType(
                    void.class, Object.class,
                    double.class, double.class, double.class, float.class, float.class, float.class,
                    float.class, boolean.class, float.class,
                    float.class, float.class, float.class, float.class,
                    boolean.class, float.class, double.class
            ));
        }

        void bind(Object sink) {
            this.activeSink = sink;
        }

        void unbind() {
            this.activeSink = null;
        }

        @Override
        public void emitPoint(
                double x, double y, double z, float radius,
                float r, float g, float b, float intensity,
                float softRadius, boolean castShadow, float volumetricWeight, double priorityScore
        ) {
            Object sink = this.activeSink;
            if (sink != null && mhAddPoint != null) {
                try {
                    mhAddPoint.invokeExact(sink, x, y, z, radius, r, g, b, intensity,
                            softRadius, castShadow, volumetricWeight, priorityScore);
                } catch (Throwable ignored) {
                }
            }
        }

        @Override
        public void emitCapsule(
                double sx, double sy, double sz, double ex, double ey, double ez,
                float radius, float coreRadius, float r, float g, float b, float intensity,
                boolean voidDarkCore, boolean castShadow, float volumetricWeight, double priorityScore
        ) {
            Object sink = this.activeSink;
            if (sink != null && mhAddCapsule != null) {
                try {
                    mhAddCapsule.invokeExact(sink, sx, sy, sz, ex, ey, ez, radius, coreRadius,
                            r, g, b, intensity, voidDarkCore, castShadow, volumetricWeight, priorityScore);
                } catch (Throwable ignored) {
                }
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
            Object sink = this.activeSink;
            if (sink != null && mhAddSpot != null) {
                try {
                    mhAddSpot.invokeExact(sink, x, y, z, dirX, dirY, dirZ, radius, innerConeDeg, outerConeDeg,
                            r, g, b, intensity, softRadius, penumbraExponent, castShadow, volumetricWeight, priorityScore);
                } catch (Throwable ignored) {
                }
            }
        }

        @Override
        public void emitRing(
                double x, double y, double z, float nx, float ny, float nz,
                float outerRadius, float innerRadius, boolean doubleSided, float maxRadius,
                float r, float g, float b, float intensity,
                boolean castShadow, float volumetricWeight, double priorityScore
        ) {
            Object sink = this.activeSink;
            if (sink != null && mhAddRing != null) {
                try {
                    mhAddRing.invokeExact(sink, x, y, z, nx, ny, nz, outerRadius, innerRadius,
                            doubleSided, maxRadius, r, g, b, intensity, castShadow, volumetricWeight, priorityScore);
                } catch (Throwable ignored) {
                }
            }
        }

        @Override
        public void emitDisc(
                double x, double y, double z, float nx, float ny, float nz,
                float discRadius, boolean doubleSided, float maxRadius,
                float r, float g, float b, float intensity,
                boolean castShadow, float volumetricWeight, double priorityScore
        ) {
            Object sink = this.activeSink;
            if (sink != null && mhAddDisc != null) {
                try {
                    mhAddDisc.invokeExact(sink, x, y, z, nx, ny, nz, discRadius, doubleSided,
                            maxRadius, r, g, b, intensity, castShadow, volumetricWeight, priorityScore);
                } catch (Throwable ignored) {
                }
            }
        }
    }
}
