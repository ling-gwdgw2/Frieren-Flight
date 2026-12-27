// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.test;

import com.frierenflight.zoltraakcinematic.logic.BarrierGeometry;
import com.frierenflight.zoltraakcinematic.logic.SpellMath;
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

    @UnitTest
    public void deduplicatedDirectionalEdgesHaveExactCountAndOuterRim() {
        List<BarrierGeometry.DirectionalEdge> edges = BarrierGeometry.uniqueEdges();
        assertEquals(210, edges.size(), "Radius-4 61-hex shield must deduplicate 366 half-edges to exactly 210 unique edges");
        long outerRimCount = edges.stream().filter(BarrierGeometry.DirectionalEdge::outerRim).count();
        assertEquals(54L, outerRimCount, "Radius-4 hex shield outer perimeter has exactly 6 * (2 * 4 + 1) = 54 rim edges");
        for (int i = 0; i < 61; i++) {
            float rn = BarrierGeometry.cellRingNorm(i);
            float h = BarrierGeometry.cellHash(i);
            assertTrue(rn >= 0.0f && rn <= 1.0f, "cellRingNorm must stay within [0, 1]");
            assertTrue(h >= 0.0f && h < 1.0f, "cellHash must stay within [0, 1)");
        }
    }

    @UnitTest
    public void staggeredDeployOpensCenterBeforeOuterRingsAndOvershoots() {
        float centerEarly = SpellMath.computeBarrierCellDeploy(1.2f, 0.0f, false);
        float outerEarly = SpellMath.computeBarrierCellDeploy(1.2f, 1.0f, false);
        assertTrue(centerEarly > 0.5f, "Center cell must be opening rapidly by tick 1.2");
        assertNear(0.0f, outerEarly, 1.0e-5f, "Outer ring cell must still wait for stagger wave at tick 1.2");

        float centerPeak = SpellMath.computeBarrierCellDeploy(1.768f, 0.0f, false);
        assertTrue(centerPeak > 1.03f && centerPeak <= 1.081f, "Deploy curve must exhibit crisp MADHOUSE overshoot (~108%)");

        assertNear(1.0f, SpellMath.computeBarrierCellDeploy(12.0f, 1.0f, false), 1.0e-5f, "Directional deploy settles to 1.0");
        assertNear(1.0f, SpellMath.computeBarrierCellDeploy(14.0f, 1.0f, true), 1.0e-5f, "Dome deploy settles to 1.0");

        float flashMid = SpellMath.computeBarrierCellDeployFlash(0.9f, 0.0f, false);
        assertTrue(flashMid > 0.35f, "Center cell must emit seam assembly flash during snap-in");
        assertNear(0.0f, SpellMath.computeBarrierCellDeployFlash(10.0f, 0.0f, false), 1.0e-5f, "Deploy flash decays to 0 after lock-in");
    }

    @UnitTest
    public void peacefulDissolveFoldsOuterRingsBeforeCenter() {
        assertNear(1.0f, SpellMath.computeBarrierCellDissolve(1.0f, 1.0f), 1.0e-5f, "Full fade keeps all rings intact");
        float outerHalf = SpellMath.computeBarrierCellDissolve(0.40f, 1.0f);
        float centerHalf = SpellMath.computeBarrierCellDissolve(0.40f, 0.0f);
        assertNear(0.0f, outerHalf, 1.0e-5f, "Outer ring dematerializes completely by fade=0.40");
        assertTrue(centerHalf > 0.5f, "Center cell remains visible after outer ring dissolves");
        assertNear(0.0f, SpellMath.computeBarrierCellDissolve(0.0f, 0.0f), 1.0e-5f, "All cells vanish at fade=0");
    }

    @UnitTest
    public void impactRecoilAndRodriguesTumblePreserveInvariants() {
        float peakRecoil = SpellMath.computeBarrierImpactRecoil(1.0f, 0.38);
        assertTrue(peakRecoil < -0.02f, "Struck hex tile at wave front must recoil inward along negative normal");
        assertNear(0.0f, SpellMath.computeBarrierImpactRecoil(16.0f, 0.5), 1.0e-5f, "Impact recoil decays to 0 after 14 ticks");

        double[] out = new double[3];
        SpellMath.rotateAroundAxis(1.0, 0.0, 0.0, 0.0, 0.0, 1.0, Math.PI * 0.5, out);
        assertNear(0.0, out[0], 1.0e-6, "90 deg +Z rotation maps X=1 to X=0");
        assertNear(1.0, out[1], 1.0e-6, "90 deg +Z rotation maps X=1 to Y=1");
        assertNear(0.0, out[2], 1.0e-6, "90 deg +Z rotation keeps Z=0");

        SpellMath.rotateAroundAxis(0.3, -0.4, 0.5, 0.0, 1.0, 0.0, 2.13, out);
        double origLen = Math.sqrt(0.3 * 0.3 + 0.4 * 0.4 + 0.5 * 0.5);
        double rotLen = Math.sqrt(out[0] * out[0] + out[1] * out[1] + out[2] * out[2]);
        assertNear(origLen, rotLen, 1.0e-6, "Rodrigues 3D shard tumble must strictly preserve vector length");
    }
}
