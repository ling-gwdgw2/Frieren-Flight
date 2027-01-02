// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.client.renderer;

import com.frierenflight.zoltraakcinematic.ZoltraakCinematicMod;
import com.frierenflight.zoltraakcinematic.client.renderer.bridge.ShaderPackBridgeManager;
import com.frierenflight.zoltraakcinematic.config.ZoltraakCinematicClientConfig;
import com.frierenflight.zoltraakcinematic.entity.boss.QualBossEntity;
import com.frierenflight.zoltraakcinematic.entity.boss.QualBossEntity.QualAnimationState;
import com.frierenflight.zoltraakcinematic.logic.geo.BedrockAnimation.AnimationSet;
import com.frierenflight.zoltraakcinematic.logic.geo.BedrockAnimation.Clip;
import com.frierenflight.zoltraakcinematic.logic.geo.BedrockAnimationParser;
import com.frierenflight.zoltraakcinematic.logic.geo.BedrockBone;
import com.frierenflight.zoltraakcinematic.logic.geo.BedrockCube;
import com.frierenflight.zoltraakcinematic.logic.geo.BedrockGeoModel;
import com.frierenflight.zoltraakcinematic.logic.geo.BedrockGeoParser;
import com.frierenflight.zoltraakcinematic.logic.geo.BedrockKeyframeEvaluator;
import com.frierenflight.zoltraakcinematic.logic.geo.BedrockKeyframeEvaluator.BoneLocalPose;
import com.frierenflight.zoltraakcinematic.logic.geo.BedrockKeyframeEvaluator.BoneWorldPose;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;

import java.io.IOException;
import java.io.InputStream;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

/**
 * Built-in Pure-Java Bedrock Keyframe Renderer for {@link QualBossEntity} (ZERO GeckoLib, ZERO raw OpenGL).
 *
 * <p>Architecture (MC 26.4 Renderpearl / EntityRenderState + SubmitNodeCollector):</p>
 * <ul>
 *   <li>Loads {@code geo/entity/qual_boss.geo.json} (27 bones, 94 cubes, 256x256 box-UV) and
 *       {@code animations/entity/qual_boss.animation.json} (6 clips) via Phase 1's pure-Java
 *       {@link BedrockGeoParser}, {@link BedrockAnimationParser}, and {@link BedrockKeyframeEvaluator}.</li>
 *   <li>Strict Extraction / Submission split: {@link QualBossRenderState} holds ZERO live {@code Entity} references.</li>
 *   <li>Evaluates hierarchical 4x4 bone matrices with 3D head tracking clamp ({@code pitch +/-45 deg},
 *       {@code yaw +/-30 deg}) and submits BOTH the base cutout pass ({@link #QUAL_TEX}) and the
 *       emissive glowmask pass ({@link #QUAL_GLOWMASK}) via {@link SubmitNodeCollector#submitCustomGeometry}.</li>
 *   <li>Submits Qual's procedural dark mana miasma, Cataclysmic singularity vortex, and teleport shockwave VFX
 *       purely through MC 26.4 Tier-1 {@link ZoltraakRenderTypes} without retaining live entities.</li>
 * </ul>
 */
public class QualBossRenderer extends EntityRenderer<QualBossEntity, QualBossRenderer.QualBossRenderState> {

    public static final Identifier QUAL_GEO = ZoltraakCinematicMod.id("geo/entity/qual_boss.geo.json");
    public static final Identifier QUAL_ANIM = ZoltraakCinematicMod.id("animations/entity/qual_boss.animation.json");
    public static final Identifier QUAL_TEX = ZoltraakCinematicMod.id("textures/entity/qual_boss.png");
    public static final Identifier QUAL_GLOWMASK = ZoltraakCinematicMod.id("textures/entity/qual_boss_glowmask.png");

    private static final String CLASSPATH_GEO = "/assets/" + ZoltraakCinematicMod.MODID + "/geo/entity/qual_boss.geo.json";
    private static final String CLASSPATH_ANIM = "/assets/" + ZoltraakCinematicMod.MODID + "/animations/entity/qual_boss.animation.json";
    private static final float PIXEL_SCALE = 1.0f / 16.0f;

    private static final int VORTEX_STEPS = 16;
    private static final float[] VORTEX_RADIUS = new float[VORTEX_STEPS + 1];

    static {
        for (int i = 0; i <= VORTEX_STEPS; i++) {
            float u = (float) i / VORTEX_STEPS;
            VORTEX_RADIUS[i] = 4.2f * (float) Math.pow(1.0f - u, 1.6d);
        }
    }

    private record LoadedQualResources(@Nullable BedrockGeoModel geoModel, @Nullable AnimationSet animationSet) {}

    private static volatile LoadedQualResources cachedResources;
    private static boolean loggedLoadErrorOnce = false;

    /**
     * Immutable, entity-free render state extracted once per frame for {@link QualBossEntity}.
     * Holds ZERO live {@code Entity} references.
     */
    public static final class QualBossRenderState extends EntityRenderState {
        public QualAnimationState animationState = QualAnimationState.IDLE;
        public float animationTimeSec = 0.0f;
        public float bodyYawDeg = 0.0f;
        public float headYawDeg = 0.0f;
        public float headPitchDeg = 0.0f;
        public int hurtTime = 0;
        public int deathTime = 0;
        public int phase = 1;
        public boolean cataclysmicCharging = false;
        public int teleportFlashTicks = 0;
        public int packedOverlay = OverlayTexture.NO_OVERLAY;
    }

    public QualBossRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.shadowRadius = 0.6f;
        reloadModelResources(context != null ? context.getResourceManager() : null);
    }

    /**
     * Reloads and caches {@code qual_boss.geo.json} and {@code qual_boss.animation.json} from the active
     * {@link ResourceManager} (falling back cleanly to classpath resources if absent).
     */
    public static void reloadModelResources(@Nullable ResourceManager resourceManager) {
        BedrockGeoModel geo = loadGeoModel(resourceManager);
        AnimationSet anims = loadAnimationSet(resourceManager);
        cachedResources = new LoadedQualResources(geo, anims);
    }

    private static LoadedQualResources ensureResourcesLoaded() {
        LoadedQualResources res = cachedResources;
        if (res != null && res.geoModel() != null) {
            return res;
        }
        reloadModelResources(null);
        res = cachedResources;
        return res != null ? res : new LoadedQualResources(null, null);
    }

    @Nullable
    private static BedrockGeoModel loadGeoModel(@Nullable ResourceManager resourceManager) {
        if (resourceManager != null) {
            Optional<Resource> opt = resourceManager.getResource(QUAL_GEO);
            if (opt.isPresent()) {
                try (InputStream in = opt.get().open()) {
                    return BedrockGeoParser.parse(in);
                } catch (IOException | RuntimeException ex) {
                    logLoadErrorOnce("Failed to parse Qual geo from ResourceManager", ex);
                }
            }
        }
        try (InputStream in = QualBossRenderer.class.getResourceAsStream(CLASSPATH_GEO)) {
            if (in != null) {
                return BedrockGeoParser.parse(in);
            }
        } catch (IOException | RuntimeException ex) {
            logLoadErrorOnce("Failed to parse Qual geo from classpath", ex);
        }
        return null;
    }

    @Nullable
    private static AnimationSet loadAnimationSet(@Nullable ResourceManager resourceManager) {
        if (resourceManager != null) {
            Optional<Resource> opt = resourceManager.getResource(QUAL_ANIM);
            if (opt.isPresent()) {
                try (InputStream in = opt.get().open()) {
                    return BedrockAnimationParser.parse(in);
                } catch (IOException | RuntimeException ex) {
                    logLoadErrorOnce("Failed to parse Qual animations from ResourceManager", ex);
                }
            }
        }
        try (InputStream in = QualBossRenderer.class.getResourceAsStream(CLASSPATH_ANIM)) {
            if (in != null) {
                return BedrockAnimationParser.parse(in);
            }
        } catch (IOException | RuntimeException ex) {
            logLoadErrorOnce("Failed to parse Qual animations from classpath", ex);
        }
        return null;
    }

    private static void logLoadErrorOnce(String context, Throwable t) {
        if (loggedLoadErrorOnce) {
            return;
        }
        loggedLoadErrorOnce = true;
        System.err.println("[ZoltraakCinematic] " + context + ": " + t.getClass().getSimpleName() + ": " + t.getMessage());
    }

    @Override
    public QualBossRenderState createRenderState() {
        return new QualBossRenderState();
    }

    @Override
    protected AABB getBoundingBoxForCulling(QualBossEntity entity, float partialTick) {
        return entity.computeBossCullingBounds();
    }

    @Override
    public boolean shouldRender(QualBossEntity entity, Frustum frustum, double camX, double camY, double camZ, float partialTick) {
        return entity.shouldRender(camX, camY, camZ);
    }

    @Override
    public void extractRenderState(QualBossEntity entity, QualBossRenderState state, float partialTick) {
        super.extractRenderState(entity, state, partialTick);

        QualAnimationState animState = entity.getAnimationState();
        state.animationState = animState;

        float ageTicks = entity.tickCount + partialTick;
        if (animState == QualAnimationState.DEATH) {
            float deathTicks = Math.max(0.0f, (entity.deathTime > 0 ? entity.deathTime - 1 : 0) + partialTick);
            state.animationTimeSec = deathTicks / 20.0f;
        } else {
            state.animationTimeSec = ageTicks / 20.0f;
        }

        float bodyYaw = Mth.rotLerp(partialTick, entity.yBodyRotO, entity.yBodyRot);
        float headYaw = Mth.rotLerp(partialTick, entity.yHeadRotO, entity.yHeadRot);
        float netHeadYaw = Mth.wrapDegrees(headYaw - bodyYaw);
        float headPitch = Mth.lerp(partialTick, entity.xRotO, entity.getXRot());

        state.bodyYawDeg = bodyYaw;
        state.headYawDeg = BedrockKeyframeEvaluator.clampHeadYaw(netHeadYaw);
        state.headPitchDeg = BedrockKeyframeEvaluator.clampHeadPitch(headPitch);
        state.hurtTime = entity.hurtTime;
        state.deathTime = entity.deathTime;
        state.phase = entity.getPhase();
        state.cataclysmicCharging = entity.isCataclysmicCharging()
                || entity.getCastingState() == QualBossEntity.CAST_STATE_CATACLYSMIC;
        state.teleportFlashTicks = entity.getTeleportFlashTicks();
        state.packedOverlay = OverlayTexture.pack(
                OverlayTexture.u(0.0f),
                OverlayTexture.v(entity.hurtTime > 0 || entity.deathTime > 0)
        );
    }

    @Override
    public void submit(
            QualBossRenderState state,
            PoseStack poseStack,
            SubmitNodeCollector collector,
            CameraRenderState cameraState
    ) {
        if (state.isInvisible) {
            super.submit(state, poseStack, collector, cameraState);
            return;
        }

        LoadedQualResources resources = ensureResourcesLoaded();
        BedrockGeoModel model = resources.geoModel();
        if (model != null) {
            Clip activeClip = resources.animationSet() != null
                    ? resources.animationSet().clip(state.animationState.clipName())
                    : null;

            // 1. Evaluate local keyframe pose with 3D head tracking clamp (+/-45 deg pitch, +/-30 deg yaw)
            Map<String, BoneLocalPose> rawLocalPoses = BedrockKeyframeEvaluator.evaluateLocalPose(
                    model,
                    activeClip,
                    state.animationTimeSec,
                    state.headPitchDeg,
                    state.headYawDeg
            );

            // Convert Bedrock JSON angles into right-handed Bedrock pixel-space rotations:
            // rx_br = -rotX, ry_br = +rotY, rz_br = -rotZ (verified against horn_left/arm/head pivots).
            Map<String, BoneLocalPose> bedrockLocalPoses = new LinkedHashMap<>(rawLocalPoses.size());
            for (Map.Entry<String, BoneLocalPose> entry : rawLocalPoses.entrySet()) {
                BoneLocalPose p = entry.getValue();
                bedrockLocalPoses.put(entry.getKey(), new BoneLocalPose(
                        p.boneName(),
                        p.posX(), p.posY(), p.posZ(),
                        -p.rotXDeg(), p.rotYDeg(), -p.rotZDeg(),
                        p.scaleX(), p.scaleY(), p.scaleZ()
                ));
            }

            // 2. Propagate parent-before-child 4x4 bone hierarchy via BedrockKeyframeEvaluator
            Map<String, BoneWorldPose> worldPoses = BedrockKeyframeEvaluator.evaluateHierarchy(model, bedrockLocalPoses);

            final int lightCoords = state.lightCoords;
            final int overlay = state.packedOverlay;

            poseStack.pushPose();
            // Rotate model so Bedrock -Z face aligns with MC entity South (+Z) at bodyYaw = 0
            poseStack.rotateDegrees(Axis.YP, 180.0f - state.bodyYawDeg);

            // Pass 1: Base Cutout Pass (textures/entity/qual_boss.png, 256x256 box-UV, all 94 cubes / 27 bones)
            collector.submitCustomGeometry(
                    poseStack,
                    RenderTypes.entityCutout(QUAL_TEX),
                    (pose, vc) -> emitBedrockModel(model, worldPoses, pose, vc, lightCoords, overlay)
            );

            // Pass 2: Emissive Glowmask Pass (textures/entity/qual_boss_glowmask.png, full-bright eyes & runes)
            if (!ShaderPackBridgeManager.isShadowPass()) {
                collector.submitCustomGeometry(
                        poseStack,
                        RenderTypes.eyes(QUAL_GLOWMASK),
                        (pose, vc) -> emitBedrockModel(model, worldPoses, pose, vc, LightCoordsUtil.FULL_BRIGHT, OverlayTexture.NO_OVERLAY)
                );
            }

            poseStack.popPose();
        }

        // Pass 3: Qual Procedural Mathematical VFX (dark mana wisps, cataclysmic vortex, teleport shockwave)
        if (!ShaderPackBridgeManager.isShadowPass()) {
            submitQualProceduralVfx(state, poseStack, collector, cameraState);
        }

        super.submit(state, poseStack, collector, cameraState);
    }

    /**
     * Emits all 94 cubes across all 27 bones of {@code model} using evaluated hierarchical bone matrices,
     * per-cube pivot rotations, X-mirror chirality alignment (preserving positive determinant +1 and CCW winding),
     * and exact 256x256 Bedrock 6-face box-UV unwrapping.
     */
    private static void emitBedrockModel(
            BedrockGeoModel model,
            Map<String, BoneWorldPose> worldPoses,
            PoseStack.Pose pose,
            VertexConsumer vc,
            int lightCoords,
            int packedOverlay
    ) {
        float invTexW = 1.0f / Math.max(1, model.textureWidth());
        float invTexH = 1.0f / Math.max(1, model.textureHeight());

        Matrix4f poseMat = pose.pose();
        Matrix3f poseNorm = pose.normal();

        Matrix4f mcBoneMat = new Matrix4f();
        Matrix4f combinedMat = new Matrix4f();
        Matrix3f mcBoneNorm = new Matrix3f();
        Matrix3f combinedNorm = new Matrix3f();
        Vector3f tmpPos = new Vector3f();
        Vector3f tmpNorm = new Vector3f();

        for (String boneName : model.topologicalOrder()) {
            BedrockBone bone = model.bone(boneName);
            if (bone == null || bone.cubes().isEmpty()) {
                continue;
            }
            BoneWorldPose boneWorld = worldPoses.get(boneName);
            if (boneWorld == null) {
                continue;
            }
            float[] boneMat = boneWorld.matrixColMajor();

            for (BedrockCube cube : bone.cubes()) {
                float[] cubeWorldBr = cube.hasRotation()
                        ? BedrockKeyframeEvaluator.multiplyMat4(boneMat, buildCubeLocalMatrix(cube))
                        : boneMat;

                // Convert Bedrock pixel-space matrix M_br into Minecraft block-space matrix:
                // M_mc = S(1/16) * M_x * M_br * M_x, where M_x = diag(-1, 1, 1).
                // Determinant stays +1 (zero winding flip), and left/right limbs align with MC world chirality.
                loadMirroredBlockMatrix(cubeWorldBr, mcBoneMat);
                combinedMat.set(poseMat).mul(mcBoneMat);
                mcBoneMat.normal(mcBoneNorm);
                combinedNorm.set(poseNorm).mul(mcBoneNorm);

                emitBoxUvCube(
                        cube, invTexW, invTexH,
                        combinedMat, combinedNorm,
                        tmpPos, tmpNorm,
                        vc, lightCoords, packedOverlay
                );
            }
        }
    }

    /**
     * Builds per-cube rotation matrix around {@code (cube.pivotX, pivotY, pivotZ)} in Bedrock pixel space
     * using verified Bedrock rotation signs {@code (-rotX, +rotY, -rotZ)}.
     */
    private static float[] buildCubeLocalMatrix(BedrockCube cube) {
        float px = cube.pivotX();
        float py = cube.pivotY();
        float pz = cube.pivotZ();

        float rx = (float) Math.toRadians(-cube.rotX());
        float ry = (float) Math.toRadians(cube.rotY());
        float rz = (float) Math.toRadians(-cube.rotZ());

        float cx = (float) Math.cos(rx), sx = (float) Math.sin(rx);
        float cy = (float) Math.cos(ry), sy = (float) Math.sin(ry);
        float cz = (float) Math.cos(rz), sz = (float) Math.sin(rz);

        // R = R_z * R_y * R_x (column-major)
        float r00 = cz * cy;
        float r10 = sz * cy;
        float r20 = -sy;

        float r01 = cz * sy * sx - sz * cx;
        float r11 = sz * sy * sx + cz * cx;
        float r21 = cy * sx;

        float r02 = cz * sy * cx + sz * sx;
        float r12 = sz * sy * cx - cz * sx;
        float r22 = cy * cx;

        float tx = px - (r00 * px + r01 * py + r02 * pz);
        float ty = py - (r10 * px + r11 * py + r12 * pz);
        float tz = pz - (r20 * px + r21 * py + r22 * pz);

        return new float[]{
                r00, r10, r20, 0.0f,
                r01, r11, r21, 0.0f,
                r02, r12, r22, 0.0f,
                tx,  ty,  tz,  1.0f
        };
    }

    /**
     * Loads {@code out = diag(1/16, 1/16, 1/16) * diag(-1, 1, 1) * M_br * diag(-1, 1, 1)} into {@code out}.
     * Conjugation by {@code diag(-1, 1, 1)} flips signs on elements (0,1), (0,2), (1,0), (2,0) and translation X.
     */
    private static void loadMirroredBlockMatrix(float[] m, Matrix4f out) {
        out.set(
                 m[0]  * PIXEL_SCALE, -m[1]  * PIXEL_SCALE, -m[2]  * PIXEL_SCALE, 0.0f,
                -m[4]  * PIXEL_SCALE,  m[5]  * PIXEL_SCALE,  m[6]  * PIXEL_SCALE, 0.0f,
                -m[8]  * PIXEL_SCALE,  m[9]  * PIXEL_SCALE,  m[10] * PIXEL_SCALE, 0.0f,
                -m[12] * PIXEL_SCALE,  m[13] * PIXEL_SCALE,  m[14] * PIXEL_SCALE, 1.0f
        );
    }

    /**
     * Emits all 6 quads of a Bedrock cube with exact Bedrock 1.12.0 box-UV unwrapping, outward CCW winding,
     * and transformed normals. Coordinates are expressed in X-mirrored pixel space {@code mx = -x_br}.
     */
    private static void emitBoxUvCube(
            BedrockCube cube,
            float invTexW,
            float invTexH,
            Matrix4f mat,
            Matrix3f normMat,
            Vector3f tmpPos,
            Vector3f tmpNorm,
            VertexConsumer vc,
            int light,
            int overlay
    ) {
        float inf = cube.inflate();
        float x0 = cube.originX() - inf;
        float x1 = cube.originX() + cube.sizeX() + inf;
        float y0 = cube.originY() - inf;
        float y1 = cube.originY() + cube.sizeY() + inf;
        float z0 = cube.originZ() - inf;
        float z1 = cube.originZ() + cube.sizeZ() + inf;

        // X-mirrored coordinates matching M_x conjugation in loadMirroredBlockMatrix
        float mx0 = -x1;
        float mx1 = -x0;

        float dx = cube.sizeX();
        float dy = cube.sizeY();
        float dz = cube.sizeZ();

        float u = cube.uvU();
        float v = cube.uvV();

        float u0 = u * invTexW;
        float u1 = (u + dz) * invTexW;
        float u2 = (u + dz + dx) * invTexW;
        float u2b = (u + dz + dx + dx) * invTexW;
        float u3 = (u + dz + dx + dz) * invTexW;
        float u4 = (u + dz + dx + dz + dx) * invTexW;

        float v0 = v * invTexH;
        float v1 = (v + dz) * invTexH;
        float v2 = (v + dz + dy) * invTexH;

        // 1. NORTH (-Z front face, z = z0): UV [u1..u2, v1..v2]
        if (dx > 0.0f && dy > 0.0f) {
            emitCubeQuad(vc, mat, normMat, tmpPos, tmpNorm,
                    mx1, y1, z0, u1, v1,
                    mx1, y0, z0, u1, v2,
                    mx0, y0, z0, u2, v2,
                    mx0, y1, z0, u2, v1,
                    0.0f, 0.0f, -1.0f, light, overlay);
        }

        // 2. SOUTH (+Z back face, z = z1): UV [u3..u4, v1..v2]
        if (dx > 0.0f && dy > 0.0f) {
            emitCubeQuad(vc, mat, normMat, tmpPos, tmpNorm,
                    mx0, y1, z1, u3, v1,
                    mx0, y0, z1, u3, v2,
                    mx1, y0, z1, u4, v2,
                    mx1, y1, z1, u4, v1,
                    0.0f, 0.0f, 1.0f, light, overlay);
        }

        // 3. EAST (+X_mc side face, x = mx1): UV [u0..u1, v1..v2]
        if (dz > 0.0f && dy > 0.0f) {
            emitCubeQuad(vc, mat, normMat, tmpPos, tmpNorm,
                    mx1, y1, z1, u0, v1,
                    mx1, y0, z1, u0, v2,
                    mx1, y0, z0, u1, v2,
                    mx1, y1, z0, u1, v1,
                    1.0f, 0.0f, 0.0f, light, overlay);
        }

        // 4. WEST (-X_mc side face, x = mx0): UV [u2..u3, v1..v2]
        if (dz > 0.0f && dy > 0.0f) {
            emitCubeQuad(vc, mat, normMat, tmpPos, tmpNorm,
                    mx0, y1, z0, u2, v1,
                    mx0, y0, z0, u2, v2,
                    mx0, y0, z1, u3, v2,
                    mx0, y1, z1, u3, v1,
                    -1.0f, 0.0f, 0.0f, light, overlay);
        }

        // 5. UP (+Y top face, y = y1): UV [u1..u2, v0..v1]
        if (dx > 0.0f && dz > 0.0f) {
            emitCubeQuad(vc, mat, normMat, tmpPos, tmpNorm,
                    mx1, y1, z1, u1, v0,
                    mx1, y1, z0, u1, v1,
                    mx0, y1, z0, u2, v1,
                    mx0, y1, z1, u2, v0,
                    0.0f, 1.0f, 0.0f, light, overlay);
        }

        // 6. DOWN (-Y bottom face, y = y0): UV [u2..u2b, v0..v1]
        if (dx > 0.0f && dz > 0.0f) {
            emitCubeQuad(vc, mat, normMat, tmpPos, tmpNorm,
                    mx1, y0, z0, u2, v1,
                    mx1, y0, z1, u2, v0,
                    mx0, y0, z1, u2b, v0,
                    mx0, y0, z0, u2b, v1,
                    0.0f, -1.0f, 0.0f, light, overlay);
        }
    }

    private static void emitCubeQuad(
            VertexConsumer vc,
            Matrix4f mat,
            Matrix3f normMat,
            Vector3f tmpPos,
            Vector3f tmpNorm,
            float x0, float y0, float z0, float u0, float v0,
            float x1, float y1, float z1, float u1, float v1,
            float x2, float y2, float z2, float u2, float v2,
            float x3, float y3, float z3, float u3, float v3,
            float nx, float ny, float nz,
            int light,
            int overlay
    ) {
        tmpNorm.set(nx, ny, nz).mul(normMat);
        float len = tmpNorm.length();
        if (len > 1.0e-5f) {
            tmpNorm.div(len);
        } else {
            tmpNorm.set(0.0f, 1.0f, 0.0f);
        }
        float fnx = tmpNorm.x;
        float fny = tmpNorm.y;
        float fnz = tmpNorm.z;

        emitEntityVertex(vc, mat, tmpPos, x0, y0, z0, u0, v0, overlay, light, fnx, fny, fnz);
        emitEntityVertex(vc, mat, tmpPos, x1, y1, z1, u1, v1, overlay, light, fnx, fny, fnz);
        emitEntityVertex(vc, mat, tmpPos, x2, y2, z2, u2, v2, overlay, light, fnx, fny, fnz);
        emitEntityVertex(vc, mat, tmpPos, x3, y3, z3, u3, v3, overlay, light, fnx, fny, fnz);
    }

    private static void emitEntityVertex(
            VertexConsumer vc,
            Matrix4f mat,
            Vector3f tmpPos,
            float x, float y, float z,
            float u, float v,
            int overlay,
            int light,
            float nx, float ny, float nz
    ) {
        tmpPos.set(x, y, z).mulPosition(mat);
        vc.addVertex(tmpPos.x, tmpPos.y, tmpPos.z)
                .setColor(255, 255, 255, 255)
                .setUv(u, v)
                .setOverlay(overlay)
                .setLight(light)
                .setNormal(nx, ny, nz);
    }

    // =========================================================================
    // Qual Procedural Mathematical VFX (Tier-1 RenderTypes, Zero Live Entity Refs)
    // =========================================================================
    private static void submitQualProceduralVfx(
            QualBossRenderState state,
            PoseStack poseStack,
            SubmitNodeCollector collector,
            CameraRenderState cameraState
    ) {
        float bloomScale = ZoltraakCinematicClientConfig.getQualGlow();
        if (bloomScale <= 0.004f) {
            return;
        }
        float clampedGlow = Math.clamp(bloomScale, 0.0f, 1.5f);
        Vector3f camRight = new Vector3f(1.0f, 0.0f, 0.0f);
        Vector3f camUp = new Vector3f(0.0f, 1.0f, 0.0f);
        if (cameraState != null && cameraState.orientation != null) {
            camRight.rotate(cameraState.orientation);
            camUp.rotate(cameraState.orientation);
        }

        float gameTime = state.ageInTicks;
        boolean isOverdrive = state.phase >= 4;

        // 1. Ambient dark mana wisps rising around Qual
        collector.submitCustomGeometry(poseStack, ZoltraakRenderTypes.BLACK_GLOW, (pose, vc) -> {
            Matrix4f mat = pose.pose();
            int particleCount = isOverdrive ? 8 : 5;
            for (int i = 0; i < particleCount; i++) {
                float offset = i * 1.618f;
                float lifeProgress = (gameTime * 0.020f + offset) % 1.0f;
                float angle = offset * 2.4f + gameTime * 0.025f;
                float radius = 0.55f + 0.20f * Mth.sin(offset * 3.1f + gameTime * 0.015f);
                float px = Mth.cos(angle) * radius;
                float pz = Mth.sin(angle) * radius;
                float py = 0.25f + lifeProgress * 1.85f;
                float alphaFactor = Mth.sin(lifeProgress * (float) Math.PI);
                int alpha = Math.clamp(Math.round(alphaFactor * (isOverdrive ? 110.0f : 75.0f) * clampedGlow), 0, 255);
                float size = (0.18f + 0.05f * Mth.sin(offset + gameTime * 0.08f)) * alphaFactor;
                if (alpha <= 4 || size <= 0.01f) {
                    continue;
                }
                emitBillboardQuad(mat, vc, px, py, pz, camRight, camUp, size, 110, 15, 160, alpha);
            }
        });

        // 2. Cataclysmic Singularity Charge Vortex
        if (state.cataclysmicCharging) {
            float bodyYawRad = state.bodyYawDeg * Mth.DEG_TO_RAD;
            float vortexX = -Mth.sin(bodyYawRad) * 1.35f;
            float vortexZ = Mth.cos(bodyYawRad) * 1.35f;
            float corePulse = 1.6f + 0.35f * Mth.sin(gameTime * 0.8f);
            int coronaAge = Math.clamp(Math.round(gameTime % 255.0f), 0, 255);

            poseStack.pushPose();
            poseStack.translate(vortexX, 1.85f, vortexZ);

            collector.submitCustomGeometry(poseStack, ZoltraakRenderTypes.CORONA, (pose, vc) ->
                    emitBillboardQuad(pose.pose(), vc, 0.0f, 0.0f, 0.0f, camRight, camUp, corePulse, coronaAge, 80, 255, 255));

            if (ZoltraakCinematicClientConfig.isLensFlaresEnabled()) {
                int flareAlpha = Math.clamp(Math.round(240.0f * clampedGlow), 0, 255);
                collector.submitCustomGeometry(poseStack, ZoltraakRenderTypes.BLACK_GLOW, (pose, vc) ->
                        emitBillboardQuad(pose.pose(), vc, 0.0f, 0.0f, 0.0f, camRight, camUp, corePulse * 1.8f, 230, 30, 255, flareAlpha));
            }

            collector.submitCustomGeometry(poseStack, ZoltraakRenderTypes.LIGHT, (pose, vc) -> {
                Matrix4f mat = pose.pose();
                float timeSpin = gameTime * 0.45f;
                int arms = 4;
                for (int a = 0; a < arms; a++) {
                    float armOffset = (float) (a * Math.PI * 2.0d / arms) + timeSpin;
                    for (int i = 0; i < VORTEX_STEPS; i++) {
                        float u0 = (float) i / VORTEX_STEPS;
                        float u1 = (float) (i + 1) / VORTEX_STEPS;
                        float r0 = VORTEX_RADIUS[i];
                        float r1 = VORTEX_RADIUS[i + 1];
                        float theta0 = u0 * (float) Math.PI * 6.0f + armOffset;
                        float theta1 = u1 * (float) Math.PI * 6.0f + armOffset;

                        float x0 = r0 * Mth.cos(theta0);
                        float z0 = r0 * Mth.sin(theta0);
                        float y0 = (u0 - 0.5f) * 0.8f;

                        float x1 = r1 * Mth.cos(theta1);
                        float z1 = r1 * Mth.sin(theta1);
                        float y1 = (u1 - 0.5f) * 0.8f;

                        float w = 0.08f * (1.0f - u0 * 0.5f);
                        int red = 240;
                        int green = (int) (30.0f * (1.0f - u0));
                        int blue = 255;
                        int alpha = Math.clamp(Math.round(230.0f * (1.0f - u0) * clampedGlow), 0, 255);

                        vc.addVertex(mat, x0, y0 - w, z0).setColor(red, green, blue, alpha);
                        vc.addVertex(mat, x1, y1 - w, z1).setColor(red, green, blue, alpha);
                        vc.addVertex(mat, x1, y1 + w, z1).setColor(red, green, blue, alpha);

                        vc.addVertex(mat, x0, y0 - w, z0).setColor(red, green, blue, alpha);
                        vc.addVertex(mat, x1, y1 + w, z1).setColor(red, green, blue, alpha);
                        vc.addVertex(mat, x0, y0 + w, z0).setColor(red, green, blue, alpha);
                    }
                }
            });

            poseStack.popPose();
        }

        // 3. Teleport / Reactive Barrier Shockwave Ring
        if (state.teleportFlashTicks > 0) {
            float progress = 1.0f - Math.max(0.0f, (state.teleportFlashTicks - state.partialTick) / 12.0f);
            if (progress >= 0.0f && progress <= 1.0f) {
                float radius = 5.2f * (1.0f - (float) Math.exp(-4.5d * progress));
                int progressByte = Math.clamp(Math.round(progress * 255.0f), 0, 255);
                int alpha = Math.clamp(Math.round(255.0f * (1.0f - progress) * (1.0f - progress) * clampedGlow), 0, 255);
                if (alpha > 2) {
                    poseStack.pushPose();
                    poseStack.translate(0.0f, 1.2f, 0.0f);
                    poseStack.rotateDegrees(Axis.XP, 90.0f);
                    collector.submitCustomGeometry(poseStack, ZoltraakRenderTypes.ZOL_IMPACT, (pose, vc) -> {
                        Matrix4f mat = pose.pose();
                        vc.addVertex(mat, -radius,  radius, 0.0f).setUv(0.0f, 0.0f).setColor(progressByte, 255, 255, alpha);
                        vc.addVertex(mat,  radius,  radius, 0.0f).setUv(1.0f, 0.0f).setColor(progressByte, 255, 255, alpha);
                        vc.addVertex(mat,  radius, -radius, 0.0f).setUv(1.0f, 1.0f).setColor(progressByte, 255, 255, alpha);
                        vc.addVertex(mat, -radius, -radius, 0.0f).setUv(0.0f, 1.0f).setColor(progressByte, 255, 255, alpha);
                    });
                    poseStack.popPose();
                }
            }
        }
    }

    private static void emitBillboardQuad(
            Matrix4f mat,
            VertexConsumer vc,
            float cx, float cy, float cz,
            Vector3f right,
            Vector3f up,
            float radius,
            int r, int g, int b, int a
    ) {
        float rx = right.x * radius, ry = right.y * radius, rz = right.z * radius;
        float ux = up.x * radius, uy = up.y * radius, uz = up.z * radius;
        vc.addVertex(mat, cx - rx + ux, cy - ry + uy, cz - rz + uz).setUv(0.0f, 0.0f).setColor(r, g, b, a);
        vc.addVertex(mat, cx + rx + ux, cy + ry + uy, cz + rz + uz).setUv(1.0f, 0.0f).setColor(r, g, b, a);
        vc.addVertex(mat, cx + rx - ux, cy + ry - uy, cz + rz - uz).setUv(1.0f, 1.0f).setColor(r, g, b, a);
        vc.addVertex(mat, cx - rx - ux, cy - ry - uy, cz - rz - uz).setUv(0.0f, 1.0f).setColor(r, g, b, a);
    }
}
