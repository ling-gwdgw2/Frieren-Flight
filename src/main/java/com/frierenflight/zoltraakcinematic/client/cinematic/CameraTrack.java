// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.client.cinematic;

import net.minecraft.util.Mth;

import java.util.ArrayList;
import java.util.List;

/**
 * Sequential keyframe-phase camera timeline supporting hard anime cuts, smooth crossfades
 * across phase boundaries, priority preemption, and interruptible fade-out skipping.
 */
public final class CameraTrack {

    @FunctionalInterface
    public interface PhaseEvaluator {
        CameraTransform evaluate(CameraRigFrame rig, float partialTick, float phaseProgress);
    }

    private record Phase(int startTick, int endTick, int easeInTicks, PhaseEvaluator evaluator) {
        float normalizedProgress(float continuousTick) {
            int span = Math.max(1, endTick - startTick);
            return Mth.clamp((continuousTick - (float) startTick) / (float) span, 0.0f, 1.0f);
        }
    }

    public static final class Builder {
        private final CameraRigFrame rig;
        private final int priority;
        private final List<Phase> phases = new ArrayList<>();
        private int cursorTick = 0;
        private int fadeInTicks = 3;
        private int fadeOutTicks = 10;
        private boolean bypassCutsceneToggle = false;
        private boolean sustainedHold = false;

        private Builder(CameraRigFrame rig, int priority) {
            this.rig = rig;
            this.priority = priority;
        }

        public Builder fadeEnvelope(int fadeInTicks, int fadeOutTicks) {
            this.fadeInTicks = Math.max(0, fadeInTicks);
            this.fadeOutTicks = Math.max(1, fadeOutTicks);
            return this;
        }

        /** Allows an explicitly selected gameplay camera mode (e.g. Over-Shoulder) to run independently of Gargantua cutscenes. */
        public Builder bypassCutsceneToggle(boolean value) {
            this.bypassCutsceneToggle = value;
            return this;
        }

        /** Holds the track at full envelope weight after fade-in until {@link CameraTrack#releaseHold()} is called. */
        public Builder sustainedHold(boolean value) {
            this.sustainedHold = value;
            return this;
        }

        /** Appends a phase starting with an instant anime cut. */
        public Builder addCutPhase(int durationTicks, PhaseEvaluator evaluator) {
            return addBlendedPhase(durationTicks, 0, evaluator);
        }

        /** Appends a phase that crossfades smoothly from the previous phase over {@code easeInTicks}. */
        public Builder addBlendedPhase(int durationTicks, int easeInTicks, PhaseEvaluator evaluator) {
            int dur = Math.max(1, durationTicks);
            int end = cursorTick + dur;
            phases.add(new Phase(cursorTick, end, Math.max(0, easeInTicks), evaluator));
            cursorTick = end;
            return this;
        }

        public CameraTrack build() {
            return new CameraTrack(rig, priority, Math.max(1, cursorTick), fadeInTicks, fadeOutTicks, bypassCutsceneToggle, sustainedHold, List.copyOf(phases));
        }
    }

    public static Builder builder(CameraRigFrame rig, int priority) {
        return new Builder(rig, priority);
    }

    private static final int SKIP_FADE_TICKS = 6;

    private final CameraRigFrame rig;
    private final int priority;
    private final int durationTicks;
    private final int fadeInTicks;
    private final int fadeOutTicks;
    private final boolean bypassCutsceneToggle;
    private final boolean sustainedHold;
    private final List<Phase> phases;

    private int elapsedTicks = 0;
    private boolean holding;
    private int releaseElapsedTicks = 0;
    private float frozenWeightAtRelease = 1.0f;
    private boolean skipping = false;
    private int skipElapsedTicks = 0;
    private float frozenWeightAtSkip = 1.0f;
    private float frozenTickAtSkip = 0.0f;

    private CameraTrack(
            CameraRigFrame rig,
            int priority,
            int durationTicks,
            int fadeInTicks,
            int fadeOutTicks,
            boolean bypassCutsceneToggle,
            boolean sustainedHold,
            List<Phase> phases
    ) {
        this.rig = rig;
        this.priority = priority;
        this.durationTicks = durationTicks;
        this.fadeInTicks = fadeInTicks;
        this.fadeOutTicks = fadeOutTicks;
        this.bypassCutsceneToggle = bypassCutsceneToggle;
        this.sustainedHold = sustainedHold;
        this.holding = sustainedHold;
        this.phases = phases;
    }

    public int priority() {
        return priority;
    }

    public int durationTicks() {
        return durationTicks;
    }

    public boolean bypassesCutsceneToggle() {
        return bypassCutsceneToggle;
    }

    public boolean isSustained() {
        return sustainedHold;
    }

    public boolean isHolding() {
        return sustainedHold && holding && !skipping;
    }

    /** Smoothly transitions a sustained hold track into its {@code fadeOutTicks} glide back to the player camera. */
    public void releaseHold() {
        if (!sustainedHold || !holding || skipping) {
            return;
        }
        frozenWeightAtRelease = computeWeight(0.0f);
        holding = false;
        releaseElapsedTicks = frozenWeightAtRelease <= 0.001f ? Math.max(1, fadeOutTicks) : 0;
    }

    /** Seamlessly resumes a releasing sustained track back into active hold without snapping camera weight. */
    public void resumeHold() {
        if (!sustainedHold || holding || skipping || isComplete()) {
            return;
        }
        float wNow = computeWeight(0.0f);
        holding = true;
        releaseElapsedTicks = 0;
        elapsedTicks = fadeInTicks > 0 ? Mth.clamp(Math.round(wNow * fadeInTicks), 0, fadeInTicks) : 0;
    }

    /** Starts directly past fade-in when seamlessly refreshing an already-active over-the-shoulder track. */
    void startAlreadyFadedIn() {
        this.elapsedTicks = Math.min(this.fadeInTicks, Math.max(0, this.durationTicks - 1));
    }

    public boolean isComplete() {
        if (skipping) {
            return skipElapsedTicks >= SKIP_FADE_TICKS;
        }
        if (sustainedHold) {
            return !holding && releaseElapsedTicks >= Math.max(1, fadeOutTicks);
        }
        return elapsedTicks >= durationTicks;
    }

    public void requestSkip() {
        if (!skipping) {
            skipping = true;
            skipElapsedTicks = 0;
            frozenTickAtSkip = Math.min((float) elapsedTicks, (float) durationTicks);
            frozenWeightAtSkip = sustainedHold ? computeNonSkipSustainedWeight(0.0f) : rawEnvelopeWeight(frozenTickAtSkip);
        }
    }

    public void advanceTick() {
        if (isComplete()) {
            return;
        }
        if (skipping) {
            skipElapsedTicks++;
        } else if (sustainedHold) {
            if (holding) {
                int cap = Math.max(durationTicks, fadeInTicks);
                if (elapsedTicks < cap) {
                    elapsedTicks++;
                }
            } else {
                releaseElapsedTicks++;
            }
        } else {
            elapsedTicks++;
        }
    }

    private float computeNonSkipSustainedWeight(float partialTick) {
        if (holding) {
            if (fadeInTicks <= 0) {
                return 1.0f;
            }
            float cont = (float) elapsedTicks + partialTick;
            return CameraRigFrame.smoothHermite(cont / (float) fadeInTicks);
        }
        float relCont = ((float) releaseElapsedTicks + partialTick) / (float) Math.max(1, fadeOutTicks);
        return frozenWeightAtRelease * (1.0f - CameraRigFrame.smoothHermite(relCont));
    }

    public float computeWeight(float partialTick) {
        if (isComplete()) {
            return 0.0f;
        }
        if (skipping) {
            float skipCont = ((float) skipElapsedTicks + partialTick) / (float) SKIP_FADE_TICKS;
            return frozenWeightAtSkip * (1.0f - CameraRigFrame.smoothHermite(skipCont));
        }
        if (sustainedHold) {
            return computeNonSkipSustainedWeight(partialTick);
        }
        float cont = Mth.clamp((float) elapsedTicks + partialTick, 0.0f, (float) durationTicks);
        return rawEnvelopeWeight(cont);
    }

    private float rawEnvelopeWeight(float continuousTick) {
        float wIn = fadeInTicks > 0
                ? CameraRigFrame.smoothHermite(continuousTick / (float) fadeInTicks)
                : 1.0f;
        float remaining = (float) durationTicks - continuousTick;
        float wOut = fadeOutTicks > 0
                ? CameraRigFrame.smoothHermite(remaining / (float) fadeOutTicks)
                : 1.0f;
        return Math.min(wIn, wOut);
    }

    public CameraTransform evaluateTransform(float partialTick) {
        if (phases.isEmpty()) {
            return null;
        }
        float cont = skipping
                ? frozenTickAtSkip
                : Mth.clamp((float) elapsedTicks + partialTick, 0.0f, (float) durationTicks);

        int idx = 0;
        for (int i = 0; i < phases.size(); i++) {
            Phase ph = phases.get(i);
            if (cont >= ph.startTick && (cont < ph.endTick || i == phases.size() - 1)) {
                idx = i;
                break;
            }
        }

        Phase active = phases.get(idx);
        CameraTransform currentPose = active.evaluator.evaluate(rig, partialTick, active.normalizedProgress(cont));
        if (idx > 0 && active.easeInTicks > 0) {
            float localAge = cont - (float) active.startTick;
            if (localAge < (float) active.easeInTicks) {
                Phase previous = phases.get(idx - 1);
                CameraTransform prevEndPose = previous.evaluator.evaluate(rig, partialTick, 1.0f);
                float alpha = CameraRigFrame.smoothHermite(localAge / (float) active.easeInTicks);
                return prevEndPose.blendTo(currentPose, alpha);
            }
        }
        return currentPose;
    }
}
