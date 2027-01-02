// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.client.renderer;

import com.frierenflight.zoltraakcinematic.client.cinematic.CinematicRigController;
import com.frierenflight.zoltraakcinematic.client.renderer.bridge.ShaderPackBridgeManager;
import com.frierenflight.zoltraakcinematic.config.ZoltraakCinematicClientConfig;
import com.frierenflight.zoltraakcinematic.entity.ZoltraakMode;
import com.mojang.blaze3d.buffers.Std140Builder;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;
import org.joml.Vector3f;
import org.joml.Vector4f;
import org.joml.Vector4fc;
import org.jspecify.annotations.Nullable;
import org.lwjgl.system.MemoryStack;

import java.nio.ByteBuffer;
import java.util.function.Consumer;

/**
 * Core MC 26.4 Renderpearl 3D volumetric beam geometry builder and Tier-2 push-constant submitter
 * (ZERO raw OpenGL / ZERO live Entity references):
 * <ul>
 *   <li>48B {@code BeamPushConstants} for {@code cinematic_photon_beam} &amp; {@code cinematic_abyssal_beam}</li>
 *   <li>16B {@code GreatBeamPushConstants} for {@code cinematic_great_photon} &amp; {@code cinematic_great_abyssal}</li>
 *   <li>16B {@code PlumePushConstants} for {@code cinematic_plasma_plume} (28-segment cubic Bezier plumes)</li>
 *   <li>Shared {@link #submitGeometry} Renderpearl deferred-draw helper and {@link FirstPersonCircleView}</li>
 * </ul>
 */
public final class ZoltraakPhotonBeamRenderer {

    public static final Identifier TEX_MAGIC_CIRCLE = ZoltraakRenderTypes.TEX_MAGIC_CIRCLE;

    /** Exact Vulkan push-constant sizes matching Phase 3 shaders. */
    public static final int BEAM_PUSH_CONSTANT_BYTES = 48;
    public static final int GREAT_BEAM_PUSH_CONSTANT_BYTES = 16;
    public static final int PLUME_PUSH_CONSTANT_BYTES = 16;

    private static final int PLUME_SEGS = 28;

    private ZoltraakPhotonBeamRenderer() {}

    /**
     * Computes DynamicTransforms {@code ColorModulator} reproducing v3.x glow/bloom scaling
     * without mutating any global shader color state.
     */
    public static Vector4f bloomColorMod(float bloomScale) {
        return bloomColorMod(bloomScale, 0.0F);
    }

    public static Vector4f bloomColorMod(float bloomScale, float minAlphaFloor) {
        float clamped = Math.clamp(bloomScale, 0.0F, 2.0F);
        if (Math.abs(clamped - 1.0F) <= 0.002F) {
            return new Vector4f(1.0F, 1.0F, 1.0F, 1.0F);
        }
        float rgbMod = clamped > 1.0F ? clamped : 1.0F;
        float alphaMod = clamped >= 1.0F
                ? 1.0F
                : Math.clamp(Mth.lerp(clamped, minAlphaFloor, 1.0F), 0.0F, 1.0F);
        return new Vector4f(rgbMod, rgbMod, rgbMod, alphaMod);
    }

    /**
     * Builds vertices using an isolated {@link ByteBufferBuilder} + {@link BufferBuilder} and
     * submits an immutable deferred draw into {@link ZoltraakRenderPass}. Safely releases native
     * scratch memory immediately via try-with-resources.
     */
    public static void submitGeometry(
            RenderPipeline pipeline,
            Matrix4fc viewRotationMatrix,
            Vector4fc colorModulator,
            @Nullable Identifier sampler0,
            @Nullable ByteBuffer pushConstants,
            int initialCapacityBytes,
            Consumer<VertexConsumer> emitter
    ) {
        if (pipeline == null || viewRotationMatrix == null || emitter == null || ShaderPackBridgeManager.isShadowPass()) {
            return;
        }
        int cap = Math.max(256, initialCapacityBytes);
        try (ByteBufferBuilder allocator = new ByteBufferBuilder(cap)) {
            BufferBuilder builder = new BufferBuilder(
                    allocator,
                    pipeline.getPrimitiveTopology(),
                    pipeline.getVertexFormatBinding(0)
            );
            emitter.accept(builder);
            try (MeshData mesh = builder.build()) {
                if (mesh != null && mesh.drawState().vertexCount() > 0) {
                    ZoltraakRenderPass.submitDeferredDraw(
                            pipeline,
                            mesh.vertexBuffer(),
                            mesh.drawState().vertexCount(),
                            pushConstants,
                            viewRotationMatrix,
                            colorModulator,
                            sampler0
                    );
                }
            }
        }
    }

    /**
     * Packs the exact 48-byte {@code layout(push_constant) uniform BeamPushConstants} block
     * for {@code cinematic_photon_beam} and {@code cinematic_abyssal_beam}:
     * <pre>
     *   vec4 BeamOptions;   // (fpComfortFade, actualLen, age, rayMode)
     *   vec4 BeamStartEye;  // (startEye.xyz, rNear)
     *   vec4 BeamEndEye;    // (endEye.xyz,   rFar)
     * </pre>
     */
    public static ByteBuffer packBeamPushConstants(
            MemoryStack stack,
            float fpComfortFade,
            float actualLen,
            float age,
            float rayMode,
            float startEyeX, float startEyeY, float startEyeZ, float rNear,
            float endEyeX, float endEyeY, float endEyeZ, float rFar
    ) {
        return Std140Builder.onStack(stack, BEAM_PUSH_CONSTANT_BYTES)
                .putVec4(fpComfortFade, actualLen, age, rayMode)
                .putVec4(startEyeX, startEyeY, startEyeZ, rNear)
                .putVec4(endEyeX, endEyeY, endEyeZ, rFar)
                .get();
    }

    /**
     * Packs the exact 16-byte {@code layout(push_constant) uniform GreatBeamPushConstants} block
     * for {@code cinematic_great_photon} and {@code cinematic_great_abyssal}:
     * <pre>
     *   vec4 BeamParams; // (age, span, halfWidth, 1.0)
     * </pre>
     */
    public static ByteBuffer packGreatBeamPushConstants(
            MemoryStack stack,
            float age,
            float span,
            float halfWidth
    ) {
        return Std140Builder.onStack(stack, GREAT_BEAM_PUSH_CONSTANT_BYTES)
                .putVec4(age, span, halfWidth, 1.0F)
                .get();
    }

    /**
     * Packs the exact 16-byte {@code layout(push_constant) uniform PlumePushConstants} block
     * for {@code cinematic_plasma_plume}:
     * <pre>
     *   vec4 PlumeParams; // (age, 1.0, 0.0, 0.0)
     * </pre>
     */
    public static ByteBuffer packPlumePushConstants(MemoryStack stack, float age) {
        return Std140Builder.onStack(stack, PLUME_PUSH_CONSTANT_BYTES)
                .putVec4(age, 1.0F, 0.0F, 0.0F)
                .get();
    }

    /**
     * Submits the Human Zoltraak Analytic 3D Volumetric Ray-Capsule beam ({@code cinematic_photon_beam}, 48B PC).
     * {@code poseMat} maps beam-local coordinates into camera-relative world space; {@code viewRot} maps
     * camera-relative world space into eye space.
     */
    public static void submitAnalyticWhiteBeam(
            Matrix4fc viewRot,
            Matrix4f poseMat,
            Vec3 beamStart,
            Vec3 dir,
            Vec3 u,
            Vec3 v,
            Vec3 cameraLocal,
            float fpComfortFade,
            double beamHalfWidthBase,
            float scale,
            float widthScale,
            double beamHead,
            float age,
            float energy,
            float bloomScale
    ) {
        double beamHalfWidth = beamHalfWidthBase * scale * Math.max(0.18F, widthScale);
        Vec3 beamEnd = beamStart.add(dir.scale(beamHead));
        float actualLen = (float) Math.max(0.05, beamHead);

        Matrix4f mvTotal = new Matrix4f(viewRot).mul(poseMat);
        Vector3f startEye = mvTotal.transformPosition((float) beamStart.x, (float) beamStart.y, (float) beamStart.z, new Vector3f());
        Vector3f endEye = mvTotal.transformPosition((float) beamEnd.x, (float) beamEnd.y, (float) beamEnd.z, new Vector3f());

        Vector4f colorMod = bloomColorMod(bloomScale);
        try (MemoryStack stack = MemoryStack.stackPush()) {
            ByteBuffer pc = packBeamPushConstants(
                    stack,
                    fpComfortFade, actualLen, age, 2.0F,
                    startEye.x, startEye.y, startEye.z, (float) beamHalfWidth,
                    endEye.x, endEye.y, endEye.z, (float) beamHalfWidth
            );
            submitGeometry(
                    ZoltraakRenderPipelines.CINEMATIC_PHOTON_BEAM,
                    viewRot,
                    colorMod,
                    null,
                    pc,
                    1536,
                    vc -> emitBeamBoundingBox(vc, poseMat, beamStart, beamEnd, dir, u, v, cameraLocal, beamHalfWidth, actualLen, energy)
            );
        }
    }

    /**
     * Submits Qual's 2-Pass MADHOUSE Dark Beam using the Infinite-Resolution Analytic 3D Volumetric Ray-Capsule:
     * <ul>
     *   <li>Pass 1 ({@code CINEMATIC_ABYSSAL_BEAM_TRANSLUCENT}, 48B PC, {@code rayMode = 2.0}):
     *       3D Fresnel Void Black Core (#05030A) + Dark Royal Blue Crystal Bed + Shadow Veil.</li>
     *   <li>Pass 2 ({@code CINEMATIC_ABYSSAL_BEAM_ADDITIVE}, 48B PC, {@code rayMode = 3.0}, radius 1.16x):
     *       Inner Crackling Indigo-Violet Crust + Outer Luminous Aqua/Ice-Cyan Sheath.</li>
     * </ul>
     */
    public static void submitTwoPassAnalyticDarkBeam(
            Matrix4fc viewRot,
            Matrix4f poseMat,
            Vec3 beamStart,
            Vec3 dir,
            Vec3 u,
            Vec3 v,
            Vec3 cameraLocal,
            float fpComfortFade,
            double head,
            double halfWidth,
            float age,
            float energy,
            float bloomScale
    ) {
        Vec3 beamEnd = beamStart.add(dir.scale(head));
        float actualLen = (float) Math.max(0.05, head);

        Matrix4f mvTotal = new Matrix4f(viewRot).mul(poseMat);
        Vector3f startEye = mvTotal.transformPosition((float) beamStart.x, (float) beamStart.y, (float) beamStart.z, new Vector3f());
        Vector3f endEye = mvTotal.transformPosition((float) beamEnd.x, (float) beamEnd.y, (float) beamEnd.z, new Vector3f());

        Vector4f colorMod = bloomColorMod(bloomScale);
        try (MemoryStack stack = MemoryStack.stackPush()) {
            ByteBuffer pcPass1 = packBeamPushConstants(
                    stack,
                    fpComfortFade, actualLen, age, 2.0F,
                    startEye.x, startEye.y, startEye.z, (float) halfWidth,
                    endEye.x, endEye.y, endEye.z, (float) halfWidth
            );
            submitGeometry(
                    ZoltraakRenderPipelines.CINEMATIC_ABYSSAL_BEAM_TRANSLUCENT,
                    viewRot,
                    colorMod,
                    null,
                    pcPass1,
                    1536,
                    vc -> emitBeamBoundingBox(vc, poseMat, beamStart, beamEnd, dir, u, v, cameraLocal, halfWidth, actualLen, energy)
            );
        }

        double auraRadius = halfWidth * 1.16;
        try (MemoryStack stack = MemoryStack.stackPush()) {
            ByteBuffer pcPass2 = packBeamPushConstants(
                    stack,
                    fpComfortFade, actualLen, age, 3.0F,
                    startEye.x, startEye.y, startEye.z, (float) auraRadius,
                    endEye.x, endEye.y, endEye.z, (float) auraRadius
            );
            submitGeometry(
                    ZoltraakRenderPipelines.CINEMATIC_ABYSSAL_BEAM_ADDITIVE,
                    viewRot,
                    colorMod,
                    null,
                    pcPass2,
                    1536,
                    vc -> emitBeamBoundingBox(vc, poseMat, beamStart, beamEnd, dir, u, v, cameraLocal, auraRadius, actualLen, energy)
            );
        }
    }

    /**
     * Emits a 6-quad (12-triangle) hardware-CULL-ready oriented bounding box enclosing the 3D beam capsule
     * {@code [a, b]} with radius {@code radius}, flipping quad winding cleanly when {@code camInside} so
     * hardware backface culling eliminates 50% of fragment dispatches in both outside and inside views.
     */
    public static void emitBeamBoundingBox(
            VertexConsumer vc,
            Matrix4f mat,
            Vec3 a,
            Vec3 b,
            Vec3 dir,
            Vec3 u,
            Vec3 v,
            Vec3 camera,
            double radius,
            float actualLen,
            float alpha
    ) {
        double backPad = Math.min(0.18, radius * 0.16);
        double boxR = radius * 1.04;
        double zStartX = a.x - dir.x * backPad, zStartY = a.y - dir.y * backPad, zStartZ = a.z - dir.z * backPad;
        double zEndX = b.x + dir.x * boxR, zEndY = b.y + dir.y * boxR, zEndZ = b.z + dir.z * boxR;
        double cx = (zStartX + zEndX) * 0.5;
        double cy = (zStartY + zEndY) * 0.5;
        double cz = (zStartZ + zEndZ) * 0.5;
        double dzx = zEndX - zStartX, dzy = zEndY - zStartY, dzz = zEndZ - zStartZ;
        double halfZ = Math.sqrt(dzx * dzx + dzy * dzy + dzz * dzz) * 0.5;

        // Guaranteed right-handed basis (X x Y == Z): X = u, Y = v, Z = -dir
        double axZx = -dir.x, axZy = -dir.y, axZz = -dir.z;
        double rcx = camera.x - cx, rcy = camera.y - cy, rcz = camera.z - cz;
        boolean inside = Math.abs(rcx * u.x + rcy * u.y + rcz * u.z) <= boxR + 0.42
                && Math.abs(rcx * v.x + rcy * v.y + rcz * v.z) <= boxR + 0.42
                && Math.abs(rcx * axZx + rcy * axZy + rcz * axZz) <= halfZ + 0.42;

        float insideFlag = inside ? 1.0F : 0.0F;
        float spanNorm = Math.clamp((float) Math.sqrt(Math.max(actualLen, 0.01F) / 256.0F) + (0.5F / 255.0F), 1.0F / 255.0F, 1.0F);
        float widthNorm = Math.clamp((float) radius / 16.0F, 0.0F, 1.0F);
        float ac = Math.clamp(alpha, 0.0F, 1.0F);

        double exx = u.x * boxR, exy = u.y * boxR, exz = u.z * boxR;
        double eyx = v.x * boxR, eyy = v.y * boxR, eyz = v.z * boxR;
        double ezx = axZx * halfZ, ezy = axZy * halfZ, ezz = axZz * halfZ;

        float p000x = (float) (cx - exx - eyx - ezx), p000y = (float) (cy - exy - eyy - ezy), p000z = (float) (cz - exz - eyz - ezz);
        float p100x = (float) (cx + exx - eyx - ezx), p100y = (float) (cy + exy - eyy - ezy), p100z = (float) (cz + exz - eyz - ezz);
        float p110x = (float) (cx + exx + eyx - ezx), p110y = (float) (cy + exy + eyy - ezy), p110z = (float) (cz + exz + eyz - ezz);
        float p010x = (float) (cx - exx + eyx - ezx), p010y = (float) (cy - exy + eyy - ezy), p010z = (float) (cz - exz + eyz - ezz);

        float p001x = (float) (cx - exx - eyx + ezx), p001y = (float) (cy - exy - eyy + ezy), p001z = (float) (cz - exz - eyz + ezz);
        float p101x = (float) (cx + exx - eyx + ezx), p101y = (float) (cy + exy - eyy + ezy), p101z = (float) (cz + exz - eyz + ezz);
        float p111x = (float) (cx + exx + eyx + ezx), p111y = (float) (cy + exy + eyy + ezy), p111z = (float) (cz + exz + eyz + ezz);
        float p011x = (float) (cx - exx + eyx + ezx), p011y = (float) (cy - exy + eyy + ezy), p011z = (float) (cz - exz + eyz + ezz);

        // +Z face (near magic circle plane)
        boxQuadRaw(vc, mat, inside, p001x, p001y, p001z, p101x, p101y, p101z, p111x, p111y, p111z, p011x, p011y, p011z, insideFlag, spanNorm, widthNorm, ac);
        // -Z face (far tip cap)
        boxQuadRaw(vc, mat, inside, p100x, p100y, p100z, p000x, p000y, p000z, p010x, p010y, p010z, p110x, p110y, p110z, insideFlag, spanNorm, widthNorm, ac);
        // +X face
        boxQuadRaw(vc, mat, inside, p101x, p101y, p101z, p100x, p100y, p100z, p110x, p110y, p110z, p111x, p111y, p111z, insideFlag, spanNorm, widthNorm, ac);
        // -X face
        boxQuadRaw(vc, mat, inside, p000x, p000y, p000z, p001x, p001y, p001z, p011x, p011y, p011z, p010x, p010y, p010z, insideFlag, spanNorm, widthNorm, ac);
        // +Y face
        boxQuadRaw(vc, mat, inside, p011x, p011y, p011z, p111x, p111y, p111z, p110x, p110y, p110z, p010x, p010y, p010z, insideFlag, spanNorm, widthNorm, ac);
        // -Y face
        boxQuadRaw(vc, mat, inside, p000x, p000y, p000z, p100x, p100y, p100z, p101x, p101y, p101z, p001x, p001y, p001z, insideFlag, spanNorm, widthNorm, ac);
    }

    private static void boxQuadRaw(
            VertexConsumer vc, Matrix4f mat, boolean flipWinding,
            float x0, float y0, float z0,
            float x1, float y1, float z1,
            float x2, float y2, float z2,
            float x3, float y3, float z3,
            float r, float g, float b, float a
    ) {
        if (flipWinding) {
            vc.addVertex(mat, x0, y0, z0).setUv(0.0F, 0.0F).setColor(r, g, b, a);
            vc.addVertex(mat, x3, y3, z3).setUv(0.0F, 1.0F).setColor(r, g, b, a);
            vc.addVertex(mat, x2, y2, z2).setUv(1.0F, 1.0F).setColor(r, g, b, a);
            vc.addVertex(mat, x1, y1, z1).setUv(1.0F, 0.0F).setColor(r, g, b, a);
        } else {
            vc.addVertex(mat, x0, y0, z0).setUv(0.0F, 0.0F).setColor(r, g, b, a);
            vc.addVertex(mat, x1, y1, z1).setUv(1.0F, 0.0F).setColor(r, g, b, a);
            vc.addVertex(mat, x2, y2, z2).setUv(1.0F, 1.0F).setColor(r, g, b, a);
            vc.addVertex(mat, x3, y3, z3).setUv(0.0F, 1.0F).setColor(r, g, b, a);
        }
    }

    /**
     * Submits the 10 Great Zoltraak cel-shaded backwash plasma plumes ({@code cinematic_plasma_plume}, 16B PC).
     */
    public static void submitGreatPlasmaPlumes(
            Matrix4fc viewRot,
            Matrix4f mat,
            Vec3 center,
            Vec3 dir,
            Vec3 normal,
            Vec3 iu,
            Vec3 iv,
            Vec3 cameraLocal,
            float age,
            float spread,
            float impactFade,
            boolean black,
            float bloomScale
    ) {
        if (impactFade < 0.004F) {
            return;
        }
        Vector4f colorMod = bloomColorMod(bloomScale);
        try (MemoryStack stack = MemoryStack.stackPush()) {
            ByteBuffer pc = packPlumePushConstants(stack, age);
            submitGeometry(
                    ZoltraakRenderPipelines.CINEMATIC_PLASMA_PLUME,
                    viewRot,
                    colorMod,
                    null,
                    pc,
                    32768,
                    plumeMesh -> {
                        for (int k = 0; k < 10; k++) {
                            double a = k * Math.PI * 2.0 / 10.0 + 0.06 * Math.sin(age * 0.12 + k);
                            double r = (14.5 + (k % 3) * 2.1) * spread;
                            Vec3 axis = iu.scale(Math.cos(a)).add(iv.scale(Math.sin(a)));
                            Vec3 curl = iu.scale(Math.cos(a + 0.80)).add(iv.scale(Math.sin(a + 0.80)));
                            Vec3 p = center.subtract(dir.scale(4.6)).add(axis.scale(2.6));
                            Vec3 q = p.add(dir.scale(4.6));
                            Vec3 r2 = center.add(curl.scale(r * 0.70)).add(normal.scale(2.6 + 0.25 * Math.sin(age * 0.18 + k)));
                            Vec3 end = center.add(iu.scale(Math.cos(a + 0.62) * r).add(iv.scale(Math.sin(a + 0.62) * r))).add(normal.scale(5.2));
                            emitBezierPlume(plumeMesh, mat, p, q, r2, end, cameraLocal, age, k * 9.0F, 3.8F, impactFade * 0.92F, black, true);
                        }
                    }
            );
        }
    }

    /** Zero-Vec3-allocation 28-segment cubic Bezier plasma plume ribbon builder. */
    public static void emitBezierPlume(
            VertexConsumer mesh,
            Matrix4f m,
            Vec3 a,
            Vec3 b,
            Vec3 c,
            Vec3 d,
            Vec3 camera,
            float t,
            float phaseOffset,
            float width,
            float alpha,
            boolean black,
            boolean attached
    ) {
        if (alpha < 0.002F) {
            return;
        }
        int count = PLUME_SEGS + 1;
        float[] px = new float[count];
        float[] py = new float[count];
        float[] pz = new float[count];
        float[] ex = new float[count];
        float[] ey = new float[count];
        float[] ez = new float[count];

        float ax = (float) a.x, ay = (float) a.y, az = (float) a.z;
        float bx = (float) b.x, by = (float) b.y, bz = (float) b.z;
        float cx = (float) c.x, cy = (float) c.y, cz = (float) c.z;
        float dx = (float) d.x, dy = (float) d.y, dz = (float) d.z;
        float camX = (float) camera.x, camY = (float) camera.y, camZ = (float) camera.z;

        float invSegs = 1.0F / PLUME_SEGS;
        for (int i = 0; i <= PLUME_SEGS; i++) {
            float u = i * invSegs;
            float s = 1.0F - u;
            float b0 = s * s * s;
            float b1 = 3.0F * s * s * u;
            float b2 = 3.0F * s * u * u;
            float b3 = u * u * u;
            px[i] = ax * b0 + bx * b1 + cx * b2 + dx * b3;
            py[i] = ay * b0 + by * b1 + cy * b2 + dy * b3;
            pz[i] = az * b0 + bz * b1 + cz * b2 + dz * b3;
        }

        float fullT = t + phaseOffset;
        for (int i = 0; i <= PLUME_SEGS; i++) {
            float p = i * invSegs;
            int prev = Math.max(0, i - 1);
            int next = Math.min(PLUME_SEGS, i + 1);
            float tx = px[next] - px[prev];
            float ty = py[next] - py[prev];
            float tz = pz[next] - pz[prev];
            float vx = camX - px[i];
            float vy = camY - py[i];
            float vz = camZ - pz[i];

            float nx = ty * vz - tz * vy;
            float ny = tz * vx - tx * vz;
            float nz = tx * vy - ty * vx;
            float nLenSq = nx * nx + ny * ny + nz * nz;
            if (nLenSq < 1.0E-5F) {
                nx = 1.0F;
                ny = 0.0F;
                nz = 0.0F;
            } else {
                float invL = 1.0F / (float) Math.sqrt(nLenSq);
                nx *= invL;
                ny *= invL;
                nz *= invL;
            }
            if (i > 0 && (nx * ex[i - 1] + ny * ey[i - 1] + nz * ez[i - 1]) < 0.0F) {
                nx = -nx;
                ny = -ny;
                nz = -nz;
            }

            float tailT = Math.clamp((p - 0.58F) / 0.42F, 0.0F, 1.0F);
            float tailEase = tailT * tailT * (3.0F - 2.0F * tailT);
            double profile = attached
                    ? (0.82 + 0.22 * Math.sin(Math.PI * p)) * (1.0F - tailEase)
                    : 0.025 + Math.pow(Math.sin(Math.PI * p), 0.7);
            float w = (float) (width * profile * (0.96 + 0.04 * Math.sin(p * 26.0 - fullT * 0.20)));
            ex[i] = nx * w;
            ey[i] = ny * w;
            ez[i] = nz * w;
        }

        float offsetNorm = Math.clamp((phaseOffset + 0.25F) / 255.0F, 0.0F, 1.0F);
        float darkVal = black ? 1.0F : 0.0F;
        float lumVal = attached ? 0.5F : (width < 0.3F ? 0.0F : 1.0F);
        float ac = Math.clamp(alpha, 0.0F, 1.0F);

        for (int i = 0; i < PLUME_SEGS; i++) {
            float p = i * invSegs;
            float q = (i + 1) * invSegs;
            mesh.addVertex(m, px[i] - ex[i], py[i] - ey[i], pz[i] - ez[i]).setUv(p, 0.0F).setColor(offsetNorm, darkVal, lumVal, ac);
            mesh.addVertex(m, px[i + 1] - ex[i + 1], py[i + 1] - ey[i + 1], pz[i + 1] - ez[i + 1]).setUv(q, 0.0F).setColor(offsetNorm, darkVal, lumVal, ac);
            mesh.addVertex(m, px[i + 1] + ex[i + 1], py[i + 1] + ey[i + 1], pz[i + 1] + ez[i + 1]).setUv(q, 1.0F).setColor(offsetNorm, darkVal, lumVal, ac);
            mesh.addVertex(m, px[i] + ex[i], py[i] + ey[i], pz[i] + ez[i]).setUv(p, 1.0F).setColor(offsetNorm, darkVal, lumVal, ac);
        }
    }

    /** First-person framing, fade, and sightline comfort profile for Standard, Black, and Convergent Zoltraak. */
    public record FirstPersonCircleView(
            boolean reduceVisuals,
            boolean beamClamped,
            String mode,
            float opacity,
            double offsetForward,
            double radiusScale,
            float phase2CircleAlphaScale,
            float phase2MuzzleAlphaScale,
            double phase2MuzzleSizeScale,
            float shaderCenterKeep,
            float shaderInnerCut
    ) {
        public static final FirstPersonCircleView INACTIVE = new FirstPersonCircleView(
                false, false, "FULL", 1.0F, 0.03, 1.0,
                1.0F, 1.0F, 1.0,
                1.0F, 1.0F
        );

        public static FirstPersonCircleView resolve(int ownerId, ZoltraakMode mode, double reachEstimate) {
            if (mode != ZoltraakMode.SINGLE) {
                return INACTIVE;
            }
            return resolveForOwner(ownerId, reachEstimate);
        }

        public static FirstPersonCircleView resolveForOwner(int ownerId, double reachEstimate) {
            Minecraft mc = Minecraft.getInstance();
            boolean first = mc != null
                    && mc.player != null
                    && mc.options != null
                    && ownerId == mc.player.getId()
                    && mc.getCameraEntity() == mc.player
                    && mc.options.getCameraType().isFirstPerson()
                    && !CinematicRigController.isPlaying();
            if (!first) {
                return INACTIVE;
            }

            String viewMode = ZoltraakCinematicClientConfig.getCircleView();
            double safeLength = Math.max(0.25, reachEstimate);
            if ("FULL".equals(viewMode)) {
                return new FirstPersonCircleView(
                        false, true, "FULL", 1.0F, Math.min(0.70, Math.max(0.15, safeLength * 0.45)), 0.75,
                        1.0F, 0.75F, 0.72,
                        1.0F, 1.0F
                );
            }

            float op = ZoltraakCinematicClientConfig.getCircleOpacity();
            double forward = Math.min(1.15, Math.max(0.22, safeLength * 0.50));

            return switch (viewMode) {
                case "MINIMAL" -> new FirstPersonCircleView(
                        true, true, viewMode, op, forward, 0.46,
                        Math.clamp(op * 0.58F, 0.0F, 1.0F), op * 0.25F, 0.40,
                        0.35F, 1.0F
                );
                case "EDGE_ONLY" -> new FirstPersonCircleView(
                        true, true, viewMode, op, forward, 0.55,
                        Math.clamp(op * 1.25F, 0.0F, 1.0F), 0.0F, 0.0,
                        0.0F, 0.56F
                );
                default -> new FirstPersonCircleView(
                        true, true, "CENTER_FADE", op, forward, 0.50,
                        Math.clamp(op * 1.15F, 0.0F, 1.0F), op * 0.40F, 0.45,
                        Math.clamp(0.10F + op * 0.25F, 0.0F, 1.0F), 1.0F
                );
            };
        }

        public double maxBeamReach(double entityLength) {
            return beamClamped ? Math.max(0.12, entityLength - offsetForward) : entityLength;
        }
    }
}
