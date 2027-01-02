// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.logic.geo;

import com.frierenflight.zoltraakcinematic.logic.geo.BedrockAnimation.AnimationSet;
import com.frierenflight.zoltraakcinematic.logic.geo.BedrockAnimation.BoneTimeline;
import com.frierenflight.zoltraakcinematic.logic.geo.BedrockAnimation.Clip;
import com.frierenflight.zoltraakcinematic.logic.geo.BedrockAnimation.Keyframe;
import com.frierenflight.zoltraakcinematic.logic.geo.BedrockAnimation.LoopMode;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Clean-room zero-dependency parser for Bedrock {@code .animation.json} keyframe clips
 * (format_version 1.8.0). Built-in zero-dependency animation loader for MC 26.4 Vulkan.
 */
public final class BedrockAnimationParser {

    private BedrockAnimationParser() {}

    public static AnimationSet parse(Path path) throws IOException {
        return parse(Files.readString(path, StandardCharsets.UTF_8));
    }

    public static AnimationSet parse(InputStream stream) throws IOException {
        return parse(new String(stream.readAllBytes(), StandardCharsets.UTF_8));
    }

    public static AnimationSet parse(String json) {
        Map<String, Object> root = MiniJson.asObject(MiniJson.parse(json), "animation root");
        String formatVersion = root.containsKey("format_version")
                ? MiniJson.asString(root.get("format_version"), "format_version")
                : "1.8.0";

        Map<String, Object> rawAnims = MiniJson.asObject(root.get("animations"), "animations");
        Map<String, Clip> clips = new LinkedHashMap<>();

        for (Map.Entry<String, Object> animEntry : rawAnims.entrySet()) {
            String clipName = animEntry.getKey();
            Map<String, Object> animObj = MiniJson.asObject(animEntry.getValue(), "animations." + clipName);

            LoopMode loopMode = parseLoopMode(animObj.get("loop"));
            float animLength = animObj.containsKey("animation_length") && animObj.get("animation_length") != null
                    ? MiniJson.asFloat(animObj.get("animation_length"), clipName + ".animation_length")
                    : 0.0f;

            Map<String, BoneTimeline> boneTimelines = new LinkedHashMap<>();
            if (animObj.containsKey("bones") && animObj.get("bones") != null) {
                Map<String, Object> rawBones = MiniJson.asObject(animObj.get("bones"), clipName + ".bones");
                for (Map.Entry<String, Object> boneEntry : rawBones.entrySet()) {
                    String boneName = boneEntry.getKey();
                    Map<String, Object> bObj = MiniJson.asObject(boneEntry.getValue(), clipName + ".bones." + boneName);
                    List<Keyframe> posKfs = parseChannel(bObj.get("position"), clipName + "." + boneName + ".position");
                    List<Keyframe> rotKfs = parseChannel(bObj.get("rotation"), clipName + "." + boneName + ".rotation");
                    List<Keyframe> scaleKfs = parseChannel(bObj.get("scale"), clipName + "." + boneName + ".scale");
                    boneTimelines.put(boneName, new BoneTimeline(boneName, posKfs, rotKfs, scaleKfs));
                }
            }

            clips.put(clipName, new Clip(clipName, loopMode, animLength, boneTimelines));
        }

        return new AnimationSet(formatVersion, clips);
    }

    private static LoopMode parseLoopMode(Object rawLoop) {
        if (rawLoop == null) {
            return LoopMode.FALSE;
        }
        if (rawLoop instanceof Boolean b) {
            return b ? LoopMode.TRUE : LoopMode.FALSE;
        }
        if (rawLoop instanceof String s) {
            String norm = s.trim().toLowerCase(Locale.ROOT);
            if ("hold_on_last_frame".equals(norm)) {
                return LoopMode.HOLD_ON_LAST_FRAME;
            }
            if ("true".equals(norm)) {
                return LoopMode.TRUE;
            }
            return LoopMode.FALSE;
        }
        throw new IllegalArgumentException("Unsupported loop value: " + rawLoop);
    }

    private static List<Keyframe> parseChannel(Object rawChannel, String context) {
        if (rawChannel == null) {
            return List.of();
        }
        // Static [x, y, z] constant pose
        if (rawChannel instanceof List<?>) {
            float[] v = MiniJson.asFloat3(rawChannel, context);
            return List.of(new Keyframe(0.0f, v[0], v[1], v[2]));
        }
        // Scalar uniform value (e.g. uniform scale)
        if (rawChannel instanceof Number n) {
            float s = n.floatValue();
            return List.of(new Keyframe(0.0f, s, s, s));
        }
        Map<String, Object> kfMap = MiniJson.asObject(rawChannel, context);
        List<Keyframe> keyframes = new ArrayList<>(kfMap.size());
        for (Map.Entry<String, Object> entry : kfMap.entrySet()) {
            float timeSec;
            try {
                timeSec = Float.parseFloat(entry.getKey().trim());
            } catch (NumberFormatException ex) {
                throw new IllegalArgumentException("Invalid keyframe timestamp '" + entry.getKey() + "' in " + context);
            }
            if (!Float.isFinite(timeSec)) {
                throw new IllegalArgumentException("Non-finite keyframe timestamp in " + context);
            }
            float[] vec = parseKeyframeVector(entry.getValue(), context + "[" + entry.getKey() + "]");
            keyframes.add(new Keyframe(timeSec, vec[0], vec[1], vec[2]));
        }
        keyframes.sort(Comparator.comparingDouble(Keyframe::timeSec));
        return List.copyOf(keyframes);
    }

    private static float[] parseKeyframeVector(Object rawVal, String context) {
        if (rawVal instanceof List<?>) {
            return MiniJson.asFloat3(rawVal, context);
        }
        if (rawVal instanceof Number n) {
            float s = n.floatValue();
            return new float[]{s, s, s};
        }
        if (rawVal instanceof Map<?, ?>) {
            Map<String, Object> obj = MiniJson.asObject(rawVal, context);
            if (obj.containsKey("vector")) {
                return parseKeyframeVector(obj.get("vector"), context + ".vector");
            }
            if (obj.containsKey("post")) {
                return parseKeyframeVector(obj.get("post"), context + ".post");
            }
            if (obj.containsKey("pre")) {
                return parseKeyframeVector(obj.get("pre"), context + ".pre");
            }
        }
        throw new IllegalArgumentException("Unsupported keyframe value format in " + context);
    }
}
