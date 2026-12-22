// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.test;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Zero-dependency reflection runner executing all {@link UnitTest}-annotated methods
 * in test classes passed on the command line.
 */
public final class ZoltraakUnitTestRunner {

    private ZoltraakUnitTestRunner() {}

    public static void main(String[] args) {
        if (args.length == 0) {
            System.err.println("Usage: ZoltraakUnitTestRunner <fully.qualified.TestClass> [...]");
            System.exit(2);
        }

        long startNanos = System.nanoTime();
        int totalPassed = 0;
        int totalFailed = 0;
        List<String> failures = new ArrayList<>();

        for (String className : args) {
            try {
                Class<?> testClass = Class.forName(className);
                List<Method> testMethods = new ArrayList<>();
                for (Method m : testClass.getDeclaredMethods()) {
                    if (m.isAnnotationPresent(UnitTest.class)) {
                        testMethods.add(m);
                    }
                }
                testMethods.sort(Comparator.comparing(Method::getName));

                int clsPassed = 0;
                int clsFailed = 0;
                for (Method m : testMethods) {
                    m.setAccessible(true);
                    try {
                        Object instance = testClass.getDeclaredConstructor().newInstance();
                        m.invoke(instance);
                        clsPassed++;
                        totalPassed++;
                    } catch (InvocationTargetException ite) {
                        Throwable cause = ite.getCause() != null ? ite.getCause() : ite;
                        clsFailed++;
                        totalFailed++;
                        failures.add(className + "#" + m.getName() + ": " + formatThrowable(cause));
                    } catch (Throwable t) {
                        clsFailed++;
                        totalFailed++;
                        failures.add(className + "#" + m.getName() + ": " + formatThrowable(t));
                    }
                }
                String status = clsFailed == 0 ? "PASS" : "FAIL";
                System.out.printf("  [%s] %s (%d/%d passed)%n",
                        status, testClass.getSimpleName(), clsPassed, clsPassed + clsFailed);
            } catch (Throwable t) {
                totalFailed++;
                failures.add(className + " (class load failed): " + formatThrowable(t));
                System.out.printf("  [FAIL] %s (failed to load: %s)%n", className, t);
            }
        }

        long elapsedMs = (System.nanoTime() - startNanos) / 1_000_000L;
        if (!failures.isEmpty()) {
            System.out.println("\nFailure details:");
            for (String f : failures) {
                System.out.println("  - " + f);
            }
            System.out.printf("%nFAILED: %d passed, %d failed across %d classes (%d ms)%n",
                    totalPassed, totalFailed, args.length, elapsedMs);
            System.exit(1);
        }

        System.out.printf("OK: Ran %d Java unit tests across %d classes (%d ms)%n",
                totalPassed, args.length, elapsedMs);
        System.exit(0);
    }

    private static String formatThrowable(Throwable t) {
        StringBuilder sb = new StringBuilder();
        sb.append(t.getClass().getSimpleName());
        if (t.getMessage() != null && !t.getMessage().isEmpty()) {
            sb.append(": ").append(t.getMessage());
        }
        StackTraceElement[] trace = t.getStackTrace();
        for (StackTraceElement el : trace) {
            if (el.getClassName().startsWith("com.frierenflight.zoltraakcinematic.")
                    && !el.getClassName().equals(Assertions.class.getName())
                    && !el.getClassName().equals(ZoltraakUnitTestRunner.class.getName())) {
                sb.append(" at ").append(el.getClassName()).append("#").append(el.getMethodName())
                        .append(":").append(el.getLineNumber());
                break;
            }
        }
        return sb.toString();
    }
}
