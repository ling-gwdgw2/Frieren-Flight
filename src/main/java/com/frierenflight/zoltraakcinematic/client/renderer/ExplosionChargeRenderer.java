// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.client.renderer;

import com.frierenflight.zoltraakcinematic.arcane.ArcaneServices;
import com.frierenflight.zoltraakcinematic.arcane.data.ArcanePlayerData;
import com.frierenflight.zoltraakcinematic.config.ZoltraakCinematicClientConfig;
import com.frierenflight.zoltraakcinematic.config.ZoltraakCinematicConfig;
import com.frierenflight.zoltraakcinematic.entity.ZoltraakCinematicBeamEntity;
import com.frierenflight.zoltraakcinematic.logic.Vec3d;
import com.frierenflight.zoltraakcinematic.registry.ModCinematicAttachments;
import com.frierenflight.zoltraakcinematic.spell.ExplosionSpell;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.renderpearl.api.commands.RenderPass;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;
import org.joml.Vector3f;
import org.joml.Vector4f;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Explosion Magic pre-detonation channeling renderer for MC 26.4 Renderpearl + Standalone
 * {@link ArcanePlayerData} (ZERO Iron's Spells, ZERO raw OpenGL).
 *
 * <p>Renders the ground crimson vortex, opening magenta shockwave rings, 12 radial electric cyan
 * mana absorption streams, overhead caster rings, 8 stacked target sky vortex rings + crackling
 * inter-ring arcs, rainbow shockwave + cross-rays + suction trails, rising golden sparks,
 * 4-color 4-point cross-stars &amp; parabolic sky streams (via {@link ExplosionChargeGeometry}),
 * and configurable horizontal sky apex lens flare.</p>
 */
public final class ExplosionChargeRenderer {

    private record ChargeSettings(
            int goldDots,
            int casterStars,
            int arcParticles,
            int crossRays,
            int suctionLines,
            float skyFlareStrength,
            float particleScale
    ) {
        static ChargeSettings load() {
            return new ChargeSettings(
                    ZoltraakCinematicClientConfig.getExplosionGoldSparks(),
                    ZoltraakCinematicClientConfig.getExplosionFourPointStars(),
                    ZoltraakCinematicClientConfig.getExplosionParabolaStreams(),
                    ZoltraakCinematicClientConfig.getExplosionCrossRays(),
                    ZoltraakCinematicClientConfig.getExplosionSuctionLines(),
                    ZoltraakCinematicClientConfig.getExplosionSkyFlareStrength(),
                    ZoltraakCinematicClientConfig.getExplosionParticleScale()
            );
        }
    }

    private static final class ChargeState {
        int casterEntityId = -1;
        int introTicks = 0;
        long lastSeenTick = -1L;
        long lastIntroTick = Long.MIN_VALUE;
        long lastTargetNanos = 0L;
        float smoothedProgress = 0.0F;
        boolean castingNow = false;
        boolean releasing = false;
        boolean firedRelease = false;
        int outroTicks = 0;
        int outroMaxTicks = 34;
        Vec3 smoothedTarget = null;
        Vec3 anchorCasterWorld = null;
        Vec3 anchorStaffWorld = null;
        Vec3 anchorTargetWorld = null;
    }

    /** Lightweight adapter routing pure-Java {@link ExplosionChargeGeometry.VertexSink} into a Blaze3D {@link VertexConsumer}. */
    private static final class MatrixVertexSink implements ExplosionChargeGeometry.VertexSink {
        private final VertexConsumer vc;
        private final Matrix4f mat;

        MatrixVertexSink(VertexConsumer vc, Matrix4f mat) {
            this.vc = vc;
            this.mat = mat;
        }

        @Override
        public ExplosionChargeGeometry.VertexSink addVertex(float x, float y, float z) {
            vc.addVertex(mat, x, y, z);
            return this;
        }

        @Override
        public ExplosionChargeGeometry.VertexSink setUv(float u, float v) {
            vc.setUv(u, v);
            return this;
        }

        @Override
        public ExplosionChargeGeometry.VertexSink setColor(int r, int g, int b, int a) {
            vc.setColor(r, g, b, a);
            return this;
        }
    }

    private static final Map<UUID, ChargeState> ACTIVE = new HashMap<>();
    private static final List<LivingEntity> SCRATCH_CASTERS = new ArrayList<>(4);

    private ExplosionChargeRenderer() {}

    public record ChargePostAnchor(Vec3 targetWorld, double radius, float progress) {}

    /** Supplies dynamic Explosion charge lights to {@link ZoltraakClientLightCollector#setExplosionChargeProvider}. */
    public static List<ZoltraakClientLightCollector.ChargeBridgeLight> getAllActiveBridgeLights(Minecraft mc, float partial) {
        if (mc == null || mc.level == null || ACTIVE.isEmpty()) {
            return Collections.emptyList();
        }
        double radius = ZoltraakCinematicConfig.getExplosionRadius();
        List<ZoltraakClientLightCollector.ChargeBridgeLight> out = null;
        for (ChargeState s : ACTIVE.values()) {
            if (s == null || (s.introTicks <= 0 && !s.releasing)) {
                continue;
            }
            boolean releasing = s.releasing;
            boolean firedRelease = releasing && s.firedRelease;
            float outroT = releasing ? Math.clamp(s.outroTicks + partial, 0.0F, s.outroMaxTicks) : 0.0F;
            float op = releasing ? Math.clamp(outroT / Math.max(1, s.outroMaxTicks), 0.0F, 1.0F) : 0.0F;
            float fade = releasing
                    ? (1.0F - ExplosionMagicRenderer.smoothstep(op))
                    : ExplosionMagicRenderer.smoothstep(s.introTicks / 6.0F);
            if (fade <= 0.008F) {
                continue;
            }

            Vec3 casterWorld = s.anchorCasterWorld;
            Vec3 staffWorld = s.anchorStaffWorld;
            if (!releasing && s.casterEntityId >= 0) {
                Entity ent = mc.level.getEntity(s.casterEntityId);
                if (ent instanceof LivingEntity living && !living.isRemoved()) {
                    casterWorld = living.getPosition(partial);
                    staffWorld = ZoltraakCinematicBeamEntity.getStaffAnchorPos(living, partial);
                }
            }
            Vec3 targetWorld = s.anchorTargetWorld != null ? s.anchorTargetWorld : s.smoothedTarget;
            if (casterWorld == null && targetWorld == null) {
                continue;
            }
            if (casterWorld == null) {
                casterWorld = targetWorld;
            }
            if (staffWorld == null) {
                staffWorld = casterWorld.add(0.0, 2.0, 0.0);
            }
            if (targetWorld == null) {
                targetWorld = casterWorld;
            }

            float progress = firedRelease ? 1.0F : Math.clamp(s.smoothedProgress, 0.0F, 1.0F);
            if (out == null) {
                out = new ArrayList<>(ACTIVE.size());
            }
            out.add(new ZoltraakClientLightCollector.ChargeBridgeLight(
                    casterWorld, staffWorld, targetWorld, radius,
                    progress, fade, releasing, firedRelease, op
            ));
        }
        return out != null ? out : Collections.emptyList();
    }

    @Nullable
    public static ChargePostAnchor getStrongestChargeAnchor(Minecraft mc, float partial) {
        if (mc == null || mc.level == null || ACTIVE.isEmpty()) {
            return null;
        }
        double radius = ZoltraakCinematicConfig.getExplosionRadius();
        ChargePostAnchor best = null;
        for (ChargeState s : ACTIVE.values()) {
            if (s == null || s.releasing || s.introTicks <= 0 || s.anchorTargetWorld == null) {
                continue;
            }
            float prog = s.smoothedProgress;
            if (prog > 0.28F && (best == null || prog > best.progress)) {
                best = new ChargePostAnchor(s.anchorTargetWorld, radius, prog);
            }
        }
        return best;
    }

    public static List<ChargePostAnchor> getAllActiveChargeAnchors(Minecraft mc, float partial) {
        if (mc == null || mc.level == null || ACTIVE.isEmpty()) {
            return Collections.emptyList();
        }
        double radius = ZoltraakCinematicConfig.getExplosionRadius();
        List<ChargePostAnchor> out = null;
        for (ChargeState s : ACTIVE.values()) {
            if (s == null || s.releasing || s.introTicks <= 0 || s.anchorTargetWorld == null) {
                continue;
            }
            float prog = s.smoothedProgress;
            if (prog > 0.28F) {
                if (out == null) {
                    out = new ArrayList<>(ACTIVE.size());
                }
                out.add(new ChargePostAnchor(s.anchorTargetWorld, radius, prog));
            }
        }
        return out != null ? out : Collections.emptyList();
    }

    /** Resets all active charge state on client level unload / disconnect. */
    public static void resetState() {
        ACTIVE.clear();
        SCRATCH_CASTERS.clear();
    }

    /** Advances charge outro state and pre-syncs active Explosion casters once per client tick. */
    public static void clientTick() {
        Minecraft mc = Minecraft.getInstance();
        if (mc == null || mc.level == null) {
            resetState();
            return;
        }
        long tick = mc.level.getGameTime();
        Iterator<Map.Entry<UUID, ChargeState>> it = ACTIVE.entrySet().iterator();
        while (it.hasNext()) {
            ChargeState s = it.next().getValue();
            if (s.releasing) {
                s.outroTicks++;
                if (s.outroTicks >= s.outroMaxTicks) {
                    s.releasing = false;
                    s.introTicks = 0;
                    s.outroTicks = 0;
                    s.smoothedProgress = 0.0F;
                    s.smoothedTarget = null;
                    s.anchorCasterWorld = null;
                    s.anchorStaffWorld = null;
                    s.anchorTargetWorld = null;
                }
            } else if (!s.castingNow && s.introTicks > 0) {
                s.releasing = true;
                s.firedRelease = (s.smoothedProgress >= 0.72F);
                s.outroTicks = 0;
                s.outroMaxTicks = s.firedRelease ? 44 : 22;
            }
            if ((s.lastSeenTick < 0L || tick < s.lastSeenTick || tick - s.lastSeenTick > 10L)
                    && s.introTicks <= 0 && !s.releasing) {
                it.remove();
            }
        }

        if (mc.player != null) {
            syncActiveCasters(mc, mc.player.position(), 1.0F, tick, System.nanoTime(), null);
        }
    }

    /**
     * {@link ZoltraakRenderPass.WeatherStageCallback} entry point.
     * Enqueues all active Explosion Magic charge vortex, star, and sky-flare passes into {@link ZoltraakRenderPass}.
     */
    public static void onWeatherStage(ZoltraakLevelRenderState state, RenderPass pass, Matrix4fc modelView) {
        if (state == null || state.isShadowPass()) {
            return;
        }
        float bloom = ZoltraakCinematicClientConfig.getExplosionGlow();
        if (bloom <= 0.004F) {
            return;
        }

        Minecraft mc = Minecraft.getInstance();
        if (mc == null || mc.level == null) {
            return;
        }

        float partial = state.partialTick();
        long gameTick = mc.level.getGameTime();
        long nowNanos = System.nanoTime();
        Vec3 camPos = state.cameraPos();

        SCRATCH_CASTERS.clear();
        boolean anyActive = syncActiveCasters(mc, camPos, partial, gameTick, nowNanos, SCRATCH_CASTERS);
        if (!anyActive) {
            SCRATCH_CASTERS.clear();
            return;
        }

        Matrix4fc viewRot = state.viewRotationMatrix();
        Vec3 camRight = new Vec3(new Vector3f(1.0F, 0.0F, 0.0F).rotate(state.cameraRotation()));
        Vec3 camUp = new Vec3(new Vector3f(0.0F, 1.0F, 0.0F).rotate(state.cameraRotation()));
        double radius = ZoltraakCinematicConfig.getExplosionRadius();
        int gameTickInt = mc.player != null ? mc.player.tickCount : (int) gameTick;
        float time = gameTickInt + partial;
        ChargeSettings cfg = ChargeSettings.load();
        Matrix4f identityMat = new Matrix4f();
        float skyHeight = ZoltraakCinematicClientConfig.getExplosionSkyHeight();
        float skyRingScale = ZoltraakCinematicClientConfig.getExplosionSkyRingScale();

        Vector4f vortexColorMod = ZoltraakPhotonBeamRenderer.bloomColorMod(bloom);
        Vector4f starColorMod = ZoltraakPhotonBeamRenderer.bloomColorMod(Math.max(0.45F, bloom));

        try {
            for (int cIdx = 0; cIdx < SCRATCH_CASTERS.size(); cIdx++) {
                LivingEntity caster = SCRATCH_CASTERS.get(cIdx);
                ChargeState cs = ACTIVE.get(caster.getUUID());
                if (cs == null || (cs.introTicks <= 0 && !cs.releasing)) {
                    continue;
                }

                final boolean releasing = cs.releasing;
                final boolean firedRelease = releasing && cs.firedRelease;
                final float outroT = releasing ? Math.clamp(cs.outroTicks + partial, 0.0F, cs.outroMaxTicks) : 0.0F;
                final float op = releasing ? Math.clamp(outroT / Math.max(1, cs.outroMaxTicks), 0.0F, 1.0F) : 0.0F;
                final float fade = releasing
                        ? (1.0F - ExplosionMagicRenderer.smoothstep(op))
                        : ExplosionMagicRenderer.smoothstep(cs.introTicks / 6.0F);
                if (fade <= 0.008F) {
                    continue;
                }

                final float p = firedRelease ? 1.0F : cs.smoothedProgress;
                final boolean isFpLocal = caster == mc.player && mc.getCameraEntity() == mc.player
                        && state.isFirstPerson();

                Vec3 casterWorld = releasing && cs.anchorCasterWorld != null ? cs.anchorCasterWorld : caster.getPosition(partial);
                Vec3 staffWorld = releasing && cs.anchorStaffWorld != null ? cs.anchorStaffWorld : ZoltraakCinematicBeamEntity.getStaffAnchorPos(caster, partial);
                Vec3 targetWorld = releasing && cs.anchorTargetWorld != null
                        ? cs.anchorTargetWorld
                        : (cs.smoothedTarget != null ? cs.smoothedTarget
                        : ExplosionSpell.computeTargetPosition(mc.level, caster, partial, ZoltraakCinematicConfig.getExplosionCastRange()));

                final Vec3 casterPos = casterWorld.subtract(camPos);
                final Vec3 staffRel = staffWorld.subtract(camPos);
                final Vec3 targetRel = targetWorld.subtract(camPos);
                final boolean skyRingsHandedOff = firedRelease
                        && (outroT >= 6.0F || ExplosionMagicRenderer.hasActiveEntityNear(mc, targetWorld));
                final float fpDamp = isFpLocal ? 0.45F : 1.0F;

                final Vec3d casterD = toVec3d(casterPos);
                final Vec3d staffD = toVec3d(staffRel);
                final Vec3d targetD = toVec3d(targetRel);
                final Vec3d rightD = toVec3d(camRight);
                final Vec3d upD = toVec3d(camUp);

                // PASS 1: EXPLOSION_VORTEX_RING (Modes 0..5 + 4-point star Gaussian halos & parabolic dots)
                ZoltraakPhotonBeamRenderer.submitGeometry(
                        ZoltraakRenderPipelines.EXPLOSION_VORTEX_RING,
                        viewRot, vortexColorMod, null, null, 32768,
                        vortexVc -> {
                            double groundExpand = releasing ? (1.0 + (firedRelease ? 0.16 : 0.08) * ExplosionMagicRenderer.smoothstep(op / 0.72F)) : 1.0;
                            double groundR = (3.2 + 4.4 * ExplosionMagicRenderer.smoothstep(p / 0.42F)) * (isFpLocal ? 0.85 : 1.0) * groundExpand;
                            float gAlpha = fade * (isFpLocal ? 0.72F : 0.96F);

                            // 1a. Pure Radial Gaussian Bloom Floor & Fountain Glow
                            ExplosionMagicRenderer.emitHorizDiscQuad(
                                    vortexVc, identityMat, casterPos.add(0.0, 0.04, 0.0),
                                    groundR * 1.32, 0.0, 0.56F, 0.10F, 0.98F, fade * (isFpLocal ? 0.14F : 0.26F)
                            );
                            ExplosionMagicRenderer.emitBillboardQuad(
                                    vortexVc, identityMat, casterPos.add(0.0, 2.0, 0.0), camRight, camUp,
                                    groundR * 0.72, 2.2, 0.26F, 0.10F, 0.98F, fade * (isFpLocal ? 0.12F : 0.22F) * (releasing ? 0.65F : 1.0F)
                            );

                            // 1b. Opening Blinding Magenta-Pink Orb Flash + Floor & Torso Shockwave Rings
                            if (!releasing && p < 0.28F) {
                                float openP = p / 0.28F;
                                float openFlash = (float) Math.exp(-openP * 2.6) * fade;
                                double burstR = (1.8 + 2.2 * (1.0 - openP)) * (isFpLocal ? 0.28 : 1.0);
                                ExplosionMagicRenderer.emitBillboardQuad(
                                        vortexVc, identityMat, staffRel, camRight, camUp, burstR, burstR,
                                        0.14F, 0.10F, 0.98F, openFlash * (isFpLocal ? 0.36F : 0.82F)
                                );
                                double purpleFloorR = (1.6 + 6.2 * ExplosionMagicRenderer.smoothstep(openP)) * (isFpLocal ? 0.80 : 1.0);
                                float ringFade = (1.0F - openP) * fade * (isFpLocal ? 0.58F : 0.82F);
                                ExplosionMagicRenderer.emitHorizDiscQuad(
                                        vortexVc, identityMat, casterPos.add(0.0, 0.12, 0.0),
                                        purpleFloorR, 0.0, 0.08F, 0.50F, 0.98F, ringFade
                                );
                                double torsoR = (1.4 + 4.4 * ExplosionMagicRenderer.smoothstep(openP)) * (isFpLocal ? 0.72 : 1.0);
                                ExplosionMagicRenderer.emitHorizDiscQuad(
                                        vortexVc, identityMat, casterPos.add(0.0, 1.55, 0.0),
                                        torsoR, 0.0, 0.10F, 0.50F, 0.98F, ringFade * 0.72F
                                );
                            }

                            if (firedRelease && outroT < 20.0F) {
                                float rpWave = outroT / 20.0F;
                                float waveAlpha = (1.0F - ExplosionMagicRenderer.smoothstep(rpWave)) * (isFpLocal ? 0.45F : 0.84F);
                                double shockR = groundR * (0.42 + 1.22 * ExplosionMagicRenderer.smoothstep(rpWave));
                                ExplosionMagicRenderer.emitHorizDiscQuad(
                                        vortexVc, identityMat, casterPos.add(0.0, 0.12, 0.0),
                                        shockR, 0.0, 0.68F, 0.50F, 0.98F, waveAlpha
                                );
                            }

                            // 1c. Ground crimson-gold swirling vortex beneath caster
                            ExplosionMagicRenderer.emitHorizDiscQuad(
                                    vortexVc, identityMat, casterPos.add(0.0, 0.07, 0.0),
                                    groundR, -time * 0.052, p, 0.21F, 0.0F, gAlpha
                            );
                            if (!releasing && p > 0.72F) {
                                float pulsePhase = (p - 0.72F) / 0.28F;
                                float pulseA = (float) Math.sin(pulsePhase * Math.PI) * fade * (isFpLocal ? 0.32F : 0.62F);
                                ExplosionMagicRenderer.emitHorizDiscQuad(
                                        vortexVc, identityMat, casterPos.add(0.0, 0.10, 0.0),
                                        groundR * (0.55 + 0.68 * pulsePhase), 0.0, 0.78F, 0.50F, 0.98F, pulseA
                                );
                            }

                            // 1d. Two overhead crimson vortex rings above the caster
                            double ringLift = releasing ? 0.65 * op : 0.0;
                            double ringWiden = releasing ? (1.0 + 0.12 * op) : 1.0;
                            if (p > 0.10F) {
                                float cRing1 = ExplosionMagicRenderer.smoothstep((p - 0.10F) / 0.18F);
                                ExplosionMagicRenderer.emitHorizDiscQuad(
                                        vortexVc, identityMat, casterPos.add(0.0, 4.4 + ringLift * 0.7, 0.0),
                                        2.5 * ringWiden * (0.72 + 0.28 * cRing1), time * 0.058,
                                        p, 0.33F, 0.5F, cRing1 * fade * 0.92F
                                );
                            }
                            if (p > 0.20F) {
                                float cRing2 = ExplosionMagicRenderer.smoothstep((p - 0.20F) / 0.20F);
                                ExplosionMagicRenderer.emitHorizDiscQuad(
                                        vortexVc, identityMat, casterPos.add(0.0, 7.8 + ringLift, 0.0),
                                        4.2 * ringWiden * (0.72 + 0.28 * cRing2), -time * 0.048,
                                        p, 0.58F, 0.5F, cRing2 * fade * 0.95F
                                );
                            }

                            // 1e. 8 Stacked Target Sky Vortex Rings + Pre-Ignition Core + Inter-Ring Lightning Arcs
                            if (!skyRingsHandedOff && p > 0.12F) {
                                float skyAlpha = firedRelease ? 0.98F : fade * 0.98F;
                                double skySpin = time * 0.055;
                                ExplosionMagicRenderer.emitSkyVortexColumn(
                                        vortexVc, identityMat, targetRel, radius,
                                        p, 1.0F, skyAlpha, ExplosionMagicRenderer.SKY_COLUMN_SEED, skySpin
                                );
                                if (p > 0.54F) {
                                    float coreP = ExplosionMagicRenderer.smoothstep((p - 0.54F) / 0.46F);
                                    Vec3 apexCenter = targetRel.add(0.0, ExplosionMagicRenderer.getSkyApexHeight(radius), 0.0);
                                    double coreR = radius * (0.14 + 0.24 * coreP);
                                    ExplosionMagicRenderer.emitBillboardQuad(
                                            vortexVc, identityMat, apexCenter, camRight, camUp, coreR, coreR,
                                            0.84F + 0.12F * coreP, 0.10F, 0.98F, skyAlpha * coreP * 0.88F
                                    );
                                }
                                if (p > 0.48F) {
                                    float arcCharge = ExplosionMagicRenderer.smoothstep((p - 0.48F) / 0.34F) * skyAlpha;
                                    int stepSeed = (int) (time * 0.65F);
                                    int nRings = ExplosionMagicRenderer.SKY_RING_HEIGHT_FACTORS.length;
                                    for (int b = 0; b < 12; b++) {
                                        float hb1 = ExplosionMagicRenderer.hashFloat(stepSeed * 31 + b * 19 + 7);
                                        float hb2 = ExplosionMagicRenderer.hashFloat(stepSeed * 47 + b * 37 + 13);
                                        int rA = Math.min(nRings - 2, (int) (hb1 * (nRings - 1)));
                                        int rB = Math.min(nRings - 1, rA + 1 + (hb2 > 0.65F ? 1 : 0));
                                        double angA = hb1 * Math.PI * 2.0 + time * 0.04;
                                        double angB = angA + (hb2 - 0.5) * 1.15;
                                        double radA = ExplosionMagicRenderer.getSkyRingRadius(radius, rA) * 0.84;
                                        double radB = ExplosionMagicRenderer.getSkyRingRadius(radius, rB) * 0.84;
                                        Vec3 pA = targetRel.add(Math.cos(angA) * radA, ExplosionMagicRenderer.getSkyRingY(radius, rA), Math.sin(angA) * radA);
                                        Vec3 pB = targetRel.add(Math.cos(angB) * radB, ExplosionMagicRenderer.getSkyRingY(radius, rB), Math.sin(angB) * radB);
                                        double boltW = (0.38 + 0.34 * hb2) * (0.75 + 0.25 * cfg.particleScale());
                                        float seedMode = 0.42F + 0.26F * hb2;
                                        ExplosionMagicRenderer.emitSoftBloomBeamQuad(
                                                vortexVc, identityMat, pA, pB, Vec3.ZERO, boltW, 0.22F, seedMode, arcCharge * 0.92F
                                        );
                                    }
                                }
                            }

                            // 1f. Radial Electric Cyan-Blue Mana Absorption Streams surging into the Staff Orb
                            if (!releasing && (!isFpLocal || p > 0.08F) && p < 0.74F) {
                                emitManaAbsorptionStreams(
                                        vortexVc, identityMat, casterPos, staffRel, camRight,
                                        p, time, fade * (isFpLocal ? 0.42F : 0.90F), isFpLocal
                                );
                            }

                            // 1g. Magenta-Pink Staff Orb Multi-Layer Radial Bloom Corona
                            float orbFade = releasing ? (1.0F - ExplosionMagicRenderer.smoothstep(outroT / (firedRelease ? 15.0F : 12.0F))) : fade;
                            if (orbFade > 0.015F) {
                                double orbExpand = releasing ? (1.0 + 0.42 * ExplosionMagicRenderer.smoothstep(outroT / 10.0F)) : 1.0;
                                double orbSize = (0.54 + 0.68 * Math.pow(p, 1.1)) * (isFpLocal ? 0.34 : 1.0) * orbExpand;
                                ExplosionMagicRenderer.emitBillboardQuad(
                                        vortexVc, identityMat, staffRel, camRight, camUp, orbSize * 2.05, orbSize * 2.05,
                                        releasing && firedRelease ? 0.68F : 0.08F, 0.10F, 0.98F,
                                        orbFade * (0.44F + 0.18F * p) * fpDamp
                                );
                                ExplosionMagicRenderer.emitBillboardQuad(
                                        vortexVc, identityMat, staffRel, camRight, camUp, orbSize * 1.15, orbSize * 1.15,
                                        0.15F, 0.10F, 0.98F, orbFade * (0.72F + 0.14F * p) * (isFpLocal ? 0.60F : 1.0F)
                                );
                                ExplosionMagicRenderer.emitBillboardQuad(
                                        vortexVc, identityMat, staffRel, camRight, camUp, orbSize * 0.52, orbSize * 0.52,
                                        0.98F, 0.10F, 0.98F, orbFade * (isFpLocal ? 0.78F : 0.96F)
                                );
                            }

                            // 1h. Rainbow Shockwave Circle + Golden Converging Cross-Rays + Suction Trails
                            boolean activeRainbow = (!releasing && p > 0.56F) || (firedRelease && outroT < 16.0F);
                            if (activeRainbow) {
                                float rp = Math.clamp((p - 0.56F) / 0.42F, 0.0F, 1.0F);
                                float rEnv = releasing
                                        ? (1.0F - ExplosionMagicRenderer.smoothstep(outroT / 16.0F)) * 0.68F
                                        : (float) Math.sin(rp * Math.PI) * fade;
                                double rExpand = releasing ? (1.0 + 0.78 * ExplosionMagicRenderer.smoothstep(outroT / 16.0F)) : 1.0;
                                double staffRingR = (1.8 + 2.1 * Math.sin(rp * Math.PI * 0.78)) * (isFpLocal ? 0.52 : 1.0) * rExpand;
                                ExplosionMagicRenderer.emitBillboardQuad(
                                        vortexVc, identityMat, staffRel, camRight, camUp,
                                        staffRingR, staffRingR, p, 0.67F, 0.72F, rEnv * 0.94F
                                );

                                float rayFade = releasing ? (1.0F - ExplosionMagicRenderer.smoothstep(outroT / 11.0F)) * 0.75F : rEnv;
                                if (cfg.crossRays() > 0 && rayFade > 0.02F) {
                                    double baseRayLen = staffRingR * (isFpLocal ? 0.88 : 1.38) * cfg.particleScale();
                                    double baseRayW = (isFpLocal ? 0.07 : 0.17) * rayFade * (0.7 + 0.3 * cfg.particleScale());
                                    for (int k = 0; k < cfg.crossRays(); k++) {
                                        double ang = k * (Math.PI / cfg.crossRays()) + 0.32 + time * 0.022;
                                        double lenMult = (cfg.crossRays() > 2 && k % 2 == 1) ? 0.78 : 1.05;
                                        double wMult = (cfg.crossRays() > 2 && k % 2 == 1) ? 0.76 : 1.05;
                                        Vec3 rayDir = camRight.scale(Math.cos(ang)).add(camUp.scale(Math.sin(ang)));
                                        ExplosionMagicRenderer.emitSoftBloomBeamQuad(
                                                vortexVc, identityMat,
                                                staffRel.subtract(rayDir.scale(baseRayLen * lenMult)),
                                                staffRel.add(rayDir.scale(baseRayLen * lenMult)),
                                                Vec3.ZERO, baseRayW * wMult, 0.35F, 0.85F, rayFade * (isFpLocal ? 0.48F : 0.88F)
                                        );
                                    }
                                }

                                if (!releasing) {
                                    int suctionCount = cfg.suctionLines();
                                    for (int s = 0; s < suctionCount; s++) {
                                        float sh = ExplosionMagicRenderer.hashFloat(s * 31 + 5);
                                        float sh2 = ExplosionMagicRenderer.hashFloat(s * 53 + 17);
                                        float sCyc = (time * (0.058F + 0.020F * sh2) + s / (float) suctionCount) % 1.0F;
                                        double sAng = s * (Math.PI * 2.0 / suctionCount) + sh * 0.42;
                                        double rOut = staffRingR * ((1.52 + 0.32 * sh) * (1.0 - 0.86 * sCyc));
                                        Vec3 dir2D = camRight.scale(Math.cos(sAng)).add(camUp.scale(Math.sin(sAng)));
                                        double trailSpan = (0.72 + 0.42 * sh2) * cfg.particleScale();
                                        Vec3 tailP = staffRel.add(dir2D.scale(rOut + trailSpan));
                                        Vec3 headP = staffRel.add(dir2D.scale(Math.max(0.14, rOut - 0.30)));
                                        float sAlpha = rEnv * (float) Math.sin(sCyc * Math.PI) * 0.88F;
                                        ExplosionMagicRenderer.emitSoftBloomBeamQuad(
                                                vortexVc, identityMat, tailP, headP, Vec3.ZERO, 0.10 * cfg.particleScale(), 0.25F, 0.85F, sAlpha
                                        );
                                    }
                                }
                            }

                            // 1i. Rising Golden-Yellow & Orange Blooming Round Spark Dots around caster
                            double outroRise = releasing ? outroT * 0.14 : 0.0;
                            double outroSpread = releasing ? (1.0 + outroT * 0.015) : 1.0;
                            int goldDots = cfg.goldDots();
                            for (int i = 0; i < goldDots; i++) {
                                float h1 = ExplosionMagicRenderer.hashFloat(i * 23 + 3);
                                float h2 = ExplosionMagicRenderer.hashFloat(i * 47 + 11);
                                float h3 = ExplosionMagicRenderer.hashFloat(i * 61 + 29);
                                float cyc = (time * (0.015F + 0.016F * h1) + i / (float) goldDots) % 1.0F;
                                double ang = i * 2.39996 + time * (0.022 + 0.012 * h3) + h2 * 2.0;
                                double rOrb = ((isFpLocal ? 1.5 : 0.7) + (isFpLocal ? 2.6 : 4.6) * Math.sqrt(h2)) * outroSpread;
                                double dy = 0.10 + cyc * (5.2 + 1.8 * p) + outroRise * (0.65 + 0.7 * h1);
                                Vec3 dotPos = casterPos.add(Math.cos(ang) * rOrb, dy, Math.sin(ang) * rOrb);
                                float dotA = fade * (float) Math.sin(cyc * Math.PI) * (0.72F + 0.28F * p);
                                if (dotA <= 0.02F) {
                                    continue;
                                }
                                double dotSz = (0.11 + 0.13 * h1) * cfg.particleScale();
                                ExplosionMagicRenderer.emitBillboardQuad(
                                        vortexVc, identityMat, dotPos, camRight, camUp, dotSz, dotSz,
                                        0.64F + 0.20F * h2, 0.10F, 0.98F, dotA
                                );
                            }

                            // 1j. 4-Point Cross-Star Gaussian Halos + Parabolic Spark Dots (via shared ExplosionChargeGeometry)
                            ExplosionChargeGeometry.emitChargeStarsAndArcLayer(
                                    new MatrixVertexSink(vortexVc, identityMat), true,
                                    casterD, staffD, targetD, rightD, upD,
                                    radius, p, time, fade, releasing, firedRelease, outroT, isFpLocal,
                                    cfg.casterStars(), cfg.arcParticles(), cfg.particleScale(),
                                    skyHeight, skyRingScale
                            );
                        }
                );

                // PASS 2: POSITION_COLOR_ADDITIVE — Crisp 4-Point Cross-Star Cores (via shared ExplosionChargeGeometry)
                ZoltraakPhotonBeamRenderer.submitGeometry(
                        ZoltraakRenderPipelines.POSITION_COLOR_ADDITIVE,
                        viewRot, starColorMod, null, null, 24576,
                        starVc -> ExplosionChargeGeometry.emitChargeStarsAndArcLayer(
                                new MatrixVertexSink(starVc, identityMat), false,
                                casterD, staffD, targetD, rightD, upD,
                                radius, p, time, fade, releasing, firedRelease, outroT, isFpLocal,
                                cfg.casterStars(), cfg.arcParticles(), cfg.particleScale(),
                                skyHeight, skyRingScale
                        )
                );

                // PASS 3: CINEMATIC_FLARE_ADDITIVE — Configurable Anamorphic Horizontal Sky Flare across Target Rings
                if (!firedRelease && p > 0.42F && cfg.skyFlareStrength() > 0.01F && ZoltraakCinematicClientConfig.isLensFlaresEnabled()) {
                    float flareStr = cfg.skyFlareStrength();
                    float glintP = ExplosionMagicRenderer.smoothstep((p - 0.42F) / 0.24F) * fade;
                    Vec3 topRingCenter = targetRel.add(0.0, ExplosionMagicRenderer.getSkyApexHeight(radius), 0.0);
                    double glintW = radius * (1.24 * Math.max(0.35, Math.sqrt(flareStr)));
                    double glintH = 1.45 * (0.65 + 0.35 * flareStr);
                    float outerA = Math.clamp(glintP * Math.min(1.35F, flareStr) * 0.82F, 0.0F, 0.96F);
                    float coreA = Math.clamp(glintP * Math.min(1.50F, flareStr) * 0.92F, 0.0F, 0.98F);
                    ZoltraakPhotonBeamRenderer.submitGeometry(
                            ZoltraakRenderPipelines.CINEMATIC_FLARE_ADDITIVE,
                            viewRot, vortexColorMod, ZoltraakRenderTypes.TEX_GLOW, null, 512,
                            flareVc -> {
                                ExplosionMagicRenderer.emitBillboardQuad(
                                        flareVc, identityMat, topRingCenter, camRight, camUp, glintW, glintH,
                                        1.0F, 0.82F, 0.30F, outerA
                                );
                                ExplosionMagicRenderer.emitBillboardQuad(
                                        flareVc, identityMat, topRingCenter, camRight, camUp, glintW * 0.82, glintH * 0.38,
                                        1.0F, 0.96F, 0.72F, coreA
                                );
                            }
                    );
                }
            }
        } finally {
            SCRATCH_CASTERS.clear();
        }
    }

    private static boolean syncActiveCasters(
            Minecraft mc, Vec3 camOrigin, float partial, long gameTick, long nowNanos, @Nullable List<LivingEntity> outCandidates
    ) {
        boolean anyActive = false;
        for (Entity ent : mc.level.entitiesForRendering()) {
            if (!(ent instanceof LivingEntity living)) {
                continue;
            }
            if (living != mc.player
                    && living.distanceToSqr(camOrigin) > 512.0 * 512.0
                    && (mc.player == null || living.distanceToSqr(mc.player) > 512.0 * 512.0)) {
                continue;
            }

            boolean isCastingExplosion = false;
            float progress = 0.0F;
            ArcanePlayerData data = resolveArcaneData(living);
            if (data != null && data.isCasting() && isExplosionSpellId(data.getCastingSpellId())) {
                isCastingExplosion = true;
                int castDur = data.getCastDuration();
                int castRem = data.getCastDurationRemaining();
                if (castDur > 0) {
                    progress = Math.clamp(1.0F - Math.max(0.0F, castRem - partial) / (float) castDur, 0.0F, 1.0F);
                } else {
                    progress = 0.5F;
                }
            }

            ChargeState state = isCastingExplosion
                    ? ACTIVE.computeIfAbsent(living.getUUID(), k -> new ChargeState())
                    : ACTIVE.get(living.getUUID());
            if (state == null) {
                continue;
            }
            if (outCandidates != null) {
                outCandidates.add(living);
            }
            state.casterEntityId = living.getId();
            state.lastSeenTick = gameTick;
            state.castingNow = isCastingExplosion;

            if (isCastingExplosion) {
                if (state.releasing) {
                    state.releasing = false;
                    state.outroTicks = 0;
                    state.smoothedProgress = 0.0F;
                }
                boolean newTick = state.lastIntroTick != gameTick;
                if (newTick) {
                    state.lastIntroTick = gameTick;
                    if (state.introTicks < 6) {
                        state.introTicks++;
                    }
                }
                if (living == mc.player) {
                    state.smoothedProgress = (progress + 0.15F < state.smoothedProgress)
                            ? progress
                            : Math.max(state.smoothedProgress, progress);
                } else if (newTick) {
                    float stepPerTick = 1.0F / Math.max(20.0F, (float) ZoltraakCinematicConfig.getExplosionCastTimeTicks());
                    state.smoothedProgress = Math.clamp(state.smoothedProgress + stepPerTick, 0.0F, 0.98F);
                }
                Vec3 rawTarget = ExplosionSpell.computeTargetPosition(mc.level, living, partial, ZoltraakCinematicConfig.getExplosionCastRange());
                double dtSec = (state.lastTargetNanos > 0L)
                        ? Math.clamp((nowNanos - state.lastTargetNanos) * 1.0E-9D, 0.0D, 0.1D)
                        : (1.0D / 60.0D);
                state.lastTargetNanos = nowNanos;
                double alpha = 1.0D - Math.exp(-17.0D * dtSec);
                state.smoothedTarget = state.smoothedTarget == null ? rawTarget : state.smoothedTarget.lerp(rawTarget, alpha);
                state.anchorCasterWorld = living.getPosition(partial);
                state.anchorStaffWorld = ZoltraakCinematicBeamEntity.getStaffAnchorPos(living, partial);
                state.anchorTargetWorld = state.smoothedTarget;
            } else if (!state.releasing && state.introTicks > 0) {
                state.releasing = true;
                state.firedRelease = (state.smoothedProgress >= 0.72F);
                state.outroTicks = 0;
                state.outroMaxTicks = state.firedRelease ? 44 : 22;
                if (state.anchorCasterWorld == null) {
                    state.anchorCasterWorld = living.getPosition(partial);
                    state.anchorStaffWorld = ZoltraakCinematicBeamEntity.getStaffAnchorPos(living, partial);
                    state.anchorTargetWorld = state.smoothedTarget != null ? state.smoothedTarget
                            : ExplosionSpell.computeTargetPosition(mc.level, living, partial, ZoltraakCinematicConfig.getExplosionCastRange());
                }
            }

            if (state.introTicks > 0 || state.releasing) {
                anyActive = true;
            }
        }
        return anyActive;
    }

    @Nullable
    private static ArcanePlayerData resolveArcaneData(LivingEntity living) {
        if (living instanceof Player player) {
            return ArcaneServices.get().getPlayerData(player);
        }
        if (living.hasData(ModCinematicAttachments.ARCANE_PLAYER_DATA.get())) {
            return living.getData(ModCinematicAttachments.ARCANE_PLAYER_DATA.get());
        }
        return null;
    }

    private static boolean isExplosionSpellId(@Nullable String spellId) {
        return spellId != null && (spellId.equals(ExplosionSpell.ID.toString()) || spellId.endsWith(":explosion"));
    }

    private static Vec3d toVec3d(Vec3 v) {
        return new Vec3d(v.x, v.y, v.z);
    }

    private static void emitManaAbsorptionStreams(
            VertexConsumer vc, Matrix4f mat,
            Vec3 casterPos, Vec3 staffRel, Vec3 camRight,
            float p, float time, float baseAlpha, boolean isFpLocal
    ) {
        float gatherEnv = ExplosionMagicRenderer.smoothstep((p - 0.02F) / 0.10F)
                * (1.0F - ExplosionMagicRenderer.smoothstep((p - 0.56F) / 0.16F));
        float alpha = baseAlpha * gatherEnv;
        if (alpha <= 0.015F) {
            return;
        }

        double tighten = 1.0 - 0.52 * ExplosionMagicRenderer.smoothstep((p - 0.36F) / 0.34F);
        double absorbPull = 0.62 * ExplosionMagicRenderer.smoothstep((p - 0.44F) / 0.26F);
        Vec3 groundHub = new Vec3(
                Mth.lerp(0.35, casterPos.x, staffRel.x),
                casterPos.y,
                Mth.lerp(0.35, casterPos.z, staffRel.z)
        );

        int totalStreams = 12;
        for (int a = 0; a < totalStreams; a++) {
            float h0 = ExplosionMagicRenderer.hashFloat(a * 29 + 7);
            float h1 = ExplosionMagicRenderer.hashFloat(a * 43 + 19);
            float h2 = ExplosionMagicRenderer.hashFloat(a * 67 + 31);

            double streamAng = a * (Math.PI * 2.0 / totalStreams) + (h0 - 0.5) * 0.26 + time * 0.012;
            double cosA = Math.cos(streamAng);
            double sinA = Math.sin(streamAng);
            double rootR = (isFpLocal ? 2.2 : (2.9 + 1.15 * h1)) * tighten;
            double archH = (isFpLocal ? 1.7 : (2.2 + 1.35 * h2)) * tighten;

            Vec3 root = groundHub.add(cosA * rootR, 0.08, sinA * rootR);
            Vec3 mid1 = groundHub.add(Math.cos(streamAng + 0.07) * (rootR * 0.94), archH * 0.96, Math.sin(streamAng + 0.07) * (rootR * 0.94));
            Vec3 mid2 = staffRel.add(Math.cos(streamAng + 0.03) * (rootR * 0.22), Math.max(0.42, archH * 0.42), Math.sin(streamAng + 0.03) * (rootR * 0.22));
            double plumeW = (isFpLocal ? 0.065 : (0.095 + 0.045 * h2)) * (0.78 + 0.22 * p);

            for (int w = 0; w < 2; w++) {
                double speed = 0.044 + 0.016 * h2;
                double cyc = (time * speed + a * 0.31 + w * 0.50) % 1.0;
                double accelCyc = cyc * (0.62 + 0.38 * cyc);
                double uEndRaw = accelCyc * 1.48 + absorbPull;
                double uStartRaw = uEndRaw - 0.50;
                double uStart = Math.clamp(uStartRaw, 0.0, 1.0);
                double uEnd = Math.clamp(uEndRaw, 0.0, 1.0);
                if (uEnd - uStart <= 0.06) {
                    continue;
                }
                float waveSeed = ((a * 17 + w * 43) % 100) / 100.0F;
                emitCyanStreamPacket(vc, mat, camRight, root, mid1, mid2, staffRel, uStart, uEnd, p, waveSeed, plumeW, alpha);
            }
        }
    }

    private static Vec3 evalCubicBezier(Vec3 a, Vec3 b, Vec3 c, Vec3 d, double u) {
        double mu = 1.0 - u;
        return a.scale(mu * mu * mu)
                .add(b.scale(3.0 * mu * mu * u))
                .add(c.scale(3.0 * mu * u * u))
                .add(d.scale(u * u * u));
    }

    private static void emitCyanStreamPacket(
            VertexConsumer vc, Matrix4f mat, Vec3 fallbackRight,
            Vec3 a, Vec3 b, Vec3 c, Vec3 d,
            double uStart, double uEnd,
            float progress, float seedNorm, double width, float alpha
    ) {
        final int segs = 12;
        Vec3[] pts = new Vec3[segs + 1];
        Vec3[] edges = new Vec3[segs + 1];

        for (int i = 0; i <= segs; i++) {
            double localU = i / (double) segs;
            pts[i] = evalCubicBezier(a, b, c, d, Mth.lerp(localU, uStart, uEnd));
        }

        for (int i = 0; i <= segs; i++) {
            double localU = i / (double) segs;
            Vec3 tang = pts[Math.min(segs, i + 1)].subtract(pts[Math.max(0, i - 1)]);
            Vec3 side = tang.cross(pts[i].scale(-1.0));
            side = side.lengthSqr() < 1.0E-5 ? fallbackRight : side.normalize();
            double packetShape = Math.pow(localU, 0.72) * (1.0F - ExplosionMagicRenderer.smoothstep(0.84F, 1.0F, (float) localU));
            double orbPinch = uEnd > 0.90 ? (1.0 - 0.55 * ExplosionMagicRenderer.smoothstep(0.90F, 1.0F, (float) Mth.lerp(localU, uStart, uEnd))) : 1.0;
            edges[i] = side.scale(width * (0.20 + 0.95 * packetShape) * orbPinch);
        }

        for (int i = 0; i < segs; i++) {
            float lu0 = i / (float) segs;
            float lu1 = (i + 1) / (float) segs;
            Vec3 l0 = pts[i].subtract(edges[i]);
            Vec3 l1 = pts[i + 1].subtract(edges[i + 1]);
            Vec3 r1 = pts[i + 1].add(edges[i + 1]);
            Vec3 r0 = pts[i].add(edges[i]);

            vc.addVertex(mat, (float) l0.x, (float) l0.y, (float) l0.z).setUv(lu0, 0.0F).setColor(progress, seedNorm, 0.84F, alpha);
            vc.addVertex(mat, (float) l1.x, (float) l1.y, (float) l1.z).setUv(lu1, 0.0F).setColor(progress, seedNorm, 0.84F, alpha);
            vc.addVertex(mat, (float) r1.x, (float) r1.y, (float) r1.z).setUv(lu1, 1.0F).setColor(progress, seedNorm, 0.84F, alpha);
            vc.addVertex(mat, (float) r0.x, (float) r0.y, (float) r0.z).setUv(lu0, 1.0F).setColor(progress, seedNorm, 0.84F, alpha);
        }
    }
}
