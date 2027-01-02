// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.client.renderer.bridge;

import com.mojang.renderpearl.api.textures.GpuTextureView;
import org.jspecify.annotations.Nullable;

/**
 * Renderpearl graphics-API-agnostic shaderpack integration contract (MC 26.4 Vulkan &amp; OpenGL fallback).
 * Replaces legacy OpenGL {@code int} texture ID scraping with native Renderpearl {@link GpuTextureView} handles.
 */
public interface IShaderPackBridge {

    /**
     * Returns the current scene depth texture view (including translucents when available),
     * or {@code null} if no valid depth attachment exists yet.
     * Returned views are owned by Minecraft / Iris and MUST NOT be closed by callers.
     */
    @Nullable
    GpuTextureView getSceneDepthTextureView();

    /**
     * Returns the pre-translucent depth texture view when supported by an active shaderpack
     * (e.g. Iris {@code depthtex1}), falling back to {@link #getSceneDepthTextureView()}.
     */
    @Nullable
    GpuTextureView getPreTranslucentDepthTextureView();

    /** Returns {@code true} when an external shaderpack (e.g. Iris 1.12.5) is actively rendering the world. */
    boolean isShaderPackActive();

    /** Returns {@code true} while the renderer is currently executing a shaderpack shadow map pass. */
    boolean isShadowPass();

    /**
     * Returns {@code true} when the active projection/depth buffer uses Reverse-Z (near = 1.0, far = 0.0).
     * Minecraft 26.4 vanilla uses Reverse-Z by default; Iris shaderpacks may opt into Forward-Z or Reverse-Z.
     */
    boolean isReverseZ();

    /** Human-readable name of the active bridge implementation for diagnostics and logging. */
    String getBridgeName();
}
