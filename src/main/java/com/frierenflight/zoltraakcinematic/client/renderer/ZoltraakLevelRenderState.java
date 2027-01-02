// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.client.renderer;

import com.frierenflight.zoltraakcinematic.ZoltraakCinematicMod;
import com.frierenflight.zoltraakcinematic.api.light.ZoltraakLightBridge;
import com.frierenflight.zoltraakcinematic.api.light.ZoltraakLightSnapshot;
import com.frierenflight.zoltraakcinematic.client.renderer.bridge.IShaderPackBridge;
import com.frierenflight.zoltraakcinematic.config.ZoltraakCinematicClientConfig;
import com.frierenflight.zoltraakcinematic.entity.DefenseBarrierEntity;
import com.frierenflight.zoltraakcinematic.entity.ExplosionMagicEntity;
import com.frierenflight.zoltraakcinematic.entity.GargantuaEntity;
import com.frierenflight.zoltraakcinematic.entity.ZoltraakChargeCircleEntity;
import com.frierenflight.zoltraakcinematic.entity.ZoltraakCinematicBeamEntity;
import com.frierenflight.zoltraakcinematic.entity.ZoltraakMode;
import com.frierenflight.zoltraakcinematic.entity.spiegel.MirrorRefractionEntity;
import com.frierenflight.zoltraakcinematic.entity.spiegel.SpiegelCoreEntity;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.device.GpuDevice;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.state.level.LevelRenderState;
import net.minecraft.util.context.ContextKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;
import org.joml.Quaternionf;
import org.joml.Quaternionfc;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Immutable, entity-free level render snapshot extracted once per frame during
 * {@code ExtractLevelRenderStateEvent} and attached to {@link LevelRenderState} via {@link #KEY}.
 *
 * <p>Guarantees ZERO live {@link Entity} references are retained across MC 26.4 Renderpearl
 * render stages ({@code AfterWeather}, {@code OitTranslucent}, {@code AfterLevel}).</p>
 */
public final class ZoltraakLevelRenderState {

    public static final ContextKey<ZoltraakLevelRenderState> KEY =
            new ContextKey<>(ZoltraakCinematicMod.id("level_render_state"));

    public record GargantuaSnapshot(
            int entityId,
            double centerX, double centerY, double centerZ,
            float axisX, float axisY, float axisZ,
            float visualAgeTicks,
            float gravitationalRadius,
            float opened,
            float criticality,
            float blastProgress,
            float brightness,
            int swallowedCount,
            boolean blasting,
            int tearEndTick,
            int criticalEndTick,
            int blastTick,
            int seed,
            boolean displayOnly
    ) {
        public Vec3 center() {
            return new Vec3(centerX, centerY, centerZ);
        }
    }

    public record ExplosionSnapshot(
            int entityId,
            double startX, double startY, double startZ,
            double blastX, double blastY, double blastZ,
            double skyApexX, double skyApexY, double skyApexZ,
            double baseRadius,
            float visualRadius,
            float chargeIntensity,
            float normTime,
            float dt,
            float blastProgress,
            float power,
            int seed
    ) {
        public Vec3 startPos() {
            return new Vec3(startX, startY, startZ);
        }

        public Vec3 blastPos() {
            return new Vec3(blastX, blastY, blastZ);
        }

        public Vec3 skyApexPos() {
            return new Vec3(skyApexX, skyApexY, skyApexZ);
        }
    }

    public record BeamSnapshot(
            int entityId,
            int casterId,
            ZoltraakMode mode,
            boolean black,
            boolean fired,
            boolean impact,
            double originX, double originY, double originZ,
            double dirX, double dirY, double dirZ,
            double endX, double endY, double endZ,
            double normalX, double normalY, double normalZ,
            float rawAge,
            float age,
            float chargeTicks,
            float chargeRatio,
            float scale,
            float beamFront,
            float impactAge,
            float impactDuration,
            float impactScale,
            float beamDurationScale,
            boolean skipMagicCircle
    ) {}

    public record ChargeCircleSnapshot(
            int entityId,
            int ownerId,
            double originX, double originY, double originZ,
            double dirX, double dirY, double dirZ,
            float chargeRatio,
            float disperseProgress,
            float ageTicks,
            boolean charging,
            boolean corrupted
    ) {}

    public record SpiegelCoreSnapshot(
            int entityId,
            double x, double y, double z,
            float ageTicks,
            int exposedTicks,
            boolean blindspotActive,
            int deflectFlashTicks,
            int activeCloneCount,
            float healthRatio
    ) {}

    public record MirrorRefractionSnapshot(
            int entityId,
            double x, double y, double z,
            double normalX, double normalY, double normalZ,
            float ageTicks,
            float openScale,
            float flashStrength,
            float shatterProgress
    ) {}

    public record BarrierSnapshot(
            int entityId,
            int ownerId,
            int mode,
            double x, double y, double z,
            float normalX, float normalY, float normalZ,
            float capacity,
            float maximum,
            float ageTicks,
            boolean dissolving
    ) {}

    private final long gameTime;
    private final float partialTick;
    private final Vec3 cameraPos;
    private final Quaternionf cameraRotation;
    private final Matrix4f viewRotationMatrix;
    private final Matrix4f projectionMatrix;
    private final boolean isFirstPerson;
    private final boolean isShadowPass;
    private final boolean isShaderPackActive;
    private final boolean isZZeroToOne;
    private final boolean isReverseZ;
    private final List<GargantuaSnapshot> gargantuas;
    private final List<ExplosionSnapshot> explosions;
    @Nullable
    private final ExplosionSnapshot primaryExplosion;
    private final List<BeamSnapshot> beams;
    private final List<ChargeCircleSnapshot> chargeCircles;
    private final List<SpiegelCoreSnapshot> spiegelCores;
    private final List<MirrorRefractionSnapshot> mirrorRefractions;
    private final List<BarrierSnapshot> barriers;
    private final ZoltraakClientLightCollector.@Nullable ScreenSpaceSceneBundle impactLightBundle;
    private final ZoltraakLightSnapshot lightSnapshot;

    public ZoltraakLevelRenderState(
            long gameTime,
            float partialTick,
            Vec3 cameraPos,
            Quaternionfc cameraRotation,
            Matrix4fc viewRotationMatrix,
            Matrix4fc projectionMatrix,
            boolean isFirstPerson,
            boolean isShadowPass,
            boolean isShaderPackActive,
            boolean isZZeroToOne,
            boolean isReverseZ,
            List<GargantuaSnapshot> gargantuas,
            List<ExplosionSnapshot> explosions,
            @Nullable ExplosionSnapshot primaryExplosion,
            List<BeamSnapshot> beams,
            List<ChargeCircleSnapshot> chargeCircles,
            List<SpiegelCoreSnapshot> spiegelCores,
            List<MirrorRefractionSnapshot> mirrorRefractions,
            List<BarrierSnapshot> barriers,
            ZoltraakClientLightCollector.@Nullable ScreenSpaceSceneBundle impactLightBundle,
            ZoltraakLightSnapshot lightSnapshot
    ) {
        this.gameTime = gameTime;
        this.partialTick = partialTick;
        this.cameraPos = cameraPos != null ? cameraPos : Vec3.ZERO;
        this.cameraRotation = cameraRotation != null ? new Quaternionf(cameraRotation) : new Quaternionf();
        this.viewRotationMatrix = viewRotationMatrix != null ? new Matrix4f(viewRotationMatrix) : new Matrix4f();
        this.projectionMatrix = projectionMatrix != null ? new Matrix4f(projectionMatrix) : new Matrix4f();
        this.isFirstPerson = isFirstPerson;
        this.isShadowPass = isShadowPass;
        this.isShaderPackActive = isShaderPackActive;
        this.isZZeroToOne = isZZeroToOne;
        this.isReverseZ = isReverseZ;
        this.gargantuas = gargantuas != null ? Collections.unmodifiableList(gargantuas) : Collections.emptyList();
        this.explosions = explosions != null ? Collections.unmodifiableList(explosions) : Collections.emptyList();
        this.primaryExplosion = primaryExplosion;
        this.beams = beams != null ? Collections.unmodifiableList(beams) : Collections.emptyList();
        this.chargeCircles = chargeCircles != null ? Collections.unmodifiableList(chargeCircles) : Collections.emptyList();
        this.spiegelCores = spiegelCores != null ? Collections.unmodifiableList(spiegelCores) : Collections.emptyList();
        this.mirrorRefractions = mirrorRefractions != null ? Collections.unmodifiableList(mirrorRefractions) : Collections.emptyList();
        this.barriers = barriers != null ? Collections.unmodifiableList(barriers) : Collections.emptyList();
        this.impactLightBundle = impactLightBundle;
        this.lightSnapshot = lightSnapshot != null ? lightSnapshot : ZoltraakLightSnapshot.EMPTY;
    }

    public long gameTime() { return gameTime; }
    public float partialTick() { return partialTick; }
    public Vec3 cameraPos() { return cameraPos; }
    public Quaternionfc cameraRotation() { return cameraRotation; }
    public Matrix4fc viewRotationMatrix() { return viewRotationMatrix; }
    public Matrix4fc projectionMatrix() { return projectionMatrix; }
    public boolean isFirstPerson() { return isFirstPerson; }
    public boolean isShadowPass() { return isShadowPass; }
    public boolean isShaderPackActive() { return isShaderPackActive; }
    public boolean isZZeroToOne() { return isZZeroToOne; }
    public boolean isReverseZ() { return isReverseZ; }
    public List<GargantuaSnapshot> gargantuas() { return gargantuas; }
    public List<ExplosionSnapshot> explosions() { return explosions; }
    @Nullable public ExplosionSnapshot primaryExplosion() { return primaryExplosion; }
    public List<BeamSnapshot> beams() { return beams; }
    public List<ChargeCircleSnapshot> chargeCircles() { return chargeCircles; }
    public List<SpiegelCoreSnapshot> spiegelCores() { return spiegelCores; }
    public List<MirrorRefractionSnapshot> mirrorRefractions() { return mirrorRefractions; }
    public List<BarrierSnapshot> barriers() { return barriers; }
    public ZoltraakClientLightCollector.@Nullable ScreenSpaceSceneBundle impactLightBundle() { return impactLightBundle; }
    public ZoltraakLightSnapshot lightSnapshot() { return lightSnapshot; }

    public boolean hasAnyPostWork() {
        return !gargantuas.isEmpty()
                || primaryExplosion != null
                || (impactLightBundle != null && !impactLightBundle.isEmpty());
    }

    /**
     * Extracts an immutable {@link ZoltraakLevelRenderState} during {@code ExtractLevelRenderStateEvent}.
     * Zero live {@link Entity} instances escape this method.
     */
    public static ZoltraakLevelRenderState extract(
            Minecraft mc,
            ClientLevel level,
            Camera camera,
            LevelRenderState levelState,
            float partialTick,
            IShaderPackBridge bridge
    ) {
        CameraRenderState camState = levelState != null ? levelState.cameraRenderState : null;
        Vec3 camPos = (camState != null && camState.pos != null)
                ? camState.pos
                : (camera != null ? camera.position() : Vec3.ZERO);
        Quaternionf camRot = (camState != null && camState.orientation != null)
                ? new Quaternionf(camState.orientation)
                : (camera != null ? new Quaternionf(camera.rotation()) : new Quaternionf());
        Matrix4f viewRot = (camState != null && camState.viewRotationMatrix != null)
                ? new Matrix4f(camState.viewRotationMatrix)
                : new Matrix4f().rotation(new Quaternionf(camRot).conjugate());
        Matrix4f projMat = (camState != null && camState.projectionMatrix != null)
                ? new Matrix4f(camState.projectionMatrix)
                : new Matrix4f();

        boolean firstPerson = camState != null
                ? camState.isFirstPerson
                : (mc != null && mc.options != null && mc.options.getCameraType().isFirstPerson());
        boolean shadowPass = bridge != null && bridge.isShadowPass();
        boolean shaderPackActive = bridge != null && bridge.isShaderPackActive();
        boolean reverseZ = bridge == null || bridge.isReverseZ();

        GpuDevice device = RenderSystem.tryGetDevice();
        boolean zZeroToOne = device != null && device.getDeviceInfo().isZZeroToOne();

        if (level == null || shadowPass) {
            return new ZoltraakLevelRenderState(
                    level != null ? level.getGameTime() : 0L, partialTick,
                    camPos, camRot, viewRot, projMat,
                    firstPerson, shadowPass, shaderPackActive, zZeroToOne, reverseZ,
                    Collections.emptyList(), Collections.emptyList(), null,
                    Collections.emptyList(), Collections.emptyList(), Collections.emptyList(),
                    Collections.emptyList(), Collections.emptyList(),
                    null, ZoltraakLightSnapshot.EMPTY
            );
        }

        List<GargantuaSnapshot> gargantuas = null;
        List<ExplosionSnapshot> explosions = null;
        List<BeamSnapshot> beams = null;
        List<ChargeCircleSnapshot> chargeCircles = null;
        List<SpiegelCoreSnapshot> spiegelCores = null;
        List<MirrorRefractionSnapshot> mirrorRefractions = null;
        List<BarrierSnapshot> barriers = null;

        float domeScale = ZoltraakCinematicClientConfig.getExplosionDomeScale();
        ExplosionSnapshot bestExplosion = null;
        double bestExplosionScore = -1.0d;

        for (Entity entity : level.entitiesForRendering()) {
            if (entity == null || entity.isRemoved()) {
                continue;
            }

            if (entity instanceof GargantuaEntity g && g.isAlive()) {
                Vec3 c = g.centre(partialTick);
                Vec3 axis = g.spinAxis();
                if (axis == null || axis.lengthSqr() < 1.0e-6d) {
                    axis = new Vec3(0.0d, 1.0d, 0.0d);
                }
                if (gargantuas == null) gargantuas = new ArrayList<>(2);
                gargantuas.add(new GargantuaSnapshot(
                        g.getId(),
                        c.x, c.y, c.z,
                        (float) axis.x, (float) axis.y, (float) axis.z,
                        g.getVisualAgeTicks(partialTick),
                        g.gravitationalRadius(partialTick),
                        g.opened(partialTick),
                        g.criticality(partialTick),
                        g.blastProgress(partialTick),
                        g.brightness(partialTick),
                        g.getSwallowedCount(),
                        g.isBlasting(partialTick),
                        g.getTearEndTick(),
                        g.getCriticalEndTick(),
                        g.getBlastTick(),
                        g.getId() * 0x9E3779B9,
                        false
                ));
                continue;
            }

            if (entity instanceof ExplosionMagicEntity exp) {
                float timeScale = Math.max(0.4f, exp.getTimeScale());
                float ageTicks = exp.tickCount + partialTick;
                float normTime = ageTicks / timeScale;
                int detTick = exp.getDetonateTick();
                int lifeTicks = exp.getLifetimeTicks();
                float dt = (ageTicks - detTick) / timeScale;
                float postDur = Math.max(20.0f, (lifeTicks - detTick) / timeScale);
                float blastProg = dt >= 0.0f ? Math.clamp(dt / postDur, 0.0f, 1.0f) : -1.0f;
                double baseRadius = exp.getRadius();
                float visualRadius = (float) (baseRadius * domeScale);
                Vec3 start = exp.getStartPos();
                Vec3 blast = exp.getTargetPos();
                double skyApexH = ZoltraakClientLightCollector.getExplosionSkyRingY(
                        baseRadius, ExplosionChargeGeometry.SKY_RING_HEIGHT_FACTORS.length - 1);
                Vec3 skyApex = blast.add(0.0d, skyApexH, 0.0d);
                float chargeIntensity = normTime < 28.0f ? Math.clamp(normTime / 28.0f, 0.0f, 1.0f) : 0.0f;

                ExplosionSnapshot snap = new ExplosionSnapshot(
                        exp.getId(),
                        start.x, start.y, start.z,
                        blast.x, blast.y, blast.z,
                        skyApex.x, skyApex.y, skyApex.z,
                        baseRadius, visualRadius, chargeIntensity, normTime, dt, blastProg,
                        exp.getPower(), exp.getSeed()
                );
                if (explosions == null) explosions = new ArrayList<>(2);
                explosions.add(snap);

                double dist = Math.max(1.0d, camPos.distanceTo(blast));
                double score = (1.0d + (dt >= 0.0f ? 2.0d : 0.5d)) / dist;
                if (score > bestExplosionScore) {
                    bestExplosionScore = score;
                    bestExplosion = snap;
                }
                continue;
            }

            if (entity instanceof ZoltraakCinematicBeamEntity beam) {
                Vec3 origin = beam.visualOrigin(partialTick);
                Vec3 dir = beam.visualDirection(partialTick);
                Vec3 end = beam.end();
                Vec3 normal = beam.normal();
                if (beams == null) beams = new ArrayList<>(4);
                beams.add(new BeamSnapshot(
                        beam.getId(), beam.casterId(), beam.mode(),
                        beam.black(), beam.fired(), beam.impact(),
                        origin.x, origin.y, origin.z,
                        dir.x, dir.y, dir.z,
                        end.x, end.y, end.z,
                        normal.x, normal.y, normal.z,
                        beam.rawAge(partialTick), beam.age(partialTick),
                        (float) beam.chargeTicks(), beam.chargeRatio(),
                        beam.scale(), (float) beam.beamFront(partialTick),
                        beam.impactAge(), beam.impactDuration(),
                        beam.impactScale(), beam.beamDurationScale(),
                        beam.skipMagicCircle()
                ));
                continue;
            }

            if (entity instanceof ZoltraakChargeCircleEntity circle) {
                Vec3 origin = circle.getVisualOrigin(partialTick);
                Vec3 dir = circle.getVisualDirection(partialTick);
                if (chargeCircles == null) chargeCircles = new ArrayList<>(2);
                chargeCircles.add(new ChargeCircleSnapshot(
                        circle.getId(), circle.getOwnerId(),
                        origin.x, origin.y, origin.z,
                        dir.x, dir.y, dir.z,
                        circle.getSmoothedChargeRatio(partialTick),
                        circle.getDisperseProgress(partialTick),
                        circle.tickCount + partialTick,
                        circle.isCharging(), circle.isCorrupted()
                ));
                continue;
            }

            if (entity instanceof SpiegelCoreEntity core && (core.isAlive() || core.deathTime > 0)) {
                Vec3 pos = core.getPosition(partialTick);
                float maxHp = Math.max(1.0f, core.getMaxHealth());
                if (spiegelCores == null) spiegelCores = new ArrayList<>(2);
                spiegelCores.add(new SpiegelCoreSnapshot(
                        core.getId(), pos.x, pos.y, pos.z,
                        core.tickCount + partialTick,
                        core.getExposedTicks(), core.isBlindspotActive(),
                        core.getDeflectFlashTicks(), core.getActiveCloneCount(),
                        Math.clamp(core.getHealth() / maxHp, 0.0f, 1.0f)
                ));
                continue;
            }

            if (entity instanceof MirrorRefractionEntity mirror && mirror.isAlive()) {
                Vec3 pos = mirror.getPosition(partialTick);
                Vec3 n = mirror.getNormal();
                float ageTicks = mirror.tickCount + partialTick;
                float openScale = Math.clamp(ageTicks / 4.0f, 0.0f, 1.0f);
                float flashStrength = mirror.getReflectFlashTicks() > 0
                        ? Math.clamp((mirror.getReflectFlashTicks() - partialTick) / 8.0f, 0.0f, 1.0f)
                        : 0.0f;
                float shatterProg = mirror.isShattering()
                        ? Math.clamp((mirror.getShatterTicks() + partialTick) / 6.0f, 0.0f, 1.0f)
                        : 0.0f;
                if (mirrorRefractions == null) mirrorRefractions = new ArrayList<>(2);
                mirrorRefractions.add(new MirrorRefractionSnapshot(
                        mirror.getId(), pos.x, pos.y, pos.z,
                        n.x, n.y, n.z,
                        ageTicks, openScale, flashStrength, shatterProg
                ));
                continue;
            }

            if (entity instanceof DefenseBarrierEntity barrier) {
                DefenseBarrierEntity.VisualPose pose = barrier.visualPose(partialTick);
                Vec3 pos = pose.center();
                Vec3 n = pose.normal();
                if (barriers == null) barriers = new ArrayList<>(4);
                barriers.add(new BarrierSnapshot(
                        barrier.getId(),
                        barrier.owner() != null ? barrier.owner().getId() : -1,
                        barrier.mode(),
                        pos.x, pos.y, pos.z,
                        (float) n.x, (float) n.y, (float) n.z,
                        barrier.capacity(), barrier.maximum(),
                        barrier.age(partialTick), barrier.isDissolving()
                ));
            }
        }

        // Fallback to active Explosion channeling anchor if no detonation entity exists yet
        if (bestExplosion == null && mc != null) {
            List<ZoltraakClientLightCollector.ChargeBridgeLight> charges =
                    ZoltraakClientLightCollector.getActiveExplosionCharges(mc, partialTick);
            for (ZoltraakClientLightCollector.ChargeBridgeLight c : charges) {
                if (c != null && c.progress() > 0.28f && c.fade() > 0.01f) {
                    double baseR = c.radius();
                    float visR = (float) (baseR * domeScale);
                    double skyH = ZoltraakClientLightCollector.getExplosionSkyRingY(
                            baseR, ExplosionChargeGeometry.SKY_RING_HEIGHT_FACTORS.length - 1);
                    Vec3 apex = c.targetWorld().add(0.0d, skyH, 0.0d);
                    bestExplosion = new ExplosionSnapshot(
                            -1,
                            c.staffWorld().x, c.staffWorld().y, c.staffWorld().z,
                            c.targetWorld().x, c.targetWorld().y, c.targetWorld().z,
                            apex.x, apex.y, apex.z,
                            baseR, visR, c.progress() * c.fade(),
                            -1.0f, -1.0f, -1.0f, 0.0f, 0
                    );
                    break;
                }
            }
        }

        // Extract screen-space light bundle & ABI v2.0 light snapshot without retaining entities
        boolean wantTerrain = !ZoltraakLightBridge.isNativeTerrainLightingActive()
                && ZoltraakCinematicClientConfig.isWorldGlowActive(shaderPackActive);
        boolean wantVolumetric = !ZoltraakLightBridge.isNativeVolumetricBloomActive();
        ZoltraakClientLightCollector.ScreenSpaceSceneBundle impactBundle = (wantTerrain || wantVolumetric)
                ? ZoltraakClientLightCollector.collectForImpactPost(mc, camPos, partialTick, wantTerrain)
                : null;
        ZoltraakLightSnapshot lightSnapshot = ZoltraakClientLightCollector.collectForBridge(
                camPos.x, camPos.y, camPos.z, partialTick
        );

        return new ZoltraakLevelRenderState(
                level.getGameTime(), partialTick,
                camPos, camRot, viewRot, projMat,
                firstPerson, false, shaderPackActive, zZeroToOne, reverseZ,
                gargantuas != null ? gargantuas : Collections.emptyList(),
                explosions != null ? explosions : Collections.emptyList(),
                bestExplosion,
                beams != null ? beams : Collections.emptyList(),
                chargeCircles != null ? chargeCircles : Collections.emptyList(),
                spiegelCores != null ? spiegelCores : Collections.emptyList(),
                mirrorRefractions != null ? mirrorRefractions : Collections.emptyList(),
                barriers != null ? barriers : Collections.emptyList(),
                impactBundle,
                lightSnapshot
        );
    }
}
