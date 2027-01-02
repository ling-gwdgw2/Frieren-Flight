// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.test;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;

/**
 * Zero-dependency reflection runner executing all {@link UnitTest}-annotated methods
 * across all 15 registered Pure-Java test suites (or specific suites passed on the command line).
 */
public final class ZoltraakUnitTestRunner {

    public static final List<String> REGISTERED_SUITES = List.of(
            "com.frierenflight.zoltraakcinematic.test.ArcaneCoreTest",
            "com.frierenflight.zoltraakcinematic.test.BossAndConfigUiTest",
            "com.frierenflight.zoltraakcinematic.test.CinematicCameraTest",
            "com.frierenflight.zoltraakcinematic.test.DefenseBarrierGeometryTest",
            "com.frierenflight.zoltraakcinematic.test.ExplosionChargeBufferContractTest",
            "com.frierenflight.zoltraakcinematic.test.FlightMechanicsTest",
            "com.frierenflight.zoltraakcinematic.test.KingsTombTest",
            "com.frierenflight.zoltraakcinematic.test.LightBridgeApiTest",
            "com.frierenflight.zoltraakcinematic.test.QualGeoKeyframeTest",
            "com.frierenflight.zoltraakcinematic.test.SpellMathAndDamageTest",
            "com.frierenflight.zoltraakcinematic.test.SpiegelPhaseATest",
            "com.frierenflight.zoltraakcinematic.test.SpiegelPhaseBTest",
            "com.frierenflight.zoltraakcinematic.test.SpiegelVisualMathTest",
            "com.frierenflight.zoltraakcinematic.test.VulkanShaderContractTest",
            "com.frierenflight.zoltraakcinematic.test.ZoltraakChargeMathTest"
    );

    private ZoltraakUnitTestRunner() {}

    public static void main(String[] args) {
        List<String> targets = (args == null || args.length == 0)
                ? REGISTERED_SUITES
                : Arrays.asList(args);

        long startNanos = System.nanoTime();
        int totalPassed = 0;
        int totalFailed = 0;
        List<String> failures = new ArrayList<>();

        for (String className : targets) {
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
                    totalPassed, totalFailed, targets.size(), elapsedMs);
            System.exit(1);
        }

        System.out.printf("OK: Ran %d Java unit tests across %d classes (%d ms)%n",
                totalPassed, targets.size(), elapsedMs);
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
