// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.client.renderer;

import com.frierenflight.zoltraakcinematic.ZoltraakCinematicMod;
import com.frierenflight.zoltraakcinematic.config.ZoltraakCinematicClientConfig;
import com.frierenflight.zoltraakcinematic.entity.DefenseBarrierEntity;
import com.frierenflight.zoltraakcinematic.logic.BarrierGeometry;
import com.frierenflight.zoltraakcinematic.logic.SpellMath;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexSorting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Matrix4fStack;
import org.joml.Vector3f;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Studio MADHOUSE / Frieren Prismatic Crystal Glass renderer for Defensive Magic.
 * Renders both the 61-cell hexagonal Directional Aegis and 492-cell Frequency-7 Geodesic Dome
 * in a single analytic hex-apothem SDF pass with staggered ripple assembly, elastic impact recoil,
 * surface-aligned crystalline deflection rings, 3D Rodrigues tumbling shard shatter, and deduplicated
 * Iris/Oculus emissive seam proxies.
 */
public final class DefenseBarrierRenderer extends EntityRenderer<DefenseBarrierEntity> {
    private static final ResourceLocation TEX_GROUND_CIRCLE =
            ResourceLocation.fromNamespaceAndPath(ZoltraakCinematicMod.MODID, "textures/spell/defense_ground_circle.png");

    private static final double[] HEX_COS = new double[7];
    private static final double[] HEX_SIN = new double[7];

    static {
        for (int k = 0; k <= 6; k++) {
            double a = (Math.PI / 6.0) + k * Math.PI / 3.0;
            HEX_COS[k] = Math.cos(a);
            HEX_SIN[k] = Math.sin(a);
        }
    }

    private static final Map<Integer, DeferredBarrierDraw> DEFERRED_DRAWS = new LinkedHashMap<>();
    private static final Vector3f SCRATCH_ORIGIN = new Vector3f();

    public record DeferredBarrierDraw(
            DefenseBarrierRenderer renderer,
            DefenseBarrierEntity entity,
            float yaw,
            float partial,
            PoseStack pose,
            Matrix4f modelView,
            Matrix4f projection,
            int light
    ) {}

    public static boolean hasDeferredDraw() {
        return !DEFERRED_DRAWS.isEmpty();
    }

    public static void clearDeferred() {
        DEFERRED_DRAWS.clear();
    }

    public static void renderIrisPhase1(MultiBufferSource.BufferSource bufferSource, Matrix4fStack modelViewStack) {
        if (DEFERRED_DRAWS.isEmpty()) return;
        float bloomScale = ZoltraakCinematicClientConfig.getBarrierGlow();
        for (DeferredBarrierDraw draw : DEFERRED_DRAWS.values()) {
            if (draw.entity.isRemoved()) continue;
            float fade = draw.entity.fade(draw.partial);
            if (fade <= 0.0F) continue;
            modelViewStack.set(draw.modelView);
            RenderSystem.applyModelViewMatrix();
            RenderSystem.setProjectionMatrix(draw.projection, VertexSorting.DISTANCE_TO_ORIGIN);
            ZoltraakRenderPass.renderIrisScaled(bufferSource, bloomScale,
                    () -> draw.renderer.emitIrisEmissiveProxy(draw.entity, draw.partial, draw.pose, bufferSource, fade));
        }
    }

    public static void renderDeferred(MultiBufferSource.BufferSource bufferSource, Matrix4fStack modelViewStack) {
        if (DEFERRED_DRAWS.isEmpty()) return;
        for (DeferredBarrierDraw draw : DEFERRED_DRAWS.values()) {
            if (draw.entity.isRemoved()) continue;
            modelViewStack.set(draw.modelView);
            RenderSystem.applyModelViewMatrix();
            RenderSystem.setProjectionMatrix(draw.projection, VertexSorting.DISTANCE_TO_ORIGIN);
            draw.renderer.renderInternal(draw.entity, draw.yaw, draw.partial, draw.pose, bufferSource, draw.light);
        }
        DEFERRED_DRAWS.clear();
    }

    public DefenseBarrierRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.shadowRadius = 0.0F;
    }

    @Override
    public ResourceLocation getTextureLocation(DefenseBarrierEntity entity) {
        return TEX_GROUND_CIRCLE;
    }

    @Override
    public boolean shouldRender(DefenseBarrierEntity entity, Frustum frustum, double camX, double camY, double camZ) {
        return entity.shouldRender(camX, camY, camZ);
    }

    @Override
    public void render(DefenseBarrierEntity entity, float yaw, float partial, PoseStack stack, MultiBufferSource buffers, int light) {
        float fade = entity.fade(partial);
        if (fade <= 0.0F) {
            return;
        }

        if (ShaderCompatibility.isShadowPass()) {
            return;
        }
        if (ZoltraakRenderPass.shouldDefer()) {
            PoseStack copy = new PoseStack();
            copy.last().pose().set(stack.last().pose());
            copy.last().normal().set(stack.last().normal());
            DEFERRED_DRAWS.put(entity.getId(), new DeferredBarrierDraw(
                    this,
                    entity,
                    yaw,
                    partial,
                    copy,
                    new Matrix4f(RenderSystem.getModelViewMatrix()),
                    new Matrix4f(RenderSystem.getProjectionMatrix()),
                    light
            ));
            return;
        }

        renderInternal(entity, yaw, partial, stack, buffers, light);
    }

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

        float irisWidthScale() {
            if (!active) {
                return 1.0F;
            }
            return switch (mode) {
                case "MINIMAL" -> Mth.lerp(opacity, 0.28F, 0.50F);
                case "EDGE_ONLY" -> Mth.lerp(opacity, 0.36F, 0.65F);
                default -> Mth.lerp(opacity, 0.30F, 0.56F);
            };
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
                    float peripheral = isDome ? Mth.clamp((0.80F - align) / 0.28F, 0.0F, 1.0F) : 1.0F;
                    base = opacity * peripheral * (isSurface ? 0.32F : 1.0F);
                }
                default -> {
                    float t = Mth.clamp((align - 0.66F) / 0.22F, 0.0F, 1.0F);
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
            return Mth.clamp(base, 0.0F, 1.0F);
        }
    }

    private FirstPersonView resolveFirstPersonView(DefenseBarrierEntity entity, DefenseBarrierEntity.VisualPose pose) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.options == null || !mc.options.getCameraType().isFirstPerson()) {
            return FirstPersonView.INACTIVE;
        }
        if (mc.player == null || mc.getCameraEntity() != mc.player) {
            return FirstPersonView.INACTIVE;
        }
        String mode = ZoltraakCinematicClientConfig.getBarrierView();
        if ("FULL".equals(mode)) {
            return FirstPersonView.INACTIVE;
        }
        Vec3 camPos = this.entityRenderDispatcher.camera.getPosition();
        boolean isDome = entity.mode() == DefenseBarrierEntity.MODE_DOME;
        boolean inside;
        if (isDome) {
            double maxR = DefenseBarrierEntity.DOME_RADIUS + 0.35;
            inside = camPos.distanceToSqr(pose.center()) <= maxR * maxR;
        } else {
            inside = entity.owner() == mc.player;
        }
        if (!inside) {
            return FirstPersonView.INACTIVE;
        }
        Vec3 camRight = new Vec3(new Vector3f(1.0F, 0.0F, 0.0F).rotate(this.entityRenderDispatcher.cameraOrientation()));
        Vec3 camUp = new Vec3(new Vector3f(0.0F, 1.0F, 0.0F).rotate(this.entityRenderDispatcher.cameraOrientation()));
        Vec3 camForward = camUp.cross(camRight).normalize();
        float opacity = ZoltraakCinematicClientConfig.getBarrierOpacity();
        return new FirstPersonView(true, isDome, mode, opacity, camForward, pose.center().subtract(camPos));
    }

    private static Vec3 resolveDomeWrapForward(DefenseBarrierEntity entity, float partial) {
        LivingEntity owner = entity.owner();
        if (owner != null) {
            Vec3 view = owner.getViewVector(partial);
            if (view.lengthSqr() > 1.0E-4) {
                return view.normalize();
            }
        }
        return new Vec3(0.0, 0.0, 1.0);
    }

    // =========================================================================
    // IRIS / OCULUS PHASE 1 EMISSIVE BLOOM PROXY (DEDUPLICATED, ZERO 360 ARC)
    // =========================================================================

    private void emitIrisEmissiveProxy(DefenseBarrierEntity entity, float partial, PoseStack stack, MultiBufferSource buffers, float fade) {
        float age = entity.age(partial);
        float upgradeAge = entity.upgradeAge(partial);
        boolean broken = entity.isBroken();
        float hitAge = entity.hitAge(partial);
        boolean hasHit = hitAge >= 0.0F && hitAge < 14.0F;
        if (broken && !hasHit) {
            return;
        }

        DefenseBarrierEntity.VisualPose pose = entity.visualPose(partial);
        FirstPersonView fpView = resolveFirstPersonView(entity, pose);
        Vec3 currentPos = new Vec3(
                Mth.lerp(partial, entity.xOld, entity.getX()),
                Mth.lerp(partial, entity.yOld, entity.getY()),
                Mth.lerp(partial, entity.zOld, entity.getZ())
        );
        Vec3 offset = pose.center().subtract(currentPos);
        Vec3 hit = entity.visualHit(pose);

        Vec3 camRight = new Vec3(new Vector3f(1.0F, 0.0F, 0.0F).rotate(this.entityRenderDispatcher.cameraOrientation()));
        Vec3 camUp = new Vec3(new Vector3f(0.0F, 1.0F, 0.0F).rotate(this.entityRenderDispatcher.cameraOrientation()));

        stack.pushPose();
        stack.translate(offset.x, offset.y, offset.z);
        Matrix4f m = stack.last().pose();
        VertexConsumer vc = buffers.getBuffer(ZoltraakRenderTypes.IRIS_EMISSIVE_QUAD);

        float hitBoost = hasHit ? (float) Math.exp(-hitAge * 0.24) * 0.42F : 0.0F;

        if (entity.mode() == DefenseBarrierEntity.MODE_DOME) {
            boolean upgradeMorph = upgradeAge < 10.0F;
            float animClock = upgradeMorph ? upgradeAge : age;
            Vec3 wrapForward = upgradeMorph ? resolveDomeWrapForward(entity, partial) : Vec3.ZERO;
            double R = DefenseBarrierEntity.DOME_RADIUS * 1.001;
            float guard = ZoltraakRenderPass.irisFadeGuard(fade);
            float coreA = Mth.clamp(fade * (0.68F + hitBoost) * 0.66F, 0.0F, 0.68F);
            float haloA = Mth.clamp(fade * (0.44F + hitBoost * 0.65F) * 0.36F, 0.0F, 0.40F);

            Vec3 camPos = this.entityRenderDispatcher.camera.getPosition();
            Vec3 camToCenter = pose.center().subtract(camPos);
            double camDist = camToCenter.length();
            float outT = Mth.clamp((float) ((camDist - (R - 0.15)) / 0.50), 0.0F, 1.0F);
            float cameraOutside = outT * outT * (3.0F - 2.0F * outT);

            if (!broken && coreA > 0.01F) {
                float coreR = 0.58F * guard;
                float coreG = 0.90F * guard;
                float coreB = 1.00F * guard;
                float haloR = 0.16F * guard;
                float haloG = 0.58F * guard;
                float haloB = 1.00F * guard;
                float widthScale = fpView.irisWidthScale();

                for (GeodesicDomeData.Edge edge : GeodesicDomeData.EDGES) {
                    Vec3 en = edge.normal();
                    float ringNorm = upgradeMorph
                            ? Mth.clamp((float) ((1.0 - en.dot(wrapForward)) * 0.5), 0.0F, 1.0F)
                            : (float) Math.abs(en.y);
                    float cellScale = SpellMath.computeBarrierCellDeploy(animClock, ringNorm, true);
                    if (fade < 0.999F) {
                        cellScale *= SpellMath.computeBarrierCellDissolve(fade, ringNorm);
                    }
                    if (cellScale <= 0.04F) continue;

                    float deployFlash = SpellMath.computeBarrierCellDeployFlash(animClock, ringNorm, true);
                    double localR = R * Mth.lerp(Mth.clamp(cellScale, 0.0F, 1.0F), 0.94, 1.0);
                    Vec3 ep1 = edge.p1();
                    Vec3 ep2 = edge.p2();
                    double p1x = ep1.x * localR, p1y = ep1.y * localR, p1z = ep1.z * localR;
                    double p2x = ep2.x * localR, p2y = ep2.y * localR, p2z = ep2.z * localR;
                    double mx = (p1x + p2x) * 0.5, my = (p1y + p2y) * 0.5, mz = (p1z + p2z) * 0.5;
                    float edgeAttn = fpView.factor(mx, my, mz, Math.max(hitBoost, deployFlash * 0.65F), false) * Mth.clamp(cellScale, 0.0F, 1.0F);
                    if (edgeAttn <= 0.015F) continue;

                    // 3rd-person Dome back-hemisphere depth separation & silhouette rim boost (0 in 1st-person)
                    float backWallMask = 0.0F;
                    float silBoost = 1.0F;
                    if (cameraOutside > 0.005F) {
                        double tx = -camToCenter.x - mx;
                        double ty = -camToCenter.y - my;
                        double tz = -camToCenter.z - mz;
                        double tLenSqr = tx * tx + ty * ty + tz * tz;
                        if (tLenSqr > 1.0E-6) {
                            double invTLen = 1.0 / Math.sqrt(tLenSqr);
                            float radialDot = (float) ((en.x * tx + en.y * ty + en.z * tz) * invTLen);
                            float bt = Mth.clamp((radialDot + 0.24F) / 0.30F, 0.0F, 1.0F);
                            float frontSmooth = bt * bt * (3.0F - 2.0F * bt);
                            backWallMask = cameraOutside * (1.0F - frontSmooth);
                            silBoost = 1.0F + 0.28F * cameraOutside * (float) Math.exp(-(radialDot * radialDot) / 0.09);
                        }
                    }

                    double dx = p2x - p1x, dy = p2y - p1y, dz = p2z - p1z;
                    double sx = dy * en.z - dz * en.y;
                    double sy = dz * en.x - dx * en.z;
                    double sz = dx * en.y - dy * en.x;
                    double sLenSqr = sx * sx + sy * sy + sz * sz;
                    if (sLenSqr < 1.0E-8) continue;
                    double invSLen = 1.0 / Math.sqrt(sLenSqr);
                    float boost = (1.0F + deployFlash * 0.85F) * silBoost;
                    float rgbAttn = fpView.active() ? Mth.sqrt(edgeAttn) : 1.0F;
                    float backCoreAtten = Mth.lerp(backWallMask, 1.0F, 0.34F);
                    float backHaloAtten = Mth.lerp(backWallMask, 1.0F, 0.46F);
                    float backRedShift = Mth.lerp(backWallMask, 1.0F, 0.48F);
                    float backGreenShift = Mth.lerp(backWallMask, 1.0F, 0.78F);
                    ZoltraakRenderPass.emitFeatheredBeamSegment(
                            vc, m, p1x, p1y, p1z, p2x, p2y, p2z,
                            sx * invSLen, sy * invSLen, sz * invSLen,
                            0.008 * widthScale, 0.044 * widthScale * silBoost,
                            Mth.clamp(coreR * boost * rgbAttn * backRedShift, 0.0F, 1.0F),
                            Mth.clamp(coreG * boost * rgbAttn * backGreenShift, 0.0F, 1.0F),
                            Mth.clamp(coreB * boost * rgbAttn, 0.0F, 1.0F),
                            Mth.clamp(coreA * edgeAttn * boost * backCoreAtten, 0.0F, 0.82F),
                            haloR * rgbAttn, haloG * rgbAttn, haloB * rgbAttn,
                            Mth.clamp(haloA * edgeAttn * silBoost * backHaloAtten * 0.82F, 0.0F, 0.40F)
                    );
                }
            }

            if (hasHit) {
                emitIrisImpactRings(vc, m, hit, true, Vec3.ZERO, Vec3.ZERO, Vec3.ZERO, camRight, camUp, hitAge, fade);
            }
        } else {
            Vec3 u = pose.right();
            Vec3 v = pose.up();
            Vec3 normal = pose.normal();
            float guard = ZoltraakRenderPass.irisFadeGuard(fade);
            float coreA = Mth.clamp(fade * (0.80F + hitBoost) * 0.68F, 0.0F, 0.76F);
            float haloA = Mth.clamp(fade * (0.56F + hitBoost * 0.65F) * 0.36F, 0.0F, 0.42F);

            if (!broken && coreA > 0.01F) {
                float coreR = 0.60F * guard;
                float coreG = 0.90F * guard;
                float coreB = 1.00F * guard;
                float haloR = 0.16F * guard;
                float haloG = 0.58F * guard;
                float haloB = 1.00F * guard;
                float widthScale = fpView.irisWidthScale();
                boolean edgeOnly = fpView.active() && "EDGE_ONLY".equals(fpView.mode());

                // Deduplicated 210 unique edges (43% fewer segments, zero double-bright interior knots)
                for (BarrierGeometry.DirectionalEdge edge : BarrierGeometry.uniqueEdges()) {
                    if (edgeOnly && !edge.outerRim() && hitBoost <= 0.10F) continue;
                    float ringNorm = edge.ringNorm();
                    float cellScale = SpellMath.computeBarrierCellDeploy(age, ringNorm, false);
                    if (fade < 0.999F) {
                        cellScale *= SpellMath.computeBarrierCellDissolve(fade, ringNorm);
                    }
                    if (cellScale <= 0.04F) continue;

                    float deployFlash = SpellMath.computeBarrierCellDeployFlash(age, ringNorm, false);
                    double zSnap = -0.14 * (1.0 - Mth.clamp(cellScale, 0.0F, 1.0F));
                    double p1x = u.x * edge.x1() + v.x * edge.y1() + normal.x * zSnap;
                    double p1y = u.y * edge.x1() + v.y * edge.y1() + normal.y * zSnap;
                    double p1z = u.z * edge.x1() + v.z * edge.y1() + normal.z * zSnap;
                    double p2x = u.x * edge.x2() + v.x * edge.y2() + normal.x * zSnap;
                    double p2y = u.y * edge.x2() + v.y * edge.y2() + normal.y * zSnap;
                    double p2z = u.z * edge.x2() + v.z * edge.y2() + normal.z * zSnap;

                    double mx = (p1x + p2x) * 0.5, my = (p1y + p2y) * 0.5, mz = (p1z + p2z) * 0.5;
                    float edgeAttn = fpView.factor(mx, my, mz, Math.max(hitBoost, deployFlash * 0.65F), false) * Mth.clamp(cellScale, 0.0F, 1.0F);
                    if (edgeAttn <= 0.015F) continue;

                    double dx = p2x - p1x, dy = p2y - p1y, dz = p2z - p1z;
                    double sx = dy * normal.z - dz * normal.y;
                    double sy = dz * normal.x - dx * normal.z;
                    double sz = dx * normal.y - dy * normal.x;
                    double sLenSqr = sx * sx + sy * sy + sz * sz;
                    if (sLenSqr < 1.0E-8) continue;
                    double invSLen = 1.0 / Math.sqrt(sLenSqr);

                    float rimMult = edge.outerRim() ? 1.38F : 0.90F;
                    float boost = (1.0F + deployFlash * 0.85F) * (edge.outerRim() ? 1.24F : 1.0F);
                    float haloRimBoost = edge.outerRim() ? 1.35F : 1.0F;
                    float rgbAttn = fpView.active() ? Mth.sqrt(edgeAttn) : 1.0F;
                    ZoltraakRenderPass.emitFeatheredBeamSegment(
                            vc, m, p1x, p1y, p1z, p2x, p2y, p2z,
                            sx * invSLen, sy * invSLen, sz * invSLen,
                            0.011 * widthScale * rimMult, 0.058 * widthScale * rimMult,
                            Mth.clamp(coreR * boost * rgbAttn, 0.0F, 1.0F),
                            Mth.clamp(coreG * boost * rgbAttn, 0.0F, 1.0F),
                            Mth.clamp(coreB * boost * rgbAttn, 0.0F, 1.0F),
                            Mth.clamp(coreA * edgeAttn * boost, 0.0F, 0.86F),
                            haloR * rgbAttn, haloG * rgbAttn, haloB * rgbAttn,
                            Mth.clamp(haloA * edgeAttn * haloRimBoost * 0.82F, 0.0F, 0.44F)
                    );
                }
            }

            if (hasHit) {
                emitIrisImpactRings(vc, m, hit, false, u, v, normal, camRight, camUp, hitAge, fade);
            }
        }

        ZoltraakRenderTypes.endIrisBatch(buffers, ZoltraakRenderTypes.IRIS_EMISSIVE_QUAD);
        stack.popPose();
    }

    private static void emitIrisImpactRings(VertexConsumer vc, Matrix4f m, Vec3 hit, boolean isDome,
                                            Vec3 u, Vec3 v, Vec3 normal,
                                            Vec3 camRight, Vec3 camUp, float hitAge, float fade) {
        float impactFade = Mth.clamp((float) Math.exp(-hitAge * 0.24) * fade * 0.88F, 0.0F, 0.86F);
        if (impactFade <= 0.02F) {
            return;
        }
        float ig = ZoltraakRenderPass.irisFadeGuard(impactFade);
        Vec3 iu;
        Vec3 iv;
        Vec3 sparkCenter;
        if (isDome) {
            Vec3 hitNormal = hit.lengthSqr() > 1.0E-4 ? hit.normalize() : new Vec3(0.0, 1.0, 0.0);
            sparkCenter = hit.add(hitNormal.scale(0.08));
            Vec3 t = hitNormal.cross(new Vec3(1.0, 0.0, 0.0));
            iu = t.lengthSqr() < 0.01 ? hitNormal.cross(new Vec3(0.0, 0.0, 1.0)).normalize() : t.normalize();
            iv = iu.cross(hitNormal).normalize();
        } else {
            sparkCenter = hit.add(normal.scale(0.08));
            iu = u;
            iv = v;
        }
        double ringR = 0.36 + hitAge * 0.34;
        ZoltraakRenderPass.emitFeatheredRing(
                vc, m, sparkCenter, iu, iv,
                Math.max(0.04, ringR - 0.34), ringR, ringR + 0.42, 24,
                0.76F * ig, 0.94F * ig, 1.00F * ig, impactFade
        );
        ZoltraakRenderPass.emitFeatheredStarBurst(
                vc, m, sparkCenter, camRight, camUp, 1.15 + hitAge * 0.12,
                0.72F * ig, 0.94F * ig, 1.00F * ig, Mth.clamp(impactFade * 0.78F, 0.0F, 0.72F)
        );
    }

    // =========================================================================
    // MAIN DEFERRED RENDER DISPATCH
    // =========================================================================

    private void renderInternal(DefenseBarrierEntity entity, float yaw, float partial, PoseStack stack, MultiBufferSource buffers, int light) {
        float age = entity.age(partial);
        float fade = entity.fade(partial);
        float life = Mth.clamp(entity.capacity() / entity.maximum(), 0.0F, 1.0F);
        boolean broken = entity.isBroken();

        if (fade <= 0.0F) {
            return;
        }

        DefenseBarrierEntity.VisualPose pose = entity.visualPose(partial);
        FirstPersonView fpView = resolveFirstPersonView(entity, pose);
        Vec3 u = pose.right();
        Vec3 v = pose.up();
        Vec3 normal = pose.normal();
        Vec3 hit = entity.visualHit(pose);

        Vec3 currentPos = new Vec3(
                Mth.lerp(partial, entity.xOld, entity.getX()),
                Mth.lerp(partial, entity.yOld, entity.getY()),
                Mth.lerp(partial, entity.zOld, entity.getZ())
        );
        Vec3 offset = pose.center().subtract(currentPos);

        Vec3 camRight = new Vec3(new Vector3f(1.0F, 0.0F, 0.0F).rotate(this.entityRenderDispatcher.cameraOrientation()));
        Vec3 camUp = new Vec3(new Vector3f(0.0F, 1.0F, 0.0F).rotate(this.entityRenderDispatcher.cameraOrientation()));

        stack.pushPose();
        stack.translate(offset.x, offset.y, offset.z);
        Matrix4f matrix = stack.last().pose();

        if (entity.mode() == DefenseBarrierEntity.MODE_DOME) {
            renderDome(entity, matrix, buffers, age, fade, life, broken, partial, hit, camRight, camUp, fpView);
        } else {
            renderDirectional(entity, matrix, buffers, age, fade, life, broken, partial, hit, u, v, normal, camRight, camUp, fpView);
        }

        stack.popPose();
    }

    // =========================================================================
    // 1. 360-DEGREE GEODESIC CRYSTAL DOME (SINGLE-PASS HEX FAN, ZERO 360 ARC)
    // =========================================================================

    private void renderDome(DefenseBarrierEntity entity, Matrix4f m, MultiBufferSource buffers,
                            float age, float fade, float life, boolean broken, float partial,
                            Vec3 hit, Vec3 camRight, Vec3 camUp, FirstPersonView fpView) {
        double radius = DefenseBarrierEntity.DOME_RADIUS;
        float hitAge = entity.hitAge(partial);
        boolean hasHit = hitAge >= 0.0F && hitAge < 16.0F;
        float safeHitAge = Math.max(0.0F, hitAge);
        double hitAgeExp = hasHit ? Math.exp(-safeHitAge * 0.28) : 0.0;
        float upgradeAge = entity.upgradeAge(partial);
        boolean upgradeMorph = upgradeAge < 10.0F;
        float animClock = upgradeMorph ? upgradeAge : age;
        Vec3 wrapForward = upgradeMorph ? resolveDomeWrapForward(entity, partial) : Vec3.ZERO;
        float damage = 1.0F - life;
        float shatter = broken ? (1.0F - fade) : 0.0F;

        double[] curX = new double[8];
        double[] curY = new double[8];
        double[] curZ = new double[8];
        double[] rotOut = new double[3];

        // --- Single Pass: 492 Crystal Geodesic Hex/Pentagon Fans (DEFENSE_SURFACE with UV0 apothem SDF) ---
        VertexConsumer surface = buffers.getBuffer(ZoltraakRenderTypes.DEFENSE_SURFACE);
        for (GeodesicDomeData.Cell cell : GeodesicDomeData.CELLS) {
            Vec3 norm = cell.center();
            Vec3[] verts = cell.vertices();
            int vCount = verts.length;
            float cellHash = cell.hash();

            float ringNorm = upgradeMorph
                    ? Mth.clamp((float) ((1.0 - norm.dot(wrapForward)) * 0.5), 0.0F, 1.0F)
                    : (float) Math.abs(norm.y);

            float tileScale = SpellMath.computeBarrierCellDeploy(animClock, ringNorm, true);
            if (!broken && fade < 0.999F) {
                tileScale *= SpellMath.computeBarrierCellDissolve(fade, ringNorm);
            }
            if (tileScale <= 0.015F) {
                continue;
            }

            float deployFlash = broken ? 0.0F : SpellMath.computeBarrierCellDeployFlash(animClock, ringNorm, true);
            double snapOffset = -0.18 * (1.0 - Mth.clamp(tileScale, 0.0F, 1.0F));
            double baseCx = norm.x * (radius + snapOffset);
            double baseCy = norm.y * (radius + snapOffset);
            double baseCz = norm.z * (radius + snapOffset);

            double hdx = baseCx - hit.x, hdy = baseCy - hit.y, hdz = baseCz - hit.z;
            double distToHitSqr = hdx * hdx + hdy * hdy + hdz * hdz;
            double distToHit = Math.sqrt(distToHitSqr);

            // Elastic normal recoil + propagating impact glow
            float recoil = (!broken && hasHit) ? SpellMath.computeBarrierImpactRecoil(safeHitAge, distToHit) : 0.0F;
            double hitGlow = hasHit ? hitAgeExp * Math.exp(-distToHitSqr * 0.34) : 0.0;
            float impactStress = (float) Math.exp(-distToHitSqr * 0.22);

            double cx = baseCx + norm.x * recoil;
            double cy = baseCy + norm.y * recoil;
            double cz = baseCz + norm.z * recoil;
            double polyScale = tileScale;
            double tumbleAngle = 0.0;

            if (broken) {
                // True 3D Rodrigues tumbling crystal shard explosion weighted strongest around breach point
                double breachBoost = 1.0 + 1.35 * Math.exp(-distToHitSqr * 0.30);
                double launch = shatter * (1.75 + cellHash * 1.65) * breachBoost;
                double gravDrop = -1.35 * shatter * shatter;
                cx += norm.x * launch;
                cy += norm.y * launch + gravDrop;
                cz += norm.z * launch;
                tumbleAngle = shatter * (3.6 + cellHash * 4.4) * (cellHash > 0.5F ? 1.0 : -1.0);
                polyScale *= Mth.lerp(shatter * shatter, 0.96F, 0.28F);
            }

            float cellStress = Mth.clamp(damage * 0.72F + damage * impactStress * 0.65F + shatter * 0.85F, 0.0F, 1.0F);
            float cellVis = Mth.clamp(fade * Mth.clamp(tileScale, 0.0F, 1.0F)
                    * fpView.factor(cx, cy, cz, (float) Math.max(hitGlow, deployFlash * 0.65), true), 0.0F, 1.0F);
            if (cellVis <= 0.004F) {
                continue;
            }

            Vec3 tAxis = cell.tumbleAxis();
            for (int k = 0; k < vCount; k++) {
                Vec3 vp = verts[k];
                double rx = (vp.x - norm.x) * radius * polyScale;
                double ry = (vp.y - norm.y) * radius * polyScale;
                double rz = (vp.z - norm.z) * radius * polyScale;
                if (broken && Math.abs(tumbleAngle) > 1.0E-4) {
                    SpellMath.rotateAroundAxis(rx, ry, rz, tAxis.x, tAxis.y, tAxis.z, tumbleAngle, rotOut);
                    rx = rotOut[0];
                    ry = rotOut[1];
                    rz = rotOut[2];
                }
                curX[k] = cx + rx;
                curY[k] = cy + ry;
                curZ[k] = cz + rz;
            }

            float packHit = Mth.clamp((float) hitGlow, 0.0F, 1.0F);
            float packFlash = Mth.clamp(deployFlash, 0.0F, 1.0F);
            for (int k = 0; k < vCount; k++) {
                int next = (k + 1) % vCount;
                triUv(surface, m,
                        cx, cy, cz, 0.0F, cellHash,
                        curX[k], curY[k], curZ[k], 1.0F, cellHash,
                        curX[next], curY[next], curZ[next], 1.0F, cellHash,
                        packHit, packFlash, cellStress, cellVis);
            }
        }

        applyBarrierUniforms(m, life, hitAge, shatter, true, hit, hasHit, (float) radius,
                new Vec3(1.0, 0.0, 0.0), new Vec3(0.0, 1.0, 0.0), fpView);
        flush(buffers, ZoltraakRenderTypes.DEFENSE_SURFACE);

        // --- Impact Surface Crystal Shock Ring + Crisp 4-Point Star Glint (No Barrage Smoke!) ---
        if (hasHit && hitAge < 14.0F) {
            Vec3 hitNormal = hit.lengthSqr() > 1.0E-4 ? hit.normalize() : new Vec3(0.0, 1.0, 0.0);
            Vec3 t = hitNormal.cross(new Vec3(1.0, 0.0, 0.0));
            Vec3 impU = t.lengthSqr() < 0.01 ? hitNormal.cross(new Vec3(0.0, 0.0, 1.0)).normalize() : t.normalize();
            Vec3 impV = impU.cross(hitNormal).normalize();
            renderCrystalImpactFlash(m, buffers, hit, impU, impV, hitNormal, camRight, camUp, hitAge, fade, 1.15);
        }

        // --- Shatter Rupture Flash ---
        if (broken && fade > 0.04F) {
            renderCrystalShatterFlash(m, buffers, hit, true, Vec3.ZERO, Vec3.ZERO, Vec3.ZERO, camRight, camUp, fade);
        }
    }

    // =========================================================================
    // 2. DIRECTIONAL CRYSTAL AEGIS (61-CELL SINGLE-PASS HEX FAN)
    // =========================================================================

    private void renderDirectional(DefenseBarrierEntity entity, Matrix4f m, MultiBufferSource buffers,
                                   float age, float fade, float life, boolean broken, float partial,
                                   Vec3 hit, Vec3 u, Vec3 v, Vec3 normal,
                                   Vec3 camRight, Vec3 camUp, FirstPersonView fpView) {
        double cellRadius = DefenseBarrierEntity.CELL_RADIUS;
        float hitAge = entity.hitAge(partial);
        boolean hasHit = hitAge >= 0.0F && hitAge < 16.0F;
        float safeHitAge = Math.max(0.0F, hitAge);
        double hitExp = hasHit ? Math.exp(-safeHitAge * 0.30) : 0.0;
        float damage = 1.0F - life;
        float shatter = broken ? (1.0F - fade) : 0.0F;

        double[] curX = new double[6];
        double[] curY = new double[6];
        double[] curZ = new double[6];
        double[] rotOut = new double[3];

        // --- Single Pass: 61 Crystal Hexagonal Fans (366 tris total vs 3,294 legacy!) ---
        VertexConsumer surface = buffers.getBuffer(ZoltraakRenderTypes.DEFENSE_SURFACE);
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
            double zSnap = -0.14 * (1.0 - Mth.clamp(tileScale, 0.0F, 1.0F));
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

            float cellStress = Mth.clamp(damage * 0.72F + damage * impactStress * 0.65F + shatter * 0.85F, 0.0F, 1.0F);
            float cellVis = Mth.clamp(fade * Mth.clamp(tileScale, 0.0F, 1.0F)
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

            float packHit = Mth.clamp((float) hitGlow, 0.0F, 1.0F);
            float packFlash = Mth.clamp(deployFlash, 0.0F, 1.0F);
            for (int k = 0; k < 6; k++) {
                int next = (k + 1) % 6;
                triUv(surface, m,
                        cx, cy, cz, 0.0F, cellHash,
                        curX[k], curY[k], curZ[k], 1.0F, cellHash,
                        curX[next], curY[next], curZ[next], 1.0F, cellHash,
                        packHit, packFlash, cellStress, cellVis);
            }
        }

        applyBarrierUniforms(m, life, hitAge, shatter, false, hit, hasHit, (float) DefenseBarrierEntity.BARRIER_RADIUS, u, v, fpView);
        flush(buffers, ZoltraakRenderTypes.DEFENSE_SURFACE);

        // --- Surface-Aligned Crystal Deflection Shock Ring + Crisp 4-Point Diamond Glint ---
        if (hasHit && hitAge < 14.0F) {
            renderCrystalImpactFlash(m, buffers, hit, u, v, normal, camRight, camUp, hitAge, fade, 1.0);
        }

        // --- Shatter Rupture Flash ---
        if (broken && fade > 0.04F) {
            renderCrystalShatterFlash(m, buffers, hit, false, u, v, normal, camRight, camUp, fade);
        }
    }

    // =========================================================================
    // CRYSTAL IMPACT & SHATTER OVERLAYS (SURFACE-ALIGNED RINGS + 4-POINT GLINT)
    // =========================================================================

    private static void renderCrystalImpactFlash(Matrix4f m, MultiBufferSource buffers,
                                                 Vec3 hit, Vec3 impU, Vec3 impV, Vec3 impN,
                                                 Vec3 camRight, Vec3 camUp,
                                                 float hitAge, float fade, double scaleMult) {
        float impactProgress = Mth.clamp(hitAge / 14.0F, 0.0F, 1.0F);
        float ringFade = (float) Math.exp(-hitAge * 0.26) * fade * 0.88F;
        Vec3 surfaceCenter = hit.add(impN.scale(0.055));

        // 1. Surface-aligned crystalline shockwave rings & mana fissures (ZOL_IMPACT Mode 1, zero smoke puffs!)
        double ringSize = (0.72 + hitAge * 0.22) * scaleMult;
        VertexConsumer impactConsumer = buffers.getBuffer(ZoltraakRenderTypes.ZOL_IMPACT);
        quadImpact(impactConsumer, m, surfaceCenter, impU.scale(ringSize), impV.scale(ringSize),
                impactProgress, false, true, ringFade);
        flush(buffers, ZoltraakRenderTypes.ZOL_IMPACT);

        // 2. Crisp 4-point MADHOUSE anamorphic diamond deflection star glint
        if (hitAge < 8.5F) {
            float starFade = (float) Math.exp(-hitAge * 0.48) * fade;
            if (starFade > 0.02F) {
                Vec3 glintCenter = hit.add(impN.scale(0.09));
                double mainLen = (0.62 + hitAge * 0.08) * scaleMult;
                double crossLen = mainLen * 0.62;
                double mainW = 0.032 * scaleMult * (1.0 - hitAge / 10.0);
                VertexConsumer lightVc = buffers.getBuffer(ZoltraakRenderTypes.LIGHT);
                emitDiamondSpike(lightVc, m, glintCenter, camRight, camUp, mainLen, mainW * 1.9, 0.58F, 0.88F, 1.00F, starFade * 0.45F);
                emitDiamondSpike(lightVc, m, glintCenter, camUp, camRight, crossLen, mainW * 1.7, 0.58F, 0.88F, 1.00F, starFade * 0.45F);
                emitDiamondSpike(lightVc, m, glintCenter, camRight, camUp, mainLen * 0.86, mainW, 1.00F, 1.00F, 1.00F, starFade * 0.96F);
                emitDiamondSpike(lightVc, m, glintCenter, camUp, camRight, crossLen * 0.86, mainW * 0.9, 1.00F, 1.00F, 1.00F, starFade * 0.96F);
                flush(buffers, ZoltraakRenderTypes.LIGHT);
            }
        }
    }

    private static void renderCrystalShatterFlash(Matrix4f m, MultiBufferSource buffers,
                                                  Vec3 hit, boolean isDome, Vec3 u, Vec3 v, Vec3 normal,
                                                  Vec3 camRight, Vec3 camUp, float fade) {
        float shatterProgress = Mth.clamp(1.0F - fade, 0.0F, 1.0F);
        float shatterFade = fade * 0.86F;

        VertexConsumer impactConsumer = buffers.getBuffer(ZoltraakRenderTypes.ZOL_IMPACT);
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
            quadImpact(impactConsumer, m, hit.add(impN.scale(0.06)), impU.scale(breachSize), impV.scale(breachSize),
                    shatterProgress, false, true, shatterFade);
        }
        flush(buffers, ZoltraakRenderTypes.ZOL_IMPACT);

        if (shatterProgress < 0.48F) {
            float starAlpha = (1.0F - shatterProgress / 0.48F) * fade;
            Vec3 starOrigin = hit.lengthSqr() > 1.0E-4 ? hit : Vec3.ZERO;
            double len = (1.55 + shatterProgress * 1.40) * (isDome ? 1.15 : 1.0);
            VertexConsumer lightVc = buffers.getBuffer(ZoltraakRenderTypes.LIGHT);
            emitDiamondSpike(lightVc, m, starOrigin, camRight, camUp, len, 0.075, 0.65F, 0.90F, 1.00F, starAlpha * 0.55F);
            emitDiamondSpike(lightVc, m, starOrigin, camUp, camRight, len * 0.72, 0.065, 0.65F, 0.90F, 1.00F, starAlpha * 0.55F);
            emitDiamondSpike(lightVc, m, starOrigin, camRight, camUp, len * 0.85, 0.032, 1.00F, 1.00F, 1.00F, starAlpha * 0.95F);
            emitDiamondSpike(lightVc, m, starOrigin, camUp, camRight, len * 0.62, 0.028, 1.00F, 1.00F, 1.00F, starAlpha * 0.95F);
            flush(buffers, ZoltraakRenderTypes.LIGHT);
        }
    }

    // =========================================================================
    // HELPER PRIMITIVES
    // =========================================================================

    private static void emitDiamondSpike(VertexConsumer b, Matrix4f m, Vec3 c, Vec3 axis, Vec3 perp,
                                         double halfLen, double halfWidth, float r, float g, float blue, float alpha) {
        double p0x = c.x - axis.x * halfLen, p0y = c.y - axis.y * halfLen, p0z = c.z - axis.z * halfLen;
        double p1x = c.x + axis.x * halfLen, p1y = c.y + axis.y * halfLen, p1z = c.z + axis.z * halfLen;
        double s0x = c.x - perp.x * halfWidth, s0y = c.y - perp.y * halfWidth, s0z = c.z - perp.z * halfWidth;
        double s1x = c.x + perp.x * halfWidth, s1y = c.y + perp.y * halfWidth, s1z = c.z + perp.z * halfWidth;
        triColor(b, m, p0x, p0y, p0z, s0x, s0y, s0z, s1x, s1y, s1z, r, g, blue, alpha);
        triColor(b, m, p1x, p1y, p1z, s1x, s1y, s1z, s0x, s0y, s0z, r, g, blue, alpha);
    }

    private static void triColor(VertexConsumer b, Matrix4f m,
                                 double ax, double ay, double az,
                                 double cx, double cy, double cz,
                                 double dx, double dy, double dz,
                                 float r, float g, float blue, float alpha) {
        float rc = Mth.clamp(r, 0.0F, 1.0F);
        float gc = Mth.clamp(g, 0.0F, 1.0F);
        float bc = Mth.clamp(blue, 0.0F, 1.0F);
        float ac = Mth.clamp(alpha, 0.0F, 1.0F);
        b.addVertex(m, (float) ax, (float) ay, (float) az).setColor(rc, gc, bc, ac);
        b.addVertex(m, (float) cx, (float) cy, (float) cz).setColor(rc, gc, bc, ac);
        b.addVertex(m, (float) dx, (float) dy, (float) dz).setColor(rc, gc, bc, ac);
    }

    private static void triUv(VertexConsumer b, Matrix4f m,
                              double ax, double ay, double az, float au, float av,
                              double cx, double cy, double cz, float cu, float cv,
                              double dx, double dy, double dz, float du, float dv,
                              float r, float g, float blue, float alpha) {
        float rc = Mth.clamp(r, 0.0F, 1.0F);
        float gc = Mth.clamp(g, 0.0F, 1.0F);
        float bc = Mth.clamp(blue, 0.0F, 1.0F);
        float ac = Mth.clamp(alpha, 0.0F, 1.0F);
        b.addVertex(m, (float) ax, (float) ay, (float) az).setUv(au, av).setColor(rc, gc, bc, ac);
        b.addVertex(m, (float) cx, (float) cy, (float) cz).setUv(cu, cv).setColor(rc, gc, bc, ac);
        b.addVertex(m, (float) dx, (float) dy, (float) dz).setUv(du, dv).setColor(rc, gc, bc, ac);
    }

    private static void quadImpact(VertexConsumer b, Matrix4f m, Vec3 c, Vec3 u, Vec3 v,
                                   float progress, boolean isBlack, boolean isSurface, float alpha) {
        float r = progress;
        float g = isBlack ? 1.0F : 0.0F;
        float bl = isSurface ? 1.0F : 0.0F;

        b.addVertex(m, (float) (c.x - u.x - v.x), (float) (c.y - u.y - v.y), (float) (c.z - u.z - v.z))
                .setUv(0.0F, 1.0F).setColor(r, g, bl, alpha);
        b.addVertex(m, (float) (c.x + u.x - v.x), (float) (c.y + u.y - v.y), (float) (c.z + u.z - v.z))
                .setUv(1.0F, 1.0F).setColor(r, g, bl, alpha);
        b.addVertex(m, (float) (c.x + u.x + v.x), (float) (c.y + u.y + v.y), (float) (c.z + u.z + v.z))
                .setUv(1.0F, 0.0F).setColor(r, g, bl, alpha);
        b.addVertex(m, (float) (c.x - u.x + v.x), (float) (c.y - u.y + v.y), (float) (c.z - u.z + v.z))
                .setUv(0.0F, 0.0F).setColor(r, g, bl, alpha);
    }

    private static void applyBarrierUniforms(Matrix4f m, float life, float hitAge, float shatter, boolean isDome,
                                             Vec3 hit, boolean hasHit, float radius,
                                             Vec3 barrierRightWorld, Vec3 barrierUpWorld, FirstPersonView fpView) {
        ShaderInstance shader = ZoltraakCinematicShaders.defenseBarrier;
        if (shader == null) {
            return;
        }
        float safeRadius = Math.max(0.5F, radius);
        shader.safeGetUniform("BarrierState").set(
                Mth.clamp(life, 0.0F, 1.0F),
                Math.max(0.0F, hitAge),
                Mth.clamp(shatter, 0.0F, 1.0F),
                isDome ? 1.0F : 0.0F
        );
        SCRATCH_ORIGIN.set(0.0F, 0.0F, 0.0F);
        m.transformPosition(SCRATCH_ORIGIN);
        shader.safeGetUniform("BarrierOrigin").set(SCRATCH_ORIGIN.x, SCRATCH_ORIGIN.y, SCRATCH_ORIGIN.z, safeRadius);
        // Pass ImpactPos as world-space offset from barrier center (matches Forge 1.20.1 IViewRotMat localPos identically)
        if (hit != null) {
            shader.safeGetUniform("ImpactPos").set((float) hit.x, (float) hit.y, (float) hit.z, hasHit ? 1.0F : 0.0F);
        } else {
            shader.safeGetUniform("ImpactPos").set(0.0F, 0.0F, 0.0F, 0.0F);
        }
        shader.safeGetUniform("BarrierRight").set(
                (float) barrierRightWorld.x, (float) barrierRightWorld.y, (float) barrierRightWorld.z,
                fpView.seamWidthScale()
        );
        shader.safeGetUniform("BarrierUp").set(
                (float) barrierUpWorld.x, (float) barrierUpWorld.y, (float) barrierUpWorld.z,
                fpView.active() ? 0.65F : 1.0F
        );
    }

    private static void flush(MultiBufferSource b, RenderType t) {
        float bloomScale = ZoltraakCinematicClientConfig.getBarrierGlow();
        float minAlphaFloor = (t == ZoltraakRenderTypes.DEFENSE_SURFACE) ? 0.22F : 0.0F;
        ZoltraakRenderPass.endBatchWithBloom(b, t, bloomScale, minAlphaFloor);
    }
}
