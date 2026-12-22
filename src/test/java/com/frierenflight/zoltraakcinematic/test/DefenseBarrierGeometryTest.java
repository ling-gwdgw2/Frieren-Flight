// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.test;

import com.frierenflight.zoltraakcinematic.logic.BarrierGeometry;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.Optional;

import static com.frierenflight.zoltraakcinematic.test.Assertions.*;

/**
 * Pure-Java unit tests for 61-cell hexagonal directional shield and 360-degree geodesic dome
 * ray-segment intersection geometry.
 */
public final class DefenseBarrierGeometryTest {

    @UnitTest
    public void hexagonalGridContainsSixtyOneCellsAndTwentyFourPerimeterCells() {
        List<Vec3> cells = BarrierGeometry.cells();
        assertEquals(61, cells.size(), "Radius-4 hex lattice (q,r in -4..4, |q+r|<=4) has 61 cells");
        long perimeterCount = cells.stream().filter(BarrierGeometry::isPerimeterCell).count();
        assertEquals(24L, perimeterCount, "Ring-4 hexagonal perimeter has exactly 6 * 4 = 24 cells");
        assertTrue(BarrierGeometry.inside(0.0, 0.0), "Origin (0, 0) must lie inside the shield");
        assertFalse(BarrierGeometry.inside(10.0, 10.0), "Point (10, 10) must lie outside the shield");
    }

    @UnitTest
    public void directionalBarrierInterceptsIncomingFrontRaysOnly() {
        Vec3 center = new Vec3(0.0, 65.0, 5.0);
        Vec3 normal = new Vec3(0.0, 0.0, 1.0);
        Vec3 right = new Vec3(1.0, 0.0, 0.0);
        Vec3 up = new Vec3(0.0, 1.0, 0.0);

        // Front-to-back hit through shield center
        Optional<Vec3> hit = BarrierGeometry.intersectDirectionalSegment(
                center, normal, right, up,
                new Vec3(0.0, 65.0, 9.0), new Vec3(0.0, 65.0, 2.0));
        assertTrue(hit.isPresent(), "Direct front-to-back ray must intersect shield");
        assertNear(5.0, hit.get().z, 1.0e-5, "Intersection lies on shield plane z=5");

        // Ray originating behind the shield (outgoing caster attack) must NOT be blocked
        Optional<Vec3> outgoing = BarrierGeometry.intersectDirectionalSegment(
                center, normal, right, up,
                new Vec3(0.0, 65.0, 2.0), new Vec3(0.0, 65.0, 9.0));
        assertFalse(outgoing.isPresent(), "Back-to-front outgoing ray must pass through directional shield");

        // Ray stopping in front of shield never reaches plane
        Optional<Vec3> shortRay = BarrierGeometry.intersectDirectionalSegment(
                center, normal, right, up,
                new Vec3(0.0, 65.0, 9.0), new Vec3(0.0, 65.0, 6.0));
        assertFalse(shortRay.isPresent(), "Segment stopping before shield plane must not intersect");

        // Ray crossing plane far off to the side misses hexagonal footprint
        Optional<Vec3> lateralMiss = BarrierGeometry.intersectDirectionalSegment(
                center, normal, right, up,
                new Vec3(8.0, 65.0, 9.0), new Vec3(8.0, 65.0, 2.0));
        assertFalse(lateralMiss.isPresent(), "Ray passing outside hex cells must miss");
    }

    @UnitTest
    public void domeBarrierInterceptsSphereAndHandlesZeroLengthSegment() {
        Vec3 center = new Vec3(0.0, 65.0, 0.0);
        double radius = BarrierGeometry.DOME_RADIUS;

        // Incoming projectile from outside toward caster at center
        Optional<Vec3> entry = BarrierGeometry.intersectDomeSegment(
                center, radius,
                new Vec3(10.0, 65.0, 0.0), new Vec3(0.0, 65.0, 0.0));
        assertTrue(entry.isPresent(), "Incoming ray from outside dome must intersect shell");
        assertNear(radius, entry.get().distanceTo(center), 1.0e-4, "Hit point must lie on dome radius");
        assertTrue(entry.get().x > 0.0, "Entry hit should occur on the incoming +X side");

        // Ray completely missing the sphere
        Optional<Vec3> miss = BarrierGeometry.intersectDomeSegment(
                center, radius,
                new Vec3(10.0, 80.0, 0.0), new Vec3(-10.0, 80.0, 0.0));
        assertFalse(miss.isPresent(), "Ray passing far above dome must miss");

        // Degenerate zero-length segment must not produce NaN or crash
        Optional<Vec3> degenerate = BarrierGeometry.intersectDomeSegment(
                center, radius,
                new Vec3(3.0, 65.0, 0.0), new Vec3(3.0, 65.0, 0.0));
        assertFalse(degenerate.isPresent(), "Zero-length segment must cleanly return empty");
    }
}
