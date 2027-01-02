// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.client.renderer.bridge;

import net.neoforged.fml.ModList;

/**
 * Selects the active {@link IShaderPackBridge} implementation safely at runtime.
 * {@link IrisRenderpearlBridge} is ONLY class-loaded when {@code ModList.get().isLoaded("iris")} is {@code true},
 * guaranteeing zero {@code ClassNotFoundException}/{@code LinkageError} on pure Vanilla NeoForge installs.
 */
public final class ShaderPackBridgeManager {

    private static volatile IShaderPackBridge activeBridge;

    private ShaderPackBridgeManager() {}

    public static IShaderPackBridge get() {
        IShaderPackBridge bridge = activeBridge;
        if (bridge != null) {
            return bridge;
        }
        synchronized (ShaderPackBridgeManager.class) {
            bridge = activeBridge;
            if (bridge != null) {
                return bridge;
            }
            bridge = createBridge();
            activeBridge = bridge;
            return bridge;
        }
    }

    public static boolean isShaderPackActive() {
        return get().isShaderPackActive();
    }

    public static boolean isShadowPass() {
        return get().isShadowPass();
    }

    public static boolean isReverseZ() {
        return get().isReverseZ();
    }

    public static void reset() {
        activeBridge = null;
    }

    private static IShaderPackBridge createBridge() {
        ModList modList = ModList.get();
        if (modList != null && modList.isLoaded("iris")) {
            try {
                return IrisBridgeLoader.create();
            } catch (Throwable t) {
                System.err.println("[ZoltraakCinematic] Iris detected but IrisRenderpearlBridge failed to load (falling back to VanillaRenderpearlBridge): "
                        + t.getClass().getSimpleName() + ": " + t.getMessage());
            }
        }
        return VanillaRenderpearlBridge.INSTANCE;
    }

    /** Lazy inner holder ensuring JVM never verifies IrisRenderpearlBridge unless Iris is loaded. */
    private static final class IrisBridgeLoader {
        private IrisBridgeLoader() {}

        static IShaderPackBridge create() {
            return new IrisRenderpearlBridge();
        }
    }
}
