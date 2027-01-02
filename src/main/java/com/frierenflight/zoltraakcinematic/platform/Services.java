// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.platform;

import net.neoforged.fml.loading.FMLEnvironment;

import java.util.ServiceLoader;

/**
 * Platform SPI locator resolving {@link IPlatformHelper} via {@link ServiceLoader}
 * or direct fallback to {@code NeoForgePlatformHelper}.
 */
public final class Services {

    public static final IPlatformHelper PLATFORM = loadPlatform();

    private Services() {}

    public static boolean isClientDist() {
        return FMLEnvironment.getDist().isClient();
    }

    private static IPlatformHelper loadPlatform() {
        ServiceLoader<IPlatformHelper> loader = ServiceLoader.load(IPlatformHelper.class);
        for (IPlatformHelper helper : loader) {
            return helper;
        }
        try {
            Class<?> clazz = Class.forName("com.frierenflight.zoltraakcinematic.platform.neoforge.NeoForgePlatformHelper");
            return (IPlatformHelper) clazz.getDeclaredConstructor().newInstance();
        } catch (Throwable t) {
            throw new RuntimeException("Failed to locate an IPlatformHelper implementation via ServiceLoader or fallback", t);
        }
    }
}
