// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.arcane;

import net.neoforged.fml.loading.FMLEnvironment;

import java.util.ServiceLoader;

/**
 * SPI locator for {@link IArcaneBackend}.
 * Defaults to {@link StandaloneArcaneBackend} on Pure NeoForge 26.4 while allowing an optional
 * external service provider to plug in via {@code META-INF/services}.
 */
public final class ArcaneServices {

    private static volatile IArcaneBackend backend = loadDefaultBackend();

    private ArcaneServices() {}

    public static IArcaneBackend get() {
        return backend;
    }

    public static boolean isClientRuntime() {
        return FMLEnvironment.getDist().isClient();
    }

    /**
     * Optional runtime override hook for future third-party magic bridges or test harnesses.
     */
    public static void setBackend(IArcaneBackend customBackend) {
        if (customBackend != null) {
            backend = customBackend;
        }
    }

    private static IArcaneBackend loadDefaultBackend() {
        try {
            ServiceLoader<IArcaneBackend> loader = ServiceLoader.load(IArcaneBackend.class);
            for (IArcaneBackend candidate : loader) {
                if (candidate != null) {
                    return candidate;
                }
            }
        } catch (Throwable ignored) {
            // Fall through to built-in standalone backend
        }
        return StandaloneArcaneBackend.INSTANCE;
    }
}
