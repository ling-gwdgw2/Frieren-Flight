// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.logic.geo;

import com.frierenflight.zoltraakcinematic.logic.geo.BedrockAnimation.BoneTimeline;
import com.frierenflight.zoltraakcinematic.logic.geo.BedrockAnimation.Clip;
import com.frierenflight.zoltraakcinematic.logic.geo.BedrockAnimation.Keyframe;
import com.frierenflight.zoltraakcinematic.logic.geo.BedrockAnimation.LoopMode;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Pure-Java keyframe interpolation, loop/hold time resolution, 3D head tracking clamp
 * (pitch +-45 deg, yaw +-30 deg), and hierarchical 4x4 column-major skeletal pose evaluator
 * for Bedrock models (zero third-party, JOML, or Minecraft dependencies).
 */
public final class BedrockKeyframeEvaluator {

    public static final float MAX_HEAD_PITCH_DEG = 45.0f;
    public static final float MAX_HEAD_YAW_DEG = 30.0f;
    public static final String DEFAULT_HEAD_BONE_NAME = "head";

    private BedrockKeyframeEvaluator() {}

    /** Evaluated per-bone local animation offsets (model pixels for position, degrees for rotation). */
    public record BoneLocalPose(
            String boneName,
            float posX,
            float posY,
            float posZ,
            float rotXDeg,
            float rotYDeg,
            float rotZDeg,
            float scaleX,
            float scaleY,
            float scaleZ
    ) {}

    /** Evaluated per-bone model-space 4x4 column-major matrix after parent hierarchy propagation. */
    public record BoneWorldPose(
            String boneName,
            float[] matrixColMajor
    ) {
        public BoneWorldPose {
            if (matrixColMajor == null || matrixColMajor.length != 16) {
                throw new IllegalArgumentException("Expected 16-element column-major 4x4 matrix");
            }
            matrixColMajor = matrixColMajor.clone();
        }

        public float[] matrixCopy() {
            return matrixColMajor.clone();
        }

        /** Transforms a model-space point {@code (x, y, z)} by this bone's hierarchical world matrix. */
        public float[] transformPoint(float x, float y, float z) {
            float[] m = matrixColMajor;
            return new float[]{
                    m[0] * x + m[4] * y + m[8] * z + m[12],
                    m[1] * x + m[5] * y + m[9] * z + m[13],
                    m[2] * x + m[6] * y + m[10] * z + m[14]
            };
        }

        public boolean isAllFinite() {
            for (float v : matrixColMajor) {
                if (!Float.isFinite(v)) {
                    return false;
                }
            }
            return true;
        }
    }

    /** Clamps 3D head tracking pitch safely to {@code [-45.0, +45.0]} degrees (NaN/Inf -> 0). */
    public static float clampHeadPitch(float pitchDeg) {
        if (!Float.isFinite(pitchDeg)) {
            return 0.0f;
        }
        return Math.max(-MAX_HEAD_PITCH_DEG, Math.min(MAX_HEAD_PITCH_DEG, pitchDeg));
    }

    /** Clamps 3D head tracking yaw safely to {@code [-30.0, +30.0]} degrees (NaN/Inf -> 0). */
    public static float clampHeadYaw(float yawDeg) {
        if (!Float.isFinite(yawDeg)) {
            return 0.0f;
        }
        return Math.max(-MAX_HEAD_YAW_DEG, Math.min(MAX_HEAD_YAW_DEG, yawDeg));
    }

    /**
     * Resolves an arbitrary playback timestamp against a clip's {@link LoopMode} and {@code animation_length}:
     * <ul>
     *   <li>{@link LoopMode#TRUE}: positive modulo wrap into {@code [0, animationLength)}</li>
     *   <li>{@link LoopMode#HOLD_ON_LAST_FRAME} / {@link LoopMode#FALSE}: clamp into {@code [0, animationLength]}</li>
     * </ul>
     */
    public static float resolveTime(Clip clip, float timeSec) {
        if (clip == null || !Float.isFinite(timeSec)) {
            return 0.0f;
        }
        float len = clip.animationLength();
        if (len <= 1.0e-6f) {
            return 0.0f;
        }
        if (clip.loopMode() == LoopMode.TRUE) {
            float wrapped = timeSec % len;
            if (wrapped < 0.0f) {
                wrapped += len;
            }
            // Guard against -0.0f or floating rounding to == len
            if (wrapped >= len || wrapped == 0.0f) {
                return 0.0f;
            }
            return wrapped;
        }
        if (timeSec <= 0.0f) {
            return 0.0f;
        }
        return Math.min(timeSec, len);
    }

    /**
     * Linearly interpolates a sorted keyframe channel at {@code sampleTimeSec}, writing {@code [x, y, z]} into {@code out3}.
     */
    public static void sampleChannel(
            List<Keyframe> keyframes,
            float sampleTimeSec,
            float defaultX,
            float defaultY,
            float defaultZ,
            float[] out3
    ) {
        if (keyframes == null || keyframes.isEmpty()) {
            out3[0] = defaultX;
            out3[1] = defaultY;
            out3[2] = defaultZ;
            return;
        }
        float t = Float.isFinite(sampleTimeSec) ? sampleTimeSec : 0.0f;
        Keyframe first = keyframes.get(0);
        if (keyframes.size() == 1 || t <= first.timeSec()) {
            out3[0] = first.x();
            out3[1] = first.y();
            out3[2] = first.z();
            return;
        }
        Keyframe last = keyframes.get(keyframes.size() - 1);
        if (t >= last.timeSec()) {
            out3[0] = last.x();
            out3[1] = last.y();
            out3[2] = last.z();
            return;
        }
        for (int i = 0; i < keyframes.size() - 1; i++) {
            Keyframe a = keyframes.get(i);
            Keyframe b = keyframes.get(i + 1);
            if (t >= a.timeSec() && t <= b.timeSec()) {
                float span = b.timeSec() - a.timeSec();
                float alpha = span > 1.0e-6f ? (t - a.timeSec()) / span : 0.0f;
                out3[0] = a.x() + (b.x() - a.x()) * alpha;
                out3[1] = a.y() + (b.y() - a.y()) * alpha;
                out3[2] = a.z() + (b.z() - a.z()) * alpha;
                return;
            }
        }
        out3[0] = last.x();
        out3[1] = last.y();
        out3[2] = last.z();
    }

    /**
     * Evaluates local animated poses for every bone in {@code model} at {@code timeSec}, applying
     * clamped 3D head tracking (pitch +-45 deg, yaw +-30 deg) to the {@code "head"} bone.
     */
    public static Map<String, BoneLocalPose> evaluateLocalPose(
            BedrockGeoModel model,
            Clip clip,
            float timeSec,
            float headPitchDeg,
            float headYawDeg
    ) {
        return evaluateLocalPose(model, clip, timeSec, DEFAULT_HEAD_BONE_NAME, headPitchDeg, headYawDeg);
    }

    public static Map<String, BoneLocalPose> evaluateLocalPose(
            BedrockGeoModel model,
            Clip clip,
            float timeSec,
            String headBoneName,
            float headPitchDeg,
            float headYawDeg
    ) {
        float resolvedTime = resolveTime(clip, timeSec);
        float clampedPitch = clampHeadPitch(headPitchDeg);
        float clampedYaw = clampHeadYaw(headYawDeg);

        Map<String, BoneLocalPose> poses = new LinkedHashMap<>(model.boneCount());
        float[] pos = new float[3];
        float[] rot = new float[3];
        float[] scl = new float[3];

        for (BedrockBone bone : model.bones()) {
            BoneTimeline tl = clip != null ? clip.bone(bone.name()) : null;
            if (tl != null) {
                sampleChannel(tl.positionKeyframes(), resolvedTime, 0.0f, 0.0f, 0.0f, pos);
                sampleChannel(tl.rotationKeyframes(), resolvedTime, 0.0f, 0.0f, 0.0f, rot);
                sampleChannel(tl.scaleKeyframes(), resolvedTime, 1.0f, 1.0f, 1.0f, scl);
            } else {
                pos[0] = 0.0f; pos[1] = 0.0f; pos[2] = 0.0f;
                rot[0] = 0.0f; rot[1] = 0.0f; rot[2] = 0.0f;
                scl[0] = 1.0f; scl[1] = 1.0f; scl[2] = 1.0f;
            }

            float rx = bone.bindRotX() + rot[0];
            float ry = bone.bindRotY() + rot[1];
            float rz = bone.bindRotZ() + rot[2];
            if (headBoneName != null && headBoneName.equals(bone.name())) {
                rx += clampedPitch;
                ry += clampedYaw;
            }

            poses.put(bone.name(), new BoneLocalPose(
                    bone.name(),
                    pos[0], pos[1], pos[2],
                    rx, ry, rz,
                    scl[0], scl[1], scl[2]
            ));
        }
        return Collections.unmodifiableMap(poses);
    }

    /**
     * Propagates evaluated local poses down {@code model}'s parent-before-child hierarchy into
     * 4x4 column-major model-space bone matrices around each bone's Bedrock pivot.
     */
    public static Map<String, BoneWorldPose> evaluateHierarchy(
            BedrockGeoModel model,
            Map<String, BoneLocalPose> localPoses
    ) {
        Map<String, BoneWorldPose> worldPoses = new LinkedHashMap<>(model.boneCount());
        for (String boneName : model.topologicalOrder()) {
            BedrockBone bone = model.bone(boneName);
            BoneLocalPose local = localPoses.get(boneName);
            float[] localMat = buildBoneLocalMatrix(bone, local);
            float[] worldMat;
            if (bone.isRoot()) {
                worldMat = localMat;
            } else {
                BoneWorldPose parentWorld = worldPoses.get(bone.parentName());
                worldMat = multiplyMat4(parentWorld.matrixColMajor(), localMat);
            }
            worldPoses.put(boneName, new BoneWorldPose(boneName, worldMat));
        }
        return Collections.unmodifiableMap(worldPoses);
    }

    /**
     * Convenience entry point: evaluates local animation + clamped head tracking + full skeletal hierarchy in one call.
     */
    public static Map<String, BoneWorldPose> evaluateWorldPose(
            BedrockGeoModel model,
            Clip clip,
            float timeSec,
            float headPitchDeg,
            float headYawDeg
    ) {
        Map<String, BoneLocalPose> local = evaluateLocalPose(model, clip, timeSec, headPitchDeg, headYawDeg);
        return evaluateHierarchy(model, local);
    }

    /**
     * Builds {@code M_local = T(pivot + animPos) * R_z(rotZ) * R_y(rotY) * R_x(rotX) * S(scale) * T(-pivot)}.
     */
    public static float[] buildBoneLocalMatrix(BedrockBone bone, BoneLocalPose local) {
        float px = bone.pivotX();
        float py = bone.pivotY();
        float pz = bone.pivotZ();

        float ax = local != null ? local.posX() : 0.0f;
        float ay = local != null ? local.posY() : 0.0f;
        float az = local != null ? local.posZ() : 0.0f;

        float rx = (float) Math.toRadians(local != null ? local.rotXDeg() : bone.bindRotX());
        float ry = (float) Math.toRadians(local != null ? local.rotYDeg() : bone.bindRotY());
        float rz = (float) Math.toRadians(local != null ? local.rotZDeg() : bone.bindRotZ());

        float sx = local != null ? local.scaleX() : 1.0f;
        float sy = local != null ? local.scaleY() : 1.0f;
        float sz = local != null ? local.scaleZ() : 1.0f;

        float cx = (float) Math.cos(rx), sxr = (float) Math.sin(rx);
        float cy = (float) Math.cos(ry), syr = (float) Math.sin(ry);
        float cz = (float) Math.cos(rz), szr = (float) Math.sin(rz);

        // R = R_z * R_y * R_x (column-major)
        float r00 = cz * cy;
        float r10 = szr * cy;
        float r20 = -syr;

        float r01 = cz * syr * sxr - szr * cx;
        float r11 = szr * syr * sxr + cz * cx;
        float r21 = cy * sxr;

        float r02 = cz * syr * cx + szr * sxr;
        float r12 = szr * syr * cx - cz * sxr;
        float r22 = cy * cx;

        // RS = R * diag(sx, sy, sz)
        float m00 = r00 * sx, m10 = r10 * sx, m20 = r20 * sx;
        float m01 = r01 * sy, m11 = r11 * sy, m21 = r21 * sy;
        float m02 = r02 * sz, m12 = r12 * sz, m22 = r22 * sz;

        // t = (pivot + animPos) - RS * pivot
        float tx = (px + ax) - (m00 * px + m01 * py + m02 * pz);
        float ty = (py + ay) - (m10 * px + m11 * py + m12 * pz);
        float tz = (pz + az) - (m20 * px + m21 * py + m22 * pz);

        return new float[]{
                m00, m10, m20, 0.0f,
                m01, m11, m21, 0.0f,
                m02, m12, m22, 0.0f,
                tx,  ty,  tz,  1.0f
        };
    }

    public static float[] multiplyMat4(float[] a, float[] b) {
        float[] c = new float[16];
        for (int col = 0; col < 4; col++) {
            int colOff = col * 4;
            float b0 = b[colOff];
            float b1 = b[colOff + 1];
            float b2 = b[colOff + 2];
            float b3 = b[colOff + 3];
            c[colOff]     = a[0] * b0 + a[4] * b1 + a[8]  * b2 + a[12] * b3;
            c[colOff + 1] = a[1] * b0 + a[5] * b1 + a[9]  * b2 + a[13] * b3;
            c[colOff + 2] = a[2] * b0 + a[6] * b1 + a[10] * b2 + a[14] * b3;
            c[colOff + 3] = a[3] * b0 + a[7] * b1 + a[11] * b2 + a[15] * b3;
        }
        return c;
    }
}
