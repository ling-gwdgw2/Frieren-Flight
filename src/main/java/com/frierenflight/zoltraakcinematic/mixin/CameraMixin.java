// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.mixin;

import com.frierenflight.zoltraakcinematic.client.NeoForgeClientRenderHooks;
import net.minecraft.client.Camera;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Lightweight, zero-@Shadow tail hook on MC 26.4 {@code Camera#alignWithEntity(float)}
 * for cutscene camera takeover and native {@code Camera#setRotation(yaw, pitch, roll)}.
 * Runs right after {@code ViewportEvent.ComputeCameraAngles} and before {@code prepareCullFrustum()},
 * keeping frustum culling and fog evaluation synced with the orbiting cinematic camera while
 * avoiding visibility/attribute conflicts with other camera mods.
 */
@Mixin(value = Camera.class)
public abstract class CameraMixin {

    @Inject(method = "alignWithEntity(F)V", at = @At("TAIL"), require = 0)
    private void zoltraak$cinematicCamera(float partialTick, CallbackInfo ci) {
        NeoForgeClientRenderHooks.applyCutsceneCamera((Camera) (Object) this, partialTick);
    }
}
