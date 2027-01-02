// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.client.renderer;

import com.frierenflight.zoltraakcinematic.config.ZoltraakCinematicClientConfig;
import com.frierenflight.zoltraakcinematic.config.ZoltraakCinematicConfig;
import com.frierenflight.zoltraakcinematic.entity.ExplosionMagicEntity;
import com.frierenflight.zoltraakcinematic.logic.SpellMath;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;
import org.joml.Vector3f;
import org.joml.Vector4f;

/**
 * MC 26.4 Renderpearl {@link EntityRenderer} for {@link ExplosionMagicEntity}.
 *
 * <p>Executes the complete 4-stage Megumin Explosion detonation sequence strictly from an
 * entity-free {@link ExplosionRenderState} via {@link ZoltraakRenderPass}:</p>
 * <ul>
 *   <li>Stage 1-3 (t = 0..50): Diagonal launch beam, 8-ring sky vortex column, apex lens-flare slash,
 *       crossed Heavens Pillar, "Ma" vacuum implosion singularity + 24 inward needles, crackling plasma arcs.</li>
 *   <li>Stage 4 (dt = 0..192): Sphere-traced 3D mushroom cloud ({@code explosion_pyroclast}),
 *       dual sculpted 3D Wilson condensation toroids ({@code explosion_dome}), 1.48x corona &amp; twin
 *       Mach shockwave shells, molten crater fissures &amp; lightning arcs ({@code explosion_vortex_ring}),
 *       outer ground dust surge ({@code explosion_dust_wave}), 56 craggy boulders / Yutapon shards,
 *       96 speed streaks, and 160 twinkling aftermath embers.</li>
 * </ul>
 */
public final class ExplosionMagicRenderer
        extends EntityRenderer<ExplosionMagicEntity, ExplosionMagicRenderer.ExplosionRenderState> {

    public static final float BLAST_DURATION = 192.0F;

    public static final double SKY_RING_BASE_LIFT = 22.0;
    public static final float SKY_COLUMN_SEED = 0.42F;
    public static final double[] SKY_RING_HEIGHT_FACTORS = { 0.22, 0.42, 0.64, 0.88, 1.14, 1.42, 1.72, 2.15 };
    public static final double[] SKY_RING_SCALE_FACTORS  = { 0.26, 0.20, 0.46, 0.72, 0.48, 0.38, 0.30, 1.18 };

    private static final float PHI = 1.6180339F;
    private static final float[][] ICO_VERTS = {
            {-1.0F,  PHI, 0.0F}, { 1.0F,  PHI, 0.0F}, {-1.0F, -PHI, 0.0F}, { 1.0F, -PHI, 0.0F},
            { 0.0F, -1.0F,  PHI}, { 0.0F,  1.0F,  PHI}, { 0.0F, -1.0F, -PHI}, { 0.0F,  1.0F, -PHI},
            {  PHI, 0.0F, -1.0F}, {  PHI, 0.0F,  1.0F}, { -PHI, 0.0F, -1.0F}, { -PHI, 0.0F,  1.0F}
    };
    private static final int[][] ICO_FACES = {
            {0,11,5}, {0,5,1}, {0,1,7}, {0,7,10}, {0,10,11},
            {1,5,9}, {5,11,4}, {11,10,2}, {10,7,6}, {7,1,8},
            {3,9,4}, {3,4,2}, {3,2,6}, {3,6,8}, {3,8,9},
            {4,9,5}, {2,4,11}, {6,2,10}, {8,6,7}, {9,8,1}
    };

    private static final float[][] CUBE_VERTS = {
            {-1, -1, -1}, { 1, -1, -1}, { 1,  1, -1}, {-1,  1, -1},
            {-1, -1,  1}, { 1, -1,  1}, { 1,  1,  1}, {-1,  1,  1}
    };
    private static final int[][] CUBE_TRIS = {
            {0, 2, 1}, {0, 3, 2}, {4, 5, 6}, {4, 6, 7},
            {0, 1, 5}, {0, 5, 4}, {3, 7, 6}, {3, 6, 2},
            {0, 4, 7}, {0, 7, 3}, {1, 2, 6}, {1, 6, 5}
    };

    /** Entity-free render snapshot for an {@link ExplosionMagicEntity}. */
    public static final class ExplosionRenderState extends EntityRenderState {
        public float normTime;
        public float dt;
        public double worldTime;
        public double radius = 22.0;
        public int seed = 1337;
        public Vec3 entityPos = Vec3.ZERO;
        public Vec3 relTarget = Vec3.ZERO;
        public Vec3 relStart = Vec3.ZERO;
    }

    public ExplosionMagicRenderer(EntityRendererProvider.Context ctx) {
        super(ctx);
        this.shadowRadius = 0.0F;
    }

    public static double getSkyRingY(double radius, int ringIndex) {
        return (SKY_RING_BASE_LIFT + radius * SKY_RING_HEIGHT_FACTORS[ringIndex])
                * ZoltraakCinematicClientConfig.getExplosionSkyHeight();
    }

    public static double getSkyRingRadius(double radius, int ringIndex) {
        return radius * SKY_RING_SCALE_FACTORS[ringIndex]
                * ZoltraakCinematicClientConfig.getExplosionSkyRingScale();
    }

    public static double getSkyApexHeight(double radius) {
        return getSkyRingY(radius, SKY_RING_HEIGHT_FACTORS.length - 1);
    }

    /** Lifecycle reset hook invoked on client level unload / disconnect. */
    public static void resetState() {
        // Stateless under MC 26.4 EntityRenderState + ZoltraakRenderPass deferred queue.
    }

    /** Returns true if an active {@link ExplosionMagicEntity} exists near {@code targetWorld} (suppresses duplicate charge sky funnel). */
    public static boolean hasActiveEntityNear(Minecraft mc, Vec3 targetWorld) {
        if (mc == null || mc.level == null || targetWorld == null) {
            return false;
        }
        double maxDistSq = 24.0 * 24.0;
        for (Entity e : mc.level.entitiesForRendering()) {
            if (e instanceof ExplosionMagicEntity exp && !exp.isRemoved() && exp.tickCount < 60) {
                if (exp.position().distanceToSqr(targetWorld) <= maxDistSq
                        || exp.getTargetPos().distanceToSqr(targetWorld) <= maxDistSq) {
                    return true;
                }
            }
        }
        return false;
    }

    @Override
    public ExplosionRenderState createRenderState() {
        return new ExplosionRenderState();
    }

    @Override
    protected boolean affectedByCulling(ExplosionMagicEntity entity) {
        return false;
    }

    @Override
    protected AABB getBoundingBoxForCulling(ExplosionMagicEntity entity, float partialTick) {
        double r = Math.max(96.0, entity.getRadius() * 4.5);
        return entity.getBoundingBox().inflate(r, r * 2.0, r);
    }

    @Override
    public boolean shouldRender(ExplosionMagicEntity entity, Frustum camera, double camX, double camY, double camZ, float partialTick) {
        return true;
    }

    @Override
    public void extractRenderState(ExplosionMagicEntity entity, ExplosionRenderState state, float partialTick) {
        super.extractRenderState(entity, state, partialTick);

        float timeScale = entity.getTimeScale();
        float t = (entity.tickCount + partialTick) / timeScale;
        Vec3 entPos = entity.getPosition(partialTick);
        Vec3 targetPos = entity.getTargetPos();
        Vec3 startPos = entity.getStartPos();
        boolean uninitializedSync = entity.tickCount == 0 && targetPos.distanceToSqr(entPos) > 16.0;
        if (uninitializedSync) {
            targetPos = entPos;
        }
        if (startPos.distanceToSqr(targetPos) > 256.0 * 256.0) {
            startPos = targetPos;
        }

        Minecraft mc = Minecraft.getInstance();
        double worldTime = ((mc != null && mc.player != null) ? mc.player.tickCount : entity.tickCount) + partialTick;

        state.normTime = t;
        state.dt = t - ExplosionMagicEntity.DETONATE_TICK;
        state.worldTime = worldTime;
        state.radius = uninitializedSync ? ZoltraakCinematicConfig.getExplosionRadius() : entity.getRadius();
        state.seed = entity.getSeed();
        state.entityPos = entPos;
        state.relTarget = targetPos.subtract(entPos);
        state.relStart = startPos.subtract(entPos);
    }

    @Override
    public void submit(ExplosionRenderState state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState cameraState) {
        float t = state.normTime;
        if (t < 0.0F || t > ExplosionMagicEntity.LIFETIME_TICKS) {
            return;
        }

        Matrix4f mat = new Matrix4f(pose.last().pose());
        Matrix4fc viewRot = cameraState.viewRotationMatrix;
        Vec3 relCam = cameraState.pos.subtract(state.entityPos);
        Vec3 camRight = new Vec3(new Vector3f(1.0F, 0.0F, 0.0F).rotate(cameraState.orientation));
        Vec3 camUp = new Vec3(new Vector3f(0.0F, 1.0F, 0.0F).rotate(cameraState.orientation));

        Vec3 relTarget = state.relTarget;
        Vec3 relStart = state.relStart;
        double radius = state.radius;
        int seed = state.seed;
        float seedNorm = (Math.abs(seed % 1000)) / 1000.0F;
        float dt = state.dt;
        float bloom = ZoltraakCinematicClientConfig.getExplosionGlow();

        // 1. Strike Sequence: Diagonal Beam -> Sky Flare -> Vertical Pillar & 8 Sky Rings fading together (t = 0 .. 50)
        if (t < 50.0F) {
            submitStrikeAndPersistentLaser(viewRot, mat, relTarget, relStart, relCam, camRight, camUp, radius, t, state.worldTime, seed, bloom);
        }

        // 2. Detonation & Slow-Burning Pyroclastic Aftermath Sequence (dt = -0.5 .. 192)
        if (dt >= -0.5F && dt < BLAST_DURATION) {
            float safeDt = Math.max(0.0F, dt);
            float p = Math.clamp(safeDt / BLAST_DURATION, 0.0F, 1.0F);
            float domeP = Math.clamp(safeDt / 160.0F, 0.0F, 1.0F);
            double visualR = radius * ZoltraakCinematicClientConfig.getExplosionDomeScale();
            float blastScale = (float) (Math.pow(Math.clamp(safeDt / 16.0F, 0.0F, 1.0F), 0.34) * (0.85 + 0.16 * domeP));
            double domeRadius = visualR * 0.88 * blastScale;

            Vec3 domeCenter = relTarget.add(0.0, domeRadius * 0.08, 0.0);
            float heatFlash = (float) Math.exp(-safeDt * 0.058);
            float domeFade = 1.0F - smoothstep((domeP - 0.56F) / 0.22F);
            float domeAnimT = safeDt * 0.042F;

            // 2a-1. Hero Adaptive Sphere-Traced 3D Volumetric Anime Mushroom Cloud (dt = 0..186)
            if (safeDt < 186.0F) {
                float pyroP = Math.clamp(safeDt / 186.0F, 0.0F, 1.0F);
                float pyroFade = smoothstep(pyroP / 0.022F) * (1.0F - smoothstep((pyroP - 0.78F) / 0.22F));
                if (pyroFade > 0.006F) {
                    double boundR = visualR * (1.22 + 0.48 * Math.pow(pyroP, 0.42));
                    Vec3 pyroCenter = relTarget.add(0.0, boundR * 0.46, 0.0);
                    boolean camInside = relCam.distanceTo(pyroCenter) <= boundR + 0.25;
                    Vector4f pyroMod = ZoltraakPhotonBeamRenderer.bloomColorMod(Math.max(0.55F, bloom));
                    ZoltraakPhotonBeamRenderer.submitGeometry(
                            ZoltraakRenderPipelines.EXPLOSION_PYROCLAST,
                            viewRot, pyroMod, null, null, 65536,
                            pyroVc -> emitVolumetricMushroomSphere(
                                    pyroVc, mat, pyroCenter, boundR, 18, 28,
                                    (float) boundR, seedNorm,
                                    pyroP, heatFlash, camInside ? 1.0F : 0.0F, pyroFade
                            )
                    );
                }
            }

            // 2a-2. Sculpted Wind-Sheared 3D Wilson Mach Condensation Vapor Rings (waist & crown)
            if (safeDt >= 3.0F && safeDt < 156.0F) {
                double[] waistProfile = new double[4];
                double[] crownProfile = new double[4];
                SpellMath.computeExplosionWilsonTorus(safeDt, false, visualR, waistProfile);
                SpellMath.computeExplosionWilsonTorus(safeDt, true, visualR, crownProfile);
                if (waistProfile[3] > 0.008 || crownProfile[3] > 0.008) {
                    Vector4f wilsonMod = ZoltraakPhotonBeamRenderer.bloomColorMod(Math.max(0.55F, bloom));
                    ZoltraakPhotonBeamRenderer.submitGeometry(
                            ZoltraakRenderPipelines.EXPLOSION_DOME_TRANSLUCENT,
                            viewRot, wilsonMod, null, null, 131072,
                            wilsonVc -> {
                                if (waistProfile[3] > 0.008) {
                                    float wp = Math.clamp((safeDt - 3.0F) / 152.0F, 0.0F, 1.0F);
                                    emitWilsonCondensationTorus(
                                            wilsonVc, mat, relTarget.add(0.0, waistProfile[0], 0.0),
                                            waistProfile[1], waistProfile[2], wp, heatFlash, (float) (waistProfile[3] * 0.56),
                                            domeAnimT, seedNorm * 6.283F
                                    );
                                }
                                if (crownProfile[3] > 0.008) {
                                    float cp = Math.clamp((safeDt - 5.0F) / 133.0F, 0.0F, 1.0F);
                                    emitWilsonCondensationTorus(
                                            wilsonVc, mat, relTarget.add(0.0, crownProfile[0], 0.0),
                                            crownProfile[1], crownProfile[2], cp, heatFlash, (float) (crownProfile[3] * 0.38),
                                            -domeAnimT * 0.85F, seedNorm * 4.12F + 1.2F
                                    );
                                }
                            }
                    );
                }
            }

            Vector4f bloomMod = ZoltraakPhotonBeamRenderer.bloomColorMod(bloom);

            // 2a-3. Exterior 1.48x Volumetric Corona & Double Translucent Supersonic Mach Shockwave Shells
            if (bloom > 0.004F && domeRadius > 0.25 && domeP < 0.86F) {
                ZoltraakPhotonBeamRenderer.submitGeometry(
                        ZoltraakRenderPipelines.EXPLOSION_DOME_ADDITIVE,
                        viewRot, bloomMod, null, null, 196608,
                        haloVc -> {
                            if (domeP < 0.74F && domeFade > 0.005F) {
                                emitPyroclasticExplosionDome(
                                        haloVc, mat, domeCenter, domeRadius * 1.48,
                                        domeP, heatFlash, 1.0F, domeFade * 0.86F, domeAnimT, 0.030F
                                );
                            }
                            if (safeDt < 26.0F) {
                                float sp = safeDt / 26.0F;
                                double pressureR = visualR * (0.68 + 1.24 * Math.pow(sp, 0.50));
                                emitPyroclasticExplosionDome(
                                        haloVc, mat, domeCenter, pressureR,
                                        sp, 1.0F, 0.60F, 1.0F - sp, domeAnimT, 0.015F
                                );
                            }
                            if (safeDt >= 4.0F && safeDt < 42.0F) {
                                float sp2 = (safeDt - 4.0F) / 38.0F;
                                double pressureR2 = visualR * (0.82 + 1.48 * Math.pow(sp2, 0.55));
                                emitPyroclasticExplosionDome(
                                        haloVc, mat, domeCenter, pressureR2,
                                        sp2, 0.65F, 0.60F, (1.0F - sp2) * 0.62F, domeAnimT, 0.012F
                                );
                            }
                        }
                );
            }

            // 2b. Mode 5 Pure Radial Gaussian Blooms, Swirling Gold Flame Arcs & Ground Crater Ripples
            if (bloom > 0.004F) {
                ZoltraakPhotonBeamRenderer.submitGeometry(
                        ZoltraakRenderPipelines.EXPLOSION_VORTEX_RING,
                        viewRot, bloomMod, null, null, 16384,
                        bloomVc -> {
                            if (safeDt < 14.0F) {
                                float flashFade = (float) Math.exp(-safeDt * 0.34) * (1.0F - smoothstep((safeDt - 7.5F) / 6.5F));
                                double flashR = visualR * (1.36 + 1.65 * smoothstep(safeDt / 12.0F));
                                emitHorizDiscQuad(bloomVc, mat, relTarget.add(0.0, 0.14, 0.0), flashR, 0.0, 0.96F, 0.10F, 0.98F, flashFade * 0.82F);
                                double airR = flashR * 0.64;
                                emitBillboardQuad(bloomVc, mat, relTarget.add(0.0, airR * 0.90, 0.0), camRight, camUp, flashR * 0.90, airR, 0.96F, 0.10F, 0.98F, flashFade * 0.76F);
                            }

                            float groundGlowLife = 1.0F - smoothstep(0.0F, 0.90F, p);
                            if (groundGlowLife > 0.01F) {
                                double groundLightR = Math.max(visualR * 1.15, domeRadius * 2.25);
                                float palTint = Mth.lerp(smoothstep(0.28F, 0.78F, domeP), 0.74F, 0.46F);
                                emitHorizDiscQuad(bloomVc, mat, relTarget.add(0.0, 0.07, 0.0), groundLightR, 0.0, palTint, 0.10F, 0.98F, groundGlowLife * 0.46F);
                                if (domeRadius > 0.5 && domeP < 0.74F) {
                                    float baseBlend = (1.0F - smoothstep(0.0F, 0.74F, domeP)) * 0.54F;
                                    emitHorizDiscQuad(bloomVc, mat, relTarget.add(0.0, 0.14, 0.0), domeRadius * 1.28, 0.0, 0.60F, 0.10F, 0.98F, baseBlend);
                                }
                            }

                            if (safeDt < 22.0F && domeRadius > 0.5) {
                                float capAlpha = (1.0F - smoothstep(0.0F, 22.0F, safeDt)) * 0.90F;
                                double capR = visualR * (0.34 + 0.16 * (1.0F - safeDt / 22.0F));
                                emitBillboardQuad(bloomVc, mat, relTarget.add(0.0, domeRadius * 0.98, 0.0), camRight, camUp, capR, capR * 0.65, 0.96F, 0.10F, 0.98F, capAlpha);
                            }

                            if (p >= 0.16F && p < 0.72F && domeRadius > 1.0) {
                                float arcP = (p - 0.16F) / 0.56F;
                                float arcAlpha = (float) Math.sin(arcP * Math.PI) * 0.90F;
                                emitHorizDiscQuad(bloomVc, mat, relTarget.add(0.0, domeRadius * 0.22, 0.0), domeRadius * 1.18, safeDt * 0.032, 0.74F, 0.85F, 0.98F, arcAlpha);
                                emitHorizDiscQuad(bloomVc, mat, relTarget.add(0.0, domeRadius * 0.48, 0.0), domeRadius * 0.94, -safeDt * 0.042 + 1.4, 0.68F, 0.85F, 0.98F, arcAlpha * 0.80F);
                            }

                            if (p >= 0.36F && p < 0.96F) {
                                float hazeP = (p - 0.36F) / 0.60F;
                                float hazeAlpha = (float) Math.sin(hazeP * Math.PI) * 0.46F;
                                double hazeR = visualR * 1.02;
                                emitBillboardQuad(bloomVc, mat, relTarget.add(0.0, hazeR * 0.54, 0.0), camRight, camUp, hazeR * 1.15, hazeR * 0.56, 0.48F, 0.10F, 0.98F, hazeAlpha);
                            }

                            if (safeDt >= 1.0F && safeDt < 188.0F) {
                                float fP = (safeDt - 1.0F) / 187.0F;
                                float fEnv = smoothstep(fP / 0.06F) * (1.0F - smoothstep((fP - 0.58F) / 0.42F));
                                double crackR = visualR * (0.85 + 0.52 * smoothstep(fP / 0.24F));
                                emitHorizDiscQuad(bloomVc, mat, relTarget.add(0.0, 0.12, 0.0), crackR, seedNorm * Math.PI * 2.0, fP, 0.68F, 0.98F, fEnv * 0.94F);
                            }

                            if (safeDt < 58.0F && domeRadius > 1.0) {
                                float boltLife = (1.0F - smoothstep(26.0F, 58.0F, safeDt)) * 0.94F;
                                int boltStep = (int) (safeDt * 0.60F);
                                for (int i = 0; i < 12; i++) {
                                    float hb1 = hashFloat(seed + boltStep * 37 + i * 29 + 5);
                                    float hb2 = hashFloat(seed + boltStep * 53 + i * 41 + 11);
                                    float hb3 = hashFloat(seed + boltStep * 71 + i * 59 + 17);
                                    double thA = hb1 * Math.PI * 2.0;
                                    double phA = (0.08 + 0.65 * hb2) * (Math.PI * 0.5);
                                    double thB = thA + (hb3 - 0.5) * 1.45;
                                    double phB = Math.max(0.05, Math.min(1.42, phA + (hb1 - 0.5) * 0.75));
                                    double surfR = domeRadius * (0.96 + 0.14 * hb3);
                                    Vec3 bA = relTarget.add(Math.cos(phA) * Math.cos(thA) * surfR, Math.sin(phA) * surfR + domeRadius * 0.08, Math.cos(phA) * Math.sin(thA) * surfR);
                                    Vec3 bB = relTarget.add(Math.cos(phB) * Math.cos(thB) * surfR, Math.sin(phB) * surfR + domeRadius * 0.08, Math.cos(phB) * Math.sin(thB) * surfR);
                                    emitSoftBloomBeamQuad(bloomVc, mat, bA, bB, relCam, 0.42 + 0.36 * hb2, 0.18F, 0.42F + 0.26F * hb3, boltLife);
                                }
                            }

                            if (safeDt >= 4.0F && safeDt < 188.0F) {
                                float cP = (safeDt - 4.0F) / 184.0F;
                                float cEnv = smoothstep(cP / 0.10F) * (1.0F - smoothstep((cP - 0.58F) / 0.42F));
                                if (cP > 0.28F) {
                                    float rEnv = (float) Math.sin(Math.min(1.0F, (cP - 0.28F) / 0.68F) * Math.PI) * 0.85F;
                                    emitHorizDiscQuad(bloomVc, mat, relTarget.add(0.0, 0.09, 0.0), visualR * 0.40, 0.0, 0.78F, 0.50F, 0.98F, rEnv);
                                    emitHorizDiscQuad(bloomVc, mat, relTarget.add(0.0, 0.10, 0.0), visualR * 0.68, 0.0, 0.74F, 0.50F, 0.98F, rEnv * 0.76F);
                                    emitHorizDiscQuad(bloomVc, mat, relTarget.add(0.0, 0.11, 0.0), visualR * 0.96, 0.0, 0.68F, 0.50F, 0.98F, rEnv * 0.56F);
                                }
                                int puddles = 22;
                                for (int i = 0; i < puddles; i++) {
                                    float h1 = hashFloat(seed + i * 37 + 201);
                                    float h2 = hashFloat(seed + i * 59 + 211);
                                    double pAng = i * (Math.PI * 2.0 / puddles) + h1 * 0.45;
                                    double pDist = visualR * (0.42 + 1.02 * h2);
                                    double pSize = 0.60 + 0.75 * h1;
                                    Vec3 puddlePos = relTarget.add(Math.cos(pAng) * pDist, 0.09, Math.sin(pAng) * pDist);
                                    emitHorizDiscQuad(bloomVc, mat, puddlePos, pSize, 0.0, 0.74F + 0.10F * h1, 0.10F, 0.98F, cEnv * 0.92F);
                                }
                            }
                        }
                );
            }

            // 2c. Crisp Expanding Outer Orange Shock Ring + Twin Flat Ground Pressure Rings
            if (bloom > 0.004F) {
                ZoltraakPhotonBeamRenderer.submitGeometry(
                        ZoltraakRenderPipelines.POSITION_COLOR_ADDITIVE,
                        viewRot, bloomMod, null, null, 12288,
                        ringVc -> {
                            if (p >= 0.14F && p < 0.72F) {
                                float sp = (p - 0.14F) / 0.58F;
                                float sAlpha = (float) Math.sin(sp * Math.PI) * 0.94F;
                                double shockR = domeRadius * (0.94 + 0.36 * sp);
                                emitThinHorizRing(ringVc, mat, relTarget.add(0.0, domeRadius * 0.24, 0.0), shockR, 0.30, 40, 1.0F, 0.60F, 0.10F, sAlpha);
                            }
                            if (safeDt >= 1.0F && safeDt < 58.0F) {
                                float gp = (safeDt - 1.0F) / 57.0F;
                                float gAlpha = (1.0F - smoothstep(0.32F, 1.0F, gp)) * 0.78F;
                                double gShockR = visualR * (0.72 + 1.92 * Math.pow(gp, 0.54));
                                emitThinHorizRing(ringVc, mat, relTarget.add(0.0, 0.18, 0.0), gShockR, 0.42 * (1.0 - 0.5 * gp), 44, 0.98F, 0.90F, 0.72F, gAlpha);
                            }
                            if (safeDt >= 6.0F && safeDt < 76.0F) {
                                float gp2 = (safeDt - 6.0F) / 70.0F;
                                float gAlpha2 = (1.0F - smoothstep(0.30F, 1.0F, gp2)) * 0.60F;
                                double gShockR2 = visualR * (0.56 + 1.72 * Math.pow(gp2, 0.58));
                                emitThinHorizRing(ringVc, mat, relTarget.add(0.0, 0.14, 0.0), gShockR2, 0.28 * (1.0 - 0.45 * gp2), 40, 1.0F, 0.62F, 0.18F, gAlpha2);
                            }
                        }
                );
            }

            // 2d. Slim Outer Ground Dust Surge + Dark Soot Ejecta
            Vector4f dustMod = ZoltraakPhotonBeamRenderer.bloomColorMod(Math.max(0.55F, bloom));
            ZoltraakPhotonBeamRenderer.submitGeometry(
                    ZoltraakRenderPipelines.EXPLOSION_DUST_WAVE,
                    viewRot, dustMod, null, null, 8192,
                    dustVc -> {
                        if (safeDt >= 1.5F && safeDt < 188.0F) {
                            float dp = Math.clamp((safeDt - 1.5F) / 186.5F, 0.0F, 1.0F);
                            float dFade = smoothstep(dp / 0.04F) * (1.0F - smoothstep((dp - 0.54F) / 0.46F));
                            if (dFade > 0.008F) {
                                int puffCount = 26;
                                double wallR = visualR * (0.76 + 1.48 * Math.pow(dp, 0.52));
                                double halfW = visualR * (0.28 + 0.22 * smoothstep(dp / 0.36F));
                                double halfH = visualR * (0.105 + 0.105 * smoothstep(dp / 0.50F));
                                for (int i = 0; i < puffCount; i++) {
                                    float hj = hashFloat(seed + i * 19 + 307);
                                    float hw = hashFloat(seed + i * 41 + 317);
                                    double ringOffset = (i % 2 == 0) ? 1.0 : 0.84;
                                    double ang = i * (Math.PI * 2.0 / puffCount) + seedNorm * 3.14 + (i % 2) * 0.11 + (hj - 0.5) * 0.14;
                                    double rCur = wallR * ringOffset * (0.92 + 0.14 * hj);
                                    double curW = halfW * (0.88 + 0.28 * hw);
                                    double curH = halfH * (0.86 + 0.30 * hj);
                                    Vec3 puffCenter = relTarget.add(Math.cos(ang) * rCur, curH * (0.84 + 0.16 * hw), Math.sin(ang) * rCur);
                                    float puffSeed = ((i * 53 + Math.abs(seed % 89)) % 100) / 100.0F;
                                    emitBillboardQuad(dustVc, mat, puffCenter, camRight, camUp, curW, curH, dp, puffSeed, 1.0F, dFade * 0.86F);
                                }
                            }
                        }

                        if (safeDt >= 1.5F && safeDt < 124.0F) {
                            float sp = (safeDt - 1.5F) / 122.5F;
                            float smokeAlpha = smoothstep(sp / 0.08F) * (1.0F - smoothstep(0.45F, 0.94F, sp));
                            float tSec = safeDt * 0.032F;
                            int chunkCount = 12;
                            for (int i = 0; i < chunkCount; i++) {
                                float h1 = hashFloat(seed + i * 29 + 401);
                                float h2 = hashFloat(seed + i * 47 + 409);
                                float h3 = hashFloat(seed + i * 61 + 419);
                                double ang = h1 * Math.PI * 2.0 + i * 0.72;
                                double vH = visualR * (0.46 + 0.56 * h2);
                                double vU = visualR * (0.48 + 0.58 * h3);
                                double gx = Math.cos(ang) * (visualR * 0.26 + vH * tSec / (1.0 + tSec * 0.60));
                                double gz = Math.sin(ang) * (visualR * 0.26 + vH * tSec / (1.0 + tSec * 0.60));
                                double gy = 1.2 + vU * tSec - 0.5 * 9.5 * tSec * tSec;
                                if (gy < 0.25) {
                                    continue;
                                }
                                double cSz = 0.82 + 0.96 * h1 + sp * 0.84;
                                Vec3 scPos = relTarget.add(gx, gy, gz);
                                emitBillboardQuad(dustVc, mat, scPos, camRight, camUp, cSz * 1.15, cSz * 0.92, sp, h2, 0.50F, smokeAlpha * 0.44F);
                            }
                        }
                    }
            );

            // 2e. 56 Craggy 3D Dark Boulders, 96 Radial Speed Streaks & 160 Twinkling Embers
            if (safeDt >= 0.2F && safeDt < 190.0F) {
                submitDebrisSparksAndEmbers(viewRot, mat, relTarget, relCam, camRight, camUp, visualR, safeDt, seed, bloom);
            }
        }
    }

    private static void submitStrikeAndPersistentLaser(
            Matrix4fc viewRot, Matrix4f mat,
            Vec3 relTarget, Vec3 relStart, Vec3 relCam, Vec3 camRight, Vec3 camUp,
            double radius, float t, double worldTime, int seed, float bloom
    ) {
        double apexHeight = getSkyApexHeight(radius);
        Vec3 skyApex = relTarget.add(0.0, apexHeight, 0.0);
        Vec3 groundTip = relTarget.add(0.0, 0.15, 0.0);

        Vector4f vortexMod = ZoltraakPhotonBeamRenderer.bloomColorMod(Math.max(0.5F, bloom));
        ZoltraakPhotonBeamRenderer.submitGeometry(
                ZoltraakRenderPipelines.EXPLOSION_VORTEX_RING,
                viewRot, vortexMod, null, null, 24576,
                vortexVc -> {
                    // 1. Inverted-cone sky rings holding steady at 1.0x until apex lock (t=7), converging 1.0 -> 0.72, fading at t=26..50
                    if (t < 50.0F && bloom > 0.004F) {
                        float collapseP = smoothstep((t - 7.0F) / 22.0F);
                        float skyFade = 1.0F - smoothstep((t - 26.0F) / 24.0F);
                        emitSkyVortexColumn(vortexVc, mat, relTarget, radius, 1.0F, 1.0F - 0.28F * collapseP, skyFade, SKY_COLUMN_SEED, worldTime * 0.055);
                    }

                    // 2. Stage 1 (t = 0 .. 26): Diagonal Golden Beam + Tilted Launch Ring & Ignition Flash
                    if (t < 26.0F && relStart.distanceToSqr(skyApex) > 4.0) {
                        Vec3 diagAxis = skyApex.subtract(relStart).normalize();
                        Vec3 beamU = diagAxis.cross(new Vec3(0.0, 1.0, 0.0));
                        beamU = beamU.lengthSqr() < 1.0E-4 ? diagAxis.cross(new Vec3(1.0, 0.0, 0.0)).normalize() : beamU.normalize();
                        Vec3 beamV = diagAxis.cross(beamU).normalize();

                        if (t < 14.5F) {
                            float diagFade = 1.0F - smoothstep((t - 8.5F) / 6.0F);
                            float diagReach = Math.clamp(t / 6.8F, 0.06F, 1.0F);
                            Vec3 diagHead = relStart.lerp(skyApex, diagReach);
                            emitSoftBloomBeamQuad(vortexVc, mat, relStart, diagHead, relCam, 0.78 * diagFade, 0.15F, 0.20F, diagFade * 0.98F);
                        }

                        if (t < 16.0F && bloom > 0.004F) {
                            float mFade = (float) Math.exp(-t * 0.16) * (1.0F - smoothstep((t - 9.0F) / 7.0F));
                            double mRad = 1.45 + 1.85 * smoothstep(t / 5.5F);
                            emitBillboardQuad(vortexVc, mat, relStart, camRight, camUp, mRad * 1.45, mRad * 1.45, 0.72F, 0.10F, 0.98F, mFade * 0.80F);
                            emitBillboardQuad(vortexVc, mat, relStart, camRight, camUp, mRad * 0.85, mRad * 0.85, 0.98F, 0.10F, 0.98F, mFade * 0.96F);
                        }

                        if (bloom > 0.004F) {
                            float ringFade = 1.0F - smoothstep((t - 9.0F) / 17.0F);
                            double launchR = 1.50 + 1.45 * smoothstep(t / 9.5F);
                            Vec3 launchPos = relStart.lerp(skyApex, Math.min(0.16, 0.05 + t * 0.0045));
                            double rotAngle = t * 0.055;
                            Vec3 ru = beamU.scale(Math.cos(rotAngle)).add(beamV.scale(Math.sin(rotAngle)));
                            Vec3 rv = beamU.scale(-Math.sin(rotAngle)).add(beamV.scale(Math.cos(rotAngle)));
                            emitBillboardQuad(vortexVc, mat, launchPos, ru, rv, launchR, launchR, 1.0F, 0.35F, 0.50F, ringFade * 0.94F);
                            emitBillboardQuad(vortexVc, mat, launchPos, ru, rv, launchR * 1.28, launchR * 1.28, 0.66F, 0.10F, 0.98F, ringFade * 0.34F);
                        }
                    }

                    // 3. Stage 2 (t = 6.2 .. 22.0): Super-Wide Horizontal Golden Lens-Flare Slash & Apex Supernova Core
                    if (t >= 6.2F && t < 22.0F && bloom > 0.004F && ZoltraakCinematicClientConfig.isLensFlaresEnabled()) {
                        float flareP = (t - 6.2F) / 15.8F;
                        float flareAlpha = (float) Math.sin(flareP * Math.PI);
                        double slashHalfLen = radius * (1.45 + 0.92 * flareP);
                        double slashHalfW = radius * 0.22 * flareAlpha;
                        emitSoftBloomBeamQuad(
                                vortexVc, mat,
                                skyApex.subtract(camRight.scale(slashHalfLen)),
                                skyApex.add(camRight.scale(slashHalfLen)),
                                relCam, slashHalfW, 0.20F, 0.85F, flareAlpha * 0.98F
                        );
                        emitBillboardQuad(vortexVc, mat, skyApex, camRight, camUp, radius * 0.62, radius * 0.62, 0.96F, 0.10F, 0.98F, flareAlpha * 0.94F);
                    }

                    // 4. Stage 3 (t = 15.0 .. 50.0): Cross-Plane Heavens Pillar -> Needle Pinch -> Vacuum Implosion
                    if (t >= 15.0F && t < 50.0F) {
                        float vAge = t - 15.0F;
                        float strikeReach = Math.clamp(vAge / 4.2F, 0.06F, 1.0F);
                        Vec3 headPos = skyApex.lerp(groundTip, strikeReach);

                        float implodePinch = (t < 28.4F) ? smoothstep((t - 19.2F) / 8.2F) : 1.0F;
                        float pillarFade = 1.0F - smoothstep((t - 26.0F) / 24.0F);
                        float widePhase = Mth.lerp(implodePinch, 1.0F, 0.26F) * pillarFade;
                        double beamHalfW = radius * (0.042 + 0.26 * widePhase) * (0.35F + 0.65F * pillarFade);
                        float pinkTint = 0.46F * (0.45F + 0.55F * implodePinch) * pillarFade;
                        emitCrossedPlasmaPillar(vortexVc, mat, skyApex, headPos, relCam, beamHalfW, pinkTint, 0.15F, pillarFade * 0.98F);

                        float impScale = SpellMath.computeExplosionImplosionCoreScale(t);
                        if (impScale > 0.005F && bloom > 0.004F) {
                            float cp = Math.clamp((t - 18.8F) / 9.2F, 0.0F, 1.0F);
                            float impFade = 1.0F - smoothstep((t - 27.7F) / 0.7F);
                            double coreR = radius * impScale;
                            Vec3 singCenter = relTarget.add(0.0, 0.55, 0.0);
                            emitBillboardQuad(vortexVc, mat, singCenter, camRight, camUp, coreR * 1.45, coreR * 1.45, 0.52F + 0.36F * cp, 0.10F, 0.98F, (0.48F + 0.52F * cp) * impFade);
                            emitBillboardQuad(vortexVc, mat, singCenter, camRight, camUp, coreR * 0.78, coreR * 0.78, 0.98F, 0.10F, 0.98F, (0.65F + 0.35F * cp) * impFade);
                            emitHorizDiscQuad(vortexVc, mat, relTarget.add(0.0, 0.16, 0.0), coreR * 1.85, 0.0, 0.88F, 0.50F, 0.98F, (0.42F + 0.56F * cp) * impFade);

                            if (t >= 19.4F && t < 27.9F) {
                                float suckEnv = smoothstep((t - 19.4F) / 1.4F) * impFade;
                                int needleCount = 24;
                                for (int n = 0; n < needleCount; n++) {
                                    float hn1 = hashFloat(seed + n * 31 + 503);
                                    float hn2 = hashFloat(seed + n * 53 + 521);
                                    float hn3 = hashFloat(seed + n * 73 + 541);
                                    float cyc = ((t - 19.4F) * (0.24F + 0.14F * hn2) + n / (float) needleCount) % 1.0F;
                                    float accel = cyc * cyc;
                                    double theta = hn1 * Math.PI * 2.0 + n * 0.618;
                                    double elev = (0.04 + 0.58 * hn3) * (Math.PI * 0.5);
                                    Vec3 dir = new Vec3(Math.cos(elev) * Math.cos(theta), Math.sin(elev), Math.cos(elev) * Math.sin(theta));
                                    double rHead = radius * Mth.lerp(accel, 1.55, 0.06);
                                    double len = radius * (0.14 + 0.24 * (1.0 - accel)) * (0.65 + 0.55 * hn2);
                                    Vec3 pOuter = singCenter.add(dir.scale(rHead + len));
                                    Vec3 pInner = singCenter.add(dir.scale(Math.max(0.15, rHead)));
                                    float na = suckEnv * (float) Math.sin(cyc * Math.PI) * 0.92F;
                                    if (na > 0.02F) {
                                        emitSoftBloomBeamQuad(vortexVc, mat, pOuter, pInner, relCam, 0.10 + 0.10 * hn1, 0.25F, 0.85F, na);
                                    }
                                }
                            }
                        }
                    }

                    // 5. Lingering Diagonal Sparkle Trail
                    if (t >= 1.0F && t < 24.0F && bloom > 0.004F && relStart.distanceToSqr(skyApex) > 4.0) {
                        float trailFade = 1.0F - smoothstep(12.0F, 24.0F, t);
                        int trailSparks = 38;
                        for (int i = 0; i < trailSparks; i++) {
                            float h1 = hashFloat(seed + i * 29 + 301);
                            float h2 = hashFloat(seed + i * 53 + 313);
                            double u = (i + 0.5) / (double) trailSparks;
                            if (u > t / 7.0) {
                                continue;
                            }
                            Vec3 base = relStart.lerp(skyApex, u);
                            Vec3 jitter = new Vec3((h1 - 0.5) * 1.6, (h2 - 0.5) * 1.6 - 0.03 * t, ((h1 * 1.7) % 1.0 - 0.5) * 1.6);
                            double sz = (0.18 + 0.22 * h1) * trailFade;
                            emitBillboardQuad(vortexVc, mat, base.add(jitter), camRight, camUp, sz, sz, 0.68F + 0.16F * h2, 0.10F, 0.98F, trailFade * 0.92F);
                        }
                    }

                    // 5b. Crackling Inter-Ring & Vertical Pillar Mana Lightning Arcs
                    if (t >= 4.0F && t < 50.0F && bloom > 0.004F) {
                        float skyFade = 1.0F - smoothstep((t - 26.0F) / 24.0F);
                        float arcFade = smoothstep((t - 4.0F) / 4.0F) * skyFade;
                        int stepSeed = (int) (t * 0.72F);
                        int nRings = SKY_RING_HEIGHT_FACTORS.length;
                        float collapseP = smoothstep((t - 7.0F) / 22.0F);
                        float ringScale = 1.0F - 0.28F * collapseP;

                        if (t < 46.0F) {
                            for (int b = 0; b < 10; b++) {
                                float hb1 = hashFloat(seed + stepSeed * 29 + b * 23 + 3);
                                float hb2 = hashFloat(seed + stepSeed * 43 + b * 37 + 9);
                                int rA = Math.min(nRings - 2, (int) (hb1 * (nRings - 1)));
                                int rB = Math.min(nRings - 1, rA + 1 + (hb2 > 0.62F ? 1 : 0));
                                double angA = hb1 * Math.PI * 2.0 + t * 0.08;
                                double angB = angA + (hb2 - 0.5) * 1.10;
                                double radA = getSkyRingRadius(radius, rA) * ringScale * 0.85;
                                double radB = getSkyRingRadius(radius, rB) * ringScale * 0.85;
                                Vec3 pA = relTarget.add(Math.cos(angA) * radA, getSkyRingY(radius, rA), Math.sin(angA) * radA);
                                Vec3 pB = relTarget.add(Math.cos(angB) * radB, getSkyRingY(radius, rB), Math.sin(angB) * radB);
                                emitSoftBloomBeamQuad(vortexVc, mat, pA, pB, relCam, 0.45 + 0.38 * hb2, 0.16F, 0.42F + 0.26F * hb2, arcFade * 0.94F);
                            }
                        }
                        if (t >= 15.0F) {
                            float pReach = Math.clamp((t - 15.0F) / 4.2F, 0.10F, 1.0F);
                            for (int b = 0; b < 6; b++) {
                                float hb1 = hashFloat(seed + stepSeed * 59 + b * 31 + 17);
                                float hb2 = hashFloat(seed + stepSeed * 71 + b * 47 + 23);
                                double y0 = apexHeight * (0.15 + 0.65 * hb1) * pReach;
                                double y1 = Math.min(apexHeight, y0 + apexHeight * (0.18 + 0.22 * hb2));
                                double a0 = hb1 * Math.PI * 2.0 + t * 0.16;
                                double a1 = a0 + 1.15;
                                double colR = radius * (0.12 + 0.16 * hb2);
                                Vec3 pA = relTarget.add(Math.cos(a0) * colR, y0, Math.sin(a0) * colR);
                                Vec3 pB = relTarget.add(Math.cos(a1) * colR, y1, Math.sin(a1) * colR);
                                emitSoftBloomBeamQuad(vortexVc, mat, pA, pB, relCam, 0.48 + 0.42 * hb2, 0.28F, 0.44F + 0.24F * hb1, arcFade * 0.92F);
                            }
                        }
                    }
                }
        );

        // 6. Coaxial Smoke Rings + Cascading Vertical Rings + Twin Vacuum Rings
        if (t < 38.0F) {
            Vector4f ringMod = ZoltraakPhotonBeamRenderer.bloomColorMod(Math.max(0.45F, bloom));
            ZoltraakPhotonBeamRenderer.submitGeometry(
                    ZoltraakRenderPipelines.POSITION_COLOR_ADDITIVE,
                    viewRot, ringMod, null, null, 16384,
                    ringVc -> {
                        if (t < 13.5F && relStart.distanceToSqr(skyApex) > 4.0) {
                            float diagFade = 1.0F - smoothstep((t - 7.5F) / 6.0F);
                            Vec3 diagAxis = skyApex.subtract(relStart).normalize();
                            double adv = smoothstep(t / 13.5F);
                            emitCoaxialBeamRing(ringVc, mat, relStart.lerp(skyApex, 0.12 + 0.26 * adv), diagAxis, 1.50 + t * 0.14, 0.15, 28, 1.00F, 0.86F, 0.36F, diagFade * 0.78F);
                            emitCoaxialBeamRing(ringVc, mat, relStart.lerp(skyApex, 0.32 + 0.30 * adv), diagAxis, 1.25 + t * 0.12, 0.13, 28, 1.00F, 0.76F, 0.26F, diagFade * 0.66F);
                            emitCoaxialBeamRing(ringVc, mat, relStart.lerp(skyApex, 0.54 + 0.32 * adv), diagAxis, 1.05 + t * 0.10, 0.11, 28, 1.00F, 0.66F, 0.18F, diagFade * 0.54F);
                        }
                        if (t >= 15.5F && t < 38.0F) {
                            float ringAge = t - 15.5F;
                            float rLife = 1.0F - smoothstep(10.0F, 22.5F, ringAge);
                            double[] ringAltitudes = { 0.10, 0.26, 0.46, 0.66, 0.84 };
                            for (int i = 0; i < ringAltitudes.length; i++) {
                                double ry = apexHeight * ringAltitudes[i];
                                double rr = radius * (0.18 + 0.055 * i + 0.032 * ringAge);
                                emitThinHorizRing(ringVc, mat, relTarget.add(0.0, ry, 0.0), rr, 0.15 * rLife, 32, 1.0F, 0.86F, 0.28F, rLife * 0.86F);
                            }
                        }
                        if (t >= 19.0F && t < 28.2F) {
                            float sp = (t - 19.0F) / 9.2F;
                            float sa = (float) Math.sin(sp * Math.PI) * 0.92F;
                            double sR1 = radius * Mth.lerp(smoothstep(sp), 1.32, 0.14);
                            double sR2 = radius * Mth.lerp(sp * sp, 0.92, 0.08);
                            emitThinHorizRing(ringVc, mat, relTarget.add(0.0, 0.18, 0.0), Math.max(0.45, sR1), 0.24, 36, 1.0F, 0.94F, 0.58F, sa);
                            emitThinHorizRing(ringVc, mat, relTarget.add(0.0, 0.14, 0.0), Math.max(0.35, sR2), 0.18, 36, 1.0F, 0.52F, 0.16F, sa * 0.80F);
                        }
                    }
            );
        }

        // 7. Crisp Anamorphic Horizontal Glint on Sky Apex Flare Slash
        if (t >= 6.2F && t < 22.0F && bloom > 0.004F && ZoltraakCinematicClientConfig.isLensFlaresEnabled()) {
            float flareP = (t - 6.2F) / 15.8F;
            float flareAlpha = (float) Math.sin(flareP * Math.PI);
            Vector4f flareMod = ZoltraakPhotonBeamRenderer.bloomColorMod(bloom);
            ZoltraakPhotonBeamRenderer.submitGeometry(
                    ZoltraakRenderPipelines.CINEMATIC_FLARE_ADDITIVE,
                    viewRot, flareMod, ZoltraakRenderTypes.TEX_GLOW, null, 512,
                    flareVc -> emitBillboardQuad(flareVc, mat, skyApex, camRight, camUp, radius * 1.55, 2.0, 1.0F, 0.92F, 0.52F, flareAlpha * 0.88F)
            );
        }
    }

    private static void submitDebrisSparksAndEmbers(
            Matrix4fc viewRot, Matrix4f mat,
            Vec3 relTarget, Vec3 relCam, Vec3 camRight, Vec3 camUp,
            double radius, float dt, int seed, float bloom
    ) {
        float tSec = dt * 0.036F;

        // A. 56 Craggy 3D Dark Rock Boulders & Yutapon Cube Shards
        if (dt < 136.0F) {
            float rockAlpha = 1.0F - smoothstep((dt - 96.0F) / 40.0F);
            if (rockAlpha > 0.01F) {
                Vector4f unitMod = new Vector4f(1.0F, 1.0F, 1.0F, 1.0F);
                ZoltraakPhotonBeamRenderer.submitGeometry(
                        ZoltraakRenderPipelines.POSITION_COLOR_TRANSLUCENT,
                        viewRot, unitMod, null, null, 65536,
                        rockVc -> {
                            int rockCount = 56;
                            for (int i = 0; i < rockCount; i++) {
                                float h1 = hashFloat(seed + i * 19 + 1);
                                float h2 = hashFloat(seed + i * 37 + 2);
                                float h3 = hashFloat(seed + i * 53 + 3);
                                float h4 = hashFloat(seed + i * 71 + 4);

                                double ang = h1 * Math.PI * 2.0 + i * 0.618;
                                double vHoriz = radius * (0.34 + 0.58 * h2);
                                double vUp = radius * (0.46 + 0.72 * h3);
                                double drag = 1.0 / (1.0 + tSec * 0.36);
                                double gx = Math.cos(ang) * (radius * 0.20 + vHoriz * tSec * drag);
                                double gz = Math.sin(ang) * (radius * 0.20 + vHoriz * tSec * drag);
                                double gy = 0.8 + vUp * tSec - 0.5 * 11.2 * tSec * tSec;
                                if (gy < -0.3) {
                                    continue;
                                }

                                double sz = 0.16 + 0.50 * (h4 * h4);
                                Vec3 center = relTarget.add(gx, gy, gz);
                                float spinA = dt * (0.09F + 0.12F * h2) + h1 * 6.28F;
                                float spinB = dt * (0.07F + 0.10F * h3) + h2 * 6.28F;
                                if (i % 3 == 0) {
                                    emitYutaponCubeShard(rockVc, mat, center, relTarget, sz * 1.12, spinA, spinB, i * 23 + seed, rockAlpha);
                                } else {
                                    emitCraggyRockBoulder(rockVc, mat, center, relTarget, sz, spinA, spinB, i * 17 + seed, rockAlpha);
                                }
                            }
                        }
                );
            }
        }

        if (bloom <= 0.004F) {
            return;
        }

        // B & C. 96 Soft-Blooming Radial Speed Streaks + 160 Twinkling Aftermath Embers
        Vector4f fxMod = ZoltraakPhotonBeamRenderer.bloomColorMod(bloom);
        ZoltraakPhotonBeamRenderer.submitGeometry(
                ZoltraakRenderPipelines.EXPLOSION_VORTEX_RING,
                viewRot, fxMod, null, null, 32768,
                fxVc -> {
                    if (dt < 64.0F) {
                        float sparkFade = 1.0F - smoothstep((dt - 24.0F) / 40.0F);
                        int sparkCount = 96;
                        for (int i = 0; i < sparkCount; i++) {
                            float h1 = hashFloat(seed + i * 29 + 11);
                            float h2 = hashFloat(seed + i * 43 + 17);
                            float h3 = hashFloat(seed + i * 61 + 23);

                            double theta = h1 * Math.PI * 2.0;
                            double phi = (0.05 + 0.74 * h2) * (Math.PI * 0.5);
                            Vec3 launchDir = new Vec3(
                                    Math.cos(phi) * Math.cos(theta),
                                    Math.sin(phi),
                                    Math.cos(phi) * Math.sin(theta)
                            );

                            double speed = radius * (0.95 + 1.25 * h3);
                            double travel = speed * tSec * (1.0 / (1.0 + tSec * 1.02));
                            Vec3 pos = relTarget.add(launchDir.scale(radius * 0.26 + travel)).add(0.0, -1.8 * tSec * tSec, 0.0);
                            if (pos.y < -0.2) {
                                continue;
                            }

                            double halfLen = (0.44 + 0.76 * h2) * (0.48 + 0.52 * sparkFade);
                            double halfW = 0.12 + 0.09 * h1;
                            Vec3 tail = pos.subtract(launchDir.scale(halfLen));
                            Vec3 head = pos.add(launchDir.scale(halfLen));
                            emitSoftBloomBeamQuad(fxVc, mat, tail, head, relCam, halfW, 0.10F, 0.85F, sparkFade * 0.96F);
                        }
                    }

                    if (dt >= 10.0F && dt < 190.0F) {
                        float ep = (dt - 10.0F) / 180.0F;
                        float emberEnv = smoothstep(ep / 0.12F) * (1.0F - smoothstep((ep - 0.68F) / 0.32F));
                        int emberCount = 160;
                        for (int i = 0; i < emberCount; i++) {
                            float h1 = hashFloat(seed + i * 31 + 101);
                            float h2 = hashFloat(seed + i * 47 + 107);
                            float h3 = hashFloat(seed + i * 73 + 113);

                            double ang = h1 * Math.PI * 2.0 + tSec * (0.18 + 0.26 * h2);
                            double rDist = radius * (0.12 + 0.88 * Math.sqrt(h2)) * (0.85 + 0.30 * ep);
                            double ey = 0.35 + h3 * (radius * 0.72) + Math.sin(tSec * 1.9 + i) * 0.55 + ep * 4.5;
                            Vec3 ePos = relTarget.add(Math.cos(ang) * rDist, ey, Math.sin(ang) * rDist);

                            float twinkle = 0.48F + 0.52F * (float) Math.sin(dt * (0.22 + 0.16 * h1) + i * 1.7);
                            float ea = emberEnv * twinkle * 0.95F;
                            if (ea <= 0.02F) {
                                continue;
                            }
                            double eSize = 0.16 + 0.20 * h1;
                            emitBillboardQuad(fxVc, mat, ePos, camRight, camUp, eSize, eSize, 0.66F + 0.18F * h2, 0.10F, 0.98F, ea);
                        }
                    }
                }
        );
    }

    // =========================================================================
    // SHARED EXPLOSION GEOMETRY BUILDERS (REUSED BY ExplosionChargeRenderer)
    // =========================================================================

    public static void emitSoftBloomBeamQuad(
            VertexConsumer vc, Matrix4f mat, Vec3 start, Vec3 end, Vec3 relCam,
            double halfW, float progressTint, float seedMode, float alpha
    ) {
        Vec3 axis = end.subtract(start);
        if (axis.lengthSqr() < 1.0E-5) {
            return;
        }
        Vec3 side = axis.cross(relCam.subtract(start));
        if (side.lengthSqr() < 1.0E-5) {
            side = Math.abs(axis.x) > 0.9 * axis.length()
                    ? new Vec3(0.0, halfW, 0.0)
                    : new Vec3(halfW, 0.0, 0.0);
        } else {
            side = side.normalize().scale(halfW);
        }

        Vec3 s0 = start.subtract(side);
        Vec3 s1 = start.add(side);
        Vec3 e1 = end.add(side);
        Vec3 e0 = end.subtract(side);
        float rc = Math.clamp(progressTint, 0.0F, 1.0F);
        float gc = Math.clamp(seedMode, 0.0F, 1.0F);
        float ac = Math.clamp(alpha, 0.0F, 1.0F);

        vc.addVertex(mat, (float) s0.x, (float) s0.y, (float) s0.z).setUv(0.0F, 0.0F).setColor(rc, gc, 0.92F, ac);
        vc.addVertex(mat, (float) e0.x, (float) e0.y, (float) e0.z).setUv(1.0F, 0.0F).setColor(rc, gc, 0.92F, ac);
        vc.addVertex(mat, (float) e1.x, (float) e1.y, (float) e1.z).setUv(1.0F, 1.0F).setColor(rc, gc, 0.92F, ac);
        vc.addVertex(mat, (float) s1.x, (float) s1.y, (float) s1.z).setUv(0.0F, 1.0F).setColor(rc, gc, 0.92F, ac);
    }

    private static void emitCrossedPlasmaPillar(
            VertexConsumer vc, Matrix4f mat, Vec3 start, Vec3 end, Vec3 relCam,
            double halfW, float progressTint, float seedMode, float alpha
    ) {
        emitSoftBloomBeamQuad(vc, mat, start, end, relCam, halfW, progressTint, seedMode, alpha * 0.82F);
        float rc = Math.clamp(progressTint, 0.0F, 1.0F);
        float gc = Math.clamp(seedMode, 0.0F, 1.0F);
        float ac = Math.clamp(alpha * 0.68F, 0.0F, 1.0F);
        double wCross = halfW * 0.84;
        emitBeamPlane(vc, mat, start, end, wCross, 0.0, 0.0, rc, gc, ac);
        emitBeamPlane(vc, mat, start, end, 0.0, 0.0, wCross, rc, gc, ac);
    }

    private static void emitBeamPlane(
            VertexConsumer vc, Matrix4f mat, Vec3 start, Vec3 end,
            double sx, double sy, double sz, float rc, float gc, float ac
    ) {
        vc.addVertex(mat, (float) (start.x - sx), (float) (start.y - sy), (float) (start.z - sz)).setUv(0.0F, 0.0F).setColor(rc, gc, 0.92F, ac);
        vc.addVertex(mat, (float) (end.x - sx), (float) (end.y - sy), (float) (end.z - sz)).setUv(1.0F, 0.0F).setColor(rc, gc, 0.92F, ac);
        vc.addVertex(mat, (float) (end.x + sx), (float) (end.y + sy), (float) (end.z + sz)).setUv(1.0F, 1.0F).setColor(rc, gc, 0.92F, ac);
        vc.addVertex(mat, (float) (start.x + sx), (float) (start.y + sy), (float) (start.z + sz)).setUv(0.0F, 1.0F).setColor(rc, gc, 0.92F, ac);
    }

    private static void emitWilsonCondensationTorus(
            VertexConsumer vc, Matrix4f mat, Vec3 center,
            double majorR, double tubeR, float progress, float heatFlash, float fade,
            float animPhase, float angleOffset
    ) {
        int rings = 14;
        int sectors = 36;
        double tubeXZ = tubeR * 1.50;
        double tubeY = tubeR * 0.44;
        float cr = Math.clamp(progress, 0.0F, 1.0F);
        float cg = Math.clamp(heatFlash, 0.0F, 1.0F);
        float ca = Math.clamp(fade, 0.0F, 1.0F);

        for (int ri = 0; ri < rings; ri++) {
            double phi1 = (ri / (double) rings) * Math.PI * 2.0;
            double phi2 = ((ri + 1) / (double) rings) * Math.PI * 2.0;
            for (int si = 0; si < sectors; si++) {
                float u1 = si / (float) sectors;
                float u2 = (si + 1) / (float) sectors;
                double th1 = u1 * Math.PI * 2.0 + angleOffset + animPhase * 0.18;
                double th2 = u2 * Math.PI * 2.0 + angleOffset + animPhase * 0.18;

                emitWilsonTorusVert(vc, mat, center, majorR, tubeXZ, tubeY, animPhase, phi1, th1, u1, cr, cg, ca);
                emitWilsonTorusVert(vc, mat, center, majorR, tubeXZ, tubeY, animPhase, phi1, th2, u2, cr, cg, ca);
                emitWilsonTorusVert(vc, mat, center, majorR, tubeXZ, tubeY, animPhase, phi2, th2, u2, cr, cg, ca);

                emitWilsonTorusVert(vc, mat, center, majorR, tubeXZ, tubeY, animPhase, phi1, th1, u1, cr, cg, ca);
                emitWilsonTorusVert(vc, mat, center, majorR, tubeXZ, tubeY, animPhase, phi2, th2, u2, cr, cg, ca);
                emitWilsonTorusVert(vc, mat, center, majorR, tubeXZ, tubeY, animPhase, phi2, th1, u1, cr, cg, ca);
            }
        }
    }

    private static void emitWilsonTorusVert(
            VertexConsumer vc, Matrix4f mat, Vec3 center,
            double majorR, double tubeXZ, double tubeY, float animPhase,
            double phi, double th, float u, float cr, float cg, float ca
    ) {
        double cp = Math.cos(phi);
        double sp = Math.sin(phi);
        double ct = Math.cos(th);
        double st = Math.sin(th);

        double billow = 1.0 + 0.22 * Math.sin(th * 5.0 + animPhase * 1.4)
                + 0.14 * Math.cos(th * 9.0 - phi * 2.0 - animPhase * 1.9)
                + 0.08 * Math.sin(th * 13.0 + phi * 1.5 + animPhase * 1.1);
        double localR = majorR + cp * tubeXZ * billow;
        float px = (float) (center.x + localR * st);
        float py = (float) (center.y + sp * tubeY * billow);
        float pz = (float) (center.z + localR * ct);

        double nx = (cp / Math.max(tubeXZ, 0.05)) * st;
        double ny = sp / Math.max(tubeY, 0.05);
        double nz = (cp / Math.max(tubeXZ, 0.05)) * ct;
        double nLen = Math.sqrt(nx * nx + ny * ny + nz * nz);
        if (nLen > 1.0E-5) {
            nx /= nLen;
            ny /= nLen;
            nz /= nLen;
        }
        float vElev = (float) (0.5 + 0.5 * sp);
        vc.addVertex(mat, px, py, pz).setUv(u, vElev).setColor(cr, cg, 0.0F, ca).setNormal((float) nx, (float) ny, (float) nz);
    }

    /** Emits the 8 stacked fiery sky vortex rings above the blast target. */
    public static void emitSkyVortexColumn(
            VertexConsumer vc, Matrix4f mat, Vec3 center, double radius,
            float castProgress, float scaleMult, float alpha, float seedNorm, double spinPhase
    ) {
        if (alpha <= 0.005F) {
            return;
        }
        int ringCount = SKY_RING_HEIGHT_FACTORS.length;
        float denom = Math.max(1.0F, ringCount - 1.0F);
        for (int i = 0; i < ringCount; i++) {
            float appearStart = 0.12F + i * (0.36F / denom);
            float ringReveal = smoothstep((castProgress - appearStart) / 0.14F);
            if (ringReveal <= 0.01F) {
                continue;
            }

            float layerFade = alpha * ringReveal * (0.56F + 0.44F * (i / denom));
            double r = getSkyRingRadius(radius, i) * scaleMult * (0.76 + 0.24 * ringReveal);
            Vec3 pos = center.add(0.0, getSkyRingY(radius, i), 0.0);
            double dirSpin = (i % 2 == 0 ? 1.0 : -1.15) * spinPhase + i * 0.72;
            float tierSeed = SpellMath.computeExplosionRingArchetypeSeed(i);
            emitHorizDiscQuad(vc, mat, pos, r, dirSpin, castProgress, tierSeed, 0.5F, layerFade);
        }
    }

    public static void emitBillboardQuad(
            VertexConsumer vc, Matrix4f mat, Vec3 center, Vec3 right, Vec3 up,
            double halfW, double halfH, float r, float g, float b, float a
    ) {
        Vec3 u = right.scale(halfW);
        Vec3 v = up.scale(halfH);
        float rc = Math.clamp(r, 0.0F, 1.0F);
        float gc = Math.clamp(g, 0.0F, 1.0F);
        float bc = Math.clamp(b, 0.0F, 1.0F);
        float ac = Math.clamp(a, 0.0F, 1.0F);

        Vec3 p0 = center.subtract(u).subtract(v);
        Vec3 p1 = center.add(u).subtract(v);
        Vec3 p2 = center.add(u).add(v);
        Vec3 p3 = center.subtract(u).add(v);

        vc.addVertex(mat, (float) p0.x, (float) p0.y, (float) p0.z).setUv(0.0F, 1.0F).setColor(rc, gc, bc, ac);
        vc.addVertex(mat, (float) p1.x, (float) p1.y, (float) p1.z).setUv(1.0F, 1.0F).setColor(rc, gc, bc, ac);
        vc.addVertex(mat, (float) p2.x, (float) p2.y, (float) p2.z).setUv(1.0F, 0.0F).setColor(rc, gc, bc, ac);
        vc.addVertex(mat, (float) p3.x, (float) p3.y, (float) p3.z).setUv(0.0F, 0.0F).setColor(rc, gc, bc, ac);
    }

    public static void emitHorizDiscQuad(
            VertexConsumer vc, Matrix4f mat, Vec3 center, double radius, double rotRad,
            float r, float g, float b, float a
    ) {
        double c = Math.cos(rotRad) * radius;
        double s = Math.sin(rotRad) * radius;
        Vec3 u = new Vec3(c, 0.0, s);
        Vec3 v = new Vec3(-s, 0.0, c);
        float rc = Math.clamp(r, 0.0F, 1.0F);
        float gc = Math.clamp(g, 0.0F, 1.0F);
        float bc = Math.clamp(b, 0.0F, 1.0F);
        float ac = Math.clamp(a, 0.0F, 1.0F);

        Vec3 p0 = center.subtract(u).subtract(v);
        Vec3 p1 = center.add(u).subtract(v);
        Vec3 p2 = center.add(u).add(v);
        Vec3 p3 = center.subtract(u).add(v);

        vc.addVertex(mat, (float) p0.x, (float) p0.y, (float) p0.z).setUv(0.0F, 1.0F).setColor(rc, gc, bc, ac);
        vc.addVertex(mat, (float) p1.x, (float) p1.y, (float) p1.z).setUv(1.0F, 1.0F).setColor(rc, gc, bc, ac);
        vc.addVertex(mat, (float) p2.x, (float) p2.y, (float) p2.z).setUv(1.0F, 0.0F).setColor(rc, gc, bc, ac);
        vc.addVertex(mat, (float) p3.x, (float) p3.y, (float) p3.z).setUv(0.0F, 0.0F).setColor(rc, gc, bc, ac);
    }

    public static void emitFourPointStar(
            VertexConsumer vc, Matrix4f mat, Vec3 center, Vec3 right, Vec3 up,
            double radius, float r, float g, float b, float a
    ) {
        float rc = Math.clamp(r, 0.0F, 1.0F);
        float gc = Math.clamp(g, 0.0F, 1.0F);
        float bc = Math.clamp(b, 0.0F, 1.0F);
        float ac = Math.clamp(a, 0.0F, 1.0F);

        double waist = radius * 0.22;
        Vec3 tipT = center.add(up.scale(radius));
        Vec3 tipB = center.subtract(up.scale(radius));
        Vec3 tipR = center.add(right.scale(radius));
        Vec3 tipL = center.subtract(right.scale(radius));

        Vec3 wTR = center.add(right.scale(waist)).add(up.scale(waist));
        Vec3 wBR = center.add(right.scale(waist)).subtract(up.scale(waist));
        Vec3 wBL = center.subtract(right.scale(waist)).subtract(up.scale(waist));
        Vec3 wTL = center.subtract(right.scale(waist)).add(up.scale(waist));

        emitTri(vc, mat, center, tipT, wTR, rc, gc, bc, ac);
        emitTri(vc, mat, center, wTR, tipR, rc, gc, bc, ac);
        emitTri(vc, mat, center, tipR, wBR, rc, gc, bc, ac);
        emitTri(vc, mat, center, wBR, tipB, rc, gc, bc, ac);
        emitTri(vc, mat, center, tipB, wBL, rc, gc, bc, ac);
        emitTri(vc, mat, center, wBL, tipL, rc, gc, bc, ac);
        emitTri(vc, mat, center, tipL, wTL, rc, gc, bc, ac);
        emitTri(vc, mat, center, wTL, tipT, rc, gc, bc, ac);
    }

    private static void emitThinHorizRing(
            VertexConsumer vc, Matrix4f mat, Vec3 center, double radius, double halfWidth,
            int segs, float r, float g, float b, float a
    ) {
        float rc = Math.clamp(r, 0.0F, 1.0F);
        float gc = Math.clamp(g, 0.0F, 1.0F);
        float bc = Math.clamp(b, 0.0F, 1.0F);
        float ac = Math.clamp(a, 0.0F, 1.0F);
        double rIn = Math.max(0.1, radius - halfWidth);
        double rOut = radius + halfWidth;

        for (int i = 0; i < segs; i++) {
            double a0 = i * (Math.PI * 2.0 / segs);
            double a1 = (i + 1) * (Math.PI * 2.0 / segs);
            Vec3 i0 = center.add(Math.cos(a0) * rIn, 0.0, Math.sin(a0) * rIn);
            Vec3 o0 = center.add(Math.cos(a0) * rOut, 0.0, Math.sin(a0) * rOut);
            Vec3 o1 = center.add(Math.cos(a1) * rOut, 0.0, Math.sin(a1) * rOut);
            Vec3 i1 = center.add(Math.cos(a1) * rIn, 0.0, Math.sin(a1) * rIn);
            emitTri(vc, mat, i0, o0, o1, rc, gc, bc, ac);
            emitTri(vc, mat, i0, o1, i1, rc, gc, bc, ac);
        }
    }

    private static void emitCoaxialBeamRing(
            VertexConsumer vc, Matrix4f mat, Vec3 center, Vec3 axis,
            double radius, double halfWidth, int segs,
            float r, float g, float b, float a
    ) {
        Vec3 u = axis.cross(new Vec3(0.0, 1.0, 0.0));
        u = u.lengthSqr() < 0.01 ? axis.cross(new Vec3(1.0, 0.0, 0.0)).normalize() : u.normalize();
        Vec3 v = axis.cross(u).normalize();

        float rc = Math.clamp(r, 0.0F, 1.0F);
        float gc = Math.clamp(g, 0.0F, 1.0F);
        float bc = Math.clamp(b, 0.0F, 1.0F);
        float ac = Math.clamp(a, 0.0F, 1.0F);
        double rIn = Math.max(0.05, radius - halfWidth);
        double rOut = radius + halfWidth;

        for (int i = 0; i < segs; i++) {
            double a0 = i * (Math.PI * 2.0 / segs);
            double a1 = (i + 1) * (Math.PI * 2.0 / segs);
            Vec3 dir0 = u.scale(Math.cos(a0)).add(v.scale(Math.sin(a0)));
            Vec3 dir1 = u.scale(Math.cos(a1)).add(v.scale(Math.sin(a1)));
            Vec3 i0 = center.add(dir0.scale(rIn));
            Vec3 o0 = center.add(dir0.scale(rOut));
            Vec3 o1 = center.add(dir1.scale(rOut));
            Vec3 i1 = center.add(dir1.scale(rIn));
            emitTri(vc, mat, i0, o0, o1, rc, gc, bc, ac);
            emitTri(vc, mat, i0, o1, i1, rc, gc, bc, ac);
        }
    }

    public static void emitCraggyRockBoulder(
            VertexConsumer vc, Matrix4f mat, Vec3 center, Vec3 blastOrigin,
            double radius, float rotX, float rotY, int rockSeed, float alpha
    ) {
        float sx = 0.75F + 0.50F * hashFloat(rockSeed + 1);
        float sy = 0.65F + 0.55F * hashFloat(rockSeed + 2);
        float sz = 0.75F + 0.50F * hashFloat(rockSeed + 3);

        Vec3[] v = new Vec3[12];
        for (int i = 0; i < 12; i++) {
            float deform = 0.52F + 0.24F * hashFloat(rockSeed * 13 + i * 7);
            Vector3f p = new Vector3f(
                    ICO_VERTS[i][0] * sx * deform,
                    ICO_VERTS[i][1] * sy * deform,
                    ICO_VERTS[i][2] * sz * deform
            );
            p.rotateX(rotX).rotateY(rotY).mul((float) radius);
            v[i] = center.add(p.x, p.y, p.z);
        }

        Vec3 toBlast = blastOrigin.subtract(center);
        Vec3 blastDir = toBlast.lengthSqr() > 1.0E-4 ? toBlast.normalize() : new Vec3(0.0, -1.0, 0.0);
        Vec3 skyDir = new Vec3(0.35, 0.85, 0.30).normalize();

        for (int[] f : ICO_FACES) {
            Vec3 n = v[f[1]].subtract(v[f[0]]).cross(v[f[2]].subtract(v[f[0]]));
            Vec3 unitN = n.lengthSqr() > 1.0E-6 ? n.normalize() : skyDir;
            double skyDot = unitN.dot(skyDir) * 0.5 + 0.5;
            double blastDot = Math.max(0.0, unitN.dot(blastDir));

            float baseR = (float) (0.045 + 0.08 * skyDot + 0.92 * blastDot * blastDot);
            float baseG = (float) (0.032 + 0.06 * skyDot + 0.42 * blastDot * blastDot);
            float baseB = (float) (0.035 + 0.06 * skyDot + 0.08 * blastDot * blastDot);
            emitTri(vc, mat, v[f[0]], v[f[1]], v[f[2]], Math.clamp(baseR, 0.0F, 1.0F), Math.clamp(baseG, 0.0F, 1.0F), Math.clamp(baseB, 0.0F, 1.0F), alpha);
        }
    }

    private static void emitYutaponCubeShard(
            VertexConsumer vc, Matrix4f mat, Vec3 center, Vec3 blastOrigin,
            double radius, float rotX, float rotY, int shardSeed, float alpha
    ) {
        float sx = 0.65F + 0.55F * hashFloat(shardSeed + 1);
        float sy = 0.55F + 0.65F * hashFloat(shardSeed + 2);
        float sz = 0.65F + 0.55F * hashFloat(shardSeed + 3);
        Vec3[] v = new Vec3[8];
        for (int i = 0; i < 8; i++) {
            Vector3f p = new Vector3f(CUBE_VERTS[i][0] * sx, CUBE_VERTS[i][1] * sy, CUBE_VERTS[i][2] * sz);
            p.rotateX(rotX).rotateY(rotY).mul((float) radius);
            v[i] = center.add(p.x, p.y, p.z);
        }
        Vec3 toBlast = blastOrigin.subtract(center);
        Vec3 blastDir = toBlast.lengthSqr() > 1.0E-4 ? toBlast.normalize() : new Vec3(0.0, -1.0, 0.0);
        for (int[] f : CUBE_TRIS) {
            Vec3 n = v[f[1]].subtract(v[f[0]]).cross(v[f[2]].subtract(v[f[0]]));
            Vec3 unitN = n.lengthSqr() > 1.0E-6 ? n.normalize() : blastDir;
            double bDot = Math.max(0.0, unitN.dot(blastDir));
            float hot = (float) (bDot * bDot * bDot);
            float r = Math.clamp(0.035F + 0.96F * hot, 0.0F, 1.0F);
            float g = Math.clamp(0.025F + 0.46F * hot, 0.0F, 1.0F);
            float b = Math.clamp(0.030F + 0.09F * hot, 0.0F, 1.0F);
            emitTri(vc, mat, v[f[0]], v[f[1]], v[f[2]], r, g, b, alpha);
        }
    }

    private static void emitVolumetricMushroomSphere(
            VertexConsumer vc, Matrix4f mat, Vec3 center, double radius,
            int rings, int sectors, float uBoundRadius, float vSeedNorm,
            float progress, float heatFlash, float insideFlag, float alpha
    ) {
        float cr = Math.clamp(progress, 0.0F, 1.0F);
        float cg = Math.clamp(heatFlash, 0.0F, 1.0F);
        float cb = Math.clamp(insideFlag, 0.0F, 1.0F);
        float ca = Math.clamp(alpha, 0.0F, 1.0F);

        for (int ri = 0; ri < rings; ri++) {
            double phi1 = -Math.PI * 0.5 + (ri / (double) rings) * Math.PI;
            double phi2 = -Math.PI * 0.5 + ((ri + 1) / (double) rings) * Math.PI;
            for (int si = 0; si < sectors; si++) {
                double th1 = (si / (double) sectors) * Math.PI * 2.0;
                double th2 = ((si + 1) / (double) sectors) * Math.PI * 2.0;

                if (ri > 0) {
                    emitVolumeSphereVert(vc, mat, center, radius, phi1, th1, uBoundRadius, vSeedNorm, cr, cg, cb, ca);
                    emitVolumeSphereVert(vc, mat, center, radius, phi1, th2, uBoundRadius, vSeedNorm, cr, cg, cb, ca);
                    emitVolumeSphereVert(vc, mat, center, radius, phi2, th2, uBoundRadius, vSeedNorm, cr, cg, cb, ca);
                }
                if (ri < rings - 1) {
                    emitVolumeSphereVert(vc, mat, center, radius, phi1, th1, uBoundRadius, vSeedNorm, cr, cg, cb, ca);
                    emitVolumeSphereVert(vc, mat, center, radius, phi2, th2, uBoundRadius, vSeedNorm, cr, cg, cb, ca);
                    emitVolumeSphereVert(vc, mat, center, radius, phi2, th1, uBoundRadius, vSeedNorm, cr, cg, cb, ca);
                }
            }
        }
    }

    private static void emitVolumeSphereVert(
            VertexConsumer vc, Matrix4f mat, Vec3 center, double radius,
            double phi, double th, float u, float v,
            float r, float g, float b, float a
    ) {
        float nx = (float) (Math.cos(phi) * Math.sin(th));
        float ny = (float) Math.sin(phi);
        float nz = (float) (Math.cos(phi) * Math.cos(th));
        float px = (float) (center.x + nx * radius);
        float py = (float) (center.y + ny * radius);
        float pz = (float) (center.z + nz * radius);
        vc.addVertex(mat, px, py, pz).setUv(u, v).setColor(r, g, b, a).setNormal(nx, ny, nz);
    }

    private static void emitPyroclasticExplosionDome(
            VertexConsumer vc, Matrix4f mat, Vec3 center, double radius,
            float progress, float heatFlash, float shellLayer, float fade,
            float timeSec, float lobeAmp
    ) {
        int rings = 20;
        int sectors = 36;
        double minPhi = -0.32 * (Math.PI * 0.5);
        double maxPhi = Math.PI * 0.5;
        double xzFlare = shellLayer <= 0.35F ? (1.06 + 0.04 * progress) : 1.04;
        double yStretch = shellLayer <= 0.35F ? (0.98 + 0.12 * smoothstep(progress / 0.65F)) : 1.02;

        float cr = Math.clamp(progress, 0.0F, 1.0F);
        float cg = Math.clamp(heatFlash, 0.0F, 1.0F);
        float cb = Math.clamp(shellLayer, 0.0F, 1.0F);
        float ca = Math.clamp(fade, 0.0F, 1.0F);

        for (int ri = 0; ri < rings; ri++) {
            float tf1 = ri / (float) rings;
            float tf2 = (ri + 1) / (float) rings;
            double phi1 = Mth.lerp(tf1, minPhi, maxPhi);
            double phi2 = Mth.lerp(tf2, minPhi, maxPhi);

            for (int si = 0; si < sectors; si++) {
                float sf1 = si / (float) sectors;
                float sf2 = (si + 1) / (float) sectors;
                double th1 = sf1 * Math.PI * 2.0;
                double th2 = sf2 * Math.PI * 2.0;

                emitPyroVertex(vc, mat, center, radius, xzFlare, yStretch, lobeAmp, timeSec, phi1, th1, sf1, tf1, cr, cg, cb, ca);
                emitPyroVertex(vc, mat, center, radius, xzFlare, yStretch, lobeAmp, timeSec, phi1, th2, sf2, tf1, cr, cg, cb, ca);
                emitPyroVertex(vc, mat, center, radius, xzFlare, yStretch, lobeAmp, timeSec, phi2, th2, sf2, tf2, cr, cg, cb, ca);
                if (ri < rings - 1) {
                    emitPyroVertex(vc, mat, center, radius, xzFlare, yStretch, lobeAmp, timeSec, phi1, th1, sf1, tf1, cr, cg, cb, ca);
                    emitPyroVertex(vc, mat, center, radius, xzFlare, yStretch, lobeAmp, timeSec, phi2, th2, sf2, tf2, cr, cg, cb, ca);
                    emitPyroVertex(vc, mat, center, radius, xzFlare, yStretch, lobeAmp, timeSec, phi2, th1, sf1, tf2, cr, cg, cb, ca);
                }
            }
        }
    }

    private static void emitPyroVertex(
            VertexConsumer vc, Matrix4f mat, Vec3 center, double radius,
            double xzFlare, double yStretch, float lobeAmp, float timeSec,
            double phi, double th, float u, float v,
            float r, float g, float b, float a
    ) {
        double cp = Math.cos(phi);
        double sp = Math.sin(phi);
        double ct = Math.cos(th);
        double st = Math.sin(th);

        double lobeWave = Math.sin(th * 3.0 + timeSec * 1.4) * 0.50
                + Math.cos(th * 5.0 - phi * 2.5 - timeSec * 1.9) * 0.35
                + Math.sin(th * 7.0 + phi * 3.0 + timeSec * 1.1) * 0.15;
        double radScale = 1.0 + lobeAmp * lobeWave * Math.max(0.0, cp);

        float nx = (float) (cp * st);
        float ny = (float) sp;
        float nz = (float) (cp * ct);
        float px = (float) (center.x + nx * radius * xzFlare * radScale);
        float py = (float) (center.y + ny * radius * yStretch * radScale);
        float pz = (float) (center.z + nz * radius * xzFlare * radScale);
        vc.addVertex(mat, px, py, pz).setUv(u, v).setColor(r, g, b, a).setNormal(nx, ny, nz);
    }

    private static void emitTri(
            VertexConsumer vc, Matrix4f mat, Vec3 a, Vec3 b, Vec3 c,
            float r, float g, float bl, float al
    ) {
        vc.addVertex(mat, (float) a.x, (float) a.y, (float) a.z).setColor(r, g, bl, al);
        vc.addVertex(mat, (float) b.x, (float) b.y, (float) b.z).setColor(r, g, bl, al);
        vc.addVertex(mat, (float) c.x, (float) c.y, (float) c.z).setColor(r, g, bl, al);
    }

    public static float hashFloat(int n) {
        int x = (n << 13) ^ n;
        return 1.0F - ((x * (x * x * 15731 + 789221) + 1376312589) & 0x7FFFFFFF) / 1073741824.0F * 0.5F;
    }

    public static float smoothstep(float x) {
        float t = Math.clamp(x, 0.0F, 1.0F);
        return t * t * (3.0F - 2.0F * t);
    }

    public static float smoothstep(float edge0, float edge1, float x) {
        if (edge0 > edge1) {
            return 1.0F - smoothstep((x - edge1) / Math.max(1.0E-5F, edge0 - edge1));
        }
        return smoothstep((x - edge0) / Math.max(1.0E-5F, edge1 - edge0));
    }
}
