// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.test;

import com.frierenflight.zoltraakcinematic.client.renderer.ExplosionChargeRenderer;
import com.frierenflight.zoltraakcinematic.logic.SpellMath;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * Pure-Java runtime contract tests replicating Minecraft 1.21.1's vanilla
 * {@code MultiBufferSource.BufferSource} single-sharedBuffer lifecycle (and Forge 1.20.1
 * vertex-format/primitive alignment invariants) for {@link ExplosionChargeRenderer}.
 *
 * Prevents regressions of Crash #1 ({@code IllegalStateException: Not building!}) where
 * acquiring a second unfixed RenderType ({@code LIGHT}) auto-closes the previously active
 * {@code BufferBuilder} ({@code EXPLOSION_VORTEX_RING}).
 */
public final class ExplosionChargeBufferContractTest {

    private enum BatchKind {
        EXPLOSION_VORTEX_RING(4, true),  // QUADS, POSITION_TEX_COLOR
        LIGHT(3, false);                 // TRIANGLES, POSITION_COLOR

        final int verticesPerPrimitive;
        final boolean expectsUv;

        BatchKind(int verticesPerPrimitive, boolean expectsUv) {
            this.verticesPerPrimitive = verticesPerPrimitive;
            this.expectsUv = expectsUv;
        }
    }

    /**
     * Strict behavioral model of MC 1.21.1 {@code MultiBufferSource.BufferSource} backed by a
     * single {@code sharedBuffer} with empty {@code fixedBuffers} (matching {@code ZoltraakRenderPass.BUFFERS}
     * and custom RenderTypes on {@code mc.renderBuffers().bufferSource()}).
     */
    private static final class StrictMc121BufferSource {
        private final Map<BatchKind, StrictBufferBuilder> startedBuilders = new EnumMap<>(BatchKind.class);
        private BatchKind lastSharedType = null;
        final List<BatchKind> flushOrder = new ArrayList<>();
        final Map<BatchKind, Integer> flushedVertices = new EnumMap<>(BatchKind.class);

        StrictBufferBuilder getBuffer(BatchKind type) {
            StrictBufferBuilder existing = startedBuilders.get(type);
            if (existing != null) {
                return existing;
            }
            if (lastSharedType != null) {
                // Exact MC 1.21.1 BufferSource.getBuffer behavior: auto-flush & close previous shared builder!
                endBatch(lastSharedType);
            }
            StrictBufferBuilder builder = new StrictBufferBuilder(type);
            lastSharedType = type;
            startedBuilders.put(type, builder);
            return builder;
        }

        void endBatch(BatchKind type) {
            StrictBufferBuilder builder = startedBuilders.remove(type);
            if (builder != null) {
                int verts = builder.build();
                if (verts > 0) {
                    flushOrder.add(type);
                    flushedVertices.merge(type, verts, Integer::sum);
                }
                if (type == lastSharedType) {
                    lastSharedType = null;
                }
            }
        }
    }

    private static final class StrictBufferBuilder implements VertexConsumer {
        private final BatchKind kind;
        private boolean building = true;
        private int vertices = 0;
        private boolean uvSetForCurrentVertex = false;

        StrictBufferBuilder(BatchKind kind) {
            this.kind = kind;
        }

        private void ensureBuilding() {
            if (!building) {
                throw new IllegalStateException("Not building!");
            }
        }

        int build() {
            ensureBuilding();
            if (vertices % kind.verticesPerPrimitive != 0) {
                throw new AssertionError("Incomplete primitive in " + kind + ": vertices=" + vertices
                        + " not divisible by " + kind.verticesPerPrimitive);
            }
            building = false;
            return vertices;
        }

        @Override
        public VertexConsumer addVertex(float x, float y, float z) {
            ensureBuilding();
            if (!Float.isFinite(x) || !Float.isFinite(y) || !Float.isFinite(z)) {
                throw new AssertionError("Non-finite vertex position in " + kind + ": (" + x + ", " + y + ", " + z + ")");
            }
            vertices++;
            uvSetForCurrentVertex = false;
            return this;
        }

        @Override
        public VertexConsumer setColor(int r, int g, int b, int a) {
            ensureBuilding();
            if (r < 0 || r > 255 || g < 0 || g > 255 || b < 0 || b > 255 || a < 0 || a > 255) {
                throw new AssertionError("Out-of-range RGBA byte in " + kind + ": (" + r + "," + g + "," + b + "," + a + ")");
            }
            return this;
        }

        @Override
        public VertexConsumer setUv(float u, float v) {
            ensureBuilding();
            if (!kind.expectsUv) {
                throw new AssertionError("Unexpected setUv() written into non-UV format " + kind
                        + " (would silently corrupt Forge 1.20.1 POSITION_COLOR buffer)");
            }
            if (!Float.isFinite(u) || !Float.isFinite(v)) {
                throw new AssertionError("Non-finite UV in " + kind + ": (" + u + ", " + v + ")");
            }
            uvSetForCurrentVertex = true;
            return this;
        }

        @Override
        public VertexConsumer setUv1(int u, int v) {
            ensureBuilding();
            return this;
        }

        @Override
        public VertexConsumer setUv2(int u, int v) {
            ensureBuilding();
            return this;
        }

        @Override
        public VertexConsumer setNormal(float nx, float ny, float nz) {
            ensureBuilding();
            return this;
        }
    }

    @UnitTest
    void strictBufferSourceReproducesCrash1WhenInterleaved() {
        StrictMc121BufferSource buffers = new StrictMc121BufferSource();
        Matrix4f mat = new Matrix4f();
        Vec3 right = new Vec3(1.0, 0.0, 0.0);
        Vec3 up = new Vec3(0.0, 1.0, 0.0);

        // Old buggy sequence: acquire EXPLOSION_VORTEX_RING, then acquire LIGHT, then write back into vortexVc
        VertexConsumer vortexVc = buffers.getBuffer(BatchKind.EXPLOSION_VORTEX_RING);
        ExplosionChargeRenderer.emitFourPointStarHalo(vortexVc, mat, Vec3.ZERO, right, up, 0.4, 0, 0.9F);
        VertexConsumer starVc = buffers.getBuffer(BatchKind.LIGHT);
        ExplosionChargeRenderer.emitFourPointStarCore(starVc, mat, Vec3.ZERO, right, up, 0.4, 0, 0.9F);

        boolean threwNotBuilding = false;
        try {
            ExplosionChargeRenderer.emitFourPointStarHalo(vortexVc, mat, Vec3.ZERO, right, up, 0.4, 1, 0.9F);
        } catch (IllegalStateException ex) {
            threwNotBuilding = "Not building!".equals(ex.getMessage());
        }
        Assertions.assertTrue(threwNotBuilding,
                "StrictMc121BufferSource must throw IllegalStateException('Not building!') when writing to a stale VertexConsumer");
    }

    @UnitTest
    void emitChargeStarPassesObeysStrict121BufferContractAcrossCastProgress() {
        Matrix4f mat = new Matrix4f();
        Vec3 casterPos = new Vec3(0.0, 0.0, 0.0);
        Vec3 staffRel = new Vec3(0.5, 1.5, 0.5);
        Vec3 targetRel = new Vec3(0.0, 0.0, 28.0);
        Vec3 camRight = new Vec3(1.0, 0.0, 0.0);
        Vec3 camUp = new Vec3(0.0, 1.0, 0.0);

        float[] progressSamples = { 0.05F, 0.25F, 0.65F, 1.0F };
        boolean[] fpModes = { false, true };

        for (boolean isFp : fpModes) {
            for (float p : progressSamples) {
                StrictMc121BufferSource buffers = new StrictMc121BufferSource();
                VertexConsumer vortexVc = buffers.getBuffer(BatchKind.EXPLOSION_VORTEX_RING);

                ExplosionChargeRenderer.emitChargeStarPasses(
                        vortexVc,
                        () -> buffers.endBatch(BatchKind.EXPLOSION_VORTEX_RING),
                        () -> buffers.getBuffer(BatchKind.LIGHT),
                        () -> buffers.endBatch(BatchKind.LIGHT),
                        mat, casterPos, staffRel, targetRel, camRight, camUp,
                        28.0, p, 42.5F, 0.95F,
                        false, false, 0.0F, isFp,
                        64, 64, 1.15F, 1.0F, 1.0F
                );

                Assertions.assertEquals(
                        List.of(BatchKind.EXPLOSION_VORTEX_RING, BatchKind.LIGHT),
                        buffers.flushOrder,
                        "Pass flush order must strictly be [EXPLOSION_VORTEX_RING, LIGHT] for p=" + p + ", fp=" + isFp
                );
                int vortexVerts = buffers.flushedVertices.getOrDefault(BatchKind.EXPLOSION_VORTEX_RING, 0);
                int starVerts = buffers.flushedVertices.getOrDefault(BatchKind.LIGHT, 0);
                Assertions.assertTrue(vortexVerts > 0 && vortexVerts % 4 == 0,
                        "EXPLOSION_VORTEX_RING must emit valid quad vertices (got " + vortexVerts + ")");
                Assertions.assertTrue(starVerts > 0 && starVerts % 24 == 0,
                        "LIGHT must emit 24 triangle vertices (8 triangles) per 4-point star (got " + starVerts + ")");
            }
        }
    }

    @UnitTest
    void emitChargeStarPassesHandlesReleasingAndFiredReleaseStates() {
        Matrix4f mat = new Matrix4f();
        Vec3 casterPos = Vec3.ZERO;
        Vec3 staffRel = new Vec3(0.3, 1.4, 0.4);
        Vec3 targetRel = new Vec3(0.0, 0.0, 24.0);
        Vec3 camRight = new Vec3(1.0, 0.0, 0.0);
        Vec3 camUp = new Vec3(0.0, 1.0, 0.0);

        // 1. Cancelled release (releasing=true, firedRelease=false): funnel stars remain active while fading
        StrictMc121BufferSource cancelBuf = new StrictMc121BufferSource();
        VertexConsumer cancelVortex = cancelBuf.getBuffer(BatchKind.EXPLOSION_VORTEX_RING);
        ExplosionChargeRenderer.emitChargeStarPasses(
                cancelVortex,
                () -> cancelBuf.endBatch(BatchKind.EXPLOSION_VORTEX_RING),
                () -> cancelBuf.getBuffer(BatchKind.LIGHT),
                () -> cancelBuf.endBatch(BatchKind.LIGHT),
                mat, casterPos, staffRel, targetRel, camRight, camUp,
                24.0, 0.55F, 80.0F, 0.65F,
                true, false, 6.0F, false,
                32, 32, 1.0F, 1.0F, 1.0F
        );

        // 2. Fired release (releasing=true, firedRelease=true): funnel stars suppressed for ExplosionMagicEntity handoff
        StrictMc121BufferSource firedBuf = new StrictMc121BufferSource();
        VertexConsumer firedVortex = firedBuf.getBuffer(BatchKind.EXPLOSION_VORTEX_RING);
        ExplosionChargeRenderer.emitChargeStarPasses(
                firedVortex,
                () -> firedBuf.endBatch(BatchKind.EXPLOSION_VORTEX_RING),
                () -> firedBuf.getBuffer(BatchKind.LIGHT),
                () -> firedBuf.endBatch(BatchKind.LIGHT),
                mat, casterPos, staffRel, targetRel, camRight, camUp,
                24.0, 1.0F, 80.0F, 0.65F,
                true, true, 6.0F, false,
                32, 32, 1.0F, 1.0F, 1.0F
        );

        int cancelStars = cancelBuf.flushedVertices.getOrDefault(BatchKind.LIGHT, 0) / 24;
        int firedStars = firedBuf.flushedVertices.getOrDefault(BatchKind.LIGHT, 0) / 24;
        Assertions.assertTrue(cancelStars > firedStars,
                "Fired release should suppress funnel stars compared to cancelled release (cancel=" + cancelStars + ", fired=" + firedStars + ")");
        Assertions.assertTrue(firedStars > 0, "Fired release should still draw fading caster/arc stars");
    }

    @UnitTest
    void emitChargeStarPassesHandlesMultipleCastersSequentiallyOnSharedBufferSource() {
        StrictMc121BufferSource shared = new StrictMc121BufferSource();
        Matrix4f mat = new Matrix4f();
        Vec3 camRight = new Vec3(1.0, 0.0, 0.0);
        Vec3 camUp = new Vec3(0.0, 1.0, 0.0);

        for (int c = 0; c < 2; c++) {
            VertexConsumer vortexVc = shared.getBuffer(BatchKind.EXPLOSION_VORTEX_RING);
            ExplosionChargeRenderer.emitChargeStarPasses(
                    vortexVc,
                    () -> shared.endBatch(BatchKind.EXPLOSION_VORTEX_RING),
                    () -> shared.getBuffer(BatchKind.LIGHT),
                    () -> shared.endBatch(BatchKind.LIGHT),
                    mat,
                    new Vec3(c * 12.0, 0.0, 0.0),
                    new Vec3(c * 12.0 + 0.5, 1.5, 0.4),
                    new Vec3(c * 12.0, 0.0, 30.0),
                    camRight, camUp,
                    28.0, 0.75F, 50.0F + c * 7.0F, 1.0F,
                    false, false, 0.0F, false,
                    24, 24, 1.0F, 1.0F, 1.0F
            );
        }

        Assertions.assertEquals(
                List.of(
                        BatchKind.EXPLOSION_VORTEX_RING, BatchKind.LIGHT,
                        BatchKind.EXPLOSION_VORTEX_RING, BatchKind.LIGHT
                ),
                shared.flushOrder,
                "Two consecutive casters must alternate cleanly [VORTEX, LIGHT, VORTEX, LIGHT] without stale reuse"
        );
    }

    @UnitTest
    void starHaloAndCoreCountsMatchOneToOneAcrossAllColorVariants() {
        StrictMc121BufferSource buffers = new StrictMc121BufferSource();
        Matrix4f mat = new Matrix4f();
        Vec3 camRight = new Vec3(1.0, 0.0, 0.0);
        Vec3 camUp = new Vec3(0.0, 1.0, 0.0);

        // Verify all 5 star color variants (0..4) emit exact 4 halo vertices and 24 star vertices each
        VertexConsumer haloVc = buffers.getBuffer(BatchKind.EXPLOSION_VORTEX_RING);
        for (int variant = 0; variant < 5; variant++) {
            ExplosionChargeRenderer.emitFourPointStarHalo(haloVc, mat, new Vec3(variant, 1.0, 0.0), camRight, camUp, 0.35, variant, 0.85F);
        }
        buffers.endBatch(BatchKind.EXPLOSION_VORTEX_RING);

        VertexConsumer coreVc = buffers.getBuffer(BatchKind.LIGHT);
        for (int variant = 0; variant < 5; variant++) {
            ExplosionChargeRenderer.emitFourPointStarCore(coreVc, mat, new Vec3(variant, 1.0, 0.0), camRight, camUp, 0.35, variant, 0.85F);
        }
        buffers.endBatch(BatchKind.LIGHT);

        int haloVerts = buffers.flushedVertices.getOrDefault(BatchKind.EXPLOSION_VORTEX_RING, 0);
        int coreVerts = buffers.flushedVertices.getOrDefault(BatchKind.LIGHT, 0);
        Assertions.assertEquals(20, haloVerts,
                "5 star halos must emit exactly 5 * 4 = 20 quad vertices");
        Assertions.assertEquals(120, coreVerts,
                "5 star cores must emit exactly 5 * 24 = 120 triangle vertices");

        // Verify full pass alignment: for p=0.60 with arcParticles=30 (10 stars + 20 non-star arc dots),
        // haloQuads must equal totalStars + nonStarArcDots!
        StrictMc121BufferSource full = new StrictMc121BufferSource();
        int arcParticles = 30;
        int expectedNonStarArcDots = 20; // i % 3 != 0 for i in 0..29
        VertexConsumer vVc = full.getBuffer(BatchKind.EXPLOSION_VORTEX_RING);
        ExplosionChargeRenderer.emitChargeStarPasses(
                vVc,
                () -> full.endBatch(BatchKind.EXPLOSION_VORTEX_RING),
                () -> full.getBuffer(BatchKind.LIGHT),
                () -> full.endBatch(BatchKind.LIGHT),
                mat, Vec3.ZERO, new Vec3(0.5, 1.5, 0.5), new Vec3(0.0, 0.0, 26.0), camRight, camUp,
                26.0, 0.60F, 33.0F, 1.0F,
                false, false, 0.0F, false,
                32, arcParticles, 1.0F, 1.0F, 1.0F
        );
        int totalHaloQuads = full.flushedVertices.getOrDefault(BatchKind.EXPLOSION_VORTEX_RING, 0) / 4;
        int totalStarMeshes = full.flushedVertices.getOrDefault(BatchKind.LIGHT, 0) / 24;
        Assertions.assertEquals(totalStarMeshes + expectedNonStarArcDots, totalHaloQuads,
                "Every 4-point star mesh must have an exact 1:1 matching Mode 5 bloom halo quad");
    }

    @UnitTest
    void skyRingArchetypeSeedsCoverAllFourDistinctTiers() {
        boolean[] seenTier = new boolean[4];
        for (int i = 0; i < 8; i++) {
            float seed = SpellMath.computeExplosionRingArchetypeSeed(i);
            Assertions.assertTrue(seed >= 0.0F && seed < 1.0F, "Ring seed must lie in [0, 1): " + seed);
            // Verify 8-bit RGBA quantization keeps the seed strictly inside its intended [0..3] shader bucket
            float quantized = Math.round(seed * 255.0F) / 255.0F;
            int tier = (int) Math.floor(Math.min(0.999F, Math.max(0.0F, quantized)) * 4.0F);
            Assertions.assertTrue(tier >= 0 && tier < 4, "Quantized tier out of range: " + tier);
            seenTier[tier] = true;
        }
        for (int t = 0; t < 4; t++) {
            Assertions.assertTrue(seenTier[t], "All 4 sky ring sacred geometry archetypes must be represented (missing tier " + t + ")");
        }
        // Top apex crown ring (index 7) must be Archetype 0 (Grand 12-Point Astrolabe Crown)
        Assertions.assertEquals(0, (int) Math.floor(SpellMath.computeExplosionRingArchetypeSeed(7) * 4.0F),
                "Top sky crown ring must map to Archetype 0");
    }

    @UnitTest
    void implosionCoreScalePeaksThenPinchesInwardBeforeDetonation() {
        Assertions.assertEquals(0.0F, SpellMath.computeExplosionImplosionCoreScale(18.0F),
                "Implosion scale must be 0 before strike arrival");
        float strike = SpellMath.computeExplosionImplosionCoreScale(19.5F);
        float peak = SpellMath.computeExplosionImplosionCoreScale(21.2F);
        float midPinch = SpellMath.computeExplosionImplosionCoreScale(25.0F);
        float finalPinpoint = SpellMath.computeExplosionImplosionCoreScale(27.6F);
        Assertions.assertTrue(peak > strike && peak >= 0.50F,
                "Implosion core must flare wide on pillar impact (strike=" + strike + ", peak=" + peak + ")");
        Assertions.assertTrue(midPinch < peak && finalPinpoint < midPinch && finalPinpoint > 0.05F && finalPinpoint <= 0.15F,
                "Implosion core must pinch strictly inward before detonation (peak=" + peak + ", mid=" + midPinch + ", end=" + finalPinpoint + ")");
        Assertions.assertEquals(0.0F, SpellMath.computeExplosionImplosionCoreScale(28.5F),
                "Implosion scale must drop cleanly to 0 after detonation snap");
    }

    @UnitTest
    void wilsonTorusProfileExpandsRisesAndFadesCleanly() {
        double[] out = new double[4];
        for (boolean isCrown : new boolean[] { false, true }) {
            SpellMath.computeExplosionWilsonTorus(0.5F, isCrown, 22.0, out);
            Assertions.assertEquals(0.0, out[3], "Wilson torus alpha must be 0 before start tick");

            double prevY = -1.0;
            double prevMajor = -1.0;
            float[] ticks = isCrown ? new float[] { 6.0F, 30.0F, 75.0F, 120.0F } : new float[] { 5.0F, 35.0F, 85.0F, 135.0F };
            for (float dt : ticks) {
                SpellMath.computeExplosionWilsonTorus(dt, isCrown, 22.0, out);
                Assertions.assertTrue(Double.isFinite(out[0]) && Double.isFinite(out[1]) && Double.isFinite(out[2]) && Double.isFinite(out[3]),
                        "Wilson torus outputs must be finite at dt=" + dt);
                Assertions.assertTrue(out[0] > prevY && out[1] > prevMajor && out[2] > 0.2,
                        "Wilson torus must rise and expand monotonically (isCrown=" + isCrown + ", dt=" + dt + ")");
                Assertions.assertTrue(out[3] > 0.0 && out[3] <= 1.0,
                        "Wilson torus alpha must be in (0, 1] while active (dt=" + dt + ", a=" + out[3] + ")");
                prevY = out[0];
                prevMajor = out[1];
            }

            SpellMath.computeExplosionWilsonTorus(160.0F, isCrown, 22.0, out);
            Assertions.assertEquals(0.0, out[3], "Wilson torus alpha must return to 0 after expiry");
        }
    }
}
