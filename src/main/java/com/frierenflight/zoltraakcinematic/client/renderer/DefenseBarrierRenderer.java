// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.client.renderer;

import com.frierenflight.zoltraakcinematic.config.ZoltraakCinematicClientConfig;
import com.frierenflight.zoltraakcinematic.entity.DefenseBarrierEntity;
import com.frierenflight.zoltraakcinematic.logic.BarrierGeometry;
import com.frierenflight.zoltraakcinematic.logic.SpellMath;
import com.frierenflight.zoltraakcinematic.logic.Vec3d;
import com.mojang.blaze3d.buffers.Std140Builder;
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
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;
import org.joml.Vector3f;
import org.joml.Vector4f;
import org.lwjgl.system.MemoryStack;

import java.nio.ByteBuffer;
import java.util.List;

/**
 * Studio MADHOUSE / Frieren Prismatic Crystal Glass Defensive Magic renderer for MC 26.4 Renderpearl.
 *
 * <p>Renders both the 61-cell hexagonal Directional Aegis and the 492-cell Frequency-7 Geodesic Dome
 * ({@link GeodesicDomeData}) via {@link ZoltraakRenderPipelines#DEFENSE_BARRIER} packing exact
 * 80-byte {@code BarrierPushConstants} ({@code BarrierState}, {@code BarrierOrigin}, {@code ImpactPos},
 * {@code BarrierRight}, {@code BarrierUp}), plus surface-aligned crystalline impact deflection rings,
 * 4-point diamond glints, and 3D Rodrigues tumbling shard shatter.</p>
 */
public final class DefenseBarrierRenderer
        extends EntityRenderer<DefenseBarrierEntity, DefenseBarrierRenderer.BarrierRenderState> {

    /** Exact Vulkan push-constant size matching {@code defense_barrier.fsh} (5 x vec4 = 80 bytes). */
    public static final int BARRIER_PUSH_CONSTANT_BYTES = 80;

    private static final double[] HEX_COS = new double[7];
    private static final double[] HEX_SIN = new double[7];

    static {
        for (int k = 0; k <= 6; k++) {
            double a = (Math.PI / 6.0) + k * Math.PI / 3.0;
            HEX_COS[k] = Math.cos(a);
            HEX_SIN[k] = Math.sin(a);
        }
    }

    /** Entity-free snapshot of a {@link DefenseBarrierEntity} for MC 26.4 Renderpearl submission. */
    public static final class BarrierRenderState extends EntityRenderState {
        public float age;
        public float fade;
        public float life = 1.0F;
        public float upgradeAge = 100.0F;
        public float hitAge = 100.0F;
        public boolean broken;
        public boolean isDome;
        public boolean hasHit;
        public Vec3 poseCenter = Vec3.ZERO;
        public Vec3 poseNormal = new Vec3(0.0, 0.0, 1.0);
        public Vec3 poseRight = new Vec3(1.0, 0.0, 0.0);
        public Vec3 poseUp = new Vec3(0.0, 1.0, 0.0);
        public Vec3 entityPos = Vec3.ZERO;
        public Vec3 hitOffset = Vec3.ZERO;
        public Vec3 wrapForward = new Vec3(0.0, 0.0, 1.0);
        public boolean fpActive;
        public String fpMode = "FULL";
        public float fpOpacity = 1.0F;
    }

    public DefenseBarrierRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.shadowRadius = 0.0F;
    }

    @Override
    public BarrierRenderState createRenderState() {
        return new BarrierRenderState();
    }

    @Override
    protected boolean affectedByCulling(DefenseBarrierEntity entity) {
        return false;
    }

    @Override
    protected AABB getBoundingBoxForCulling(DefenseBarrierEntity entity, float partialTick) {
        return entity.computeBarrierCullingBounds();
    }

    @Override
    public boolean shouldRender(DefenseBarrierEntity entity, Frustum frustum, double camX, double camY, double camZ, float partialTick) {
        return entity.shouldRender(camX, camY, camZ);
    }

    @Override
    public void extractRenderState(DefenseBarrierEntity entity, BarrierRenderState state, float partialTick) {
        super.extractRenderState(entity, state, partialTick);

        state.age = entity.age(partialTick);
        state.fade = entity.fade(partialTick);
        state.life = Math.clamp(entity.capacity() / entity.maximum(), 0.0F, 1.0F);
        state.upgradeAge = entity.upgradeAge(partialTick);
        state.hitAge = entity.hitAge(partialTick);
        state.broken = entity.isBroken();
        state.isDome = entity.mode() == DefenseBarrierEntity.MODE_DOME;
        state.hasHit = state.hitAge >= 0.0F && state.hitAge < 16.0F;

        DefenseBarrierEntity.VisualPose pose = entity.visualPose(partialTick);
        state.poseCenter = pose.center();
        state.poseNormal = pose.normal();
        state.poseRight = pose.right();
        state.poseUp = pose.up();
        state.entityPos = new Vec3(
                Mth.lerp(partialTick, entity.xOld, entity.getX()),
                Mth.lerp(partialTick, entity.yOld, entity.getY()),
                Mth.lerp(partialTick, entity.zOld, entity.getZ())
        );
        state.hitOffset = entity.visualHit(pose);

        LivingEntity owner = entity.owner();
        if (state.isDome && state.upgradeAge < 10.0F && owner != null) {
            Vec3 view = owner.getViewVector(partialTick);
            state.wrapForward = view.lengthSqr() > 1.0E-4 ? view.normalize() : new Vec3(0.0, 0.0, 1.0);
        } else {
            state.wrapForward = new Vec3(0.0, 0.0, 1.0);
        }

        // Resolve first-person comfort flag while Entity & Minecraft camera are live
        state.fpActive = false;
        state.fpMode = "FULL";
        state.fpOpacity = 1.0F;
        Minecraft mc = Minecraft.getInstance();
        if (mc != null && mc.options != null && mc.options.getCameraType().isFirstPerson()
                && mc.player != null && mc.getCameraEntity() == mc.player) {
            String mode = ZoltraakCinematicClientConfig.getBarrierView();
            if (!"FULL".equals(mode)) {
                boolean inside;
                if (state.isDome) {
                    Vec3 camPos = mc.gameRenderer.mainCamera().position();
                    double maxR = DefenseBarrierEntity.DOME_RADIUS + 0.35;
                    inside = camPos.distanceToSqr(pose.center()) <= maxR * maxR;
                } else {
                    inside = owner == mc.player;
                }
                if (inside) {
                    state.fpActive = true;
                    state.fpMode = mode;
                    state.fpOpacity = ZoltraakCinematicClientConfig.getBarrierOpacity();
                }
            }
        }
    }

    @Override
    public void submit(BarrierRenderState state, PoseStack stack, SubmitNodeCollector collector, CameraRenderState cameraState) {
        if (state.fade <= 0.0F) {
            return;
        }

        Vec3 camRight = new Vec3(new Vector3f(1.0F, 0.0F, 0.0F).rotate(cameraState.orientation));
        Vec3 camUp = new Vec3(new Vector3f(0.0F, 1.0F, 0.0F).rotate(cameraState.orientation));
        Vec3 camForward = camUp.cross(camRight).normalize();

        FirstPersonView fpView = state.fpActive
                ? new FirstPersonView(true, state.isDome, state.fpMode, state.fpOpacity, camForward, state.poseCenter.subtract(cameraState.pos))
                : FirstPersonView.INACTIVE;

        Vec3 offset = state.poseCenter.subtract(state.entityPos);
        stack.pushPose();
        stack.translate(offset.x, offset.y, offset.z);
        Matrix4f matrix = new Matrix4f(stack.last().pose());
        Matrix4fc viewRot = cameraState.viewRotationMatrix;

        if (state.isDome) {
            submitDome(state, viewRot, matrix, camRight, camUp, fpView);
        } else {
            submitDirectional(state, viewRot, matrix, camRight, camUp, fpView);
        }

        stack.popPose();
    }

    // =========================================================================
    // 1. 360-DEGREE FREQUENCY-7 GEODESIC CRYSTAL DOME (492 CELLS, 80B PC)
    // =========================================================================

    private static void submitDome(
            BarrierRenderState state, Matrix4fc viewRot, Matrix4f m,
            Vec3 camRight, Vec3 camUp, FirstPersonView fpView
    ) {
        double radius = DefenseBarrierEntity.DOME_RADIUS;
        float age = state.age;
        float fade = state.fade;
        float life = state.life;
        boolean broken = state.broken;
        float hitAge = state.hitAge;
        boolean hasHit = state.hasHit;
        Vec3 hit = state.hitOffset;
        float safeHitAge = Math.max(0.0F, hitAge);
        double hitAgeExp = hasHit ? Math.exp(-safeHitAge * 0.28) : 0.0;
        boolean upgradeMorph = state.upgradeAge < 10.0F;
        float animClock = upgradeMorph ? state.upgradeAge : age;
        Vec3 wrapForward = upgradeMorph ? state.wrapForward : Vec3.ZERO;
        float damage = 1.0F - life;
        float shatter = broken ? (1.0F - fade) : 0.0F;

        float bloomScale = ZoltraakCinematicClientConfig.getBarrierGlow();
        Vector4f surfaceColorMod = ZoltraakPhotonBeamRenderer.bloomColorMod(bloomScale, 0.22F);

        try (MemoryStack mem = MemoryStack.stackPush()) {
            ByteBuffer pc = packBarrierPushConstants(
                    mem, m, life, hitAge, shatter, true, hit, hasHit, (float) radius,
                    new Vec3(1.0, 0.0, 0.0), new Vec3(0.0, 1.0, 0.0), fpView
            );
            ZoltraakPhotonBeamRenderer.submitGeometry(
                    ZoltraakRenderPipelines.DEFENSE_BARRIER,
                    viewRot,
                    surfaceColorMod,
                    null,
                    pc,
                    196608,
                    surface -> {
                        double[] curX = new double[8];
                        double[] curY = new double[8];
                        double[] curZ = new double[8];
                        double[] rotOut = new double[3];

                        for (GeodesicDomeData.Cell cell : GeodesicDomeData.CELLS) {
                            Vec3d norm = cell.center();
                            Vec3d[] verts = cell.vertices();
                            int vCount = verts.length;
                            float cellHash = cell.hash();

                            float ringNorm = upgradeMorph
                                    ? Math.clamp((float) ((1.0 - (norm.x() * wrapForward.x + norm.y() * wrapForward.y + norm.z() * wrapForward.z)) * 0.5), 0.0F, 1.0F)
                                    : (float) Math.abs(norm.y());

                            float tileScale = SpellMath.computeBarrierCellDeploy(animClock, ringNorm, true);
                            if (!broken && fade < 0.999F) {
                                tileScale *= SpellMath.computeBarrierCellDissolve(fade, ringNorm);
                            }
                            if (tileScale <= 0.015F) {
                                continue;
                            }

                            float deployFlash = broken ? 0.0F : SpellMath.computeBarrierCellDeployFlash(animClock, ringNorm, true);
                            double snapOffset = -0.18 * (1.0 - Math.clamp(tileScale, 0.0F, 1.0F));
                            double baseCx = norm.x() * (radius + snapOffset);
                            double baseCy = norm.y() * (radius + snapOffset);
                            double baseCz = norm.z() * (radius + snapOffset);

                            double hdx = baseCx - hit.x, hdy = baseCy - hit.y, hdz = baseCz - hit.z;
                            double distToHitSqr = hdx * hdx + hdy * hdy + hdz * hdz;
                            double distToHit = Math.sqrt(distToHitSqr);

                            float recoil = (!broken && hasHit) ? SpellMath.computeBarrierImpactRecoil(safeHitAge, distToHit) : 0.0F;
                            double hitGlow = hasHit ? hitAgeExp * Math.exp(-distToHitSqr * 0.34) : 0.0;
                            float impactStress = (float) Math.exp(-distToHitSqr * 0.22);

                            double cx = baseCx + norm.x() * recoil;
                            double cy = baseCy + norm.y() * recoil;
                            double cz = baseCz + norm.z() * recoil;
                            double polyScale = tileScale;
                            double tumbleAngle = 0.0;

                            if (broken) {
                                double breachBoost = 1.0 + 1.35 * Math.exp(-distToHitSqr * 0.30);
                                double launch = shatter * (1.75 + cellHash * 1.65) * breachBoost;
                                double gravDrop = -1.35 * shatter * shatter;
                                cx += norm.x() * launch;
                                cy += norm.y() * launch + gravDrop;
                                cz += norm.z() * launch;
                                tumbleAngle = shatter * (3.6 + cellHash * 4.4) * (cellHash > 0.5F ? 1.0 : -1.0);
                                polyScale *= Mth.lerp(shatter * shatter, 0.96F, 0.28F);
                            }

                            float cellStress = Math.clamp(damage * 0.72F + damage * impactStress * 0.65F + shatter * 0.85F, 0.0F, 1.0F);
                            float cellVis = Math.clamp(fade * Math.clamp(tileScale, 0.0F, 1.0F)
                                    * fpView.factor(cx, cy, cz, (float) Math.max(hitGlow, deployFlash * 0.65), true), 0.0F, 1.0F);
                            if (cellVis <= 0.004F) {
                                continue;
                            }

                            Vec3d tAxis = cell.tumbleAxis();
                            for (int k = 0; k < vCount; k++) {
                                Vec3d vp = verts[k];
                                double rx = (vp.x() - norm.x()) * radius * polyScale;
                                double ry = (vp.y() - norm.y()) * radius * polyScale;
                                double rz = (vp.z() - norm.z()) * radius * polyScale;
                                if (broken && Math.abs(tumbleAngle) > 1.0E-4) {
                                    SpellMath.rotateAroundAxis(rx, ry, rz, tAxis.x(), tAxis.y(), tAxis.z(), tumbleAngle, rotOut);
                                    rx = rotOut[0];
                                    ry = rotOut[1];
                                    rz = rotOut[2];
                                }
                                curX[k] = cx + rx;
                                curY[k] = cy + ry;
                                curZ[k] = cz + rz;
                            }

                            float packHit = Math.clamp((float) hitGlow, 0.0F, 1.0F);
                            float packFlash = Math.clamp(deployFlash, 0.0F, 1.0F);
                            for (int k = 0; k < vCount; k++) {
                                int next = (k + 1) % vCount;
                                triUv(surface, m,
                                        cx, cy, cz, 0.0F, cellHash,
                                        curX[k], curY[k], curZ[k], 1.0F, cellHash,
                                        curX[next], curY[next], curZ[next], 1.0F, cellHash,
                                        packHit, packFlash, cellStress, cellVis);
                            }
                        }
                    }
            );
        }

        Vector4f fxColorMod = ZoltraakPhotonBeamRenderer.bloomColorMod(bloomScale);
        if (hasHit && hitAge < 14.0F) {
            Vec3 hitNormal = hit.lengthSqr() > 1.0E-4 ? hit.normalize() : new Vec3(0.0, 1.0, 0.0);
            Vec3 t = hitNormal.cross(new Vec3(1.0, 0.0, 0.0));
            Vec3 impU = t.lengthSqr() < 0.01 ? hitNormal.cross(new Vec3(0.0, 0.0, 1.0)).normalize() : t.normalize();
            Vec3 impV = impU.cross(hitNormal).normalize();
            submitCrystalImpactFlash(viewRot, m, fxColorMod, hit, impU, impV, hitNormal, camRight, camUp, hitAge, fade, 1.15);
        }

        if (broken && fade > 0.04F) {
            submitCrystalShatterFlash(viewRot, m, fxColorMod, hit, true, Vec3.ZERO, Vec3.ZERO, Vec3.ZERO, camRight, camUp, fade);
        }
    }

    // =========================================================================
    // 2. DIRECTIONAL CRYSTAL AEGIS (61 CELLS, 80B PC)
    // =========================================================================

    private static void submitDirectional(
            BarrierRenderState state, Matrix4fc viewRot, Matrix4f m,
            Vec3 camRight, Vec3 camUp, FirstPersonView fpView
    ) {
        double cellRadius = DefenseBarrierEntity.CELL_RADIUS;
        float age = state.age;
        float fade = state.fade;
        float life = state.life;
        boolean broken = state.broken;
        float hitAge = state.hitAge;
        boolean hasHit = state.hasHit;
        Vec3 hit = state.hitOffset;
        Vec3 u = state.poseRight;
        Vec3 v = state.poseUp;
        Vec3 normal = state.poseNormal;
        float safeHitAge = Math.max(0.0F, hitAge);
        double hitExp = hasHit ? Math.exp(-safeHitAge * 0.30) : 0.0;
        float damage = 1.0F - life;
        float shatter = broken ? (1.0F - fade) : 0.0F;

        float bloomScale = ZoltraakCinematicClientConfig.getBarrierGlow();
        Vector4f surfaceColorMod = ZoltraakPhotonBeamRenderer.bloomColorMod(bloomScale, 0.22F);

        try (MemoryStack mem = MemoryStack.stackPush()) {
            ByteBuffer pc = packBarrierPushConstants(
                    mem, m, life, hitAge, shatter, false, hit, hasHit,
                    (float) DefenseBarrierEntity.BARRIER_RADIUS, u, v, fpView
            );
            ZoltraakPhotonBeamRenderer.submitGeometry(
                    ZoltraakRenderPipelines.DEFENSE_BARRIER,
                    viewRot,
                    surfaceColorMod,
                    null,
                    pc,
                    32768,
                    surface -> {
                        double[] curX = new double[6];
                        double[] curY = new double[6];
                        double[] curZ = new double[6];
                        double[] rotOut = new double[3];

                        List<Vec3> cells = DefenseBarrierEntity.cells();
                        for (int index = 0; index < cells.size(); index++) {
                            Vec3 cell = cells.get(index);
                            float ringNorm = BarrierGeometry.cellRingNorm(index);
                            float cellHash = BarrierGeometry.cellHash(index);

                            float tileScale = SpellMath.computeBarrierCellDeploy(age, ringNorm, false);
                            if (!broken && fade < 0.999F) {
                                tileScale *= SpellMath.computeBarrierCellDissolve(fade, ringNorm);
                            }
                            if (tileScale <= 0.015F) {
                                continue;
                            }

                            float deployFlash = broken ? 0.0F : SpellMath.computeBarrierCellDeployFlash(age, ringNorm, false);
                            double zSnap = -0.14 * (1.0 - Math.clamp(tileScale, 0.0F, 1.0F));
                            double baseCx = u.x * cell.x + v.x * cell.y + normal.x * zSnap;
                            double baseCy = u.y * cell.x + v.y * cell.y + normal.y * zSnap;
                            double baseCz = u.z * cell.x + v.z * cell.y + normal.z * zSnap;

                            double hdx = baseCx - hit.x, hdy = baseCy - hit.y, hdz = baseCz - hit.z;
                            double distToHitSqr = hdx * hdx + hdy * hdy + hdz * hdz;
                            double distToHit = Math.sqrt(distToHitSqr);

                            float recoil = (!broken && hasHit) ? SpellMath.computeBarrierImpactRecoil(safeHitAge, distToHit) : 0.0F;
                            double hitGlow = hasHit ? hitExp * Math.exp(-distToHitSqr * 0.45) : 0.0;
                            float impactStress = (float) Math.exp(-distToHitSqr * 0.28);

                            if (!fpView.shouldRenderDirectionalCell(cell, (float) Math.max(hitGlow, deployFlash * 0.65))) {
                                continue;
                            }

                            double cx = baseCx + normal.x * recoil;
                            double cy = baseCy + normal.y * recoil;
                            double cz = baseCz + normal.z * recoil;
                            double hexSize = cellRadius * tileScale;
                            double tumbleAngle = 0.0;
                            double ax = 0.0, ay = 1.0, az = 0.0;

                            if (broken) {
                                double breachBoost = 1.0 + 1.40 * Math.exp(-distToHitSqr * 0.36);
                                double shU = cell.x * shatter * 1.45 * breachBoost;
                                double shV = cell.y * shatter * 1.45 * breachBoost;
                                double shN = (0.85 + Math.sin(index * 2.4) * 0.95) * shatter * breachBoost;
                                double gravDrop = -1.25 * shatter * shatter;
                                cx += u.x * shU + v.x * shV + normal.x * shN;
                                cy += u.y * shU + v.y * shV + normal.y * shN + gravDrop;
                                cz += u.z * shU + v.z * shV + normal.z * shN;

                                double axisAng = cellHash * Math.PI * 2.0;
                                double ca = Math.cos(axisAng), sa = Math.sin(axisAng);
                                ax = u.x * ca + v.x * sa;
                                ay = u.y * ca + v.y * sa;
                                az = u.z * ca + v.z * sa;
                                double aLen = Math.sqrt(ax * ax + ay * ay + az * az);
                                if (aLen > 1.0E-5) {
                                    ax /= aLen;
                                    ay /= aLen;
                                    az /= aLen;
                                }
                                tumbleAngle = shatter * (3.8 + cellHash * 4.6) * (cellHash > 0.5F ? 1.0 : -1.0);
                                hexSize *= Mth.lerp(shatter * shatter, 0.96F, 0.28F);
                            }

                            float cellStress = Math.clamp(damage * 0.72F + damage * impactStress * 0.65F + shatter * 0.85F, 0.0F, 1.0F);
                            float cellVis = Math.clamp(fade * Math.clamp(tileScale, 0.0F, 1.0F)
                                    * fpView.factor(cx, cy, cz, (float) Math.max(hitGlow, deployFlash * 0.65), true), 0.0F, 1.0F);
                            if (cellVis <= 0.004F) {
                                continue;
                            }

                            for (int k = 0; k < 6; k++) {
                                double c = HEX_COS[k] * hexSize;
                                double s = HEX_SIN[k] * hexSize;
                                double rx = u.x * c + v.x * s;
                                double ry = u.y * c + v.y * s;
                                double rz = u.z * c + v.z * s;
                                if (broken && Math.abs(tumbleAngle) > 1.0E-4) {
                                    SpellMath.rotateAroundAxis(rx, ry, rz, ax, ay, az, tumbleAngle, rotOut);
                                    rx = rotOut[0];
                                    ry = rotOut[1];
                                    rz = rotOut[2];
                                }
                                curX[k] = cx + rx;
                                curY[k] = cy + ry;
                                curZ[k] = cz + rz;
                            }

                            float packHit = Math.clamp((float) hitGlow, 0.0F, 1.0F);
                            float packFlash = Math.clamp(deployFlash, 0.0F, 1.0F);
                            for (int k = 0; k < 6; k++) {
                                int next = (k + 1) % 6;
                                triUv(surface, m,
                                        cx, cy, cz, 0.0F, cellHash,
                                        curX[k], curY[k], curZ[k], 1.0F, cellHash,
                                        curX[next], curY[next], curZ[next], 1.0F, cellHash,
                                        packHit, packFlash, cellStress, cellVis);
                            }
                        }
                    }
            );
        }

        Vector4f fxColorMod = ZoltraakPhotonBeamRenderer.bloomColorMod(bloomScale);
        if (hasHit && hitAge < 14.0F) {
            submitCrystalImpactFlash(viewRot, m, fxColorMod, hit, u, v, normal, camRight, camUp, hitAge, fade, 1.0);
        }

        if (broken && fade > 0.04F) {
            submitCrystalShatterFlash(viewRot, m, fxColorMod, hit, false, u, v, normal, camRight, camUp, fade);
        }
    }

    /**
     * Packs the exact 80-byte {@code layout(push_constant) uniform BarrierPushConstants} block
     * matching {@code defense_barrier.fsh}:
     * <pre>
     *   vec4 BarrierState;  // (life, hitAge, shatter, isDome)
     *   vec4 BarrierOrigin; // (camRelCenter.xyz, safeRadius)
     *   vec4 ImpactPos;     // (hitOffset.xyz, hasHit)
     *   vec4 BarrierRight;  // (barrierRightWorld.xyz, seamWidthScale)
     *   vec4 BarrierUp;     // (barrierUpWorld.xyz, shimmerAmplitude)
     * </pre>
     */
    public static ByteBuffer packBarrierPushConstants(
            MemoryStack stack,
            Matrix4f barrierToCamRel,
            float life,
            float hitAge,
            float shatter,
            boolean isDome,
            Vec3 hitOffset,
            boolean hasHit,
            float radius,
            Vec3 barrierRightWorld,
            Vec3 barrierUpWorld,
            FirstPersonView fpView
    ) {
        float safeRadius = Math.max(0.5F, radius);
        Vector3f origin = barrierToCamRel.transformPosition(0.0F, 0.0F, 0.0F, new Vector3f());
        float hitX = hitOffset != null ? (float) hitOffset.x : 0.0F;
        float hitY = hitOffset != null ? (float) hitOffset.y : 0.0F;
        float hitZ = hitOffset != null ? (float) hitOffset.z : 0.0F;
        float hitActive = (hitOffset != null && hasHit) ? 1.0F : 0.0F;

        return Std140Builder.onStack(stack, BARRIER_PUSH_CONSTANT_BYTES)
                .putVec4(Math.clamp(life, 0.0F, 1.0F), Math.max(0.0F, hitAge), Math.clamp(shatter, 0.0F, 1.0F), isDome ? 1.0F : 0.0F)
                .putVec4(origin.x, origin.y, origin.z, safeRadius)
                .putVec4(hitX, hitY, hitZ, hitActive)
                .putVec4((float) barrierRightWorld.x, (float) barrierRightWorld.y, (float) barrierRightWorld.z, fpView.seamWidthScale())
                .putVec4((float) barrierUpWorld.x, (float) barrierUpWorld.y, (float) barrierUpWorld.z, fpView.active() ? 0.65F : 1.0F)
                .get();
    }

    // =========================================================================
    // CRYSTAL IMPACT & SHATTER OVERLAYS (SURFACE-ALIGNED RINGS + 4-POINT GLINT)
    // =========================================================================

    private static void submitCrystalImpactFlash(
            Matrix4fc viewRot, Matrix4f m, Vector4f colorMod,
            Vec3 hit, Vec3 impU, Vec3 impV, Vec3 impN,
            Vec3 camRight, Vec3 camUp,
            float hitAge, float fade, double scaleMult
    ) {
        float impactProgress = Math.clamp(hitAge / 14.0F, 0.0F, 1.0F);
        float ringFade = (float) Math.exp(-hitAge * 0.26) * fade * 0.88F;
        Vec3 surfaceCenter = hit.add(impN.scale(0.055));

        double ringSize = (0.72 + hitAge * 0.22) * scaleMult;
        ZoltraakPhotonBeamRenderer.submitGeometry(
                ZoltraakRenderPipelines.ZOLTRAAK_IMPACT_ADDITIVE,
                viewRot, colorMod, ZoltraakRenderTypes.TEX_GLOW, null, 512,
                vc -> quadImpact(vc, m, surfaceCenter, impU.scale(ringSize), impV.scale(ringSize), impactProgress, false, true, ringFade)
        );

        if (hitAge < 8.5F) {
            float starFade = (float) Math.exp(-hitAge * 0.48) * fade;
            if (starFade > 0.02F) {
                Vec3 glintCenter = hit.add(impN.scale(0.09));
                double mainLen = (0.62 + hitAge * 0.08) * scaleMult;
                double crossLen = mainLen * 0.62;
                double mainW = 0.032 * scaleMult * (1.0 - hitAge / 10.0);
                ZoltraakPhotonBeamRenderer.submitGeometry(
                        ZoltraakRenderPipelines.POSITION_COLOR_ADDITIVE,
                        viewRot, colorMod, null, null, 1024,
                        lightVc -> {
                            emitDiamondSpike(lightVc, m, glintCenter, camRight, camUp, mainLen, mainW * 1.9, 0.58F, 0.88F, 1.00F, starFade * 0.45F);
                            emitDiamondSpike(lightVc, m, glintCenter, camUp, camRight, crossLen, mainW * 1.7, 0.58F, 0.88F, 1.00F, starFade * 0.45F);
                            emitDiamondSpike(lightVc, m, glintCenter, camRight, camUp, mainLen * 0.86, mainW, 1.00F, 1.00F, 1.00F, starFade * 0.96F);
                            emitDiamondSpike(lightVc, m, glintCenter, camUp, camRight, crossLen * 0.86, mainW * 0.9, 1.00F, 1.00F, 1.00F, starFade * 0.96F);
                        }
                );
            }
        }
    }

    private static void submitCrystalShatterFlash(
            Matrix4fc viewRot, Matrix4f m, Vector4f colorMod,
            Vec3 hit, boolean isDome, Vec3 u, Vec3 v, Vec3 normal,
            Vec3 camRight, Vec3 camUp, float fade
    ) {
        float shatterProgress = Math.clamp(1.0F - fade, 0.0F, 1.0F);
        float shatterFade = fade * 0.86F;

        if (hit.lengthSqr() > 1.0E-4) {
            Vec3 impU;
            Vec3 impV;
            Vec3 impN;
            if (isDome) {
                impN = hit.normalize();
                Vec3 t = impN.cross(new Vec3(1.0, 0.0, 0.0));
                impU = t.lengthSqr() < 0.01 ? impN.cross(new Vec3(0.0, 0.0, 1.0)).normalize() : t.normalize();
                impV = impU.cross(impN).normalize();
            } else {
                impU = u;
                impV = v;
                impN = normal;
            }
            double breachSize = 1.25 + shatterProgress * 1.35;
            Vec3 center = hit.add(impN.scale(0.06));
            ZoltraakPhotonBeamRenderer.submitGeometry(
                    ZoltraakRenderPipelines.ZOLTRAAK_IMPACT_ADDITIVE,
                    viewRot, colorMod, ZoltraakRenderTypes.TEX_GLOW, null, 512,
                    vc -> quadImpact(vc, m, center, impU.scale(breachSize), impV.scale(breachSize), shatterProgress, false, true, shatterFade)
            );
        }

        if (shatterProgress < 0.48F) {
            float starAlpha = (1.0F - shatterProgress / 0.48F) * fade;
            Vec3 starOrigin = hit.lengthSqr() > 1.0E-4 ? hit : Vec3.ZERO;
            double len = (1.55 + shatterProgress * 1.40) * (isDome ? 1.15 : 1.0);
            ZoltraakPhotonBeamRenderer.submitGeometry(
                    ZoltraakRenderPipelines.POSITION_COLOR_ADDITIVE,
                    viewRot, colorMod, null, null, 1024,
                    lightVc -> {
                        emitDiamondSpike(lightVc, m, starOrigin, camRight, camUp, len, 0.075, 0.65F, 0.90F, 1.00F, starAlpha * 0.55F);
                        emitDiamondSpike(lightVc, m, starOrigin, camUp, camRight, len * 0.72, 0.065, 0.65F, 0.90F, 1.00F, starAlpha * 0.55F);
                        emitDiamondSpike(lightVc, m, starOrigin, camRight, camUp, len * 0.85, 0.032, 1.00F, 1.00F, 1.00F, starAlpha * 0.95F);
                        emitDiamondSpike(lightVc, m, starOrigin, camUp, camRight, len * 0.62, 0.028, 1.00F, 1.00F, 1.00F, starAlpha * 0.95F);
                    }
            );
        }
    }

    // =========================================================================
    // FIRST-PERSON COMFORT PROFILE & PRIMITIVE HELPERS
    // =========================================================================

    private record FirstPersonView(
            boolean active,
            boolean isDome,
            String mode,
            float opacity,
            Vec3 camForward,
            Vec3 centerFromCam
    ) {
        static final FirstPersonView INACTIVE = new FirstPersonView(false, false, "FULL", 1.0F, Vec3.ZERO, Vec3.ZERO);

        float alignment(double lx, double ly, double lz) {
            double dx = centerFromCam.x + lx;
            double dy = centerFromCam.y + ly;
            double dz = centerFromCam.z + lz;
            double lenSqr = dx * dx + dy * dy + dz * dz;
            if (lenSqr < 1.0E-6) {
                return 0.0F;
            }
            double dot = dx * camForward.x + dy * camForward.y + dz * camForward.z;
            return (float) (dot / Math.sqrt(lenSqr));
        }

        float seamWidthScale() {
            return active ? Mth.lerp(opacity, 0.52F, 0.88F) : 1.0F;
        }

        boolean shouldRenderDirectionalCell(Vec3 cell, float cellHitBoost) {
            if (!active) {
                return true;
            }
            if ("EDGE_ONLY".equals(mode)) {
                return DefenseBarrierEntity.isPerimeterCell(cell) || cellHitBoost > 0.10F;
            }
            return opacity > 0.005F || cellHitBoost > 0.05F;
        }

        float factor(double lx, double ly, double lz, float hitBoost, boolean isSurface) {
            if (!active) {
                return 1.0F;
            }
            float align = alignment(lx, ly, lz);
            float base;
            switch (mode) {
                case "MINIMAL" -> base = isSurface ? opacity * 0.20F : opacity * 0.85F;
                case "EDGE_ONLY" -> {
                    float peripheral = isDome ? Math.clamp((0.80F - align) / 0.28F, 0.0F, 1.0F) : 1.0F;
                    base = opacity * peripheral * (isSurface ? 0.32F : 1.0F);
                }
                default -> {
                    float t = Math.clamp((align - 0.66F) / 0.22F, 0.0F, 1.0F);
                    float centerMask = t * t * (3.0F - 2.0F * t);
                    float outerScale = isSurface ? 0.42F : 1.0F;
                    float innerScale = isSurface ? 0.06F : 0.16F;
                    base = opacity * Mth.lerp(centerMask, outerScale, innerScale);
                }
            }
            if (hitBoost > 0.01F) {
                float hitScale = isSurface ? 0.55F : 0.82F;
                float hitFloor = hitBoost * hitScale * (0.28F + 0.72F * opacity);
                base = Math.max(base, hitFloor);
            }
            return Math.clamp(base, 0.0F, 1.0F);
        }
    }

    private static void emitDiamondSpike(
            VertexConsumer b, Matrix4f m, Vec3 c, Vec3 axis, Vec3 perp,
            double halfLen, double halfWidth, float r, float g, float blue, float alpha
    ) {
        double p0x = c.x - axis.x * halfLen, p0y = c.y - axis.y * halfLen, p0z = c.z - axis.z * halfLen;
        double p1x = c.x + axis.x * halfLen, p1y = c.y + axis.y * halfLen, p1z = c.z + axis.z * halfLen;
        double s0x = c.x - perp.x * halfWidth, s0y = c.y - perp.y * halfWidth, s0z = c.z - perp.z * halfWidth;
        double s1x = c.x + perp.x * halfWidth, s1y = c.y + perp.y * halfWidth, s1z = c.z + perp.z * halfWidth;
        triColor(b, m, p0x, p0y, p0z, s0x, s0y, s0z, s1x, s1y, s1z, r, g, blue, alpha);
        triColor(b, m, p1x, p1y, p1z, s1x, s1y, s1z, s0x, s0y, s0z, r, g, blue, alpha);
    }

    private static void triColor(
            VertexConsumer b, Matrix4f m,
            double ax, double ay, double az,
            double cx, double cy, double cz,
            double dx, double dy, double dz,
            float r, float g, float blue, float alpha
    ) {
        float rc = Math.clamp(r, 0.0F, 1.0F);
        float gc = Math.clamp(g, 0.0F, 1.0F);
        float bc = Math.clamp(blue, 0.0F, 1.0F);
        float ac = Math.clamp(alpha, 0.0F, 1.0F);
        b.addVertex(m, (float) ax, (float) ay, (float) az).setColor(rc, gc, bc, ac);
        b.addVertex(m, (float) cx, (float) cy, (float) cz).setColor(rc, gc, bc, ac);
        b.addVertex(m, (float) dx, (float) dy, (float) dz).setColor(rc, gc, bc, ac);
    }

    private static void triUv(
            VertexConsumer b, Matrix4f m,
            double ax, double ay, double az, float au, float av,
            double cx, double cy, double cz, float cu, float cv,
            double dx, double dy, double dz, float du, float dv,
            float r, float g, float blue, float alpha
    ) {
        float rc = Math.clamp(r, 0.0F, 1.0F);
        float gc = Math.clamp(g, 0.0F, 1.0F);
        float bc = Math.clamp(blue, 0.0F, 1.0F);
        float ac = Math.clamp(alpha, 0.0F, 1.0F);
        b.addVertex(m, (float) ax, (float) ay, (float) az).setUv(au, av).setColor(rc, gc, bc, ac);
        b.addVertex(m, (float) cx, (float) cy, (float) cz).setUv(cu, cv).setColor(rc, gc, bc, ac);
        b.addVertex(m, (float) dx, (float) dy, (float) dz).setUv(du, dv).setColor(rc, gc, bc, ac);
    }

    private static void quadImpact(
            VertexConsumer b, Matrix4f m, Vec3 c, Vec3 u, Vec3 v,
            float progress, boolean isBlack, boolean isSurface, float alpha
    ) {
        float r = Math.clamp(progress, 0.0F, 1.0F);
        float g = isBlack ? 1.0F : 0.0F;
        float bl = isSurface ? 1.0F : 0.0F;
        float a = Math.clamp(alpha, 0.0F, 1.0F);

        b.addVertex(m, (float) (c.x - u.x - v.x), (float) (c.y - u.y - v.y), (float) (c.z - u.z - v.z))
                .setUv(0.0F, 1.0F).setColor(r, g, bl, a);
        b.addVertex(m, (float) (c.x + u.x - v.x), (float) (c.y + u.y - v.y), (float) (c.z + u.z - v.z))
                .setUv(1.0F, 1.0F).setColor(r, g, bl, a);
        b.addVertex(m, (float) (c.x + u.x + v.x), (float) (c.y + u.y + v.y), (float) (c.z + u.z + v.z))
                .setUv(1.0F, 0.0F).setColor(r, g, bl, a);
        b.addVertex(m, (float) (c.x - u.x + v.x), (float) (c.y - u.y + v.y), (float) (c.z - u.z + v.z))
                .setUv(0.0F, 0.0F).setColor(r, g, bl, a);
    }
}
