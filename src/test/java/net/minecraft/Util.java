// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package net.minecraft;

import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * Minimal test-only shim for {@code net.minecraft.Util#make} so {@code net.minecraft.util.Mth}
 * initializes its real sine table cleanly during offline pure-Java unit tests without spawning
 * Minecraft background thread pools or requiring fastutil/slf4j.
 * Never compiled into production NeoForge or Forge JARs.
 */
public final class Util {
    private Util() {}

    public static <T> T make(T object, Consumer<? super T> consumer) {
        consumer.accept(object);
        return object;
    }

    public static <T> T make(Supplier<T> supplier) {
        return supplier.get();
    }
}
