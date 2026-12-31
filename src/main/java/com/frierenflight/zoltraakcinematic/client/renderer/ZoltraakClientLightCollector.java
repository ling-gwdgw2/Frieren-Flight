// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.client.renderer;

import com.frierenflight.zoltraakcinematic.api.light.ZoltraakAreaLight;
import com.frierenflight.zoltraakcinematic.api.light.ZoltraakCapsuleLight;
import com.frierenflight.zoltraakcinematic.api.light.ZoltraakLightBridge;
import com.frierenflight.zoltraakcinematic.api.light.ZoltraakLightBufferPacker;
import com.frierenflight.zoltraakcinematic.api.light.ZoltraakLightSnapshot;
import com.frierenflight.zoltraakcinematic.api.light.ZoltraakPointLight;
import com.frierenflight.zoltraakcinematic.api.light.ZoltraakSpotLight;
import com.frierenflight.zoltraakcinematic.client.cinematic.CinematicRigController;
import com.frierenflight.zoltraakcinematic.config.ZoltraakCinematicClientConfig;
import com.frierenflight.zoltraakcinematic.entity.DefenseBarrierEntity;
import com.frierenflight.zoltraakcinematic.entity.GargantuaEntity;
import com.frierenflight.zoltraakcinematic.entity.ZoltraakBarrageProjectileEntity;
import com.frierenflight.zoltraakcinematic.entity.ZoltraakChargeCircleEntity;
import com.frierenflight.zoltraakcinematic.entity.ZoltraakCinematicBeamEntity;
import com.frierenflight.zoltraakcinematic.entity.ZoltraakMode;
import com.frierenflight.zoltraakcinematic.entity.boss.QualBossEntity;
import com.frierenflight.zoltraakcinematic.logic.SpellMath;
import com.frierenflight.zoltraakcinematic.logic.ZoltraakChargeMath;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Single Source of Truth for all client-side Zoltraak dynamic world lights.
 *
 * <p>Feeds BOTH:
 * <ul>
 *   <li>External shader bridge mods via {@link com.frierenflight.zoltraakcinematic.api.light.ZoltraakLightBridge}
 *       (full Point + Capsule snapshot including Explosion Magic and Gargantua for native HDR/PBR packs)</li>
 *   <li>Built-in Screen-Space fallback in {@link ZoltraakImpactPostProcessor} (exact same radii, colors,
 *       intensities, and priority ranking with zero duplicated formulas)</li>
 * </ul>
 *
 * <p>Allocates zero lists or records on idle frames when no spells, barriers, bosses, or seals are active.
 */
public final class ZoltraakClientLightCollector {

    /**
     * Zero-GC primitive callback interface allowing {@code ZoltraakArcaneLightCompat} to stream
     * lights straight into {@code LightCollectorSink} without intermediate record or list allocations,
     * while keeping {@code ZoltraakClientLightCollector} 100% free of {@code arcanelight_bridge} imports.
     */
    public interface LightEmitter {
        void emitPoint(
                double x, double y, double z, float radius,
                float r, float g, float b, float intensity,
                float softRadius, boolean castShadow, float volumetricWeight, double priorityScore
        );

        void emitCapsule(
                double sx, double sy, double sz, double ex, double ey, double ez,
                float radius, float coreRadius, float r, float g, float b, float intensity,
                boolean voidDarkCore, boolean castShadow, float volumetricWeight, double priorityScore
        );

        void emitSpot(
                double x, double y, double z, float dirX, float dirY, float dirZ,
                float radius, float innerConeDeg, float outerConeDeg,
                float r, float g, float b, float intensity,
                float softRadius, float penumbraExponent, boolean castShadow,
                float volumetricWeight, double priorityScore
        );

        void emitRing(
                double x, double y, double z, float nx, float ny, float nz,
                float outerRadius, float innerRadius, boolean doubleSided, float maxRadius,
                float r, float g, float b, float intensity,
                boolean castShadow, float volumetricWeight, double priorityScore
        );

        void emitDisc(
                double x, double y, double z, float nx, float ny, float nz,
                float discRadius, boolean doubleSided, float maxRadius,
                float r, float g, float b, float intensity,
                boolean castShadow, float volumetricWeight, double priorityScore
        );
    }

    public record BeamLightJob(
            Vec3 originWorld,
            Vec3 startWorld,
            Vec3 endWorld,
            Vec3 blastWorld,
            Vec3 dir,
            float circleOuterRadius,
            float chargeProgress,
            boolean fired,
            boolean isLarge,
            float circlePower,
            float beamPower,
            float impactPower,
            float impactProgress,
            boolean black,
            float scale,
            float bloomScale,
            float fpReduce,
            float voidCoreRadius,
            float distFactor
    ) {}

    public record AuxPointLight(
            Vec3 posWorld,
            float radius,
            float r,
            float g,
            float b,
            float bloomWeight,
            double score
    ) {}

    public record AuxSegLight(
            Vec3 startWorld,
            Vec3 endWorld,
            float radius,
            float r,
            float g,
            float b,
            float bloomWeight,
            boolean dark,
            double score
    ) {}

    public record ScreenSpaceSceneBundle(
            BeamLightJob primary,
            List<AuxPointLight> auxPoints,
            AuxSegLight auxSeg
    ) {
        public boolean isEmpty() {
            return primary == null && (auxPoints == null || auxPoints.isEmpty()) && auxSeg == null;
        }
    }

    private static final float[] SCRATCH_LIN_RGB = new float[3];
    private static final SnapshotCollector REUSABLE_SNAPSHOT_COLLECTOR = new SnapshotCollector();

    private ZoltraakClientLightCollector() {}

    /**
     * Collects the complete world-space ABI v2.0 {@link ZoltraakLightSnapshot} for external
     * {@link ZoltraakLightBridge} consumers (including legacy {@code ZoltraakLightAdapter}).
     * Returns {@link ZoltraakLightSnapshot#EMPTY} with zero allocations when idle.
     */
    public static ZoltraakLightSnapshot collectForBridge(double camX, double camY, double camZ, float partialTick) {
        Minecraft mc = Minecraft.getInstance();
        if (mc == null || mc.level == null) {
            return ZoltraakLightSnapshot.EMPTY;
        }
        if (!ZoltraakCinematicClientConfig.isWorldGlowActive(ShaderCompatibility.useFullDetailPass())) {
            return ZoltraakLightSnapshot.EMPTY;
        }
        REUSABLE_SNAPSHOT_COLLECTOR.reset();
        try {
            collectWorldLights(camX, camY, camZ, partialTick, true, REUSABLE_SNAPSHOT_COLLECTOR);
            return REUSABLE_SNAPSHOT_COLLECTOR.build();
        } finally {
            REUSABLE_SNAPSHOT_COLLECTOR.reset();
        }
    }

    private static final class SnapshotCollector implements LightEmitter {
        List<ZoltraakPointLight> points;
        List<ZoltraakCapsuleLight> capsules;
        List<ZoltraakSpotLight> spots;
        List<ZoltraakAreaLight> areas;

        void reset() {
            points = null;
            capsules = null;
            spots = null;
            areas = null;
        }

        @Override
        public void emitPoint(
                double x, double y, double z, float radius,
                float r, float g, float b, float intensity,
                float softRadius, boolean castShadow, float volumetricWeight, double priorityScore
        ) {
            if (points == null) points = new ArrayList<>(8);
            points.add(new ZoltraakPointLight(
                    x, y, z, radius, r, g, b, intensity, softRadius, castShadow, volumetricWeight, priorityScore));
        }

        @Override
        public void emitCapsule(
                double sx, double sy, double sz, double ex, double ey, double ez,
                float radius, float coreRadius, float r, float g, float b, float intensity,
                boolean voidDarkCore, boolean castShadow, float volumetricWeight, double priorityScore
        ) {
            if (capsules == null) capsules = new ArrayList<>(6);
            capsules.add(new ZoltraakCapsuleLight(
                    sx, sy, sz, ex, ey, ez, radius, coreRadius, r, g, b, intensity,
                    voidDarkCore, castShadow, volumetricWeight, priorityScore));
        }

        @Override
        public void emitSpot(
                double x, double y, double z, float dirX, float dirY, float dirZ,
                float radius, float innerConeDeg, float outerConeDeg,
                float r, float g, float b, float intensity,
                float softRadius, float penumbraExponent, boolean castShadow,
                float volumetricWeight, double priorityScore
        ) {
            if (spots == null) spots = new ArrayList<>(4);
            spots.add(new ZoltraakSpotLight(
                    x, y, z, dirX, dirY, dirZ, radius, innerConeDeg, outerConeDeg,
                    r, g, b, intensity, softRadius, penumbraExponent, castShadow, volumetricWeight, priorityScore));
        }

        @Override
        public void emitRing(
                double x, double y, double z, float nx, float ny, float nz,
                float outerRadius, float innerRadius, boolean doubleSided, float maxRadius,
                float r, float g, float b, float intensity,
                boolean castShadow, float volumetricWeight, double priorityScore
        ) {
            if (areas == null) areas = new ArrayList<>(6);
            areas.add(ZoltraakAreaLight.ring(
                    x, y, z, nx, ny, nz, outerRadius, innerRadius, doubleSided, maxRadius,
                    r, g, b, intensity, castShadow, volumetricWeight, priorityScore));
        }

        @Override
        public void emitDisc(
                double x, double y, double z, float nx, float ny, float nz,
                float discRadius, boolean doubleSided, float maxRadius,
                float r, float g, float b, float intensity,
                boolean castShadow, float volumetricWeight, double priorityScore
        ) {
            if (areas == null) areas = new ArrayList<>(6);
            areas.add(ZoltraakAreaLight.disc(
                    x, y, z, nx, ny, nz, discRadius, doubleSided, maxRadius,
                    r, g, b, intensity, castShadow, volumetricWeight, priorityScore));
        }

        ZoltraakLightSnapshot build() {
            if (points == null && capsules == null && spots == null && areas == null) {
                return ZoltraakLightSnapshot.EMPTY;
            }
            return new ZoltraakLightSnapshot(points, capsules, spots, areas);
        }
    }

    /**
     * Streams all active world-space Zoltraak lights directly into {@code emitter} using physical
     * far-cull fade, hue-preserving Linear HDR chromaticity (gamma 2.2), and standardized cross-mod
     * {@code LightPriority} tiers ({@code EFFECT=60}, {@code SPELL=120}, {@code BEAM=220}, {@code HERO=400}).
     *
     * <p>When {@code abiV20} is {@code true}, emits true oriented {@code RING}/{@code DISC} planar
     * lights and directional {@code SPOT} cones for magic circles, shields, and charging focal beams;
     * when {@code abiV20} is {@code false} (legacy ABI v1.x shader packs), seamlessly downgrades
     * {@code RING}/{@code DISC} emitters to equivalent {@code POINT} lights so illumination never drops.
     */
    public static void collectWorldLights(
            double camX, double camY, double camZ, float partialTick, boolean abiV20, LightEmitter emitter
    ) {
        Minecraft mc = Minecraft.getInstance();
        if (mc == null || mc.level == null || emitter == null) {
            return;
        }
        if (!ZoltraakCinematicClientConfig.isWorldGlowActive(ShaderCompatibility.useFullDetailPass())) {
            return;
        }
        // Lazily materialize camPos only when at least one active light source is present (true 0 bytes/frame when idle)
        Vec3 camPos = null;

        boolean isFirstPersonCam = mc.player != null
                && mc.options != null
                && mc.getCameraEntity() == mc.player
                && mc.options.getCameraType().isFirstPerson()
                && !CinematicRigController.isPlaying();

        float zolGlow = ZoltraakCinematicClientConfig.getZoltraakGlow();
        float greatGlow = ZoltraakCinematicClientConfig.getGreatZoltraakGlow();
        float barrageGlow = ZoltraakCinematicClientConfig.getBarrageGlow();
        float barrierGlow = ZoltraakCinematicClientConfig.getBarrierGlow();
        float qualGlow = ZoltraakCinematicClientConfig.getQualGlow();
        float gargGlow = ZoltraakCinematicClientConfig.getGargantuaGlow();
        float expGlow = ZoltraakCinematicClientConfig.getExplosionGlow();
        boolean barrierFpFull = "FULL".equals(ZoltraakCinematicClientConfig.getBarrierView());

        // 1. World entities: Zoltraak Beams, Defense Barriers, Qual Boss, Rapid Barrage Bolts
        for (Entity entity : mc.level.entitiesForRendering()) {
            if (entity == null || entity.isRemoved()) {
                continue;
            }

            if (entity instanceof ZoltraakChargeCircleEntity chargeCircle) {
                if (zolGlow <= 0.005f) continue;
                if (camPos == null) camPos = new Vec3(camX, camY, camZ);
                float ratio = chargeCircle.getSmoothedChargeRatio(partialTick);
                float disperseFade = 1.0f - smooth01(chargeCircle.getDisperseProgress(partialTick));
                float introFade = smooth01(((float) chargeCircle.tickCount + partialTick) / 2.2f);
                float circleAlpha = introFade * disperseFade;
                if (circleAlpha <= 0.02f) continue;

                Vec3 cOrigin = chargeCircle.getVisualOrigin(partialTick);
                Vec3 cDir = chargeCircle.getVisualDirection(partialTick);
                double dist = camPos.distanceTo(cOrigin);
                double maxViewDist = 140.0 + 70.0 * ratio;
                if (dist >= maxViewDist) continue;

                float distFactor = ZoltraakLightBufferPacker.worldDistanceFade(dist, maxViewDist);
                float mult = distFactor * Mth.clamp(zolGlow, 0.25f, 2.0f);
                boolean dark = chargeCircle.isCorrupted();
                float outerR = (float) ZoltraakChargeMath.computeCircleRadius(ratio, dark);
                float cPeak = ZoltraakLightBufferPacker.linearizeHuePreserving(
                        dark ? 0.520f : 0.360f,
                        dark ? 0.520f : 0.820f,
                        dark ? 1.260f : 1.240f,
                        SCRATCH_LIN_RGB
                );
                float powerScale = circleAlpha * (0.72f + 1.65f * ratio);
                float cInten = Math.min(26.0f, powerScale * 0.95f * mult * cPeak);
                float maxR = 14.0f + 26.0f * ratio;
                double cPriority = ZoltraakLightBridge.PRIORITY_SPELL * (1.05 + 1.25 * ratio) * circleAlpha;
                if (cInten > 1.0e-4f) {
                    if (abiV20) {
                        // Keep castShadow=false on the charging circle RING & SPOT (matches Regular Zoltraak's circle)
                        // so holding RMB never triggers dual full-screen 3D voxel DDA shadow raymarches before firing.
                        emitter.emitRing(
                                cOrigin.x, cOrigin.y, cOrigin.z,
                                (float) cDir.x, (float) cDir.y, (float) cDir.z,
                                Math.max(0.65f, outerR), Math.max(0.35f, outerR * 0.56f), true, maxR,
                                SCRATCH_LIN_RGB[0], SCRATCH_LIN_RGB[1], SCRATCH_LIN_RGB[2],
                                Math.min(28.0f, cInten * 1.12f), false,
                                0.48f * circleAlpha * (0.7f + 0.8f * ratio) * distFactor, cPriority
                        );
                        if (chargeCircle.isCharging() && ratio > 0.10f) {
                            float spotInten = Math.min(26.0f, (0.65f + 2.85f * ratio) * circleAlpha * mult * cPeak);
                            emitter.emitSpot(
                                    cOrigin.x, cOrigin.y, cOrigin.z,
                                    (float) cDir.x, (float) cDir.y, (float) cDir.z,
                                    16.0f + 24.0f * ratio,
                                    14.0f + 4.0f * ratio,
                                    32.0f + 8.0f * ratio,
                                    SCRATCH_LIN_RGB[0], SCRATCH_LIN_RGB[1], SCRATCH_LIN_RGB[2],
                                    spotInten,
                                    0.65f + 1.45f * ratio,
                                    1.35f, false,
                                    0.62f * ratio * circleAlpha * distFactor,
                                    cPriority * 0.96
                            );
                        }
                    } else {
                        emitter.emitPoint(
                                cOrigin.x, cOrigin.y, cOrigin.z,
                                maxR, SCRATCH_LIN_RGB[0], SCRATCH_LIN_RGB[1], SCRATCH_LIN_RGB[2],
                                cInten, Math.max(0.65f, 0.75f + 1.25f * ratio), false,
                                0.48f * circleAlpha * (0.7f + 0.8f * ratio) * distFactor, cPriority
                        );
                    }
                }
                continue;
            }

            if (entity instanceof ZoltraakCinematicBeamEntity beam) {
                if (camPos == null) camPos = new Vec3(camX, camY, camZ);
                BeamLightJob job = evalBeamJob(beam, mc, camPos, partialTick, isFirstPersonCam, zolGlow, greatGlow, true);
                if (job == null) continue;
                float mult = job.distFactor() * Mth.clamp(job.bloomScale(), 0.25f, 2.0f);
                boolean dark = job.black();
                boolean isLarge = job.isLarge();
                float s = job.scale();
                Vec3 dir = job.dir();

                // 1a. Muzzle Magic Circle pinned strictly to originWorld (never slides during Great Zoltraak tail collapse)
                if (job.circlePower() > 0.01f) {
                    float cPeak = ZoltraakLightBufferPacker.linearizeHuePreserving(
                            dark ? 0.520f : 0.360f,
                            dark ? 0.520f : 0.820f,
                            dark ? 1.260f : 1.240f,
                            SCRATCH_LIN_RGB
                    );
                    float circleScale = isLarge ? 3.10f : 1.0f;
                    float cInten = Math.min(26.0f, job.circlePower() * 0.88f * circleScale * mult * cPeak);
                    if (cInten > 1.0e-4f) {
                        Vec3 circlePos = job.originWorld();
                        float circleMaxR = isLarge ? 48.0f : (13.0f * s);
                        double cPriority = isLarge
                                ? (ZoltraakLightBridge.PRIORITY_HERO * 0.85 * Mth.clamp(job.circlePower(), 0.5f, 1.4f))
                                : (ZoltraakLightBridge.PRIORITY_SPELL * Mth.clamp(job.circlePower(), 0.4f, 1.5f));
                        float cVol = 0.45f * job.circlePower() * job.distFactor();
                        if (abiV20) {
                            float outerR = Math.max(0.55f, job.circleOuterRadius());
                            float innerR = outerR * (isLarge ? 0.56f : 0.58f);
                            emitter.emitRing(
                                    circlePos.x, circlePos.y, circlePos.z,
                                    (float) dir.x, (float) dir.y, (float) dir.z,
                                    outerR, innerR, true, circleMaxR,
                                    SCRATCH_LIN_RGB[0], SCRATCH_LIN_RGB[1], SCRATCH_LIN_RGB[2],
                                    Math.min(28.0f, cInten * 1.12f), isLarge, cVol, cPriority
                            );
                        } else {
                            emitter.emitPoint(
                                    circlePos.x, circlePos.y, circlePos.z,
                                    circleMaxR, SCRATCH_LIN_RGB[0], SCRATCH_LIN_RGB[1], SCRATCH_LIN_RGB[2],
                                    cInten, Math.max(0.45f, 0.85f * s), isLarge, cVol, cPriority
                            );
                        }

                        // 1b. Charge Focus Cone (ABI v2.0 directional SPOT light while charging before release)
                        if (abiV20 && !job.fired() && job.chargeProgress() > 0.15f) {
                            float chg = Mth.clamp(job.chargeProgress(), 0.0f, 1.0f);
                            float spotInten = Math.min(28.0f, chg * (isLarge ? 4.80f : 1.05f) * mult * cPeak);
                            if (spotInten > 1.0e-4f) {
                                double sPriority = isLarge
                                        ? (ZoltraakLightBridge.PRIORITY_HERO * 0.80 * chg)
                                        : (ZoltraakLightBridge.PRIORITY_SPELL * 0.96 * chg);
                                emitter.emitSpot(
                                        circlePos.x, circlePos.y, circlePos.z,
                                        (float) dir.x, (float) dir.y, (float) dir.z,
                                        isLarge ? 64.0f : (18.0f * s),
                                        isLarge ? 18.0f : 14.0f,
                                        isLarge ? 38.0f : 32.0f,
                                        SCRATCH_LIN_RGB[0], SCRATCH_LIN_RGB[1], SCRATCH_LIN_RGB[2],
                                        spotInten,
                                        isLarge ? 2.4f : Math.max(0.45f, 0.75f * s),
                                        1.4f, true,
                                        0.65f * chg * job.distFactor(),
                                        sPriority
                                );
                            }
                        }
                    }
                }

                // 1c. Continuous Energy Beam (3D CAPSULE with Void Black dark core flag)
                if (job.beamPower() > 0.01f) {
                    float bPeak = ZoltraakLightBufferPacker.linearizeHuePreserving(
                            dark ? 0.460f : 0.300f,
                            dark ? 0.500f : 0.620f,
                            dark ? 1.260f : 1.280f,
                            SCRATCH_LIN_RGB
                    );
                    float coreR = Math.max(0.25f, job.voidCoreRadius());
                    float bInten = isLarge
                            ? computeGreatZoltraakBeamIntensity(job.beamPower(), coreR, mult, bPeak)
                            : (job.beamPower() * 1.18f * mult * bPeak);
                    if (bInten > 1.0e-4f) {
                        double bPriority = isLarge
                                ? (ZoltraakLightBridge.PRIORITY_HERO * Mth.clamp(job.beamPower(), 0.5f, 1.4f))
                                : (ZoltraakLightBridge.PRIORITY_BEAM * Mth.clamp(job.beamPower(), 0.5f, 1.5f));
                        emitter.emitCapsule(
                                job.startWorld().x, job.startWorld().y, job.startWorld().z,
                                job.endWorld().x, job.endWorld().y, job.endWorld().z,
                                isLarge ? 72.0f : (20.0f * s),
                                coreR,
                                SCRATCH_LIN_RGB[0], SCRATCH_LIN_RGB[1], SCRATCH_LIN_RGB[2],
                                bInten, dark, true,
                                0.90f * job.beamPower() * job.distFactor(),
                                bPriority
                        );
                    }
                }

                // 1d. Impact Detonation Burst (POINT)
                if (job.impactPower() > 0.01f) {
                    float iPeak = ZoltraakLightBufferPacker.linearizeHuePreserving(
                            dark ? 0.580f : 0.720f,
                            dark ? 0.680f : 0.940f,
                            dark ? 1.320f : 1.380f,
                            SCRATCH_LIN_RGB
                    );
                    float iInten = isLarge
                            ? computeGreatZoltraakImpactIntensity(job.impactPower(), mult, iPeak)
                            : (job.impactPower() * 1.35f * mult * iPeak);
                    if (iInten > 1.0e-4f) {
                        double iPriority = isLarge
                                ? (ZoltraakLightBridge.PRIORITY_HERO * 0.95 * Mth.clamp(job.impactPower(), 0.5f, 1.4f))
                                : (ZoltraakLightBridge.PRIORITY_BEAM * 1.09 * Mth.clamp(job.impactPower(), 0.5f, 1.5f));
                        emitter.emitPoint(
                                job.blastWorld().x, job.blastWorld().y, job.blastWorld().z,
                                isLarge ? 88.0f : (26.0f * s),
                                SCRATCH_LIN_RGB[0], SCRATCH_LIN_RGB[1], SCRATCH_LIN_RGB[2],
                                iInten,
                                isLarge ? 4.0f : Math.max(0.85f, 1.40f * s),
                                true,
                                0.85f * job.impactPower() * job.distFactor(),
                                iPriority
                        );
                    }
                }
                continue;
            }

            if (entity instanceof DefenseBarrierEntity barrier) {
                if (barrierGlow <= 0.005f) continue;
                float fade = barrier.fade(partialTick);
                if (fade <= 0.02f) continue;
                if (camPos == null) camPos = new Vec3(camX, camY, camZ);
                DefenseBarrierEntity.VisualPose pose = barrier.visualPose(partialTick);
                AuxPointLight aux = evalBarrierLight(barrier, pose, fade, mc, camPos, partialTick, isFirstPersonCam, barrierGlow, barrierFpFull, true);
                if (aux != null) {
                    float peak = ZoltraakLightBufferPacker.linearizeHuePreserving(aux.r(), aux.g(), aux.b(), SCRATCH_LIN_RGB);
                    if (peak > 1.0e-4f) {
                        boolean isDome = barrier.mode() == DefenseBarrierEntity.MODE_DOME;
                        float hitAge = barrier.hitAge(partialTick);
                        float hitPulse = (hitAge >= 0.0f && hitAge < 14.0f) ? (float) Math.exp(-hitAge * 0.34) : 0.0f;
                        if (!isDome && abiV20) {
                            Vec3 n = pose.normal();
                            emitter.emitDisc(
                                    aux.posWorld().x, aux.posWorld().y, aux.posWorld().z,
                                    (float) n.x, (float) n.y, (float) n.z,
                                    (float) DefenseBarrierEntity.BARRIER_RADIUS, true, aux.radius(),
                                    SCRATCH_LIN_RGB[0], SCRATCH_LIN_RGB[1], SCRATCH_LIN_RGB[2], peak * 1.08f,
                                    false, aux.bloomWeight(), 115.0 + hitPulse * 55.0
                            );
                        } else {
                            emitter.emitPoint(
                                    aux.posWorld().x, aux.posWorld().y, aux.posWorld().z,
                                    aux.radius(), SCRATCH_LIN_RGB[0], SCRATCH_LIN_RGB[1], SCRATCH_LIN_RGB[2], peak,
                                    isDome ? 1.8f : 0.9f, false, aux.bloomWeight(),
                                    isDome ? (135.0 + hitPulse * 60.0) : (115.0 + hitPulse * 55.0)
                            );
                        }
                    }
                }
                continue;
            }

            if (entity instanceof com.frierenflight.zoltraakcinematic.entity.spiegel.MirrorRefractionEntity mirror && mirror.isAlive()) {
                if (barrierGlow <= 0.005f) continue;
                if (camPos == null) camPos = new Vec3(camX, camY, camZ);
                Vec3 mPos = mirror.getPosition(partialTick);
                double mDist = camPos.distanceTo(mPos);
                if (mDist < 72.0) {
                    float mFade = ZoltraakLightBufferPacker.worldDistanceFade(mDist, 72.0);
                    float flashBoost = mirror.getReflectFlashTicks() > 0 ? 1.55f : 1.0f;
                    float mMult = mFade * flashBoost * Mth.clamp(barrierGlow, 0.0f, 2.0f);
                    float mPeak = ZoltraakLightBufferPacker.linearizeHuePreserving(0.76f * mMult, 0.62f * mMult, 1.25f * mMult, SCRATCH_LIN_RGB);
                    if (mPeak > 1.0e-4f) {
                        emitter.emitPoint(
                                mPos.x, mPos.y, mPos.z,
                                8.5f * flashBoost,
                                SCRATCH_LIN_RGB[0], SCRATCH_LIN_RGB[1], SCRATCH_LIN_RGB[2], mPeak,
                                0.55f, false, 0.36f * mFade, ZoltraakLightBridge.PRIORITY_SPELL + 10.0
                        );
                    }
                }
                continue;
            }

            if (entity instanceof com.frierenflight.zoltraakcinematic.entity.spiegel.SpiegelCoreEntity spiegelCore
                    && (spiegelCore.isAlive() || spiegelCore.deathTime > 0)) {
                if (camPos == null) camPos = new Vec3(camX, camY, camZ);
                float bob = com.frierenflight.zoltraakcinematic.logic.SpiegelVisualMath.computeBobOffset(
                        (spiegelCore.tickCount + partialTick) / 20.0f,
                        com.frierenflight.zoltraakcinematic.logic.SpiegelVisualMath.computeShatter01(spiegelCore.deathTime, partialTick)
                );
                Vec3 cPos = spiegelCore.getPosition(partialTick).add(0.0, com.frierenflight.zoltraakcinematic.logic.SpiegelVisualMath.CRYSTAL_CENTER_Y + bob, 0.0);
                double cDist = camPos.distanceTo(cPos);
                if (cDist < 96.0) {
                    float cFade = ZoltraakLightBufferPacker.worldDistanceFade(cDist, 96.0);
                    com.frierenflight.zoltraakcinematic.logic.SpiegelVisualMath.SpiegelLightSample ls =
                            com.frierenflight.zoltraakcinematic.logic.SpiegelVisualMath.evalCoreLight(
                                    spiegelCore.isAlive(),
                                    spiegelCore.deathTime,
                                    partialTick,
                                    spiegelCore.isExposed(),
                                    spiegelCore.isBlindspotActive(),
                                    spiegelCore.getDeflectFlashTicks(),
                                    spiegelCore.getActiveCloneCount(),
                                    (spiegelCore.tickCount + partialTick) / 20.0f,
                                    qualGlow,
                                    cFade,
                                    ZoltraakLightBridge.PRIORITY_SPELL + 20.0
                            );
                    if (ls.active()) {
                        float cPeak = ZoltraakLightBufferPacker.linearizeHuePreserving(ls.r(), ls.g(), ls.b(), SCRATCH_LIN_RGB);
                        if (cPeak > 1.0e-4f) {
                            emitter.emitPoint(
                                    cPos.x, cPos.y, cPos.z,
                                    ls.radius(),
                                    SCRATCH_LIN_RGB[0], SCRATCH_LIN_RGB[1], SCRATCH_LIN_RGB[2], cPeak,
                                    ls.softRadius(), false, ls.bloomWeight(), ls.priority()
                            );
                            if (abiV20 && ls.emitRing()) {
                                float ringHuePeak = ZoltraakLightBufferPacker.linearizeHuePreserving(ls.ringR(), ls.ringG(), ls.ringB(), SCRATCH_LIN_RGB);
                                float ringRadiance = Math.min(18.0f, ringHuePeak * ls.ringIntensity());
                                if (ringRadiance > 1.0e-4f) {
                                    emitter.emitRing(
                                            cPos.x, cPos.y, cPos.z,
                                            ls.ringNx(), ls.ringNy(), ls.ringNz(),
                                            ls.ringOuterRadius(), ls.ringInnerRadius(), true, ls.ringMaxRadius(),
                                            SCRATCH_LIN_RGB[0], SCRATCH_LIN_RGB[1], SCRATCH_LIN_RGB[2], ringRadiance,
                                            false, ls.bloomWeight() * 0.85f, ls.ringPriority()
                                    );
                                }
                            }
                        }
                    }
                }
                continue;
            }

            if (entity instanceof QualBossEntity qual) {
                if (camPos == null) camPos = new Vec3(camX, camY, camZ);
                AuxPointLight aux = evalQualBossLight(qual, camPos, partialTick, qualGlow, true);
                if (aux != null) {
                    float peak = ZoltraakLightBufferPacker.linearizeHuePreserving(aux.r(), aux.g(), aux.b(), SCRATCH_LIN_RGB);
                    if (peak > 1.0e-4f) {
                        int bossPhase = qual.getPhase();
                        boolean cataclysmic = qual.isCataclysmicCharging()
                                || qual.getCastingState() == QualBossEntity.CAST_STATE_CATACLYSMIC;
                        int tpTicks = qual.getTeleportFlashTicks();
                        float tpBoost = tpTicks > 0 ? Mth.clamp((tpTicks - partialTick) / 12.0f, 0.0f, 1.0f) : 0.0f;
                        double qPriority = ZoltraakLightBridge.PRIORITY_BEAM
                                + (bossPhase >= 4 ? 60.0 : 0.0)
                                + (cataclysmic ? 80.0 : 0.0)
                                + tpBoost * 60.0;
                        emitter.emitPoint(
                                aux.posWorld().x, aux.posWorld().y, aux.posWorld().z,
                                aux.radius(), SCRATCH_LIN_RGB[0], SCRATCH_LIN_RGB[1], SCRATCH_LIN_RGB[2], peak,
                                0.95f, true, aux.bloomWeight(), qPriority
                        );

                        if (abiV20 && (cataclysmic || tpTicks > 0)) {
                            float qDistFactor = ZoltraakLightBufferPacker.worldDistanceFade(
                                    camPos.distanceTo(aux.posWorld()), 145.0);
                            float qGlowMult = qDistFactor * Mth.clamp(qualGlow, 0.0f, 2.0f);
                            Vec3 qualBase = qual.getPosition(partialTick);
                            if (qGlowMult > 0.001f && cataclysmic) {
                                float bodyYawRad = Mth.rotLerp(partialTick, qual.yBodyRotO, qual.yBodyRot) * Mth.DEG_TO_RAD;
                                float fx = -Mth.sin(bodyYawRad);
                                float fz = Mth.cos(bodyYawRad);
                                Vec3 vortexWorld = qualBase.add(fx * 1.35, 1.85, fz * 1.35);
                                float vPeak = ZoltraakLightBufferPacker.linearizeHuePreserving(1.12f, 0.24f, 1.32f, SCRATCH_LIN_RGB);
                                float vInten = Math.min(18.0f, 2.40f * qGlowMult * vPeak);
                                emitter.emitRing(
                                        vortexWorld.x, vortexWorld.y, vortexWorld.z,
                                        fx, 0.0f, fz,
                                        3.6f, 1.2f, true, 24.0f,
                                        SCRATCH_LIN_RGB[0], SCRATCH_LIN_RGB[1], SCRATCH_LIN_RGB[2], vInten,
                                        false, 0.65f * qDistFactor, 320.0
                                );
                            }
                            if (qGlowMult > 0.001f && tpTicks > 0) {
                                float tpProg = Mth.clamp(1.0f - Math.max(0.0f, (tpTicks - partialTick) / 12.0f), 0.0f, 1.0f);
                                float ringEnv = (1.0f - tpProg) * (1.0f - tpProg);
                                if (ringEnv > 0.015f) {
                                    float outerR = Math.max(0.6f, 5.2f * (1.0f - (float) Math.exp(-4.5 * tpProg)));
                                    float rPeak = ZoltraakLightBufferPacker.linearizeHuePreserving(1.05f, 0.30f, 1.32f, SCRATCH_LIN_RGB);
                                    float rInten = Math.min(18.0f, ringEnv * 2.80f * qGlowMult * rPeak);
                                    emitter.emitRing(
                                            qualBase.x, qualBase.y + 1.2, qualBase.z,
                                            0.0f, 1.0f, 0.0f,
                                            outerR, Math.max(0.2f, outerR * 0.62f), true, 18.0f + outerR,
                                            SCRATCH_LIN_RGB[0], SCRATCH_LIN_RGB[1], SCRATCH_LIN_RGB[2], rInten,
                                            false, 0.55f * ringEnv * qDistFactor, 290.0 * ringEnv
                                    );
                                }
                            }
                        }
                    }
                }
                continue;
            }

            if (entity instanceof ZoltraakBarrageProjectileEntity proj) {
                if (camPos == null) camPos = new Vec3(camX, camY, camZ);
                AuxPointLight impact = evalBarrageImpactLight(proj, camPos, partialTick, barrageGlow, true);
                if (impact != null) {
                    float peak = ZoltraakLightBufferPacker.linearizeHuePreserving(impact.r(), impact.g(), impact.b(), SCRATCH_LIN_RGB);
                    if (peak > 1.0e-4f) {
                        emitter.emitPoint(
                                impact.posWorld().x, impact.posWorld().y, impact.posWorld().z,
                                impact.radius(), SCRATCH_LIN_RGB[0], SCRATCH_LIN_RGB[1], SCRATCH_LIN_RGB[2], peak,
                                0.45f, false, impact.bloomWeight(), ZoltraakLightBridge.PRIORITY_EFFECT + 5.0
                        );
                    }
                }
                AuxSegLight seg = evalBarrageSegmentLight(proj, camPos, partialTick, barrageGlow, true);
                if (seg != null) {
                    float peak = ZoltraakLightBufferPacker.linearizeHuePreserving(seg.r(), seg.g(), seg.b(), SCRATCH_LIN_RGB);
                    if (peak > 1.0e-4f) {
                        float impactDt = proj.impact() ? Math.max(0.0f, proj.rawAge(partialTick) - proj.impactAge()) : -1.0f;
                        float visualFade = SpellMath.computeBarrageVisualFade(proj.impact(), impactDt, proj.guidedFade(partialTick));
                        emitter.emitCapsule(
                                seg.startWorld().x, seg.startWorld().y, seg.startWorld().z,
                                seg.endWorld().x, seg.endWorld().y, seg.endWorld().z,
                                seg.radius(), 0.18f,
                                SCRATCH_LIN_RGB[0], SCRATCH_LIN_RGB[1], SCRATCH_LIN_RGB[2], peak,
                                seg.dark(), false, seg.bloomWeight(),
                                (ZoltraakLightBridge.PRIORITY_EFFECT + 15.0) * Mth.clamp(visualFade, 0.5f, 1.2f)
                        );
                    }
                }
            }
        }

        // 2. Active 24-Circle Barrage Casting Arrays (ABI v2.0 oriented RING -> v1.x POINT fallback)
        if (barrageGlow > 0.005f) {
            List<ZoltraakBarrageArrayRenderer.ActiveArrayLight> arrays =
                    ZoltraakBarrageArrayRenderer.getActiveArrayLights(mc, partialTick);
            if (!arrays.isEmpty() && camPos == null) camPos = new Vec3(camX, camY, camZ);
            for (int i = 0; i < arrays.size(); i++) {
                ZoltraakBarrageArrayRenderer.ActiveArrayLight arr = arrays.get(i);
                AuxPointLight aux = evalBarrageArrayLight(arr, camPos, barrageGlow, true);
                if (aux != null) {
                    float peak = ZoltraakLightBufferPacker.linearizeHuePreserving(aux.r(), aux.g(), aux.b(), SCRATCH_LIN_RGB);
                    if (peak > 1.0e-4f) {
                        double aPriority = 145.0 * Mth.clamp(arr.power(), 0.5f, 1.4f);
                        if (abiV20) {
                            Vec3 n = arr.normal();
                            float fs = Math.max(0.5f, arr.formScale());
                            emitter.emitRing(
                                    aux.posWorld().x, aux.posWorld().y, aux.posWorld().z,
                                    (float) n.x, (float) n.y, (float) n.z,
                                    Math.max(2.2f, 4.6f * fs), Math.max(0.8f, 1.8f * fs),
                                    true, aux.radius(),
                                    SCRATCH_LIN_RGB[0], SCRATCH_LIN_RGB[1], SCRATCH_LIN_RGB[2], peak * 1.10f,
                                    false, aux.bloomWeight(), aPriority
                            );
                        } else {
                            emitter.emitPoint(
                                    aux.posWorld().x, aux.posWorld().y, aux.posWorld().z,
                                    aux.radius(), SCRATCH_LIN_RGB[0], SCRATCH_LIN_RGB[1], SCRATCH_LIN_RGB[2], peak,
                                    1.6f, false, aux.bloomWeight(), aPriority
                            );
                        }
                    }
                }
            }
        }

        // 3. Qual Sealing Stone Unsealing Rituals (Ground RING + 28m Skyward Fire Pillar CAPSULE)
        if (qualGlow > 0.005f) {
            List<QualSealingStoneRenderer.ActiveSealLight> seals = QualSealingStoneRenderer.getActiveSealLights(partialTick);
            if (!seals.isEmpty() && camPos == null) camPos = new Vec3(camX, camY, camZ);
            for (int i = 0; i < seals.size(); i++) {
                QualSealingStoneRenderer.ActiveSealLight seal = seals.get(i);
                float progress = Mth.clamp(seal.progress(), 0.0f, 1.0f);
                AuxPointLight ground = evalSealGroundLight(seal, camPos, qualGlow, true);
                if (ground != null) {
                    float peak = ZoltraakLightBufferPacker.linearizeHuePreserving(ground.r(), ground.g(), ground.b(), SCRATCH_LIN_RGB);
                    if (peak > 1.0e-4f) {
                        float circPow = Mth.clamp(progress * 3.5f, 0.0f, 1.0f) * (0.78f + 0.45f * progress);
                        double gPriority = 155.0 * Mth.clamp(circPow, 0.5f, 1.4f);
                        if (abiV20) {
                            float outerR = Math.max(0.35f, Math.min(progress * 4.0f, 1.0f) * 1.65f);
                            emitter.emitRing(
                                    ground.posWorld().x, ground.posWorld().y, ground.posWorld().z,
                                    0.0f, 1.0f, 0.0f,
                                    outerR, outerR * 0.52f, true, ground.radius(),
                                    SCRATCH_LIN_RGB[0], SCRATCH_LIN_RGB[1], SCRATCH_LIN_RGB[2], peak * 1.12f,
                                    false, ground.bloomWeight(), gPriority
                            );
                        } else {
                            emitter.emitPoint(
                                    ground.posWorld().x, ground.posWorld().y, ground.posWorld().z,
                                    ground.radius(), SCRATCH_LIN_RGB[0], SCRATCH_LIN_RGB[1], SCRATCH_LIN_RGB[2], peak,
                                    1.1f, false, ground.bloomWeight(), gPriority
                            );
                        }
                    }
                }
                AuxSegLight pillar = evalSealPillarLight(seal, camPos, qualGlow, true);
                if (pillar != null) {
                    float peak = ZoltraakLightBufferPacker.linearizeHuePreserving(pillar.r(), pillar.g(), pillar.b(), SCRATCH_LIN_RGB);
                    if (peak > 1.0e-4f) {
                        float beamProg = Mth.clamp((progress - 0.60f) / 0.35f, 0.0f, 1.0f);
                        emitter.emitCapsule(
                                pillar.startWorld().x, pillar.startWorld().y, pillar.startWorld().z,
                                pillar.endWorld().x, pillar.endWorld().y, pillar.endWorld().z,
                                pillar.radius(), 0.75f,
                                SCRATCH_LIN_RGB[0], SCRATCH_LIN_RGB[1], SCRATCH_LIN_RGB[2], peak,
                                false, true, pillar.bloomWeight(),
                                260.0 * Mth.clamp(beamProg, 0.5f, 1.3f)
                        );
                    }
                }
            }
        }

        // 3b. Spiegel Pedestal 3.0s Awakening Rituals (Water-Mirror RING + Rising Amethyst CAPSULE)
        if (qualGlow > 0.005f) {
            List<SpiegelPedestalRenderer.ActiveAwakenLight> awakenings = SpiegelPedestalRenderer.getActiveAwakenLights();
            if (!awakenings.isEmpty() && camPos == null) camPos = new Vec3(camX, camY, camZ);
            for (int i = 0; i < awakenings.size(); i++) {
                SpiegelPedestalRenderer.ActiveAwakenLight aw = awakenings.get(i);
                float p = Mth.clamp(aw.progress(), 0.0f, 1.0f);
                double dist = camPos.distanceTo(aw.centerWorld());
                if (dist >= 96.0) continue;
                float fade = ZoltraakLightBufferPacker.worldDistanceFade(dist, 96.0) * Mth.clamp(qualGlow, 0.0f, 2.0f);
                float peak = ZoltraakLightBufferPacker.linearizeHuePreserving(0.74f * fade, 0.88f * fade, 1.28f * fade, SCRATCH_LIN_RGB);
                if (peak <= 1.0e-4f) continue;
                if (abiV20) {
                    float outerR = 0.65f + 1.50f * p;
                    emitter.emitRing(
                            aw.centerWorld().x, aw.centerWorld().y, aw.centerWorld().z,
                            0.0f, 1.0f, 0.0f,
                            outerR, outerR * 0.55f, true, 16.0f,
                            SCRATCH_LIN_RGB[0], SCRATCH_LIN_RGB[1], SCRATCH_LIN_RGB[2], peak * (0.85f + 0.55f * p),
                            false, 0.48f * fade, ZoltraakLightBridge.PRIORITY_SPELL + 25.0
                    );
                } else {
                    emitter.emitPoint(
                            aw.centerWorld().x, aw.centerWorld().y, aw.centerWorld().z,
                            16.0f, SCRATCH_LIN_RGB[0], SCRATCH_LIN_RGB[1], SCRATCH_LIN_RGB[2], peak,
                            0.9f, false, 0.48f * fade, ZoltraakLightBridge.PRIORITY_SPELL + 25.0
                    );
                }
                emitter.emitCapsule(
                        aw.centerWorld().x, aw.centerWorld().y, aw.centerWorld().z,
                        aw.centerWorld().x, aw.centerWorld().y + 0.6 + 2.6 * p, aw.centerWorld().z,
                        12.0f, 0.25f,
                        SCRATCH_LIN_RGB[0], SCRATCH_LIN_RGB[1], SCRATCH_LIN_RGB[2], peak * 0.95f,
                        false, false, 0.42f * fade, ZoltraakLightBridge.PRIORITY_SPELL + 20.0
                );
            }
        }

        // 4. Gargantua Aiming/Casting Preview (Ground Holographic Disk RING + Vertical Laser CAPSULE + Epicenter RING)
        //    + Active Black Holes (Height/Radius-Compensated Core POINT + Tilted Accretion RING)
        if (gargGlow > 0.005f) {
            float clampedGargGlow = Mth.clamp(gargGlow, 0.0f, 2.0f);
            GargantuaPreviewRenderer.ActiveCastingLight gargCast = GargantuaPreviewRenderer.getActiveCastingLight();
            if (gargCast != null && gargCast.fade() > 0.01f) {
                if (camPos == null) camPos = new Vec3(camX, camY, camZ);
                float prog = gargCast.progress();
                float pFade = gargCast.fade();
                boolean casting = gargCast.casting();
                float modeScale = casting ? (0.85f + 0.80f * prog) : 0.42f;
                float basePower = modeScale * pFade;

                // 4a. Ground Holographic Keplerian Accretion Disk Reticle (always grounded right above terrain!)
                Vec3 groundPos = gargCast.groundWorld().add(0.0, 0.28, 0.0);
                float gDistFactor = ZoltraakLightBufferPacker.worldDistanceFade(camPos.distanceTo(groundPos), 140.0);
                if (gDistFactor > 0.001f) {
                    float gdPeak = ZoltraakLightBufferPacker.linearizeHuePreserving(1.36f, 0.84f, 0.26f, SCRATCH_LIN_RGB);
                    float gdInten = Math.min(16.0f, basePower * 1.35f * gDistFactor * clampedGargGlow * gdPeak);
                    float gdMaxR = 18.0f + 8.0f * prog;
                    double gdPriority = (casting ? 145.0 : 85.0) * pFade;
                    if (abiV20) {
                        float outerR = 2.8f + 0.6f * prog;
                        emitter.emitRing(
                                groundPos.x, groundPos.y, groundPos.z,
                                0.0f, 1.0f, 0.0f,
                                outerR, outerR * 0.42f, true, gdMaxR,
                                SCRATCH_LIN_RGB[0], SCRATCH_LIN_RGB[1], SCRATCH_LIN_RGB[2], gdInten,
                                false, (0.38f + 0.28f * prog) * pFade * gDistFactor, gdPriority
                        );
                    } else {
                        emitter.emitPoint(
                                groundPos.x, groundPos.y, groundPos.z,
                                gdMaxR, SCRATCH_LIN_RGB[0], SCRATCH_LIN_RGB[1], SCRATCH_LIN_RGB[2], gdInten,
                                1.2f, false, (0.38f + 0.28f * prog) * pFade * gDistFactor, gdPriority
                        );
                    }
                }

                // 4b. Vertical Golden Landing Beam connecting ground disk up to the singularity epicenter
                Vec3 beamStart = gargCast.groundWorld().add(0.0, 0.20, 0.0);
                Vec3 beamEnd = gargCast.targetWorld();
                if (beamEnd.y - beamStart.y > 1.6) {
                    float bDistFactor = ZoltraakLightBufferPacker.worldDistanceFade(
                            segmentDistance(camPos, beamStart, beamEnd), 150.0);
                    if (bDistFactor > 0.001f) {
                        float vbPeak = ZoltraakLightBufferPacker.linearizeHuePreserving(1.40f, 0.92f, 0.36f, SCRATCH_LIN_RGB);
                        float vbInten = Math.min(14.0f, basePower * 0.95f * bDistFactor * clampedGargGlow * vbPeak);
                        emitter.emitCapsule(
                                beamStart.x, beamStart.y, beamStart.z,
                                beamEnd.x, beamEnd.y, beamEnd.z,
                                12.0f + 6.0f * prog, 0.28f,
                                SCRATCH_LIN_RGB[0], SCRATCH_LIN_RGB[1], SCRATCH_LIN_RGB[2], vbInten,
                                false, false, (0.32f + 0.28f * prog) * pFade * bDistFactor,
                                (casting ? 135.0 : 75.0) * pFade
                        );
                    }
                }

                // 4c. Airborne Kerr Metric Sphere & Focal Ring at targetWorld
                if (casting || pFade > 0.25f) {
                    float aDistFactor = ZoltraakLightBufferPacker.worldDistanceFade(camPos.distanceTo(beamEnd), 165.0);
                    if (aDistFactor > 0.001f) {
                        float aPeak = ZoltraakLightBufferPacker.linearizeHuePreserving(1.32f, 0.80f, 0.30f, SCRATCH_LIN_RGB);
                        float aInten = Math.min(18.0f, basePower * 1.45f * aDistFactor * clampedGargGlow * aPeak);
                        float aMaxR = 20.0f + 12.0f * prog;
                        double aPriority = (casting ? 140.0 : 70.0) * pFade;
                        if (abiV20) {
                            Vec3 axis = gargCast.spinAxis();
                            float outerR = 1.4f + 2.6f * prog;
                            emitter.emitRing(
                                    beamEnd.x, beamEnd.y, beamEnd.z,
                                    (float) axis.x, (float) axis.y, (float) axis.z,
                                    outerR, outerR * 0.45f, true, aMaxR,
                                    SCRATCH_LIN_RGB[0], SCRATCH_LIN_RGB[1], SCRATCH_LIN_RGB[2], aInten,
                                    false, (0.42f + 0.32f * prog) * pFade * aDistFactor, aPriority
                            );
                        } else {
                            emitter.emitPoint(
                                    beamEnd.x, beamEnd.y, beamEnd.z,
                                    aMaxR, SCRATCH_LIN_RGB[0], SCRATCH_LIN_RGB[1], SCRATCH_LIN_RGB[2], aInten,
                                    1.4f, false, (0.42f + 0.32f * prog) * pFade * aDistFactor, aPriority
                            );
                        }
                    }
                }
            }

            List<GargantuaEntity> holes = GargantuaPostProcessor.getActiveClientEntities(mc);
            if (!holes.isEmpty() && camPos == null) camPos = new Vec3(camX, camY, camZ);
            for (int i = 0; i < holes.size(); i++) {
                GargantuaEntity hole = holes.get(i);
                if (hole == null || hole.isRemoved()) continue;
                float rg = hole.gravitationalRadius(partialTick);
                float opened = hole.opened(partialTick);
                float brightness = hole.brightness(partialTick);
                if (rg < 0.01f || opened <= 0.001f || brightness <= 0.0f) continue;

                boolean blasting = hole.isBlasting(partialTick);
                float blastProg = blasting ? hole.blastProgress(partialTick) : 0.0f;
                float crit = hole.criticality(partialTick);
                // Keep effective scale radius at full GRAVITATIONAL_RADIUS during criticality pinch & supernova blast
                float effectiveRg = (crit > 0.01f || blasting)
                        ? Math.max(rg, GargantuaEntity.GRAVITATIONAL_RADIUS)
                        : rg;

                Vec3 center = hole.centre(partialTick);
                double dist = camPos.distanceTo(center);
                float maxR = Math.min(512.0f, Math.max(48.0f, effectiveRg * 30.0f));
                double maxDist = maxR * 3.5;
                float farFade = ZoltraakLightBufferPacker.worldDistanceFade(dist, maxDist);
                if (farFade <= 0.001f) continue;

                float blastEnv = blasting ? (float) Math.exp(-blastProg * 3.6) * 2.1f : (0.75f + 0.85f * crit);
                float effInt = brightness * opened * blastEnv * farFade * clampedGargGlow;
                if (effInt <= 0.01f) continue;

                float hotMix = blasting ? Mth.clamp(1.0f - blastProg * 2.2f, 0.0f, 1.0f) : crit * 0.35f;
                float gPeak = ZoltraakLightBufferPacker.linearizeHuePreserving(
                        Mth.lerp(hotMix, 1.32f, 1.55f),
                        Mth.lerp(hotMix, 0.72f, 1.24f),
                        Mth.lerp(hotMix, 0.28f, 1.15f),
                        SCRATCH_LIN_RGB
                );
                boolean emitAccretionRing = abiV20 && !blasting && rg >= 0.05f;
                float coreInten = computeGargantuaCoreIntensity(effInt, effectiveRg, emitAccretionRing, gPeak);
                float coreSoftR = Math.min(12.0f, Math.max(1.5f, rg * 1.8f));
                double corePriority = blasting ? 450.0 : (380.0 + crit * 50.0);
                emitter.emitPoint(
                        center.x, center.y, center.z,
                        maxR, SCRATCH_LIN_RGB[0], SCRATCH_LIN_RGB[1], SCRATCH_LIN_RGB[2], coreInten,
                        coreSoftR, true,
                        0.95f * opened * farFade, corePriority
                );

                // Relativistic tilted accretion ring plane (casts dramatic ring reflection on lakes & glass!)
                if (emitAccretionRing) {
                    Vec3 axis = hole.spinAxis();
                    if (axis == null || axis.lengthSqr() < 1.0e-6) {
                        axis = new Vec3(0.0, 1.0, 0.0);
                    }
                    float outerR = Math.max(2.2f, rg * 5.2f);
                    float innerR = Math.max(0.8f, rg * 1.6f);
                    float ringInten = computeGargantuaRingIntensity(effInt, effectiveRg, gPeak);
                    emitter.emitRing(
                            center.x, center.y, center.z,
                            (float) axis.x, (float) axis.y, (float) axis.z,
                            outerR, innerR, true, Math.min(512.0f, maxR * 0.92f),
                            SCRATCH_LIN_RGB[0], SCRATCH_LIN_RGB[1], SCRATCH_LIN_RGB[2], ringInten,
                            false, 0.45f * opened * farFade, 300.0
                    );
                }
            }
        }

        // 5. Explosion Magic (Caster Charge Circles & Staff Orb + Height-Compensated Sky Vortex RING/SPOT + Strike Beams + Fireball)
        if (expGlow > 0.005f) {
            float domeScale = ZoltraakCinematicClientConfig.getExplosionDomeScale();
            float clampedExpGlow = Mth.clamp(expGlow, 0.0f, 2.0f);
            List<ExplosionPostProcessor.ExplosionLightInfo> exps =
                    ExplosionPostProcessor.resolveActiveEntityLightInfos(mc, partialTick, domeScale);
            List<ExplosionChargeRenderer.ChargeBridgeLight> charges =
                    ExplosionChargeRenderer.getAllActiveBridgeLights(mc, partialTick);
            if ((!exps.isEmpty() || !charges.isEmpty()) && camPos == null) {
                camPos = new Vec3(camX, camY, camZ);
            }

            // 5a. Active Channeling & Release Outro Lights (Caster Ground/Overhead RINGs, Staff Orb POINT, Target Sky Vortex)
            for (int cIdx = 0; cIdx < charges.size(); cIdx++) {
                ExplosionChargeRenderer.ChargeBridgeLight charge = charges.get(cIdx);
                if (charge == null || charge.fade() <= 0.008f) continue;

                float p = charge.progress();
                float fade = charge.fade();
                boolean releasing = charge.releasing();
                boolean firedRelease = charge.firedRelease();
                float op = charge.outroProgress();
                double baseRadius = charge.radius();

                // Caster-side lights evaluated against distance to caster (not the distant target!)
                double casterDist = camPos.distanceTo(charge.casterWorld());
                double casterMaxDist = Math.max(96.0, baseRadius * 4.5);
                float casterDistFactor = ZoltraakLightBufferPacker.worldDistanceFade(casterDist, casterMaxDist);
                if (casterDistFactor > 0.001f) {
                    float casterGlow = casterDistFactor * clampedExpGlow;
                    float openMix = (!releasing && p < 0.24f) ? (1.0f - smooth01(p / 0.24f)) : 0.0f;
                    float openFlash = (!releasing && p < 0.28f) ? (float) Math.exp(-(p / 0.28f) * 2.6) : 0.0f;
                    float overloadPulse = (!releasing && p > 0.72f)
                            ? (float) Math.sin(((p - 0.72f) / 0.28f) * Math.PI)
                            : 0.0f;
                    float releasePulse = (firedRelease && op < 0.45f)
                            ? (1.0f - smooth01(op / 0.45f)) * 0.45f
                            : 0.0f;

                    // Caster Ground Crimson-Gold Swirling Magic Circle (RING in ABI v2.0, POINT fallback in v1.x)
                    float groundExpand = releasing
                            ? (1.0f + (firedRelease ? 0.16f : 0.08f) * smooth01(op / 0.72f))
                            : 1.0f;
                    float groundR = (3.2f + 4.4f * smooth01(p / 0.42f)) * groundExpand;
                    float hotBoost = Math.min(1.0f, overloadPulse * 0.65f + releasePulse);
                    float gPeak = ZoltraakLightBufferPacker.linearizeHuePreserving(
                            Mth.lerp(openMix, Mth.lerp(hotBoost, 1.34f, 1.48f), 1.22f),
                            Mth.lerp(openMix, Mth.lerp(hotBoost, 0.44f, 0.68f), 0.30f),
                            Mth.lerp(openMix, Mth.lerp(hotBoost, 0.09f, 0.16f), 0.92f),
                            SCRATCH_LIN_RGB
                    );
                    float gInten = Math.min(24.0f,
                            (0.85f + 0.85f * p + 0.25f * openMix + 0.35f * releasePulse) * fade * casterGlow * gPeak);
                    Vec3 groundPos = charge.casterWorld().add(0.0, 0.35, 0.0);
                    float groundMaxR = 24.0f + 10.0f * p;
                    if (abiV20) {
                        float outerR = Mth.clamp(groundR, 2.8f, 8.8f);
                        emitter.emitRing(
                                groundPos.x, groundPos.y, groundPos.z,
                                0.0f, 1.0f, 0.0f,
                                outerR, outerR * 0.48f, true, groundMaxR,
                                SCRATCH_LIN_RGB[0], SCRATCH_LIN_RGB[1], SCRATCH_LIN_RGB[2], gInten,
                                false, 0.45f * fade * casterDistFactor, 175.0 * fade
                        );
                    } else {
                        emitter.emitPoint(
                                groundPos.x, groundPos.y, groundPos.z,
                                groundMaxR, SCRATCH_LIN_RGB[0], SCRATCH_LIN_RGB[1], SCRATCH_LIN_RGB[2], gInten,
                                1.6f, false, 0.45f * fade * casterDistFactor, 175.0 * fade
                        );
                    }

                    // Caster Staff Orb + Opening Magenta Flash (POINT with 3D voxel shadows)
                    float orbFade = releasing
                            ? (1.0f - smooth01(op / (firedRelease ? 0.34f : 0.55f)))
                            : fade;
                    if (orbFade > 0.015f) {
                        float staffMagenta = Math.min(1.0f, openFlash * 1.15f + openMix * 0.45f);
                        float sPeak = ZoltraakLightBufferPacker.linearizeHuePreserving(
                                Mth.lerp(staffMagenta, 1.42f, 1.40f),
                                Mth.lerp(staffMagenta, 0.62f, 0.36f),
                                Mth.lerp(staffMagenta, 0.16f, 1.12f),
                                SCRATCH_LIN_RGB
                        );
                        float sInten = Math.min(24.0f,
                                (0.62f + 0.68f * p + 0.90f * openFlash + 0.35f * overloadPulse) * orbFade * casterGlow * sPeak);
                        emitter.emitPoint(
                                charge.staffWorld().x, charge.staffWorld().y, charge.staffWorld().z,
                                18.0f + 8.0f * p,
                                SCRATCH_LIN_RGB[0], SCRATCH_LIN_RGB[1], SCRATCH_LIN_RGB[2], sInten,
                                0.75f, true, (0.55f + 0.30f * openFlash) * orbFade * casterDistFactor,
                                185.0 * orbFade
                        );
                    }

                    // Two Caster Overhead Crimson Magic Rings (combined ABI v2.0 RING at +4.4..+6.2m)
                    if (abiV20 && p > 0.10f) {
                        float ohReveal = smooth01((p - 0.10f) / 0.18f);
                        float ohTier2 = smooth01((p - 0.20f) / 0.20f);
                        double ohY = 4.6 + 1.4 * ohTier2 + (releasing ? 0.8 * op : 0.0);
                        float ohOuterR = (2.5f + 1.5f * ohTier2) * (releasing ? (1.0f + 0.12f * op) : 1.0f);
                        float ohPeak = ZoltraakLightBufferPacker.linearizeHuePreserving(1.32f, 0.42f, 0.09f, SCRATCH_LIN_RGB);
                        float ohInten = Math.min(18.0f, (0.68f + 0.72f * p) * ohReveal * fade * casterGlow * ohPeak);
                        emitter.emitRing(
                                charge.casterWorld().x, charge.casterWorld().y + ohY, charge.casterWorld().z,
                                0.0f, -1.0f, 0.0f,
                                ohOuterR, ohOuterR * 0.50f, true, 26.0f,
                                SCRATCH_LIN_RGB[0], SCRATCH_LIN_RGB[1], SCRATCH_LIN_RGB[2], ohInten,
                                false, 0.35f * ohReveal * fade * casterDistFactor, 155.0 * ohReveal * fade
                        );
                    }
                }

                // Target Sky Vortex Magic Circles during channeling (starts at p > 0.12 matching ExplosionChargeRenderer)
                // Deduplicated once ExplosionMagicEntity arrives at targetWorld so handoff has zero pop or double-brightening.
                boolean skyHandedOff = firedRelease && op >= 0.16f;
                if (!skyHandedOff && p > 0.12f) {
                    boolean overlapsEntity = false;
                    for (int eIdx = 0; eIdx < exps.size(); eIdx++) {
                        ExplosionPostProcessor.ExplosionLightInfo exp = exps.get(eIdx);
                        if (exp != null && exp.blastWorld().distanceToSqr(charge.targetWorld()) < 16.0) {
                            overlapsEntity = true;
                            break;
                        }
                    }
                    if (!overlapsEntity) {
                        float visualR = (float) (baseRadius * domeScale);
                        double targetDist = camPos.distanceTo(charge.targetWorld());
                        double targetMaxDist = Math.max(160.0, visualR * 7.5);
                        float targetDistFactor = ZoltraakLightBufferPacker.worldDistanceFade(targetDist, targetMaxDist);
                        if (targetDistFactor > 0.001f) {
                            float skyReveal = smooth01((p - 0.12f) / 0.26f);
                            float skyFade = firedRelease ? 1.0f : fade;
                            float skyActivity = skyReveal * (0.45f + 0.55f * p) * skyFade;
                            float hotMix = smooth01((p - 0.54f) / 0.46f) * 0.35f;
                            emitExplosionSkyVortexLights(
                                    emitter, abiV20, charge.targetWorld(), baseRadius, visualR,
                                    skyActivity, targetDistFactor, targetDistFactor * clampedExpGlow, hotMix
                            );
                        }
                    }
                }
            }

            // 5b. Active Detonation Entities (Sky Vortex RING/SPOT, Stage 1 Diagonal Strike, Stage 3 Sky Pillar, Stage 4 Fireball)
            for (int eIdx = 0; eIdx < exps.size(); eIdx++) {
                ExplosionPostProcessor.ExplosionLightInfo exp = exps.get(eIdx);
                if (exp == null) continue;
                float visualR = exp.visualRadius();
                double baseRadius = exp.baseRadius();
                double dist = camPos.distanceTo(exp.blastWorld());
                double maxDist = Math.max(160.0, visualR * 7.5);
                float distFactor = ZoltraakLightBufferPacker.worldDistanceFade(dist, maxDist);
                if (distFactor <= 0.001f) continue;
                float glowMult = distFactor * clampedExpGlow;
                float t = exp.normTime();

                // Overhead 8-Ring Sky Vortex RING + Downward Sky Beacon SPOT (t = 0..50, Stage 2 apex flare boost at t = 6.2..22)
                if (t >= 0.0f && t < 50.0f) {
                    float skyPillarFade = (1.0f - smooth01((t - 26.0f) / 24.0f)) * 0.95f;
                    float flareBoost = (t >= 6.2f && t < 22.0f)
                            ? (float) Math.sin(((t - 6.2f) / 15.8f) * Math.PI) * 0.35f
                            : 0.0f;
                    float skyActivity = skyPillarFade + flareBoost;
                    float hotMix = Mth.clamp(0.32f + flareBoost * 1.45f, 0.0f, 0.88f);
                    emitExplosionSkyVortexLights(
                            emitter, abiV20, exp.blastWorld(), baseRadius, visualR,
                            skyActivity, distFactor, glowMult, hotMix
                    );
                }

                // Stage 1 Diagonal Golden Ascent Strike Beam (t = 0..14.5) + Launch Muzzle Burst (t = 0..16.0)
                if (exp.startWorld() != null && t >= 0.0f && t < 16.0f
                        && exp.startWorld().distanceToSqr(exp.skyApexWorld()) > 16.0) {
                    if (t < 14.5f) {
                        float diagFade = 1.0f - smooth01((t - 8.5f) / 6.0f);
                        if (diagFade > 0.015f) {
                            float diagReach = Mth.clamp(t / 6.8f, 0.08f, 1.0f);
                            Vec3 diagHead = exp.startWorld().lerp(exp.skyApexWorld(), diagReach);
                            float dPeak = ZoltraakLightBufferPacker.linearizeHuePreserving(1.45f, 0.72f, 0.18f, SCRATCH_LIN_RGB);
                            emitter.emitCapsule(
                                    exp.startWorld().x, exp.startWorld().y, exp.startWorld().z,
                                    diagHead.x, diagHead.y, diagHead.z,
                                    Math.max(24.0f, visualR * 1.4f), 0.95f,
                                    SCRATCH_LIN_RGB[0], SCRATCH_LIN_RGB[1], SCRATCH_LIN_RGB[2],
                                    Math.min(28.0f, diagFade * 2.25f * glowMult * dPeak),
                                    false, true, 0.85f * diagFade * distFactor,
                                    310.0 * Mth.clamp(diagFade, 0.4f, 1.2f)
                            );
                        }
                    }
                    double startDist = camPos.distanceTo(exp.startWorld());
                    float startDistFactor = ZoltraakLightBufferPacker.worldDistanceFade(startDist, Math.max(120.0, visualR * 5.0));
                    if (startDistFactor > 0.001f) {
                        float mFade = (float) Math.exp(-t * 0.16) * (1.0f - smooth01((t - 9.0f) / 7.0f));
                        if (mFade > 0.015f) {
                            float mPeak = ZoltraakLightBufferPacker.linearizeHuePreserving(1.52f, 0.84f, 0.24f, SCRATCH_LIN_RGB);
                            emitter.emitPoint(
                                    exp.startWorld().x, exp.startWorld().y, exp.startWorld().z,
                                    22.0f, SCRATCH_LIN_RGB[0], SCRATCH_LIN_RGB[1], SCRATCH_LIN_RGB[2],
                                    Math.min(24.0f, mFade * 2.10f * startDistFactor * clampedExpGlow * mPeak),
                                    0.90f, true, 0.70f * mFade * startDistFactor,
                                    260.0 * Mth.clamp(mFade, 0.4f, 1.2f)
                            );
                        }
                    }
                }

                // Stage 3 Vertical Heavens Pillar Descent (t = 15.0..50.0, synced 1:1 with ExplosionMagicRenderer)
                if (t >= 15.0f && t < 50.0f) {
                    float pillarEnv = smooth01((t - 15.0f) / 1.8f)
                            * (1.0f - smooth01((t - 26.0f) / 24.0f));
                    if (pillarEnv > 0.02f) {
                        float strikeReach = Mth.clamp((t - 15.0f) / 4.2f, 0.08f, 1.0f);
                        Vec3 headPos = exp.skyApexWorld().lerp(exp.blastWorld(), strikeReach);
                        float pPeak = ZoltraakLightBufferPacker.linearizeHuePreserving(1.46f, 0.66f, 0.18f, SCRATCH_LIN_RGB);
                        emitter.emitCapsule(
                                exp.skyApexWorld().x, exp.skyApexWorld().y, exp.skyApexWorld().z,
                                headPos.x, headPos.y, headPos.z,
                                Math.max(32.0f, visualR * 2.6f),
                                Math.max(1.2f, visualR * 0.14f),
                                SCRATCH_LIN_RGB[0], SCRATCH_LIN_RGB[1], SCRATCH_LIN_RGB[2],
                                Math.min(28.0f, pillarEnv * 2.10f * glowMult * pPeak),
                                false, true, 0.92f * pillarEnv * distFactor,
                                360.0 * Mth.clamp(pillarEnv, 0.5f, 1.3f)
                        );
                    }
                }

                // Stage 4 Pre-Detonation "Ma" Vacuum Implosion Singularity & Sunburst Fireball Detonation
                if (t >= 18.8f && exp.blastProgress() < 0.96f) {
                    float bp = exp.blastProgress();
                    float liftFrac = bp >= 0.0f ? (0.36f + 0.28f * bp) : 0.06f;
                    Vec3 firePos = exp.blastWorld().add(0.0, Math.max(1.4, visualR * liftFrac), 0.0);
                    float implosionScale = bp < 0.0f
                            ? com.frierenflight.zoltraakcinematic.logic.SpellMath.computeExplosionImplosionCoreScale(t)
                            : 0.0f;
                    float implodePinch = bp < 0.0f ? Mth.clamp((t - 21.2f) / 6.4f, 0.0f, 1.0f) : 0.0f;
                    float fireEnv = bp >= 0.0f
                            ? (1.0f - smooth01((bp - 0.12f) / 0.84f)) * (1.0f + 0.95f * (float) Math.exp(-bp * 5.5))
                            : smooth01((t - 18.8f) / 9.2f) * (0.85f + 0.55f * implodePinch);
                    if (fireEnv > 0.01f) {
                        float hotMix = bp >= 0.0f ? (float) Math.exp(-bp * 6.5) : Mth.lerp(implodePinch, 0.45f, 0.94f);
                        float fPeak = ZoltraakLightBufferPacker.linearizeHuePreserving(
                                Mth.lerp(hotMix, 1.38f, 1.65f),
                                Mth.lerp(hotMix, 0.46f, 1.18f),
                                Mth.lerp(hotMix, 0.10f, 0.62f),
                                SCRATCH_LIN_RGB
                        );
                        float fireInten = computeExplosionFireballIntensity(fireEnv, visualR, glowMult, fPeak);
                        float softRad = bp >= 0.0f
                                ? Math.min(18.0f, Math.max(2.2f, visualR * 0.42f))
                                : Mth.clamp(visualR * Math.max(0.09f, implosionScale * 0.65f), 1.35f, 9.0f);
                        emitter.emitPoint(
                                firePos.x, firePos.y, firePos.z,
                                Math.min(512.0f, Math.max(110.0f, visualR * 5.8f)),
                                SCRATCH_LIN_RGB[0], SCRATCH_LIN_RGB[1], SCRATCH_LIN_RGB[2],
                                fireInten,
                                softRad, true,
                                Math.min(1.5f, fireEnv) * distFactor,
                                420.0 * Mth.clamp(fireEnv, 0.5f, 1.5f)
                        );
                    }
                }
            }
        }
    }

    /**
     * Compensates Gargantua's large softRadius (rg * 1.8 = 7.2m) so terrain under the 54-block
     * accretion disk and within the 32-block supernova blast radius clears ALB_LUM_CUTOFF (0.0015)
     * while staying strictly below ALB's 32.0 intensity cap.
     */
    public static float computeGargantuaCoreIntensity(
            float effInt, float effectiveRg, boolean splitWithRing, float colorPeak
    ) {
        if (effInt <= 0.0f || colorPeak <= 0.0f) return 0.0f;
        float scaleComp = Mth.clamp((effectiveRg * effectiveRg) / 2.2f, 1.4f, 9.5f);
        float splitScale = splitWithRing ? 0.72f : 1.0f;
        return Mth.clamp(effInt * scaleComp * splitScale * colorPeak, 0.0f, 31.0f);
    }

    /**
     * Computes scaled radiance for Gargantua's tilted relativistic Accretion RING so water reflections
     * and terrain illumination beneath the 54-block disk remain vivid across all hold/criticality phases.
     */
    public static float computeGargantuaRingIntensity(
            float effInt, float effectiveRg, float colorPeak
    ) {
        if (effInt <= 0.0f || colorPeak <= 0.0f) return 0.0f;
        float scaleComp = Mth.clamp((effectiveRg * effectiveRg) / 2.6f, 1.2f, 8.0f);
        return Mth.clamp(effInt * scaleComp * 0.55f * colorPeak, 0.0f, 24.0f);
    }

    /**
     * Compensates Great Zoltraak's wide coreRadius (6.525m -> coreR^2 = 42.58) so the 22.5-block
     * mega-beam illuminates terrain stronger than normal Single Zoltraak and reaches 50m+.
     */
    public static float computeGreatZoltraakBeamIntensity(
            float beamPower, float coreRadius, float mult, float colorPeak
    ) {
        if (beamPower <= 0.0f || mult <= 0.0f || colorPeak <= 0.0f) return 0.0f;
        float coreComp = Mth.clamp(1.0f + (coreRadius * coreRadius) / 10.0f, 1.0f, 6.2f);
        return Mth.clamp(beamPower * 1.35f * coreComp * mult * colorPeak, 0.0f, 30.0f);
    }

    /**
     * Scales Great Zoltraak's Impact Detonation Burst so its 4m softRadius stays clearly lit
     * across its blast crater throughout the shockwave decay window.
     */
    public static float computeGreatZoltraakImpactIntensity(
            float impactPower, float mult, float colorPeak
    ) {
        if (impactPower <= 0.0f || mult <= 0.0f || colorPeak <= 0.0f) return 0.0f;
        return Mth.clamp(impactPower * 4.80f * mult * colorPeak, 0.0f, 31.0f);
    }

    /**
     * Computes height-compensated radiance for Explosion Magic's overhead Sky Vortex RING so ground
     * terrain beneath the 26..69m sky column consistently clears ALB_LUM_CUTOFF (0.0015) across all
     * configured radii and sky-height multipliers while staying strictly below ALB's 32.0 intensity cap.
     */
    public static float computeExplosionSkyRingIntensity(
            float skyActivity, double ringHeight, float glowMult, float colorPeak
    ) {
        if (skyActivity <= 0.0f || glowMult <= 0.0f || colorPeak <= 0.0f) return 0.0f;
        float h = (float) Math.max(8.0, ringHeight);
        float heightComp = Mth.clamp((h * h) / 110.0f, 1.5f, 20.0f);
        return Mth.clamp(skyActivity * 1.15f * heightComp * glowMult * colorPeak, 0.0f, 30.0f);
    }

    /**
     * Computes height-compensated radiance for Explosion Magic's downward Sky Beacon SPOT illuminating
     * the target blast zone with 3D voxel shadows from the mid-column sky vortex funnel.
     */
    public static float computeExplosionSkySpotIntensity(
            float skyActivity, double spotHeight, float glowMult, float colorPeak
    ) {
        if (skyActivity <= 0.0f || glowMult <= 0.0f || colorPeak <= 0.0f) return 0.0f;
        float h = (float) Math.max(10.0, spotHeight);
        float heightComp = Mth.clamp((h * h) / 72.0f, 1.5f, 24.0f);
        return Mth.clamp(skyActivity * 1.30f * heightComp * glowMult * colorPeak, 0.0f, 31.0f);
    }

    /**
     * Computes radius-scaled radiance for Explosion Magic's Stage 4 Sunburst Fireball so large
     * 22+ block detonation domes stay vividly lit across their full crater perimeter without clipping.
     */
    public static float computeExplosionFireballIntensity(
            float fireEnv, float visualRadius, float glowMult, float colorPeak
    ) {
        if (fireEnv <= 0.0f || glowMult <= 0.0f || colorPeak <= 0.0f) return 0.0f;
        float radiusScale = Mth.clamp(visualRadius / 10.0f, 1.0f, 3.6f);
        return Mth.clamp(fireEnv * 2.40f * radiusScale * glowMult * colorPeak, 0.0f, 31.0f);
    }

    private static void emitExplosionSkyVortexLights(
            LightEmitter emitter,
            boolean abiV20,
            Vec3 blastWorld,
            double baseRadius,
            float visualR,
            float skyActivity,
            float distFactor,
            float glowMult,
            float hotMix
    ) {
        if (skyActivity <= 0.01f || glowMult <= 0.001f) return;
        // Distribute light evenly across the full 8-ring sky column (Mid-Lower Bulge Ring 3 + Grand Top Crown Ring 7 + Mid-Column Spot Ring 4)
        // with balanced volumetric fog weights so light doesn't pool into a giant orange fog cloud exclusively at the bottom rings!
        double lowerRingY = ExplosionMagicRenderer.getSkyRingY(baseRadius, 3);
        double crownRingY = ExplosionMagicRenderer.getSkyRingY(baseRadius, 7);
        double spotY = ExplosionMagicRenderer.getSkyRingY(baseRadius, 4);
        Vec3 lowerRingPos = blastWorld.add(0.0, lowerRingY, 0.0);
        Vec3 crownRingPos = blastWorld.add(0.0, crownRingY, 0.0);
        Vec3 spotPos = blastWorld.add(0.0, spotY, 0.0);

        float sPeak = ZoltraakLightBufferPacker.linearizeHuePreserving(
                Mth.lerp(hotMix, 1.28f, 1.52f),
                Mth.lerp(hotMix, 0.44f, 0.96f),
                Mth.lerp(hotMix, 0.08f, 0.34f),
                SCRATCH_LIN_RGB
        );
        float lowerRingInten = Math.min(24.0f, computeExplosionSkyRingIntensity(skyActivity, lowerRingY, glowMult, sPeak) * 0.72f);
        float lowerOuterR = (float) Mth.clamp(baseRadius * 0.72, 6.0, 20.0);
        float lowerMaxR = (float) Math.min(512.0, Math.max(120.0, lowerRingY * 3.0 + lowerOuterR * 1.6));
        double ringPriority = 240.0 * Mth.clamp(skyActivity, 0.4f, 1.35f);

        if (abiV20) {
            // 1. Mid-Lower Bulge Ring (Ring 3): gentle atmospheric scatter + warm ground glow
            emitter.emitRing(
                    lowerRingPos.x, lowerRingPos.y, lowerRingPos.z,
                    0.0f, -1.0f, 0.0f,
                    lowerOuterR, lowerOuterR * 0.48f, true, lowerMaxR,
                    SCRATCH_LIN_RGB[0], SCRATCH_LIN_RGB[1], SCRATCH_LIN_RGB[2], lowerRingInten,
                    false, 0.24f * Math.min(1.2f, skyActivity) * distFactor, ringPriority
            );
            // 2. Top Grand Astrolabe Crown Ring (Ring 7): lights the upper night sky & volumetric atmosphere cleanly
            float crownOuterR = (float) Mth.clamp(baseRadius * 1.05, 8.0, 26.0);
            float crownInten = Math.min(22.0f, computeExplosionSkyRingIntensity(skyActivity, lowerRingY, glowMult, sPeak) * 0.62f);
            float crownMaxR = (float) Math.min(512.0, Math.max(110.0, crownRingY * 1.6 + crownOuterR * 2.0));
            emitter.emitRing(
                    crownRingPos.x, crownRingPos.y, crownRingPos.z,
                    0.0f, -1.0f, 0.0f,
                    crownOuterR, crownOuterR * 0.52f, true, crownMaxR,
                    SCRATCH_LIN_RGB[0], SCRATCH_LIN_RGB[1], SCRATCH_LIN_RGB[2], crownInten,
                    false, 0.26f * Math.min(1.2f, skyActivity) * distFactor, ringPriority * 0.92
            );
            // 3. Mid-Column Focused Downward Sky Beacon SPOT (Ring 4): crisp crimson-gold target spotlight without dense bottom fog soup
            if (skyActivity > 0.04f) {
                float spotInten = Math.min(24.0f, computeExplosionSkySpotIntensity(skyActivity, spotY, glowMult, sPeak) * 0.62f);
                float spotMaxR = (float) Math.min(512.0, spotY * 2.8 + Math.max(48.0, baseRadius * 2.0));
                float spotSoftR = Mth.clamp(visualR * 0.22f, 2.0f, 8.0f);
                emitter.emitSpot(
                        spotPos.x, spotPos.y, spotPos.z,
                        0.0f, -1.0f, 0.0f,
                        spotMaxR, 16.0f, 38.0f,
                        SCRATCH_LIN_RGB[0], SCRATCH_LIN_RGB[1], SCRATCH_LIN_RGB[2], spotInten,
                        spotSoftR, 1.25f, true,
                        0.22f * Math.min(1.2f, skyActivity) * distFactor,
                        270.0 * Mth.clamp(skyActivity, 0.4f, 1.35f)
                );
            }
        } else {
            float fallbackInten = Math.min(26.0f, lowerRingInten * 1.20f);
            emitter.emitPoint(
                    lowerRingPos.x, lowerRingPos.y, lowerRingPos.z,
                    lowerMaxR, SCRATCH_LIN_RGB[0], SCRATCH_LIN_RGB[1], SCRATCH_LIN_RGB[2],
                    fallbackInten, Mth.clamp(visualR * 0.25f, 2.0f, 8.0f), false,
                    0.32f * Math.min(1.2f, skyActivity) * distFactor, ringPriority
            );
        }
    }

    /**
     * Collects the prioritized Screen-Space light bundle for {@link ZoltraakImpactPostProcessor},
     * sharing the exact same per-spell math as {@link #collectForBridge} (Single Source of Truth).
     */
    public static ScreenSpaceSceneBundle collectForImpactPost(Minecraft mc, Vec3 camPos, float partial) {
        return collectForImpactPost(mc, camPos, partial, true);
    }

    public static ScreenSpaceSceneBundle collectForImpactPost(Minecraft mc, Vec3 camPos, float partial, boolean wantTerrain) {
        if (mc == null || mc.level == null) {
            return null;
        }
        boolean isFirstPersonCam = mc.player != null
                && mc.options != null
                && mc.getCameraEntity() == mc.player
                && mc.options.getCameraType().isFirstPerson()
                && !CinematicRigController.isPlaying();

        float zolGlow = ZoltraakCinematicClientConfig.getZoltraakGlow();
        float greatGlow = ZoltraakCinematicClientConfig.getGreatZoltraakGlow();
        float barrageGlow = ZoltraakCinematicClientConfig.getBarrageGlow();
        float barrierGlow = ZoltraakCinematicClientConfig.getBarrierGlow();
        float qualGlow = ZoltraakCinematicClientConfig.getQualGlow();
        float gargGlow = ZoltraakCinematicClientConfig.getGargantuaGlow();
        boolean barrierFpFull = "FULL".equals(ZoltraakCinematicClientConfig.getBarrierView());

        BeamLightJob bestPrimary = null;
        double bestPrimaryScore = 0.0;
        List<AuxPointLight> auxPoints = null;
        AuxSegLight bestSeg = null;

        for (Entity entity : mc.level.entitiesForRendering()) {
            if (entity == null || entity.isRemoved()) {
                continue;
            }

            if (entity instanceof ZoltraakChargeCircleEntity chargeCircle) {
                // Only trigger full-screen post-processing for a non-firing charge circle when terrain lighting is
                // active (Iris/Oculus without ALB, or Vanilla worldGlow=ALWAYS); avoids 2x full-res FBO blits in
                // Vanilla SHADERS_ONLY/OFF while holding RMB.
                if (wantTerrain && zolGlow > 0.005f) {
                    float ratio = chargeCircle.getSmoothedChargeRatio(partial);
                    float disperseFade = 1.0f - smooth01(chargeCircle.getDisperseProgress(partial));
                    float introFade = smooth01(((float) chargeCircle.tickCount + partial) / 2.2f);
                    float circleAlpha = introFade * disperseFade;
                    if (circleAlpha > 0.02f) {
                        Vec3 cOrigin = chargeCircle.getVisualOrigin(partial);
                        double dist = camPos.distanceTo(cOrigin);
                        double maxDist = 125.0 + 55.0 * ratio;
                        if (dist < maxDist) {
                            float distFactor = distanceFade(dist, maxDist, 0.74, false);
                            boolean dark = chargeCircle.isCorrupted();
                            float power = circleAlpha * (0.68f + 1.35f * ratio);
                            float glowMult = power * distFactor * Mth.clamp(zolGlow, 0.0f, 2.0f);
                            double score = (power * 1.45 * zolGlow * distFactor) / Math.max(3.5, dist);
                            if (auxPoints == null) auxPoints = new ArrayList<>(6);
                            auxPoints.add(new AuxPointLight(
                                    cOrigin,
                                    13.5f + 18.5f * ratio,
                                    (dark ? 0.52f : 0.36f) * glowMult,
                                    (dark ? 0.52f : 0.82f) * glowMult,
                                    (dark ? 1.26f : 1.24f) * glowMult,
                                    (0.45f + 0.45f * ratio) * circleAlpha * distFactor,
                                    score
                            ));
                        }
                    }
                }
                continue;
            }

            if (entity instanceof ZoltraakCinematicBeamEntity beam) {
                BeamLightJob job = evalBeamJob(beam, mc, camPos, partial, isFirstPersonCam, zolGlow, greatGlow, false);
                if (job == null) continue;
                double minDist = segmentDistance(camPos, job.startWorld(), job.endWorld());
                if (job.impactPower() > 0.01f) {
                    minDist = Math.min(minDist, camPos.distanceTo(job.blastWorld()));
                }
                float totalPower = job.circlePower() + job.beamPower() * 1.4f + job.impactPower() * 1.2f;
                double score = totalPower * job.distFactor() / Math.max(4.0, minDist);
                if (score > bestPrimaryScore) {
                    bestPrimaryScore = score;
                    bestPrimary = job;
                }
                continue;
            }

            if (entity instanceof DefenseBarrierEntity barrier) {
                AuxPointLight aux = evalBarrierLight(barrier, mc, camPos, partial, isFirstPersonCam, barrierGlow, barrierFpFull, false);
                if (aux != null) {
                    if (auxPoints == null) auxPoints = new ArrayList<>(6);
                    auxPoints.add(aux);
                }
                continue;
            }

            if (entity instanceof com.frierenflight.zoltraakcinematic.entity.spiegel.MirrorRefractionEntity mirror && mirror.isAlive()) {
                if (barrierGlow > 0.005f) {
                    Vec3 mPos = mirror.getPosition(partial);
                    double mDist = camPos.distanceTo(mPos);
                    if (mDist < 72.0) {
                        float mFade = distanceFade(mDist, 72.0, 0.75, false);
                        float flashBoost = mirror.getReflectFlashTicks() > 0 ? 1.55f : 1.0f;
                        float mMult = mFade * flashBoost * Mth.clamp(barrierGlow, 0.0f, 2.0f);
                        double score = (0.85 * flashBoost * barrierGlow * mFade) / Math.max(3.5, mDist);
                        if (auxPoints == null) auxPoints = new ArrayList<>(6);
                        auxPoints.add(new AuxPointLight(
                                mPos, 8.5f * flashBoost,
                                0.76f * mMult, 0.62f * mMult, 1.25f * mMult,
                                0.36f * mFade, score
                        ));
                    }
                }
                continue;
            }

            if (entity instanceof com.frierenflight.zoltraakcinematic.entity.spiegel.SpiegelCoreEntity spiegelCore
                    && (spiegelCore.isAlive() || spiegelCore.deathTime > 0)) {
                float bob = com.frierenflight.zoltraakcinematic.logic.SpiegelVisualMath.computeBobOffset(
                        (spiegelCore.tickCount + partial) / 20.0f,
                        com.frierenflight.zoltraakcinematic.logic.SpiegelVisualMath.computeShatter01(spiegelCore.deathTime, partial)
                );
                Vec3 cPos = spiegelCore.getPosition(partial).add(0.0, com.frierenflight.zoltraakcinematic.logic.SpiegelVisualMath.CRYSTAL_CENTER_Y + bob, 0.0);
                double cDist = camPos.distanceTo(cPos);
                if (cDist < 96.0) {
                    float cFade = distanceFade(cDist, 96.0, 0.72, false);
                    com.frierenflight.zoltraakcinematic.logic.SpiegelVisualMath.SpiegelLightSample ls =
                            com.frierenflight.zoltraakcinematic.logic.SpiegelVisualMath.evalCoreLight(
                                    spiegelCore.isAlive(),
                                    spiegelCore.deathTime,
                                    partial,
                                    spiegelCore.isExposed(),
                                    spiegelCore.isBlindspotActive(),
                                    spiegelCore.getDeflectFlashTicks(),
                                    spiegelCore.getActiveCloneCount(),
                                    (spiegelCore.tickCount + partial) / 20.0f,
                                    qualGlow,
                                    cFade,
                                    1.1 * qualGlow * cFade
                            );
                    if (ls.active()) {
                        double score = (1.1 * qualGlow * cFade + (spiegelCore.deathTime > 0 ? 1.5 : 0.0)) / Math.max(4.5, cDist);
                        if (auxPoints == null) auxPoints = new ArrayList<>(6);
                        auxPoints.add(new AuxPointLight(cPos, ls.radius(), ls.r(), ls.g(), ls.b(), ls.bloomWeight(), score));
                    }
                }
                continue;
            }

            if (entity instanceof QualBossEntity qual) {
                AuxPointLight aux = evalQualBossLight(qual, camPos, partial, qualGlow, false);
                if (aux != null) {
                    if (auxPoints == null) auxPoints = new ArrayList<>(6);
                    auxPoints.add(aux);
                }
                continue;
            }

            if (entity instanceof ZoltraakBarrageProjectileEntity proj) {
                AuxPointLight imp = evalBarrageImpactLight(proj, camPos, partial, barrageGlow, false);
                if (imp != null) {
                    if (auxPoints == null) auxPoints = new ArrayList<>(6);
                    auxPoints.add(imp);
                }
                AuxSegLight seg = evalBarrageSegmentLight(proj, camPos, partial, barrageGlow, false);
                if (seg != null && (bestSeg == null || seg.score() > bestSeg.score())) {
                    bestSeg = seg;
                }
            }
        }

        if (barrageGlow > 0.005f) {
            List<ZoltraakBarrageArrayRenderer.ActiveArrayLight> arrays =
                    ZoltraakBarrageArrayRenderer.getActiveArrayLights(mc, partial);
            for (int i = 0; i < arrays.size(); i++) {
                AuxPointLight aux = evalBarrageArrayLight(arrays.get(i), camPos, barrageGlow, false);
                if (aux != null) {
                    if (auxPoints == null) auxPoints = new ArrayList<>(6);
                    auxPoints.add(aux);
                }
            }
        }

        if (qualGlow > 0.005f) {
            List<QualSealingStoneRenderer.ActiveSealLight> seals = QualSealingStoneRenderer.getActiveSealLights(partial);
            for (int i = 0; i < seals.size(); i++) {
                QualSealingStoneRenderer.ActiveSealLight seal = seals.get(i);
                AuxPointLight ground = evalSealGroundLight(seal, camPos, qualGlow, false);
                if (ground != null) {
                    if (auxPoints == null) auxPoints = new ArrayList<>(6);
                    auxPoints.add(ground);
                }
                AuxSegLight pillar = evalSealPillarLight(seal, camPos, qualGlow, false);
                if (pillar != null && (bestSeg == null || pillar.score() > bestSeg.score())) {
                    bestSeg = pillar;
                }
            }

            List<SpiegelPedestalRenderer.ActiveAwakenLight> awakenings = SpiegelPedestalRenderer.getActiveAwakenLights();
            for (int i = 0; i < awakenings.size(); i++) {
                SpiegelPedestalRenderer.ActiveAwakenLight aw = awakenings.get(i);
                double dist = camPos.distanceTo(aw.centerWorld());
                if (dist >= 96.0) continue;
                float p = Mth.clamp(aw.progress(), 0.0f, 1.0f);
                float fade = distanceFade(dist, 96.0, 0.74, false);
                float mult = fade * (0.85f + 0.55f * p) * Mth.clamp(qualGlow, 0.0f, 2.0f);
                double score = (1.15 * qualGlow * fade) / Math.max(4.0, dist);
                if (auxPoints == null) auxPoints = new ArrayList<>(6);
                auxPoints.add(new AuxPointLight(
                        aw.centerWorld(), 14.0f + 4.0f * p,
                        0.74f * mult, 0.88f * mult, 1.28f * mult,
                        0.48f * fade, score
                ));
            }
        }

        if (gargGlow > 0.005f) {
            AuxPointLight preview = evalGargantuaPreviewLight(camPos, gargGlow, false);
            if (preview != null) {
                if (auxPoints == null) auxPoints = new ArrayList<>(4);
                auxPoints.add(preview);
            }
        }

        if (bestPrimary == null && auxPoints == null && bestSeg == null) {
            return null;
        }
        if (auxPoints != null && auxPoints.size() > 1) {
            auxPoints.sort(Comparator.comparingDouble(AuxPointLight::score).reversed());
        }
        return new ScreenSpaceSceneBundle(bestPrimary, auxPoints, bestSeg);
    }

    private static BeamLightJob evalBeamJob(
            ZoltraakCinematicBeamEntity beam, Minecraft mc, Vec3 camPos, float partial,
            boolean isFirstPersonCam, float zolGlow, float greatGlow, boolean worldSpace
    ) {
        ZoltraakMode mode = beam.mode();
        if (mode == ZoltraakMode.RAPID) {
            return null;
        }
        float bloomScale = mode == ZoltraakMode.LARGE ? greatGlow : zolGlow;
        if (bloomScale <= 0.005f) {
            return null;
        }

        float rawAge = beam.rawAge(partial);
        if (rawAge < 0.0f) {
            return null;
        }

        Vec3 origin = beam.visualOrigin(partial);
        Vec3 dir = beam.visualDirection(partial);
        if (dir.lengthSqr() < 1.0E-6) {
            dir = new Vec3(0.0, 0.0, 1.0);
        } else {
            dir = dir.normalize();
        }

        boolean black = beam.black();
        boolean isLarge = (mode == ZoltraakMode.LARGE);
        float circlePow;
        float beamPow;
        float impactPow = 0.0f;
        float impactProg = -1.0f;
        float lightScale;
        float voidCoreR;
        float circleOuterR;
        float chargeProg;
        double headDist;
        double tailDist = 0.0;

        if (isLarge) {
            float release = rawAge - 20.0f;
            float fade = 1.0f - smooth01((rawAge - 100.0f) / 26.0f);
            if (fade <= 0.01f) return null;
            chargeProg = smooth01(rawAge / 18.0f);
            float snapScale = SpellMath.animeCircleSnapScale(rawAge, 20.0f);
            circlePow = Mth.clamp(rawAge / 1.5f, 0.0f, 1.0f) * fade * (0.65f + 0.55f * chargeProg);
            circleOuterR = 9.3f * snapScale;
            float widthScale = (beam.fired() && release >= 0.0f) ? SpellMath.animeGreatBeamWidthScale(release) : 0.0f;
            float bodyFade = (beam.fired() && release >= 0.0f) ? SpellMath.animeGreatBeamEnergy(release) : 0.0f;
            headDist = (beam.fired() && release >= 0.0f) ? beam.beamFront(partial) : 0.0;
            tailDist = release > 80.0f ? (release - 80.0f) * 2.5 : 0.0;
            beamPow = (beam.fired() && release >= 0.0f && headDist > tailDist + 0.25 && widthScale > 0.01f && bodyFade > 0.01f)
                    ? Mth.clamp(bodyFade * fade * (0.85f + 0.40f * widthScale), 0.0f, 1.45f)
                    : 0.0f;
            if (beam.fired() && beam.impact()) {
                float impactTime = beam.largeImpactTime();
                float impDt = rawAge - impactTime;
                float largeImpactDur = SpellMath.computeGreatZoltraakImpactDuration(impactTime);
                if (impDt >= 0.0f && impDt < largeImpactDur) {
                    float impProg = Mth.clamp(impDt / largeImpactDur, 0.0f, 1.0f);
                    float impFade = (1.0f - smooth01(impProg)) * fade;
                    impactPow = (float) Math.exp(-impDt * 0.14) * impFade * 1.35f;
                    impactProg = impProg;
                }
            }
            lightScale = 2.85f;
            voidCoreR = 22.5f * widthScale * 0.29f;
        } else {
            float chargeTicks = (float) beam.chargeTicks();
            float visualAge = beam.age(partial);
            float shot = visualAge - 14.0f;
            chargeProg = smooth01(visualAge / 14.0f);
            float tremor = SpellMath.animeAnticipationTremor(rawAge, chargeTicks);
            float circleAlpha = beam.skipMagicCircle() ? 0.0f : SpellMath.animeResidualCircleAlpha(rawAge, shot);
            circlePow = circleAlpha * (0.45f + 0.45f * chargeProg + 0.35f * tremor);
            circleOuterR = (black ? 1.85f : 1.65f) * beam.scale() * SpellMath.animeCircleSnapScale(rawAge, chargeTicks);

            float widthScale = (beam.fired() && shot >= 0.0f) ? SpellMath.animeBeamWidthScale(shot) : 0.0f;
            float energy = (beam.fired() && shot >= 0.0f) ? SpellMath.animeBeamEnergy(shot) : 0.0f;
            headDist = (beam.fired() && shot >= 0.0f) ? beam.beamFront(partial) : 0.0;
            beamPow = (headDist > 0.15 && energy > 0.01f && widthScale > 0.01f)
                    ? Mth.clamp(energy * (0.65f + 0.45f * widthScale), 0.0f, 1.45f)
                    : 0.0f;

            if (beam.fired() && beam.impact()) {
                float impDt = (beam.chargeRatio() >= 0.0f)
                        ? ((visualAge - beam.impactAge()) * beam.beamDurationScale())
                        : (visualAge - beam.impactAge());
                float impDur = Math.max(1.0f, beam.impactDuration());
                if (impDt >= 0.0f && impDt < impDur) {
                    float impFade = 1.0f - smooth01(impDt / impDur);
                    impactPow = (float) Math.exp(-impDt * 0.18) * impFade * (beam.isChargedShot() ? (1.15f + 0.45f * beam.chargeRatio()) : 1.25f);
                    impactProg = Mth.clamp(impDt / impDur, 0.0f, 1.0f);
                }
            }
            lightScale = beam.isChargedShot() ? Math.min(3.15f, beam.scale() * 0.72f + 0.45f) : beam.scale();
            boolean localFirst = isFirstPersonCam && mc.player != null && beam.casterId() == mc.player.getId();
            float halfW = (localFirst ? 1.12f : 1.55f) * beam.scale() * Math.max(0.18f, widthScale);
            voidCoreR = halfW * 0.30f;
        }

        float totalPower = circlePow + beamPow * 1.4f + impactPow * 1.2f;
        if (totalPower <= 0.02f) {
            return null;
        }

        Vec3 startWorld = origin.add(dir.scale(tailDist));
        Vec3 endWorld = origin.add(dir.scale(Math.max(tailDist + 0.1, headDist)));
        Vec3 blastWorld = beam.impact() ? beam.end() : endWorld;

        double minDist = segmentDistance(camPos, startWorld, endWorld);
        if (impactPow > 0.01f) {
            minDist = Math.min(minDist, camPos.distanceTo(blastWorld));
        }
        double maxViewDist = 185.0 * Math.max(1.0, lightScale * 0.6);
        if (minDist >= maxViewDist) {
            return null;
        }
        float distFactor = distanceFade(minDist, maxViewDist, 0.72, worldSpace);
        boolean localFirst = isFirstPersonCam && mc.player != null
                && beam.casterId() == mc.player.getId() && mode == ZoltraakMode.SINGLE;

        return new BeamLightJob(
                origin, startWorld, endWorld, blastWorld, dir,
                circleOuterR, chargeProg, beam.fired(), isLarge,
                circlePow, beamPow, impactPow, impactProg,
                black, lightScale, bloomScale,
                localFirst ? 1.0f : 0.0f, voidCoreR, distFactor
        );
    }

    private static AuxPointLight evalBarrierLight(
            DefenseBarrierEntity barrier, Minecraft mc, Vec3 camPos, float partial,
            boolean isFirstPersonCam, float barrierGlow, boolean barrierFpFull, boolean worldSpace
    ) {
        if (barrierGlow <= 0.005f) return null;
        float fade = barrier.fade(partial);
        if (fade <= 0.02f) return null;
        return evalBarrierLight(barrier, barrier.visualPose(partial), fade, mc, camPos, partial, isFirstPersonCam, barrierGlow, barrierFpFull, worldSpace);
    }

    private static AuxPointLight evalBarrierLight(
            DefenseBarrierEntity barrier, DefenseBarrierEntity.VisualPose pose, float fade,
            Minecraft mc, Vec3 camPos, float partial,
            boolean isFirstPersonCam, float barrierGlow, boolean barrierFpFull, boolean worldSpace
    ) {
        Vec3 center = pose.center();
        double dist = camPos.distanceTo(center);
        if (dist >= 115.0) return null;

        boolean isDome = barrier.mode() == DefenseBarrierEntity.MODE_DOME;
        float age = barrier.age(partial);
        float upgradeAge = barrier.upgradeAge(partial);
        float hitAge = barrier.hitAge(partial);
        float hitPulse = (hitAge >= 0.0f && hitAge < 14.0f) ? (float) Math.exp(-hitAge * 0.34) : 0.0f;
        float deployAge = (isDome && upgradeAge < 10.0f) ? upgradeAge : age;
        float deployFlash = (deployAge >= 0.0f && deployAge < 7.0f)
                ? (float) Math.sin(Mth.clamp(deployAge / 7.0f, 0.0f, 1.0f) * Math.PI) * 0.42f
                : 0.0f;
        float shatterFlash = (barrier.isBroken() && fade > 0.15f) ? fade * 0.65f : 0.0f;
        float surge = Mth.clamp(hitPulse + deployFlash + shatterFlash, 0.0f, 1.35f);
        float distFactor = distanceFade(dist, 115.0, 0.75, worldSpace);
        float power = fade * ((isDome ? 0.88f : 0.72f) + surge * 0.80f);
        float glowMult = power * distFactor * Mth.clamp(barrierGlow, 0.0f, 2.0f);

        float whiteMix = Mth.clamp(surge * 0.58f, 0.0f, 0.85f);
        float r = Mth.lerp(whiteMix, 0.34f, 0.84f) * glowMult;
        float g = Mth.lerp(whiteMix, 0.82f, 1.04f) * glowMult;
        float b = Mth.lerp(whiteMix, 1.28f, 1.38f) * glowMult;
        float radius = (isDome ? 16.0f : 12.5f) + surge * 3.8f;

        boolean ownFp = isFirstPersonCam && barrier.owner() == mc.player;
        float bloomWeight = (ownFp && !barrierFpFull)
                ? (0.18f + surge * 0.30f) * distFactor
                : (0.58f + surge * 0.38f) * distFactor;
        double score = (power * 1.30 * barrierGlow * distFactor) / Math.max(3.5, dist);
        return new AuxPointLight(center, radius, r, g, b, bloomWeight, score);
    }

    private static AuxPointLight evalQualBossLight(QualBossEntity qual, Vec3 camPos, float partial, float qualGlow, boolean worldSpace) {
        if (qualGlow <= 0.005f || !qual.isAlive() || qual.isInvisible()) return null;
        Vec3 center = qual.getPosition(partial).add(0.0, 1.55, 0.0);
        double dist = camPos.distanceTo(center);
        if (dist >= 145.0) return null;

        int bossPhase = qual.getPhase();
        boolean cataclysmic = qual.isCataclysmicCharging()
                || qual.getCastingState() == QualBossEntity.CAST_STATE_CATACLYSMIC;
        int tpTicks = qual.getTeleportFlashTicks();
        float tpBoost = tpTicks > 0 ? Mth.clamp((tpTicks - partial) / 12.0f, 0.0f, 1.0f) : 0.0f;
        float overdrive = bossPhase >= 4 ? 1.0f : 0.0f;
        float surge = Mth.clamp(overdrive * 0.45f + (cataclysmic ? 0.65f : 0.0f) + tpBoost * 0.75f, 0.0f, 1.0f);

        float distFactor = distanceFade(dist, 145.0, 0.74, worldSpace);
        float power = 0.56f + overdrive * 0.38f + (cataclysmic ? 0.65f : 0.0f) + tpBoost * 0.72f;
        float glowMult = power * distFactor * Mth.clamp(qualGlow, 0.0f, 2.0f);

        float r = Mth.lerp(surge, 0.74f, 1.06f) * glowMult;
        float g = Mth.lerp(surge, 0.16f, 0.24f) * glowMult;
        float b = Mth.lerp(surge, 1.26f, 1.18f) * glowMult;
        float radius = 15.0f + overdrive * 3.5f + (cataclysmic ? 5.5f : 0.0f) + tpBoost * 4.0f;
        float bloomWeight = (0.48f + overdrive * 0.20f + (cataclysmic ? 0.34f : 0.0f) + tpBoost * 0.35f) * distFactor;
        double score = (power * 1.25 * qualGlow * distFactor) / Math.max(4.5, dist);
        return new AuxPointLight(center, radius, r, g, b, bloomWeight, score);
    }

    private static AuxPointLight evalBarrageImpactLight(
            ZoltraakBarrageProjectileEntity proj, Vec3 camPos, float partial, float barrageGlow, boolean worldSpace
    ) {
        if (barrageGlow <= 0.005f || !proj.impact()) return null;
        float fade = proj.guidedFade(partial);
        if (fade <= 0.02f) return null;
        float dt = proj.rawAge(partial) - proj.impactAge();
        if (dt < 0.0f || dt >= SpellMath.BARRAGE_MICRO_IMPACT_DURATION) return null;
        Vec3 hitPos = proj.end();
        double dist = camPos.distanceTo(hitPos);
        if (dist >= 110.0) return null;

        boolean dark = proj.black();
        float distFactor = distanceFade(dist, 110.0, 0.75, worldSpace);
        float microEnv = 1.0f - Mth.clamp(dt / SpellMath.BARRAGE_MICRO_IMPACT_DURATION, 0.0f, 1.0f);
        float impPow = (float) Math.exp(-dt * 0.62) * microEnv * fade * 1.05f;
        float glowMult = impPow * distFactor * Mth.clamp(barrageGlow, 0.0f, 2.0f);
        // Unified MADHOUSE Palette: Cold Periwinkle/Ice-Cyan for Corrupted, Ice-Cyan/White for Human
        float r = (dark ? 0.58f : 0.68f) * glowMult;
        float g = (dark ? 0.68f : 0.92f) * glowMult;
        float b = (dark ? 1.32f : 1.34f) * glowMult;
        double score = (impPow * 1.10 * barrageGlow * distFactor) / Math.max(3.5, dist);
        return new AuxPointLight(hitPos, 7.5f, r, g, b, 0.68f * distFactor, score);
    }

    private static AuxSegLight evalBarrageSegmentLight(
            ZoltraakBarrageProjectileEntity proj, Vec3 camPos, float partial, float barrageGlow, boolean worldSpace
    ) {
        if (barrageGlow <= 0.005f) return null;
        boolean impacted = proj.impact();
        float impactDt = impacted ? Math.max(0.0f, proj.rawAge(partial) - proj.impactAge()) : -1.0f;
        float fade = SpellMath.computeBarrageVisualFade(impacted, impactDt, proj.guidedFade(partial));
        if (fade <= 0.02f) return null;
        List<Vec3> path = proj.guidedPath(partial);
        if (path == null || path.size() < 2) return null;

        float targetLen = SpellMath.BARRAGE_LANCE_LENGTH * (proj.scale() / 0.6f);
        if (impacted) {
            float collapse = Mth.clamp(1.0f - (impactDt / SpellMath.BARRAGE_IMPACT_VISUAL_TICKS) * 0.82f, 0.18f, 1.0f);
            targetLen = Math.max(0.85f, targetLen * collapse);
        }
        Vec3 tip = path.get(path.size() - 1);
        Vec3 tail = path.get(0);
        double remaining = targetLen;
        for (int idx = path.size() - 1; idx > 0; idx--) {
            Vec3 curr = path.get(idx);
            Vec3 prev = path.get(idx - 1);
            double segLen = curr.distanceTo(prev);
            if (segLen >= remaining && segLen > 1.0E-4) {
                tail = curr.lerp(prev, remaining / segLen);
                break;
            }
            remaining -= segLen;
        }
        double segDist = segmentDistance(camPos, tail, tip);
        if (segDist >= 120.0) return null;

        boolean dark = proj.black();
        float distFactor = distanceFade(segDist, 120.0, 0.75, worldSpace);
        double segScore = (fade * 1.05 * barrageGlow * distFactor) / Math.max(4.0, segDist);
        float glowMult = fade * 0.82f * distFactor * Mth.clamp(barrageGlow, 0.0f, 2.0f);
        return new AuxSegLight(
                tail, tip, 9.5f,
                (dark ? 0.46f : 0.32f) * glowMult,
                (dark ? 0.50f : 0.66f) * glowMult,
                (dark ? 1.26f : 1.30f) * glowMult,
                0.62f * distFactor,
                dark,
                segScore
        );
    }

    private static AuxPointLight evalBarrageArrayLight(
            ZoltraakBarrageArrayRenderer.ActiveArrayLight arr, Vec3 camPos, float barrageGlow, boolean worldSpace
    ) {
        double dist = camPos.distanceTo(arr.centerWorld());
        if (dist >= 135.0) return null;
        float distFactor = distanceFade(dist, 135.0, 0.75, worldSpace);
        float glowMult = arr.power() * 0.88f * distFactor * Mth.clamp(barrageGlow, 0.0f, 2.0f);
        boolean dark = arr.dark();
        float r = (dark ? 0.52f : 0.36f) * glowMult;
        float g = (dark ? 0.56f : 0.80f) * glowMult;
        float b = (dark ? 1.28f : 1.28f) * glowMult;
        double score = (arr.power() * 1.40 * barrageGlow * distFactor) / Math.max(4.0, dist);
        return new AuxPointLight(arr.centerWorld(), arr.radius(), r, g, b, 0.58f * distFactor, score);
    }

    private static AuxPointLight evalSealGroundLight(
            QualSealingStoneRenderer.ActiveSealLight seal, Vec3 camPos, float qualGlow, boolean worldSpace
    ) {
        float progress = Mth.clamp(seal.progress(), 0.0f, 1.0f);
        if (progress <= 0.01f) return null;
        Vec3 baseWorld = new Vec3(seal.pos().getX() + 0.5, seal.pos().getY() + 0.65, seal.pos().getZ() + 0.5);
        double dist = camPos.distanceTo(baseWorld);
        if (dist >= 160.0) return null;
        float distFactor = distanceFade(dist, 160.0, 0.74, worldSpace);
        float corrupt = Mth.clamp(progress * 1.8f, 0.0f, 1.0f);
        float circPow = Mth.clamp(progress * 3.5f, 0.0f, 1.0f) * (0.78f + 0.45f * progress);
        float glowMult = circPow * distFactor * Mth.clamp(qualGlow, 0.0f, 2.0f);
        float r = Mth.lerp(corrupt, 0.28f, 0.96f) * glowMult;
        float g = Mth.lerp(corrupt, 0.82f, 0.20f) * glowMult;
        float b = Mth.lerp(corrupt, 1.28f, 1.22f) * glowMult;
        double score = (circPow * 1.55 * qualGlow * distFactor) / Math.max(4.0, dist);
        return new AuxPointLight(
                baseWorld, 16.0f + progress * 6.0f, r, g, b,
                (0.62f + 0.30f * progress) * distFactor, score
        );
    }

    private static AuxSegLight evalSealPillarLight(
            QualSealingStoneRenderer.ActiveSealLight seal, Vec3 camPos, float qualGlow, boolean worldSpace
    ) {
        float progress = Mth.clamp(seal.progress(), 0.0f, 1.0f);
        if (progress <= 0.60f) return null;
        float beamProg = Mth.clamp((progress - 0.60f) / 0.35f, 0.0f, 1.0f);
        if (beamProg <= 0.02f) return null;
        Vec3 baseWorld = new Vec3(seal.pos().getX() + 0.5, seal.pos().getY() + 0.65, seal.pos().getZ() + 0.5);
        Vec3 segEnd = baseWorld.add(0.0, Math.max(1.0, 28.0 * beamProg), 0.0);
        double segDist = segmentDistance(camPos, baseWorld, segEnd);
        if (segDist >= 180.0) return null;
        float segDistFactor = distanceFade(segDist, 180.0, 0.72, worldSpace);
        double segScore = (beamProg * 2.40 * qualGlow * segDistFactor) / Math.max(4.5, segDist);
        float segMult = beamProg * 1.28f * segDistFactor * Mth.clamp(qualGlow, 0.0f, 2.0f);
        return new AuxSegLight(
                baseWorld, segEnd, 22.0f,
                0.94f * segMult, 0.22f * segMult, 1.26f * segMult,
                0.86f * segDistFactor,
                false,
                segScore
        );
    }

    private static AuxPointLight evalGargantuaPreviewLight(Vec3 camPos, float gargGlow, boolean worldSpace) {
        return evalGargantuaPreviewLight(GargantuaPreviewRenderer.getActiveCastingLight(), camPos, gargGlow, worldSpace);
    }

    private static AuxPointLight evalGargantuaPreviewLight(
            GargantuaPreviewRenderer.ActiveCastingLight gargCast, Vec3 camPos, float gargGlow, boolean worldSpace
    ) {
        if (gargCast == null || !gargCast.casting()) return null;
        double dist = camPos.distanceTo(gargCast.targetWorld());
        if (dist >= 165.0) return null;
        float distFactor = distanceFade(dist, 165.0, 0.74, worldSpace);
        float prog = gargCast.progress();
        float power = 0.45f + 0.75f * prog;
        float glowMult = power * distFactor * Mth.clamp(gargGlow, 0.0f, 2.0f);
        double score = (power * 1.35 * gargGlow * distFactor) / Math.max(5.0, dist);
        return new AuxPointLight(
                gargCast.targetWorld(), 18.0f + 10.0f * prog,
                1.28f * glowMult, 0.76f * glowMult, 0.32f * glowMult,
                (0.55f + 0.35f * prog) * distFactor, score
        );
    }

    private static float distanceFade(double dist, double maxDist, double screenSpaceExp, boolean worldSpace) {
        if (worldSpace) {
            return ZoltraakLightBufferPacker.worldDistanceFade(dist, maxDist);
        }
        return (float) Math.pow(Mth.clamp(1.0 - dist / maxDist, 0.0, 1.0), screenSpaceExp);
    }

    private static double segmentDistance(Vec3 p, Vec3 a, Vec3 b) {
        Vec3 ab = b.subtract(a);
        double abLenSq = ab.lengthSqr();
        double u = abLenSq > 1.0E-4 ? Mth.clamp(p.subtract(a).dot(ab) / abLenSq, 0.0, 1.0) : 0.0;
        return p.distanceTo(a.add(ab.scale(u)));
    }

    private static float smooth01(float x) {
        float t = Mth.clamp(x, 0.0f, 1.0f);
        return t * t * (3.0f - 2.0f * t);
    }
}
