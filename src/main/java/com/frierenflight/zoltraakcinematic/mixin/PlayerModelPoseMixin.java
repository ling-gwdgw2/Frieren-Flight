// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.mixin;

import com.frierenflight.zoltraakcinematic.client.NeoForgeClientRenderHooks;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.util.Mth;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Non-fatal MC 26.4 {@link PlayerModel#setupAnim(AvatarRenderState)} pose hook applying the
 * celestial dual-arm Gargantua channeling posture strictly from the immutable
 * {@link NeoForgeClientRenderHooks.CasterPoseSnapshot} stored on {@link AvatarRenderState}
 * (zero live {@code LivingEntity} reference during model submission).
 */
@Mixin(value = PlayerModel.class)
public abstract class PlayerModelPoseMixin {

    @Inject(
            method = "setupAnim(Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;)V",
            at = @At("TAIL"),
            require = 0
    )
    private void zoltraak$gargantuaPose(AvatarRenderState state, CallbackInfo ci) {
        if (state == null) {
            return;
        }
        NeoForgeClientRenderHooks.CasterPoseSnapshot pose =
                state.getRenderData(NeoForgeClientRenderHooks.CASTER_POSE_KEY);
        if (pose == null || pose.weight() <= 0.001f) {
            return;
        }

        PlayerModel model = (PlayerModel) (Object) this;
        float weight = Math.clamp(pose.weight(), 0.0f, 1.0f);
        float w = weight * weight * (3.0f - 2.0f * weight);

        float lookPitchRad = (float) Math.toRadians(state.xRot);
        float lookYawRad = (float) Math.toRadians(state.yRot);

        // Right arm holding staff aloft along gaze with arcane tilt (rightSleeve is a child of rightArm in 26.4)
        float targetRightX = lookPitchRad - 1.35f;
        float targetRightY = lookYawRad * 0.4f - 0.25f;
        float targetRightZ = 0.35f;

        // Left arm outstretched in channeling gesture (leftSleeve is a child of leftArm in 26.4)
        float targetLeftX = lookPitchRad - 0.95f;
        float targetLeftY = lookYawRad * 0.4f + 0.35f;
        float targetLeftZ = -0.45f;

        model.rightArm.xRot = Mth.lerp(w, model.rightArm.xRot, targetRightX);
        model.rightArm.yRot = Mth.lerp(w, model.rightArm.yRot, targetRightY);
        model.rightArm.zRot = Mth.lerp(w, model.rightArm.zRot, targetRightZ);

        model.leftArm.xRot = Mth.lerp(w, model.leftArm.xRot, targetLeftX);
        model.leftArm.yRot = Mth.lerp(w, model.leftArm.yRot, targetLeftY);
        model.leftArm.zRot = Mth.lerp(w, model.leftArm.zRot, targetLeftZ);
    }
}
