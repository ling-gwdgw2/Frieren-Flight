// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.logic.geo;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Immutable Bedrock keyframe animation data model (format_version 1.8.0).
 * Supports boolean looping, one-shot playback, and {@code "hold_on_last_frame"} clips.
 * Zero third-party animation library or Minecraft dependencies.
 */
public final class BedrockAnimation {

    private BedrockAnimation() {}

    public enum LoopMode {
        FALSE,
        TRUE,
        HOLD_ON_LAST_FRAME
    }

    public record Keyframe(float timeSec, float x, float y, float z) {}

    public record BoneTimeline(
            String boneName,
            List<Keyframe> positionKeyframes,
            List<Keyframe> rotationKeyframes,
            List<Keyframe> scaleKeyframes
    ) {
        public BoneTimeline {
            Objects.requireNonNull(boneName, "boneName");
            positionKeyframes = positionKeyframes == null ? List.of() : List.copyOf(positionKeyframes);
            rotationKeyframes = rotationKeyframes == null ? List.of() : List.copyOf(rotationKeyframes);
            scaleKeyframes = scaleKeyframes == null ? List.of() : List.copyOf(scaleKeyframes);
        }
    }

    public record Clip(
            String name,
            LoopMode loopMode,
            float animationLength,
            Map<String, BoneTimeline> bones
    ) {
        public Clip {
            Objects.requireNonNull(name, "clip name");
            loopMode = loopMode == null ? LoopMode.FALSE : loopMode;
            animationLength = Float.isFinite(animationLength) ? Math.max(0.0f, animationLength) : 0.0f;
            bones = bones == null ? Map.of() : Collections.unmodifiableMap(new LinkedHashMap<>(bones));
        }

        public boolean isLooping() {
            return loopMode == LoopMode.TRUE;
        }

        public boolean holdsOnLastFrame() {
            return loopMode == LoopMode.HOLD_ON_LAST_FRAME;
        }

        public BoneTimeline bone(String boneName) {
            return bones.get(boneName);
        }
    }

    public record AnimationSet(
            String formatVersion,
            Map<String, Clip> clips
    ) {
        public AnimationSet {
            formatVersion = formatVersion == null ? "1.8.0" : formatVersion;
            clips = clips == null ? Map.of() : Collections.unmodifiableMap(new LinkedHashMap<>(clips));
        }

        public int clipCount() {
            return clips.size();
        }

        public Clip clip(String name) {
            return clips.get(name);
        }

        public boolean hasClip(String name) {
            return clips.containsKey(name);
        }
    }
}
