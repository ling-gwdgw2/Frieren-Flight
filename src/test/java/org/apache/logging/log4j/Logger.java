// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package org.apache.logging.log4j;

/** Test-only no-op Log4j Logger shim for offline ModConfigSpec unit tests. */
public interface Logger {
    void trace(String msg);
    void trace(Marker marker, String msg, Object... params);
    void debug(String msg);
    void debug(String msg, Object... params);
    void debug(Marker marker, String msg, Object... params);
    void info(String msg);
    void info(String msg, Object... params);
    void info(Marker marker, String msg, Object... params);
    void warn(String msg);
    void warn(String msg, Object... params);
    void warn(Marker marker, String msg, Object p0);
    void warn(Marker marker, String msg, Object p0, Object p1);
    void warn(Marker marker, String msg, Object... params);
    void error(String msg);
    void error(String msg, Object... params);
    void error(String msg, Throwable t);
    void error(Marker marker, String msg, Object... params);
    boolean isDebugEnabled();
    boolean isTraceEnabled();
}
