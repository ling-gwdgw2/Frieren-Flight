// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package org.apache.logging.log4j;

/** Test-only no-op Log4j MarkerManager shim for offline ModConfigSpec unit tests. */
public final class MarkerManager {
    private MarkerManager() {}

    public static Marker getMarker(String name) {
        return () -> name;
    }
}
