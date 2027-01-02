// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.test;

import com.frierenflight.zoltraakcinematic.logic.geo.BedrockAnimation;
import com.frierenflight.zoltraakcinematic.logic.geo.BedrockAnimation.AnimationSet;
import com.frierenflight.zoltraakcinematic.logic.geo.BedrockAnimation.Clip;
import com.frierenflight.zoltraakcinematic.logic.geo.BedrockAnimation.LoopMode;
import com.frierenflight.zoltraakcinematic.logic.geo.BedrockAnimationParser;
import com.frierenflight.zoltraakcinematic.logic.geo.BedrockBone;
import com.frierenflight.zoltraakcinematic.logic.geo.BedrockCube;
import com.frierenflight.zoltraakcinematic.logic.geo.BedrockGeoModel;
import com.frierenflight.zoltraakcinematic.logic.geo.BedrockGeoParser;
import com.frierenflight.zoltraakcinematic.logic.geo.BedrockKeyframeEvaluator;
import com.frierenflight.zoltraakcinematic.logic.geo.BedrockKeyframeEvaluator.BoneLocalPose;
import com.frierenflight.zoltraakcinematic.logic.geo.BedrockKeyframeEvaluator.BoneWorldPose;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static com.frierenflight.zoltraakcinematic.test.Assertions.*;

/**
 * Pure-Java unit tests for the Built-in Bedrock Geo & Keyframe Engine ({@code logic/geo/**})
 * validating the real {@code qual_boss.geo.json} (27 bones, 94 cubes, 256x256 UV bounds)
 * and {@code qual_boss.animation.json} (6 clips, keyframe interpolation, loop/hold wrapping,
 * hierarchical matrix propagation, and 3D head tracking clamps). Zero GeckoLib dependencies.
 */
public final class QualGeoKeyframeTest {

    private static final String GEO_RESOURCE = "/assets/zoltraak_cinematic/geo/entity/qual_boss.geo.json";
    private static final String ANIM_RESOURCE = "/assets/zoltraak_cinematic/animations/entity/qual_boss.animation.json";
    private static final Path GEO_FALLBACK_PATH = Path.of("src/main/resources/assets/zoltraak_cinematic/geo/entity/qual_boss.geo.json");
    private static final Path ANIM_FALLBACK_PATH = Path.of("src/main/resources/assets/zoltraak_cinematic/animations/entity/qual_boss.animation.json");

    private static BedrockGeoModel loadRealQualGeo() throws IOException {
        try (InputStream in = QualGeoKeyframeTest.class.getResourceAsStream(GEO_RESOURCE)) {
            if (in != null) {
                return BedrockGeoParser.parse(in);
            }
        }
        assertTrue(Files.exists(GEO_FALLBACK_PATH), "qual_boss.geo.json must exist on classpath or at " + GEO_FALLBACK_PATH);
        return BedrockGeoParser.parse(GEO_FALLBACK_PATH);
    }

    private static AnimationSet loadRealQualAnimations() throws IOException {
        try (InputStream in = QualGeoKeyframeTest.class.getResourceAsStream(ANIM_RESOURCE)) {
            if (in != null) {
                return BedrockAnimationParser.parse(in);
            }
        }
        assertTrue(Files.exists(ANIM_FALLBACK_PATH), "qual_boss.animation.json must exist on classpath or at " + ANIM_FALLBACK_PATH);
        return BedrockAnimationParser.parse(ANIM_FALLBACK_PATH);
    }

    @UnitTest
    public void parsesRealQualBossGeoModel27BonesAnd94Cubes() throws IOException {
        BedrockGeoModel model = loadRealQualGeo();
        assertEquals("1.12.0", model.formatVersion(), "Geo format_version must be 1.12.0");
        assertEquals("geometry.qual_boss", model.identifier(), "Geo identifier must be geometry.qual_boss");
        assertEquals(256, model.textureWidth(), "Texture width must be 256");
        assertEquals(256, model.textureHeight(), "Texture height must be 256");
        assertNear(4.0f, model.visibleBoundsWidth(), 1.0e-5f, "Visible bounds width");
        assertNear(5.0f, model.visibleBoundsHeight(), 1.0e-5f, "Visible bounds height");
        assertEquals(27, model.boneCount(), "Qual Boss model must have exact 27 bones");
        assertEquals(94, model.totalCubeCount(), "Qual Boss model must have exact 94 cubes");

        String[] expectedBones = {
                "root", "body", "torso", "fur_mantle", "head",
                "beard_upper", "beard_mid", "beard_lower",
                "horn_left", "horn_right",
                "mane_upper", "mane_mid", "mane_lower",
                "left_arm", "left_forearm", "left_hand",
                "right_arm", "right_forearm", "right_hand",
                "waist_sash", "hip_chain",
                "robe_front", "robe_back", "robe_left", "robe_right",
                "left_leg", "right_leg"
        };
        for (String name : expectedBones) {
            assertTrue(model.hasBone(name), "Missing expected Qual Boss bone: " + name);
        }

        BedrockBone head = model.bone("head");
        assertNear(0.0f, head.pivotX(), 1.0e-5f, "Head pivot X");
        assertNear(38.0f, head.pivotY(), 1.0e-5f, "Head pivot Y");
        assertNear(-1.0f, head.pivotZ(), 1.0e-5f, "Head pivot Z");
        assertEquals(10, head.cubeCount(), "Head must contain 10 cubes");
    }

    @UnitTest
    public void validatesParentHierarchyAcyclicityAndTopologicalOrder() throws IOException {
        BedrockGeoModel model = loadRealQualGeo();
        assertEquals(1, model.rootBones().size(), "Model must have a single root bone");
        assertEquals("root", model.rootBones().get(0).name(), "Single root bone must be 'root'");

        List<String> topo = model.topologicalOrder();
        assertEquals(27, topo.size(), "Topological order must include all 27 bones");
        Map<String, Integer> rank = new HashMap<>();
        for (int i = 0; i < topo.size(); i++) {
            rank.put(topo.get(i), i);
        }

        for (BedrockBone bone : model.bones()) {
            if (!bone.isRoot()) {
                assertTrue(model.hasBone(bone.parentName()), "Parent must exist for bone " + bone.name());
                assertTrue(rank.get(bone.parentName()) < rank.get(bone.name()),
                        "Parent '" + bone.parentName() + "' must precede child '" + bone.name() + "' in topological order");
            }
        }

        // Deep chain verification
        assertTrue(model.isAncestorOf("root", "beard_lower"), "root -> ... -> beard_lower");
        assertTrue(model.isAncestorOf("head", "beard_lower"), "head -> beard_upper -> beard_mid -> beard_lower");
        assertTrue(model.isAncestorOf("torso", "left_hand"), "torso -> left_arm -> left_forearm -> left_hand");
        assertTrue(model.isAncestorOf("torso", "hip_chain"), "torso -> waist_sash -> hip_chain");
        assertFalse(model.isAncestorOf("left_arm", "right_arm"), "Unrelated branches must not report ancestry");
    }

    @UnitTest
    public void validatesAll94CubesHaveFiniteGeometryAndFit256x256TextureBounds() throws IOException {
        BedrockGeoModel model = loadRealQualGeo();
        int inspected = 0;
        int rotatedCubes = 0;
        for (BedrockBone bone : model.bones()) {
            for (BedrockCube cube : bone.cubes()) {
                inspected++;
                assertTrue(cube.hasFiniteGeometry(), "Cube in bone " + bone.name() + " must have finite geometry");
                assertTrue(cube.fitsTextureBounds(256, 256),
                        "Cube in bone " + bone.name() + " UV [" + cube.uvU() + "," + cube.uvV()
                                + " -> " + cube.uvMaxU() + "," + cube.uvMaxV() + "] must fit 256x256");
                if (cube.hasRotation()) {
                    rotatedCubes++;
                }
            }
        }
        assertEquals(94, inspected, "Must validate all 94 cubes");
        assertTrue(model.allCubesFitTextureBounds(), "Model-level UV bounds check must pass");
        assertTrue(rotatedCubes > 0, "Qual Boss model includes angled cubes with per-cube pivot/rotation");

        // Verify exact angled torso flank cube metadata
        BedrockCube torsoFlank = model.bone("torso").cubes().get(2);
        assertTrue(torsoFlank.hasPivot(), "Torso flank cube declares explicit per-cube pivot");
        assertNear(6.0f, torsoFlank.pivotX(), 1.0e-5f, "Torso flank cube pivot X");
        assertNear(-14.0f, torsoFlank.rotZ(), 1.0e-5f, "Torso flank cube Z rotation");
    }

    @UnitTest
    public void parsesRealQualBossAnimationAllSixClipsAndMetadata() throws IOException {
        BedrockGeoModel model = loadRealQualGeo();
        AnimationSet anims = loadRealQualAnimations();

        assertEquals("1.8.0", anims.formatVersion(), "Animation format_version must be 1.8.0");
        assertEquals(6, anims.clipCount(), "Qual Boss animation set must have exact 6 clips");

        assertClipMeta(anims, "idle", LoopMode.TRUE, 2.8f, 19);
        assertClipMeta(anims, "fly", LoopMode.TRUE, 1.6f, 17);
        assertClipMeta(anims, "cast_beam", LoopMode.TRUE, 1.2f, 16);
        assertClipMeta(anims, "cast_barrage", LoopMode.TRUE, 0.8f, 8);
        assertClipMeta(anims, "cast_charge", LoopMode.TRUE, 1.6f, 13);
        assertClipMeta(anims, "death", LoopMode.HOLD_ON_LAST_FRAME, 1.4f, 4);

        // Every bone referenced in every animation clip must exist in qual_boss.geo.json
        for (Clip clip : anims.clips().values()) {
            for (String boneName : clip.bones().keySet()) {
                assertTrue(model.hasBone(boneName),
                        "Animated bone '" + boneName + "' in clip '" + clip.name() + "' must exist in qual_boss.geo.json");
            }
        }
    }

    private static void assertClipMeta(AnimationSet set, String name, LoopMode loop, float length, int boneCount) {
        Clip clip = set.clip(name);
        assertNotNull(clip, "Clip '" + name + "' must exist");
        assertEquals(loop, clip.loopMode(), "Clip '" + name + "' loopMode");
        assertNear(length, clip.animationLength(), 1.0e-4f, "Clip '" + name + "' animation_length");
        assertEquals(boneCount, clip.bones().size(), "Clip '" + name + "' animated bone count");
    }

    @UnitTest
    public void interpolatesPositionAndRotationKeyframesLinearly() throws IOException {
        BedrockGeoModel model = loadRealQualGeo();
        AnimationSet anims = loadRealQualAnimations();
        Clip idle = anims.clip("idle");

        // idle.body.position: 0.0 -> [0, 0.0, 0], 0.7 -> [0, 0.8, 0], 1.4 -> [0, 1.4, 0]
        // idle.body.rotation: 0.0 -> [1, 0, 0], 1.4 -> [-2, 0, 0]
        Map<String, BoneLocalPose> atMid = BedrockKeyframeEvaluator.evaluateLocalPose(model, idle, 0.35f, 0.0f, 0.0f);
        BoneLocalPose bodyMid = atMid.get("body");
        assertNear(0.40f, bodyMid.posY(), 1.0e-4f, "Midpoint (0.35s) of body.position [0.0 -> 0.8] is 0.40");
        assertNear(0.25f, bodyMid.rotXDeg(), 1.0e-4f, "Quarterpoint (0.35s) of body.rotation [1 -> -2] is 0.25");

        Map<String, BoneLocalPose> at07 = BedrockKeyframeEvaluator.evaluateLocalPose(model, idle, 0.70f, 0.0f, 0.0f);
        assertNear(0.80f, at07.get("body").posY(), 1.0e-4f, "Keyframe 0.70s body.posY = 0.80");
        assertNear(-0.50f, at07.get("body").rotXDeg(), 1.0e-4f, "Midpoint 0.70s body.rotX = -0.50");
        // beard_mid at 0.70s: [3, 0, 2]
        assertNear(3.0f, at07.get("beard_mid").rotXDeg(), 1.0e-4f, "beard_mid rotX at 0.70s");
        assertNear(2.0f, at07.get("beard_mid").rotZDeg(), 1.0e-4f, "beard_mid rotZ at 0.70s");

        // Halfway between 0.70s ([3,0,2]) and 1.40s ([4,0,0]) -> 1.05s: [3.5, 0, 1.0]
        Map<String, BoneLocalPose> at105 = BedrockKeyframeEvaluator.evaluateLocalPose(model, idle, 1.05f, 0.0f, 0.0f);
        assertNear(3.5f, at105.get("beard_mid").rotXDeg(), 1.0e-4f, "beard_mid rotX interpolated at 1.05s");
        assertNear(1.0f, at105.get("beard_mid").rotZDeg(), 1.0e-4f, "beard_mid rotZ interpolated at 1.05s");
    }

    @UnitTest
    public void wrapsLoopingClipsAndClampsHoldOnLastFrameDeathClip() throws IOException {
        BedrockGeoModel model = loadRealQualGeo();
        AnimationSet anims = loadRealQualAnimations();
        Clip idle = anims.clip("idle");   // loop = true, length = 2.8s
        Clip death = anims.clip("death"); // loop = hold_on_last_frame, length = 1.4s

        // Looping wrap: t = 0.35, t = 3.15 (2.8 + 0.35), t = -2.45 (-2.8 + 0.35) must all match
        assertNear(0.35f, BedrockKeyframeEvaluator.resolveTime(idle, 3.15f), 1.0e-4f, "Positive loop wrap");
        assertNear(0.35f, BedrockKeyframeEvaluator.resolveTime(idle, -2.45f), 1.0e-4f, "Negative loop wrap");
        assertNear(0.0f, BedrockKeyframeEvaluator.resolveTime(idle, 2.80f), 1.0e-4f, "Exact cycle boundary wraps to 0");
        assertNear(0.0f, BedrockKeyframeEvaluator.resolveTime(idle, Float.NaN), 1.0e-5f, "NaN time resolves to 0");

        BoneLocalPose bodyBase = BedrockKeyframeEvaluator.evaluateLocalPose(model, idle, 0.35f, 0.0f, 0.0f).get("body");
        BoneLocalPose bodyWrap = BedrockKeyframeEvaluator.evaluateLocalPose(model, idle, 5.95f, 0.0f, 0.0f).get("body");
        assertNear(bodyBase.posY(), bodyWrap.posY(), 1.0e-3f, "Wrapped idle pose matches base cycle posY");
        assertNear(bodyBase.rotXDeg(), bodyWrap.rotXDeg(), 1.0e-3f, "Wrapped idle pose matches base cycle rotX");

        // hold_on_last_frame death clip clamps strictly to [0, 1.4]
        assertNear(0.0f, BedrockKeyframeEvaluator.resolveTime(death, -2.0f), 1.0e-5f, "Death negative time clamps to 0");
        assertNear(1.4f, BedrockKeyframeEvaluator.resolveTime(death, 1.4f), 1.0e-5f, "Death end time stays 1.4");
        assertNear(1.4f, BedrockKeyframeEvaluator.resolveTime(death, 99.0f), 1.0e-5f, "Death past-end clamps to 1.4");

        BoneLocalPose deathEnd = BedrockKeyframeEvaluator.evaluateLocalPose(model, death, 1.4f, 0.0f, 0.0f).get("body");
        BoneLocalPose deathHeld = BedrockKeyframeEvaluator.evaluateLocalPose(model, death, 25.0f, 0.0f, 0.0f).get("body");
        assertNear(deathEnd.posY(), deathHeld.posY(), 1.0e-5f, "Death clip holds last-frame body.posY");
        assertNear(deathEnd.rotXDeg(), deathHeld.rotXDeg(), 1.0e-5f, "Death clip holds last-frame body.rotX");
    }

    @UnitTest
    public void enforces3DHeadTrackingPitchAndYawClampsAndNanGuards() throws IOException {
        assertNear(45.0f, BedrockKeyframeEvaluator.clampHeadPitch(90.0f), 1.0e-5f, "Head pitch clamps at +45 deg");
        assertNear(-45.0f, BedrockKeyframeEvaluator.clampHeadPitch(-120.0f), 1.0e-5f, "Head pitch clamps at -45 deg");
        assertNear(22.5f, BedrockKeyframeEvaluator.clampHeadPitch(22.5f), 1.0e-5f, "In-range head pitch preserved");
        assertNear(0.0f, BedrockKeyframeEvaluator.clampHeadPitch(Float.NaN), 1.0e-5f, "NaN head pitch -> 0");

        assertNear(30.0f, BedrockKeyframeEvaluator.clampHeadYaw(85.0f), 1.0e-5f, "Head yaw clamps at +30 deg");
        assertNear(-30.0f, BedrockKeyframeEvaluator.clampHeadYaw(-75.0f), 1.0e-5f, "Head yaw clamps at -30 deg");
        assertNear(-15.0f, BedrockKeyframeEvaluator.clampHeadYaw(-15.0f), 1.0e-5f, "In-range head yaw preserved");
        assertNear(0.0f, BedrockKeyframeEvaluator.clampHeadYaw(Float.POSITIVE_INFINITY), 1.0e-5f, "Infinite head yaw -> 0");

        BedrockGeoModel model = loadRealQualGeo();
        AnimationSet anims = loadRealQualAnimations();
        Clip idle = anims.clip("idle");

        // At t=0.0 in idle, head.rotation = [-1, 0, 0]
        Map<String, BoneLocalPose> tracked = BedrockKeyframeEvaluator.evaluateLocalPose(model, idle, 0.0f, 95.0f, -60.0f);
        assertNear(44.0f, tracked.get("head").rotXDeg(), 1.0e-4f, "Head rotX = -1 (anim) + 45 (clamped pitch) = 44 deg");
        assertNear(-30.0f, tracked.get("head").rotYDeg(), 1.0e-4f, "Head rotY = 0 (anim) - 30 (clamped yaw) = -30 deg");
        assertNear(1.0f, tracked.get("body").rotXDeg(), 1.0e-4f, "Head tracking must not mutate non-head bones");
    }

    @UnitTest
    public void evaluatesHierarchicalBoneMatricesPropagatingParentTransformsToChildren() throws IOException {
        BedrockGeoModel model = loadRealQualGeo();
        AnimationSet anims = loadRealQualAnimations();
        Clip idle = anims.clip("idle");

        // Evaluate all 27 bones at idle peak hover (t = 1.4s -> body posY = +1.4, head tracking pitch=+20, yaw=+30)
        Map<String, BoneWorldPose> world = BedrockKeyframeEvaluator.evaluateWorldPose(model, idle, 1.4f, 20.0f, 30.0f);
        assertEquals(27, world.size(), "All 27 bones must produce evaluated world matrices");
        for (BoneWorldPose pose : world.values()) {
            assertTrue(pose.isAllFinite(), "Bone matrix must be 100% finite for " + pose.boneName());
        }

        // Verify pure translation propagation when no clip is playing except a synthetic body shift
        Map<String, BoneWorldPose> bindWorld = BedrockKeyframeEvaluator.evaluateWorldPose(model, null, 0.0f, 0.0f, 0.0f);
        float[] headBind = bindWorld.get("head").transformPoint(0.0f, 38.0f, -1.0f);
        assertNear(0.0f, headBind[0], 1.0e-4f, "Bind-pose head pivot X unchanged");
        assertNear(38.0f, headBind[1], 1.0e-4f, "Bind-pose head pivot Y unchanged");
        assertNear(-1.0f, headBind[2], 1.0e-4f, "Bind-pose head pivot Z unchanged");

        // Apply +30 deg head yaw with no clip: horn_left (pivot [4, 44, -1]) must rotate around head pivot [0, 38, -1]
        // preserving exact radial distance sqrt(4^2 + 6^2 + 0^2) and shifting Z by -4 * sin(30 deg) = -2.0!
        Map<String, BoneWorldPose> yawWorld = BedrockKeyframeEvaluator.evaluateWorldPose(model, null, 0.0f, 0.0f, 30.0f);
        float[] hornMoved = yawWorld.get("horn_left").transformPoint(4.0f, 44.0f, -1.0f);
        assertNear(4.0f * (float) Math.cos(Math.toRadians(30.0)), hornMoved[0], 1.0e-3f,
                "horn_left inherits head +30 deg yaw on X");
        assertNear(44.0f, hornMoved[1], 1.0e-3f,
                "horn_left pure Y-yaw preserves Y height");
        assertNear(-1.0f - 4.0f * (float) Math.sin(Math.toRadians(30.0)), hornMoved[2], 1.0e-3f,
                "horn_left inherits head +30 deg yaw on Z");

        // Verify idle t=1.4 body posY=+1.4 lifts child beard_lower significantly above its bind Y
        float[] beardBind = bindWorld.get("beard_lower").transformPoint(0.0f, 22.0f, -5.0f);
        float[] beardHover = world.get("beard_lower").transformPoint(0.0f, 22.0f, -5.0f);
        assertTrue(beardHover[1] > beardBind[1] + 0.5f,
                "Child bone beard_lower must inherit body's hover lift (bindY=" + beardBind[1] + ", hoverY=" + beardHover[1] + ")");
    }
}
