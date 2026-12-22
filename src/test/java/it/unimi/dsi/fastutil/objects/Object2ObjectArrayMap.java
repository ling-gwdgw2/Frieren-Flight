// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package it.unimi.dsi.fastutil.objects;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Minimal test-only runtime shim allowing Minecraft's Vec3/DataFixerUpper codecs
 * to initialize during offline pure-Java unit tests without bundling fastutil.
 * Never compiled into production NeoForge or Forge JARs.
 */
public class Object2ObjectArrayMap<K, V> extends LinkedHashMap<K, V> {
    public Object2ObjectArrayMap() {
        super();
    }

    public Object2ObjectArrayMap(int capacity) {
        super(capacity);
    }

    public Object2ObjectArrayMap(Map<? extends K, ? extends V> m) {
        super(m);
    }
}
