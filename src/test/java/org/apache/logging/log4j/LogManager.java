// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package org.apache.logging.log4j;

import java.lang.reflect.Proxy;

/** Test-only no-op Log4j LogManager shim for offline ModConfigSpec unit tests. */
public final class LogManager {
    private static final Logger NOOP = (Logger) Proxy.newProxyInstance(
            Logger.class.getClassLoader(),
            new Class<?>[]{Logger.class},
            (proxy, method, args) -> method.getReturnType() == boolean.class ? Boolean.FALSE : null
    );

    private LogManager() {}

    public static Logger getLogger() {
        return NOOP;
    }

    public static Logger getLogger(Class<?> clazz) {
        return NOOP;
    }

    public static Logger getLogger(String name) {
        return NOOP;
    }
}
