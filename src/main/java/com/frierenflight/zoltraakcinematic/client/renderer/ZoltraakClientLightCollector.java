// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.client.renderer;

import com.frierenflight.zoltraakcinematic.api.light.ZoltraakCapsuleLight;
import com.frierenflight.zoltraakcinematic.api.light.ZoltraakLightBufferPacker;
import com.frierenflight.zoltraakcinematic.api.light.ZoltraakLightSnapshot;
import com.frierenflight.zoltraakcinematic.api.light.ZoltraakPointLight;
import com.frierenflight.zoltraakcinematic.config.ZoltraakCinematicClientConfig;
import com.frierenflight.zoltraakcinematic.entity.DefenseBarrierEntity;
import com.frierenflight.zoltraakcinematic.entity.GargantuaEntity;
import com.frierenflight.zoltraakcinematic.entity.ZoltraakBarrageProjectileEntity;
import com.frierenflight.zoltraakcinematic.entity.ZoltraakCinematicBeamEntity;
import com.frierenflight.zoltraakcinematic.entity.ZoltraakMode;
import com.frierenflight.zoltraakcinematic.entity.boss.QualBossEntity;
import com.frierenflight.zoltraakcinematic.logic.SpellMath;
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

    public record BeamLightJob(
            Vec3 startWorld,
            Vec3 endWorld,
            Vec3 blastWorld,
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

    private ZoltraakClientLightCollector() {}

    /**
     * Collects the complete world-space {@link ZoltraakLightSnapshot} for external Shader Light Bridge mods.
     * Uses physical world-space far-cull fade (invariant to camera distance inside 78% of view range)
     * and hue-preserving Linear HDR color conversion (gamma 2.2) so terrain PBR & water mirror
     * reflections look rich and physically consistent inside Complementary, Bliss, and future packs.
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
        Vec3 camPos = new Vec3(camX, camY, camZ);

        List<ZoltraakPointLight> points = null;
        List<ZoltraakCapsuleLight> capsules = null;

        boolean isFirstPersonCam = mc.player != null
                && mc.options != null
                && mc.getCameraEntity() == mc.player
                && mc.options.getCameraType().isFirstPerson();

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

            if (entity instanceof ZoltraakCinematicBeamEntity beam) {
                BeamLightJob job = evalBeamJob(beam, mc, camPos, partialTick, isFirstPersonCam, zolGlow, greatGlow, true);
                if (job == null) continue;
                float mult = job.distFactor() * Mth.clamp(job.bloomScale(), 0.25f, 2.0f);
                boolean dark = job.black();
                float s = job.scale();

                if (job.circlePower() > 0.01f) {
                    float cPeak = ZoltraakLightBufferPacker.linearizeHuePreserving(
                            dark ? 0.780f : 0.320f,
                            dark ? 0.220f : 0.760f,
                            dark ? 1.240f : 1.220f,
                            SCRATCH_LIN_RGB
                    );
                    float cInten = job.circlePower() * 0.88f * mult * cPeak;
                    if (cInten > 1.0e-4f) {
                        if (points == null) points = new ArrayList<>(8);
                        double cDist = Math.max(3.5, camPos.distanceTo(job.startWorld()));
                        points.add(new ZoltraakPointLight(
                                job.startWorld().x, job.startWorld().y, job.startWorld().z,
                                13.0f * s, SCRATCH_LIN_RGB[0], SCRATCH_LIN_RGB[1], SCRATCH_LIN_RGB[2],
                                cInten,
                                Math.max(0.45f, 0.85f * s),
                                false,
                                0.45f * job.circlePower() * job.distFactor(),
                                (job.circlePower() * 1.15 * mult) / cDist
                        ));
                    }
                }

                if (job.beamPower() > 0.01f) {
                    float bPeak = ZoltraakLightBufferPacker.linearizeHuePreserving(
                            dark ? 0.720f : 0.300f,
                            dark ? 0.160f : 0.560f,
                            dark ? 1.220f : 1.280f,
                            SCRATCH_LIN_RGB
                    );
                    float bInten = job.beamPower() * 1.18f * mult * bPeak;
                    if (bInten > 1.0e-4f) {
                        if (capsules == null) capsules = new ArrayList<>(6);
                        double bDist = Math.max(4.0, segmentDistance(camPos, job.startWorld(), job.endWorld()));
                        capsules.add(new ZoltraakCapsuleLight(
                                job.startWorld().x, job.startWorld().y, job.startWorld().z,
                                job.endWorld().x, job.endWorld().y, job.endWorld().z,
                                20.0f * s,
                                Math.max(0.25f, job.voidCoreRadius()),
                                SCRATCH_LIN_RGB[0], SCRATCH_LIN_RGB[1], SCRATCH_LIN_RGB[2],
                                bInten,
                                dark,
                                true,
                                0.90f * job.beamPower() * job.distFactor(),
                                (job.beamPower() * 2.20 * mult) / bDist
                        ));
                    }
                }

                if (job.impactPower() > 0.01f) {
                    float iPeak = ZoltraakLightBufferPacker.linearizeHuePreserving(
                            dark ? 1.040f : 0.760f,
                            dark ? 0.260f : 0.920f,
                            dark ? 1.180f : 1.380f,
                            SCRATCH_LIN_RGB
                    );
                    float iInten = job.impactPower() * 1.35f * mult * iPeak;
                    if (iInten > 1.0e-4f) {
                        if (points == null) points = new ArrayList<>(8);
                        double iDist = Math.max(4.0, camPos.distanceTo(job.blastWorld()));
                        points.add(new ZoltraakPointLight(
                                job.blastWorld().x, job.blastWorld().y, job.blastWorld().z,
                                26.0f * s, SCRATCH_LIN_RGB[0], SCRATCH_LIN_RGB[1], SCRATCH_LIN_RGB[2],
                                iInten,
                                Math.max(0.85f, 1.40f * s),
                                true,
                                0.85f * job.impactPower() * job.distFactor(),
                                (job.impactPower() * 2.00 * mult) / iDist
                        ));
                    }
                }
                continue;
            }

            if (entity instanceof DefenseBarrierEntity barrier) {
                AuxPointLight aux = evalBarrierLight(barrier, mc, camPos, partialTick, isFirstPersonCam, barrierGlow, barrierFpFull, true);
                if (aux != null) {
                    float peak = ZoltraakLightBufferPacker.linearizeHuePreserving(aux.r(), aux.g(), aux.b(), SCRATCH_LIN_RGB);
                    if (peak > 1.0e-4f) {
                        if (points == null) points = new ArrayList<>(8);
                        points.add(new ZoltraakPointLight(
                                aux.posWorld().x, aux.posWorld().y, aux.posWorld().z,
                                aux.radius(), SCRATCH_LIN_RGB[0], SCRATCH_LIN_RGB[1], SCRATCH_LIN_RGB[2], peak,
                                barrier.mode() == DefenseBarrierEntity.MODE_DOME ? 1.8f : 0.9f,
                                false, aux.bloomWeight(), aux.score()
                        ));
                    }
                }
                continue;
            }

            if (entity instanceof QualBossEntity qual) {
                AuxPointLight aux = evalQualBossLight(qual, camPos, partialTick, qualGlow, true);
                if (aux != null) {
                    float peak = ZoltraakLightBufferPacker.linearizeHuePreserving(aux.r(), aux.g(), aux.b(), SCRATCH_LIN_RGB);
                    if (peak > 1.0e-4f) {
                        if (points == null) points = new ArrayList<>(8);
                        points.add(new ZoltraakPointLight(
                                aux.posWorld().x, aux.posWorld().y, aux.posWorld().z,
                                aux.radius(), SCRATCH_LIN_RGB[0], SCRATCH_LIN_RGB[1], SCRATCH_LIN_RGB[2], peak,
                                0.95f, true, aux.bloomWeight(), aux.score()
                        ));
                    }
                }
                continue;
            }

            if (entity instanceof ZoltraakBarrageProjectileEntity proj) {
                AuxPointLight impact = evalBarrageImpactLight(proj, camPos, partialTick, barrageGlow, true);
                if (impact != null) {
                    float peak = ZoltraakLightBufferPacker.linearizeHuePreserving(impact.r(), impact.g(), impact.b(), SCRATCH_LIN_RGB);
                    if (peak > 1.0e-4f) {
                        if (points == null) points = new ArrayList<>(8);
                        points.add(new ZoltraakPointLight(
                                impact.posWorld().x, impact.posWorld().y, impact.posWorld().z,
                                impact.radius(), SCRATCH_LIN_RGB[0], SCRATCH_LIN_RGB[1], SCRATCH_LIN_RGB[2], peak,
                                0.45f, false, impact.bloomWeight(), impact.score()
                        ));
                    }
                }
                AuxSegLight seg = evalBarrageSegmentLight(proj, camPos, partialTick, barrageGlow, true);
                if (seg != null) {
                    float peak = ZoltraakLightBufferPacker.linearizeHuePreserving(seg.r(), seg.g(), seg.b(), SCRATCH_LIN_RGB);
                    if (peak > 1.0e-4f) {
                        if (capsules == null) capsules = new ArrayList<>(8);
                        capsules.add(new ZoltraakCapsuleLight(
                                seg.startWorld().x, seg.startWorld().y, seg.startWorld().z,
                                seg.endWorld().x, seg.endWorld().y, seg.endWorld().z,
                                seg.radius(), 0.22f,
                                SCRATCH_LIN_RGB[0], SCRATCH_LIN_RGB[1], SCRATCH_LIN_RGB[2], peak,
                                seg.dark(), false, seg.bloomWeight(), seg.score()
                        ));
                    }
                }
            }
        }

        // 2. Active 24-Circle Barrage Casting Arrays
        if (barrageGlow > 0.005f) {
            List<ZoltraakBarrageArrayRenderer.ActiveArrayLight> arrays =
                    ZoltraakBarrageArrayRenderer.getActiveArrayLights(mc, partialTick);
            for (int i = 0; i < arrays.size(); i++) {
                AuxPointLight aux = evalBarrageArrayLight(arrays.get(i), camPos, barrageGlow, true);
                if (aux != null) {
                    float peak = ZoltraakLightBufferPacker.linearizeHuePreserving(aux.r(), aux.g(), aux.b(), SCRATCH_LIN_RGB);
                    if (peak > 1.0e-4f) {
                        if (points == null) points = new ArrayList<>(8);
                        points.add(new ZoltraakPointLight(
                                aux.posWorld().x, aux.posWorld().y, aux.posWorld().z,
                                aux.radius(), SCRATCH_LIN_RGB[0], SCRATCH_LIN_RGB[1], SCRATCH_LIN_RGB[2], peak,
                                1.6f, false, aux.bloomWeight(), aux.score()
                        ));
                    }
                }
            }
        }

        // 3. Qual Sealing Stone Unsealing Rituals (Ground Circle + 28m Skyward Fire Pillar)
        if (qualGlow > 0.005f) {
            List<QualSealingStoneRenderer.ActiveSealLight> seals = QualSealingStoneRenderer.getActiveSealLights(partialTick);
            for (int i = 0; i < seals.size(); i++) {
                QualSealingStoneRenderer.ActiveSealLight seal = seals.get(i);
                AuxPointLight ground = evalSealGroundLight(seal, camPos, qualGlow, true);
                if (ground != null) {
                    float peak = ZoltraakLightBufferPacker.linearizeHuePreserving(ground.r(), ground.g(), ground.b(), SCRATCH_LIN_RGB);
                    if (peak > 1.0e-4f) {
                        if (points == null) points = new ArrayList<>(8);
                        points.add(new ZoltraakPointLight(
                                ground.posWorld().x, ground.posWorld().y, ground.posWorld().z,
                                ground.radius(), SCRATCH_LIN_RGB[0], SCRATCH_LIN_RGB[1], SCRATCH_LIN_RGB[2], peak,
                                1.1f, false, ground.bloomWeight(), ground.score()
                        ));
                    }
                }
                AuxSegLight pillar = evalSealPillarLight(seal, camPos, qualGlow, true);
                if (pillar != null) {
                    float peak = ZoltraakLightBufferPacker.linearizeHuePreserving(pillar.r(), pillar.g(), pillar.b(), SCRATCH_LIN_RGB);
                    if (peak > 1.0e-4f) {
                        if (capsules == null) capsules = new ArrayList<>(6);
                        capsules.add(new ZoltraakCapsuleLight(
                                pillar.startWorld().x, pillar.startWorld().y, pillar.startWorld().z,
                                pillar.endWorld().x, pillar.endWorld().y, pillar.endWorld().z,
                                pillar.radius(), 0.75f,
                                SCRATCH_LIN_RGB[0], SCRATCH_LIN_RGB[1], SCRATCH_LIN_RGB[2], peak,
                                false, true, pillar.bloomWeight(), pillar.score()
                        ));
                    }
                }
            }
        }

        // 4. Gargantua Casting Preview + Active Gargantua Black Holes
        if (gargGlow > 0.005f) {
            AuxPointLight preview = evalGargantuaPreviewLight(camPos, gargGlow, true);
            if (preview != null) {
                float peak = ZoltraakLightBufferPacker.linearizeHuePreserving(preview.r(), preview.g(), preview.b(), SCRATCH_LIN_RGB);
                if (peak > 1.0e-4f) {
                    if (points == null) points = new ArrayList<>(6);
                    points.add(new ZoltraakPointLight(
                            preview.posWorld().x, preview.posWorld().y, preview.posWorld().z,
                            preview.radius(), SCRATCH_LIN_RGB[0], SCRATCH_LIN_RGB[1], SCRATCH_LIN_RGB[2], peak,
                            1.4f, false, preview.bloomWeight(), preview.score()
                    ));
                }
            }

            List<GargantuaEntity> holes = GargantuaPostProcessor.getActiveClientEntities(mc);
            for (int i = 0; i < holes.size(); i++) {
                GargantuaEntity hole = holes.get(i);
                if (hole == null || hole.isRemoved()) continue;
                float rg = hole.gravitationalRadius(partialTick);
                float opened = hole.opened(partialTick);
                float brightness = hole.brightness(partialTick);
                if (rg < 0.01f || opened <= 0.001f || brightness <= 0.0f) continue;

                Vec3 center = hole.centre(partialTick);
                double dist = camPos.distanceTo(center);
                float maxR = Math.max(36.0f, rg * 24.0f);
                double maxDist = maxR * 3.5;
                float farFade = ZoltraakLightBufferPacker.worldDistanceFade(dist, maxDist);
                if (farFade <= 0.001f) continue;

                boolean blasting = hole.isBlasting(partialTick);
                float blastProg = blasting ? hole.blastProgress(partialTick) : 0.0f;
                float crit = hole.criticality(partialTick);
                float blastEnv = blasting ? (float) Math.exp(-blastProg * 3.6) * 2.1f : (0.75f + 0.85f * crit);
                float effInt = brightness * opened * blastEnv * farFade * Mth.clamp(gargGlow, 0.0f, 2.0f);
                if (effInt <= 0.01f) continue;

                // Warm relativistic gold-amber accretion disk shifting hot white-blue at Supernova collapse
                float hotMix = blasting ? Mth.clamp(1.0f - blastProg * 2.2f, 0.0f, 1.0f) : crit * 0.35f;
                float gPeak = ZoltraakLightBufferPacker.linearizeHuePreserving(
                        Mth.lerp(hotMix, 1.32f, 1.55f),
                        Mth.lerp(hotMix, 0.72f, 1.24f),
                        Mth.lerp(hotMix, 0.28f, 1.15f),
                        SCRATCH_LIN_RGB
                );
                if (points == null) points = new ArrayList<>(6);
                points.add(new ZoltraakPointLight(
                        center.x, center.y, center.z,
                        maxR, SCRATCH_LIN_RGB[0], SCRATCH_LIN_RGB[1], SCRATCH_LIN_RGB[2], effInt * gPeak,
                        Math.max(1.5f, rg * 1.8f),
                        true,
                        0.95f * opened * farFade,
                        (effInt * 2.50) / Math.max(5.0, dist)
                ));
            }
        }

        // 5. Explosion Magic (ALL simultaneous Sky Vortex Charges, Stage 3 Vertical Pillars, & Detonation Fireballs)
        if (expGlow > 0.005f) {
            float domeScale = ZoltraakCinematicClientConfig.getExplosionDomeScale();
            List<ExplosionPostProcessor.ExplosionLightInfo> exps =
                    ExplosionPostProcessor.resolveAllActiveLightInfos(mc, camPos, partialTick, domeScale);
            for (int eIdx = 0; eIdx < exps.size(); eIdx++) {
                ExplosionPostProcessor.ExplosionLightInfo exp = exps.get(eIdx);
                if (exp == null) continue;
                float visualR = exp.visualRadius();
                double dist = camPos.distanceTo(exp.blastWorld());
                double maxDist = Math.max(160.0, visualR * 7.5);
                float distFactor = ZoltraakLightBufferPacker.worldDistanceFade(dist, maxDist);
                if (distFactor <= 0.001f) continue;
                float glowMult = distFactor * Mth.clamp(expGlow, 0.0f, 2.0f);

                float skyPillarFade = (exp.normTime() >= 0.0f && exp.normTime() < 50.0f)
                        ? (1.0f - smooth01((exp.normTime() - 26.0f) / 24.0f)) * 0.92f
                        : 0.0f;
                float skyActivity = Math.max(exp.chargeIntensity() * 0.65f, skyPillarFade);
                if (skyActivity > 0.01f) {
                    Vec3 skyLightPos = exp.blastWorld().lerp(exp.skyApexWorld(), 0.58);
                    float sPeak = ZoltraakLightBufferPacker.linearizeHuePreserving(1.12f, 0.48f, 0.10f, SCRATCH_LIN_RGB);
                    if (points == null) points = new ArrayList<>(6);
                    points.add(new ZoltraakPointLight(
                            skyLightPos.x, skyLightPos.y, skyLightPos.z,
                            visualR * 4.5f, SCRATCH_LIN_RGB[0], SCRATCH_LIN_RGB[1], SCRATCH_LIN_RGB[2],
                            skyActivity * 0.95f * glowMult * sPeak,
                            Math.max(1.8f, visualR * 0.25f),
                            false, 0.70f * skyActivity * distFactor,
                            (skyActivity * 1.80 * glowMult) / Math.max(6.0, dist)
                    ));
                }

                // Stage 3 Vertical Sky Laser Pillar (normTime 14..46)
                if (exp.normTime() >= 14.0f && exp.normTime() < 46.0f) {
                    float pillarEnv = smooth01((exp.normTime() - 14.0f) / 3.0f)
                            * (1.0f - smooth01((exp.normTime() - 28.0f) / 18.0f));
                    if (pillarEnv > 0.02f) {
                        float pPeak = ZoltraakLightBufferPacker.linearizeHuePreserving(1.42f, 0.62f, 0.16f, SCRATCH_LIN_RGB);
                        if (capsules == null) capsules = new ArrayList<>(6);
                        capsules.add(new ZoltraakCapsuleLight(
                                exp.blastWorld().x, exp.blastWorld().y, exp.blastWorld().z,
                                exp.skyApexWorld().x, exp.skyApexWorld().y, exp.skyApexWorld().z,
                                Math.max(28.0f, visualR * 2.4f),
                                Math.max(1.0f, visualR * 0.12f),
                                SCRATCH_LIN_RGB[0], SCRATCH_LIN_RGB[1], SCRATCH_LIN_RGB[2],
                                pillarEnv * 1.35f * glowMult * pPeak,
                                false, true, 0.92f * pillarEnv * distFactor,
                                (pillarEnv * 2.40 * glowMult) / Math.max(6.0, dist)
                        ));
                    }
                }

                // Stage 4 Sunburst Fireball Detonation
                if (exp.normTime() >= 17.5f && exp.blastProgress() < 0.96f) {
                    float bp = exp.blastProgress();
                    float liftFrac = bp >= 0.0f ? (0.36f + 0.28f * bp) : 0.14f;
                    Vec3 firePos = exp.blastWorld().add(0.0, visualR * liftFrac, 0.0);
                    float fireEnv = bp >= 0.0f
                            ? (1.0f - smooth01((bp - 0.12f) / 0.84f)) * (1.0f + 0.85f * (float) Math.exp(-bp * 6.5))
                            : smooth01((exp.normTime() - 17.5f) / 10.5f) * 0.75f;
                    if (fireEnv > 0.01f) {
                        float hotMix = bp >= 0.0f ? (float) Math.exp(-bp * 7.0) : 0.35f;
                        float fPeak = ZoltraakLightBufferPacker.linearizeHuePreserving(
                                Mth.lerp(hotMix, 1.38f, 1.65f),
                                Mth.lerp(hotMix, 0.46f, 1.18f),
                                Mth.lerp(hotMix, 0.10f, 0.62f),
                                SCRATCH_LIN_RGB
                        );
                        if (points == null) points = new ArrayList<>(6);
                        points.add(new ZoltraakPointLight(
                                firePos.x, firePos.y, firePos.z,
                                Math.max(96.0f, visualR * 5.0f),
                                SCRATCH_LIN_RGB[0], SCRATCH_LIN_RGB[1], SCRATCH_LIN_RGB[2],
                                fireEnv * 1.55f * glowMult * fPeak,
                                Math.max(2.2f, visualR * 0.42f),
                                true, 1.0f * fireEnv * distFactor,
                                (fireEnv * 3.00 * glowMult) / Math.max(6.0, dist)
                        ));
                    }
                }
            }
        }

        if (points == null && capsules == null) {
            return ZoltraakLightSnapshot.EMPTY;
        }
        return new ZoltraakLightSnapshot(points, capsules);
    }

    /**
     * Collects the prioritized Screen-Space light bundle for {@link ZoltraakImpactPostProcessor},
     * sharing the exact same per-spell math as {@link #collectForBridge} (Single Source of Truth).
     */
    public static ScreenSpaceSceneBundle collectForImpactPost(Minecraft mc, Vec3 camPos, float partial) {
        if (mc == null || mc.level == null) {
            return null;
        }
        boolean isFirstPersonCam = mc.player != null
                && mc.options != null
                && mc.getCameraEntity() == mc.player
                && mc.options.getCameraType().isFirstPerson();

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
        float circlePow;
        float beamPow;
        float impactPow = 0.0f;
        float impactProg = -1.0f;
        float lightScale;
        float voidCoreR;
        double headDist;
        double tailDist = 0.0;

        if (mode == ZoltraakMode.LARGE) {
            float release = rawAge - 20.0f;
            float fade = 1.0f - smooth01((rawAge - 100.0f) / 26.0f);
            if (fade <= 0.01f) return null;
            float charge = smooth01(rawAge / 18.0f);
            circlePow = smooth01(rawAge / 3.0f) * fade * (0.65f + 0.55f * charge);
            float inflate = smooth01((rawAge - 10.0f) / 10.0f);
            float bodyFade = 1.0f - smooth01((release - 80.0f) / 12.0f);
            headDist = beam.fired() ? beam.beamFront(partial) : 0.05;
            tailDist = release > 80.0f ? (release - 80.0f) * 2.5 : 0.0;
            beamPow = (beam.fired() && headDist > tailDist + 0.25) ? (inflate * bodyFade * fade * 1.25f) : 0.0f;
            if (beam.fired() && beam.impact()) {
                float impDt = rawAge - beam.largeImpactTime();
                if (impDt >= 0.0f) {
                    impactPow = (float) Math.exp(-impDt * 0.14) * fade * 1.35f;
                    impactProg = Mth.clamp(impDt / 32.0f, 0.0f, 1.0f);
                }
            }
            lightScale = 2.85f;
            voidCoreR = 22.5f * inflate * 0.29f;
        } else {
            float chargeTicks = (float) beam.chargeTicks();
            float visualAge = beam.age(partial);
            float shot = visualAge - 14.0f;
            float charge = smooth01(visualAge / 14.0f);
            float tremor = SpellMath.animeAnticipationTremor(rawAge, chargeTicks);
            float circleAlpha = SpellMath.animeResidualCircleAlpha(rawAge, shot);
            circlePow = circleAlpha * (0.45f + 0.45f * charge + 0.35f * tremor);

            float widthScale = (beam.fired() && shot >= 0.0f) ? SpellMath.animeBeamWidthScale(shot) : 0.0f;
            float energy = (beam.fired() && shot >= 0.0f) ? SpellMath.animeBeamEnergy(shot) : 0.0f;
            headDist = (beam.fired() && shot >= 0.0f) ? beam.beamFront(partial) : 0.0;
            beamPow = (headDist > 0.15 && energy > 0.01f && widthScale > 0.01f)
                    ? Mth.clamp(energy * (0.65f + 0.45f * widthScale), 0.0f, 1.45f)
                    : 0.0f;

            if (beam.fired() && beam.impact()) {
                float impDt = visualAge - beam.impactAge();
                if (impDt >= 0.0f && impDt < ZoltraakImpactFx.IMPACT_DURATION) {
                    float impFade = 1.0f - smooth01(impDt / ZoltraakImpactFx.IMPACT_DURATION);
                    impactPow = (float) Math.exp(-impDt * 0.18) * impFade * 1.25f;
                    impactProg = Mth.clamp(impDt / ZoltraakImpactFx.IMPACT_DURATION, 0.0f, 1.0f);
                }
            }
            lightScale = beam.scale();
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
                startWorld, endWorld, blastWorld,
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
        DefenseBarrierEntity.VisualPose pose = barrier.visualPose(partial);
        Vec3 center = pose.center();
        double dist = camPos.distanceTo(center);
        if (dist >= 115.0) return null;

        boolean isDome = barrier.mode() == DefenseBarrierEntity.MODE_DOME;
        float hitAge = barrier.hitAge(partial);
        float hitPulse = (hitAge >= 0.0f && hitAge < 14.0f) ? (float) Math.exp(-hitAge * 0.34) : 0.0f;
        float distFactor = distanceFade(dist, 115.0, 0.75, worldSpace);
        float power = fade * ((isDome ? 0.88f : 0.72f) + hitPulse * 0.85f);
        float glowMult = power * distFactor * Mth.clamp(barrierGlow, 0.0f, 2.0f);

        float hitMix = hitPulse * 0.65f;
        float r = Mth.lerp(hitMix, 0.24f, 0.74f) * glowMult;
        float g = Mth.lerp(hitMix, 0.84f, 1.04f) * glowMult;
        float b = Mth.lerp(hitMix, 1.26f, 1.38f) * glowMult;
        float radius = (isDome ? 16.0f : 12.5f) + hitPulse * 4.0f;

        boolean ownFp = isFirstPersonCam && barrier.owner() == mc.player;
        float bloomWeight = (ownFp && !barrierFpFull)
                ? (0.18f + hitPulse * 0.32f) * distFactor
                : (0.58f + hitPulse * 0.42f) * distFactor;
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
        if (dt < 0.0f || dt >= 7.0f) return null;
        Vec3 hitPos = proj.end();
        double dist = camPos.distanceTo(hitPos);
        if (dist >= 110.0) return null;

        boolean dark = proj.black();
        float distFactor = distanceFade(dist, 110.0, 0.75, worldSpace);
        float impPow = (float) Math.exp(-dt * 0.42) * fade * 1.15f;
        float glowMult = impPow * distFactor * Mth.clamp(barrageGlow, 0.0f, 2.0f);
        float r = (dark ? 0.96f : 0.62f) * glowMult;
        float g = (dark ? 0.26f : 0.88f) * glowMult;
        float b = (dark ? 1.22f : 1.34f) * glowMult;
        double score = (impPow * 1.15 * barrageGlow * distFactor) / Math.max(3.5, dist);
        return new AuxPointLight(hitPos, 11.0f, r, g, b, 0.78f * distFactor, score);
    }

    private static AuxSegLight evalBarrageSegmentLight(
            ZoltraakBarrageProjectileEntity proj, Vec3 camPos, float partial, float barrageGlow, boolean worldSpace
    ) {
        if (barrageGlow <= 0.005f) return null;
        float fade = proj.guidedFade(partial);
        if (fade <= 0.02f) return null;
        List<Vec3> path = proj.guidedPath(partial);
        if (path == null || path.size() < 2) return null;

        float targetLen = 28.0f * (proj.scale() / 0.6f);
        if (proj.impact()) {
            float dt = Math.max(0.0f, proj.rawAge(partial) - proj.impactAge());
            float collapse = Mth.clamp(1.0f - (dt / 11.0f) * 0.65f, 0.35f, 1.0f);
            targetLen = Math.max(1.20f, targetLen * collapse);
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
        double segScore = (fade * 1.10 * barrageGlow * distFactor) / Math.max(4.0, segDist);
        float glowMult = fade * 0.85f * distFactor * Mth.clamp(barrageGlow, 0.0f, 2.0f);
        return new AuxSegLight(
                tail, tip, 12.5f,
                (dark ? 0.82f : 0.34f) * glowMult,
                (dark ? 0.20f : 0.72f) * glowMult,
                (dark ? 1.24f : 1.32f) * glowMult,
                0.68f * distFactor,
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
        float glowMult = arr.power() * 0.92f * distFactor * Mth.clamp(barrageGlow, 0.0f, 2.0f);
        boolean dark = arr.dark();
        float r = (dark ? 0.84f : 0.36f) * glowMult;
        float g = (dark ? 0.22f : 0.76f) * glowMult;
        float b = (dark ? 1.24f : 1.28f) * glowMult;
        double score = (arr.power() * 1.45 * barrageGlow * distFactor) / Math.max(4.0, dist);
        return new AuxPointLight(arr.centerWorld(), arr.radius(), r, g, b, 0.62f * distFactor, score);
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
        if (progress < 0.58f) return null;
        float beamProg = Mth.clamp((progress - 0.58f) / 0.37f, 0.0f, 1.0f);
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
        GargantuaPreviewRenderer.ActiveCastingLight gargCast = GargantuaPreviewRenderer.getActiveCastingLight();
        if (gargCast == null) return null;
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
