// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.client.renderer.bridge;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import net.minecraft.client.Minecraft;
import org.jspecify.annotations.Nullable;

/**
 * Default MC 26.4 Renderpearl bridge for pure Vanilla / NeoForge (works identically on Vulkan 1.2+
 * and OpenGL fallback backends with zero shaderpack dependencies).
 */
public final class VanillaRenderpearlBridge implements IShaderPackBridge {

    public static final VanillaRenderpearlBridge INSTANCE = new VanillaRenderpearlBridge();

    private VanillaRenderpearlBridge() {}

    @Override
    @Nullable
    public GpuTextureView getSceneDepthTextureView() {
        Minecraft mc = Minecraft.getInstance();
        if (mc == null || mc.gameRenderer == null) {
            return null;
        }
        RenderTarget main = mc.gameRenderer.mainRenderTarget();
        if (main == null) {
            return null;
        }
        GpuTextureView view = main.getDepthTextureView();
        return (view != null && !view.isClosed()) ? view : null;
    }

    @Override
    @Nullable
    public GpuTextureView getPreTranslucentDepthTextureView() {
        return getSceneDepthTextureView();
    }

    @Override
    public boolean isShaderPackActive() {
        return false;
    }

    @Override
    public boolean isShadowPass() {
        return false;
    }

    @Override
    public boolean isReverseZ() {
        // Verified against MC 26.4 RenderSystem.DEFAULT_DEPTH_CLEAR_VALUE = 0.0d & DepthStencilState.DEFAULT (GREATER_THAN_OR_EQUAL)
        return true;
    }

    @Override
    public String getBridgeName() {
        return "Vanilla Renderpearl";
    }
}
