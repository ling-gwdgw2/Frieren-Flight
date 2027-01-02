// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.client.renderer.bridge;

import com.mojang.renderpearl.api.textures.GpuTextureView;
import net.irisshaders.iris.Iris;
import net.irisshaders.iris.api.v0.IrisApi;
import net.irisshaders.iris.pipeline.PipelineManager;
import net.irisshaders.iris.pipeline.WorldRenderingPipeline;
import net.irisshaders.iris.targets.RenderTargets;
import org.jspecify.annotations.Nullable;

import java.lang.reflect.Field;

/**
 * Isolated optional soft-depend bridge for Iris 1.12.5+ (MC 26.4 Vulkan &amp; OpenGL Renderpearl).
 *
 * <p>NEVER class-loaded unless {@code ModList.get().isLoaded("iris")} is {@code true} via
 * {@link ShaderPackBridgeManager}. Returns borrowed Renderpearl {@link GpuTextureView} handles
 * directly from Iris's {@link RenderTargets} with graceful fallback to {@link VanillaRenderpearlBridge}.</p>
 */
final class IrisRenderpearlBridge implements IShaderPackBridge {

    private static final int DEPTH_INDEX_SCENE = 0;           // depthtex0 (full scene depth)
    private static final int DEPTH_INDEX_NO_TRANSLUCENTS = 1; // depthtex1 (pre-translucent depth)

    private Class<?> cachedPipelineClass;
    private Field cachedRenderTargetsField;
    private boolean warnedDepthOnce;

    IrisRenderpearlBridge() {}

    @Override
    @Nullable
    public GpuTextureView getSceneDepthTextureView() {
        GpuTextureView irisView = queryIrisDepthView(DEPTH_INDEX_SCENE);
        return irisView != null ? irisView : VanillaRenderpearlBridge.INSTANCE.getSceneDepthTextureView();
    }

    @Override
    @Nullable
    public GpuTextureView getPreTranslucentDepthTextureView() {
        GpuTextureView irisView = queryIrisDepthView(DEPTH_INDEX_NO_TRANSLUCENTS);
        if (irisView != null) {
            return irisView;
        }
        return getSceneDepthTextureView();
    }

    @Override
    public boolean isShaderPackActive() {
        try {
            return IrisApi.getInstance().isShaderPackInUse();
        } catch (Throwable ignored) {
            return false;
        }
    }

    @Override
    public boolean isShadowPass() {
        try {
            return IrisApi.getInstance().isRenderingShadowPass();
        } catch (Throwable ignored) {
            return false;
        }
    }

    @Override
    public boolean isReverseZ() {
        try {
            IrisApi api = IrisApi.getInstance();
            if (!api.isShaderPackInUse()) {
                return VanillaRenderpearlBridge.INSTANCE.isReverseZ();
            }
            return api.isReverseZDuringShaders();
        } catch (Throwable ignored) {
            return VanillaRenderpearlBridge.INSTANCE.isReverseZ();
        }
    }

    @Override
    public String getBridgeName() {
        return "Iris 1.12.5 Renderpearl";
    }

    @Nullable
    private GpuTextureView queryIrisDepthView(int depthIndex) {
        if (!isShaderPackActive()) {
            return null;
        }
        try {
            PipelineManager manager = Iris.getPipelineManager();
            if (manager == null) {
                return null;
            }
            WorldRenderingPipeline pipeline = manager.getPipelineNullable();
            if (pipeline == null) {
                return null;
            }
            RenderTargets targets = extractRenderTargets(pipeline);
            if (targets == null) {
                return null;
            }
            GpuTextureView view = targets.getDepthTextureView(depthIndex);
            return (view != null && !view.isClosed()) ? view : null;
        } catch (Throwable t) {
            warnDepthOnce("Iris RenderTargets depth view query failed (falling back to main target depth)", t);
            return null;
        }
    }

    @Nullable
    private RenderTargets extractRenderTargets(WorldRenderingPipeline pipeline) throws IllegalAccessException {
        Class<?> pipelineClass = pipeline.getClass();
        if (pipelineClass != cachedPipelineClass) {
            cachedPipelineClass = pipelineClass;
            cachedRenderTargetsField = findRenderTargetsField(pipelineClass);
        }
        if (cachedRenderTargetsField == null) {
            return null;
        }
        Object value = cachedRenderTargetsField.get(pipeline);
        return (value instanceof RenderTargets rt) ? rt : null;
    }

    @Nullable
    private static Field findRenderTargetsField(Class<?> type) {
        Class<?> cur = type;
        while (cur != null && cur != Object.class) {
            try {
                Field f = cur.getDeclaredField("renderTargets");
                if (RenderTargets.class.isAssignableFrom(f.getType())) {
                    f.setAccessible(true);
                    return f;
                }
            } catch (NoSuchFieldException ignored) {
            }
            for (Field f : cur.getDeclaredFields()) {
                if (RenderTargets.class.isAssignableFrom(f.getType())) {
                    f.setAccessible(true);
                    return f;
                }
            }
            cur = cur.getSuperclass();
        }
        return null;
    }

    private void warnDepthOnce(String msg, Throwable t) {
        if (warnedDepthOnce) {
            return;
        }
        warnedDepthOnce = true;
        System.err.println("[ZoltraakCinematic] " + msg + ": " + t.getClass().getSimpleName() + ": " + t.getMessage());
    }
}
