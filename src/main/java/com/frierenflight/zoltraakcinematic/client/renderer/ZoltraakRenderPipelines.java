// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.client.renderer;

import com.frierenflight.zoltraakcinematic.ZoltraakCinematicMod;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.renderpearl.api.pipeline.BindGroupLayout;
import com.mojang.renderpearl.api.pipeline.BlendFunction;
import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import com.mojang.renderpearl.api.pipeline.CompareOp;
import com.mojang.renderpearl.api.pipeline.CompiledRenderPipeline;
import com.mojang.renderpearl.api.pipeline.DepthStencilState;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import com.mojang.renderpearl.api.pipeline.RenderPassLayout;
import com.mojang.renderpearl.api.pipeline.UniformType;
import net.minecraft.client.renderer.BindGroupLayouts;
import net.minecraft.client.renderer.RenderPassLayouts;
import net.minecraft.resources.Identifier;
import net.neoforged.neoforge.client.event.RegisterRenderPipelinesEvent;
import org.jspecify.annotations.Nullable;

import java.util.Optional;

/**
 * Immutable MC 26.4 Renderpearl {@link RenderPipeline}, {@link BindGroupLayout}, and
 * {@link RenderPassLayout} registry covering ALL 32 Zoltraak: Cinematic Edition core shaders:
 * <ul>
 *   <li>17 Tier-1 standard-uniform world shaders (0 push constants)</li>
 *   <li>9 Tier-2 custom-uniform world shaders ({@code layout(push_constant)}, 16B..112B &lt;= 128B)</li>
 *   <li>6 Tier-3 fullscreen post-process shaders ({@code layout(std140)} UBOs, 0-attribute fullscreen triangle)</li>
 * </ul>
 *
 * <p>All world depth-tested pipelines use MC 26.4 Reverse-Z ({@link CompareOp#GREATER_THAN_OR_EQUAL},
 * matching {@link DepthStencilState#DEFAULT}). All 32 core shader stems are precompiled during
 * {@link RegisterRenderPipelinesEvent}.</p>
 */
public final class ZoltraakRenderPipelines {

    // =========================================================================
    // RenderPassLayouts (World Color+Depth, HDR RGBA16_FLOAT, LDR RGBA8_UNORM)
    // =========================================================================
    public static final RenderPassLayout WORLD_COLOR_DEPTH = RenderPassLayouts.COLOR_DEPTH;
    public static final RenderPassLayout LDR_COLOR_ONLY = RenderPassLayouts.COLOR_ONLY;
    public static final RenderPassLayout HDR_COLOR_ONLY = RenderPassLayout.simple(
            "zoltraak_hdr_color_only", GpuFormat.RGBA16_FLOAT
    );

    // =========================================================================
    // Shared Target & Depth States (MC 26.4 Reverse-Z: GREATER_THAN_OR_EQUAL)
    // =========================================================================
    public static final ColorTargetState COLOR_OPAQUE = ColorTargetState.DEFAULT;
    public static final ColorTargetState COLOR_TRANSLUCENT = new ColorTargetState(BlendFunction.TRANSLUCENT);
    public static final ColorTargetState COLOR_ADDITIVE = new ColorTargetState(BlendFunction.LIGHTNING);

    public static final DepthStencilState DEPTH_TEST_NO_WRITE =
            new DepthStencilState(CompareOp.GREATER_THAN_OR_EQUAL, false);
    public static final DepthStencilState DEPTH_TEST_WRITE = DepthStencilState.DEFAULT;

    // =========================================================================
    // Shared World Pipeline Snippets (no duplicate BindGroupLayout uniform names)
    // =========================================================================
    private static final RenderPipeline.Snippet WORLD_BASE_SNIPPET = RenderPipeline.builder()
            .withBindGroupLayout(BindGroupLayouts.PROJECTION)
            .withBindGroupLayout(BindGroupLayouts.DYNAMIC_TRANSFORMS)
            .buildSnippet();

    private static final RenderPipeline.Snippet WORLD_GLOBALS_SNIPPET = RenderPipeline.builder()
            .withBindGroupLayout(BindGroupLayouts.PROJECTION)
            .withBindGroupLayout(BindGroupLayouts.DYNAMIC_TRANSFORMS)
            .withBindGroupLayout(BindGroupLayouts.GLOBALS)
            .buildSnippet();

    // =========================================================================
    // Tier-3 Post-Process BindGroupLayouts (exact match with GLSL std140 UBOs & samplers)
    // =========================================================================
    public static final BindGroupLayout BGL_GARGANTUA = BindGroupLayout.builder()
            .withUniform("GargantuaParams", UniformType.UNIFORM_BUFFER)
            .withUniform("DepthSampler", UniformType.COMBINED_IMAGE_SAMPLER)
            .withUniform("NoiseSampler", UniformType.COMBINED_IMAGE_SAMPLER)
            .build();

    public static final BindGroupLayout BGL_GARGANTUA_BLOOM_DOWN = BindGroupLayout.builder()
            .withUniform("BloomDownParams", UniformType.UNIFORM_BUFFER)
            .withUniform("SourceSampler", UniformType.COMBINED_IMAGE_SAMPLER)
            .build();

    public static final BindGroupLayout BGL_GARGANTUA_BLOOM_UP = BindGroupLayout.builder()
            .withUniform("BloomUpParams", UniformType.UNIFORM_BUFFER)
            .withUniform("HighMipSampler", UniformType.COMBINED_IMAGE_SAMPLER)
            .withUniform("LowMipSampler", UniformType.COMBINED_IMAGE_SAMPLER)
            .build();

    public static final BindGroupLayout BGL_GARGANTUA_COMPOSITE = BindGroupLayout.builder()
            .withUniform("GargantuaCompositeParams", UniformType.UNIFORM_BUFFER)
            .withUniform("SceneSampler", UniformType.COMBINED_IMAGE_SAMPLER)
            .withUniform("DepthSampler", UniformType.COMBINED_IMAGE_SAMPLER)
            .withUniform("HdrSampler", UniformType.COMBINED_IMAGE_SAMPLER)
            .withUniform("BloomSampler", UniformType.COMBINED_IMAGE_SAMPLER)
            .build();

    public static final BindGroupLayout BGL_EXPLOSION_POST = BindGroupLayout.builder()
            .withUniform("ExplosionPostParams", UniformType.UNIFORM_BUFFER)
            .withUniform("SceneSampler", UniformType.COMBINED_IMAGE_SAMPLER)
            .withUniform("DepthSampler", UniformType.COMBINED_IMAGE_SAMPLER)
            .build();

    public static final BindGroupLayout BGL_ZOLTRAAK_IMPACT_FRAME = BindGroupLayout.builder()
            .withUniform("ImpactFrameParams", UniformType.UNIFORM_BUFFER)
            .withUniform("SceneSampler", UniformType.COMBINED_IMAGE_SAMPLER)
            .withUniform("DepthSampler", UniformType.COMBINED_IMAGE_SAMPLER)
            .build();

    // =========================================================================
    // Tier-1 World RenderPipelines (17 Shaders, 0 Push Constants)
    // =========================================================================
    public static final RenderPipeline BARRAGE_FX = worldPipeline(
            "barrage_fx", "barrage_fx", DefaultVertexFormat.POSITION_TEX_COLOR, PrimitiveTopology.QUADS,
            true, BindGroupLayouts.SAMPLER0, COLOR_ADDITIVE, DEPTH_TEST_NO_WRITE, false, 0
    );

    public static final RenderPipeline BLACK_MAGIC_CIRCLE = worldPipeline(
            "black_magic_circle", "black_magic_circle", DefaultVertexFormat.POSITION_TEX_COLOR, PrimitiveTopology.QUADS,
            true, null, COLOR_TRANSLUCENT, DEPTH_TEST_NO_WRITE, false, 0
    );

    public static final RenderPipeline CINEMATIC_FLARE_ADDITIVE = worldPipeline(
            "cinematic_flare_additive", "cinematic_flare", DefaultVertexFormat.POSITION_TEX_COLOR, PrimitiveTopology.QUADS,
            false, BindGroupLayouts.SAMPLER0, COLOR_ADDITIVE, DEPTH_TEST_NO_WRITE, false, 0
    );

    public static final RenderPipeline CINEMATIC_FLARE_TRANSLUCENT = worldPipeline(
            "cinematic_flare_translucent", "cinematic_flare", DefaultVertexFormat.POSITION_TEX_COLOR, PrimitiveTopology.QUADS,
            false, BindGroupLayouts.SAMPLER0, COLOR_TRANSLUCENT, DEPTH_TEST_NO_WRITE, false, 0
    );

    public static final RenderPipeline CINEMATIC_SINGULARITY_CORONA = worldPipeline(
            "cinematic_singularity_corona", "cinematic_singularity_corona", DefaultVertexFormat.POSITION_TEX_COLOR, PrimitiveTopology.QUADS,
            true, null, COLOR_ADDITIVE, DEPTH_TEST_NO_WRITE, false, 0
    );

    public static final RenderPipeline EXPLOSION_DOME_TRANSLUCENT = worldPipeline(
            "explosion_dome_translucent", "explosion_dome", DefaultVertexFormat.POSITION_TEX_COLOR_NORMAL, PrimitiveTopology.TRIANGLES,
            true, null, COLOR_TRANSLUCENT, DEPTH_TEST_NO_WRITE, false, 0
    );

    public static final RenderPipeline EXPLOSION_DOME_ADDITIVE = worldPipeline(
            "explosion_dome_additive", "explosion_dome", DefaultVertexFormat.POSITION_TEX_COLOR_NORMAL, PrimitiveTopology.TRIANGLES,
            true, null, COLOR_ADDITIVE, DEPTH_TEST_NO_WRITE, false, 0
    );

    public static final RenderPipeline EXPLOSION_DUST_WAVE = worldPipeline(
            "explosion_dust_wave", "explosion_dust_wave", DefaultVertexFormat.POSITION_TEX_COLOR, PrimitiveTopology.QUADS,
            true, null, COLOR_TRANSLUCENT, DEPTH_TEST_NO_WRITE, false, 0
    );

    public static final RenderPipeline EXPLOSION_PYROCLAST = worldPipeline(
            "explosion_pyroclast", "explosion_pyroclast", DefaultVertexFormat.POSITION_TEX_COLOR_NORMAL, PrimitiveTopology.TRIANGLES,
            true, null, COLOR_TRANSLUCENT, DEPTH_TEST_NO_WRITE, false, 0
    );

    public static final RenderPipeline EXPLOSION_VORTEX_RING = worldPipeline(
            "explosion_vortex_ring", "explosion_vortex_ring", DefaultVertexFormat.POSITION_TEX_COLOR, PrimitiveTopology.QUADS,
            true, null, COLOR_ADDITIVE, DEPTH_TEST_NO_WRITE, false, 0
    );

    public static final RenderPipeline GARGANTUA_DISK_PREVIEW = worldPipeline(
            "gargantua_disk_preview", "gargantua_disk_preview", DefaultVertexFormat.POSITION_TEX_COLOR, PrimitiveTopology.QUADS,
            true, null, COLOR_ADDITIVE, DEPTH_TEST_NO_WRITE, false, 0
    );

    public static final RenderPipeline GARGANTUA_SPHERE_PREVIEW = worldPipeline(
            "gargantua_sphere_preview", "gargantua_sphere_preview", DefaultVertexFormat.POSITION_TEX_COLOR_NORMAL, PrimitiveTopology.TRIANGLES,
            true, null, COLOR_ADDITIVE, DEPTH_TEST_NO_WRITE, false, 0
    );

    public static final RenderPipeline MAGIC_CIRCLE = worldPipeline(
            "magic_circle", "magic_circle", DefaultVertexFormat.POSITION_TEX_COLOR, PrimitiveTopology.QUADS,
            true, null, COLOR_TRANSLUCENT, DEPTH_TEST_NO_WRITE, false, 0
    );

    public static final RenderPipeline RAPID_ZOLTRAAK_BULLET_TRANSLUCENT = worldPipeline(
            "rapid_zoltraak_bullet_translucent", "rapid_zoltraak_bullet", DefaultVertexFormat.POSITION_TEX_COLOR, PrimitiveTopology.QUADS,
            true, null, COLOR_TRANSLUCENT, DEPTH_TEST_NO_WRITE, false, 0
    );

    public static final RenderPipeline RAPID_ZOLTRAAK_BULLET_ADDITIVE = worldPipeline(
            "rapid_zoltraak_bullet_additive", "rapid_zoltraak_bullet", DefaultVertexFormat.POSITION_TEX_COLOR, PrimitiveTopology.QUADS,
            true, null, COLOR_ADDITIVE, DEPTH_TEST_NO_WRITE, false, 0
    );

    public static final RenderPipeline UNSEALING_FIRE_COLUMN = worldPipeline(
            "unsealing_fire_column", "unsealing_fire_column", DefaultVertexFormat.POSITION_TEX_COLOR, PrimitiveTopology.QUADS,
            true, BindGroupLayouts.SAMPLER0, COLOR_ADDITIVE, DEPTH_TEST_NO_WRITE, false, 0
    );

    public static final RenderPipeline UNSEALING_MAGIC_CIRCLE = worldPipeline(
            "unsealing_magic_circle", "unsealing_magic_circle", DefaultVertexFormat.POSITION_TEX_COLOR, PrimitiveTopology.QUADS,
            true, BindGroupLayouts.SAMPLER0, COLOR_ADDITIVE, DEPTH_TEST_NO_WRITE, false, 0
    );

    public static final RenderPipeline ZOLTRAAK_BLAST_DOME_ADDITIVE = worldPipeline(
            "zoltraak_blast_dome_additive", "zoltraak_blast_dome", DefaultVertexFormat.POSITION_TEX_COLOR_NORMAL, PrimitiveTopology.TRIANGLES,
            true, null, COLOR_ADDITIVE, DEPTH_TEST_NO_WRITE, false, 0
    );

    public static final RenderPipeline ZOLTRAAK_BLAST_DOME_TRANSLUCENT = worldPipeline(
            "zoltraak_blast_dome_translucent", "zoltraak_blast_dome", DefaultVertexFormat.POSITION_TEX_COLOR_NORMAL, PrimitiveTopology.TRIANGLES,
            true, null, COLOR_TRANSLUCENT, DEPTH_TEST_NO_WRITE, false, 0
    );

    public static final RenderPipeline ZOLTRAAK_IMPACT_ADDITIVE = worldPipeline(
            "zoltraak_impact_additive", "zoltraak_impact", DefaultVertexFormat.POSITION_TEX_COLOR, PrimitiveTopology.QUADS,
            true, BindGroupLayouts.SAMPLER0, COLOR_ADDITIVE, DEPTH_TEST_NO_WRITE, false, 0
    );

    public static final RenderPipeline ZOLTRAAK_IMPACT_TRANSLUCENT = worldPipeline(
            "zoltraak_impact_translucent", "zoltraak_impact", DefaultVertexFormat.POSITION_TEX_COLOR, PrimitiveTopology.QUADS,
            true, BindGroupLayouts.SAMPLER0, COLOR_TRANSLUCENT, DEPTH_TEST_NO_WRITE, false, 0
    );

    public static final RenderPipeline ZOLTRAAK_PYROCLAST = worldPipeline(
            "zoltraak_pyroclast", "zoltraak_pyroclast", DefaultVertexFormat.POSITION_TEX_COLOR_NORMAL, PrimitiveTopology.TRIANGLES,
            true, null, COLOR_TRANSLUCENT, DEPTH_TEST_NO_WRITE, true, 0
    );

    // =========================================================================
    // Tier-2 World RenderPipelines (9 Shaders, Push Constants 16B..112B <= 128B)
    // =========================================================================
    public static final RenderPipeline CINEMATIC_PHOTON_BEAM = worldPipeline(
            "cinematic_photon_beam", "cinematic_photon_beam", DefaultVertexFormat.POSITION_TEX_COLOR, PrimitiveTopology.QUADS,
            false, null, COLOR_TRANSLUCENT, DEPTH_TEST_NO_WRITE, true, 48
    );

    public static final RenderPipeline CINEMATIC_ABYSSAL_BEAM_TRANSLUCENT = worldPipeline(
            "cinematic_abyssal_beam_translucent", "cinematic_abyssal_beam", DefaultVertexFormat.POSITION_TEX_COLOR, PrimitiveTopology.QUADS,
            false, null, COLOR_TRANSLUCENT, DEPTH_TEST_NO_WRITE, true, 48
    );

    public static final RenderPipeline CINEMATIC_ABYSSAL_BEAM_ADDITIVE = worldPipeline(
            "cinematic_abyssal_beam_additive", "cinematic_abyssal_beam", DefaultVertexFormat.POSITION_TEX_COLOR, PrimitiveTopology.QUADS,
            false, null, COLOR_ADDITIVE, DEPTH_TEST_NO_WRITE, true, 48
    );

    public static final RenderPipeline CINEMATIC_GREAT_PHOTON = worldPipeline(
            "cinematic_great_photon", "cinematic_great_photon", DefaultVertexFormat.POSITION_TEX_COLOR, PrimitiveTopology.QUADS,
            false, null, COLOR_TRANSLUCENT, DEPTH_TEST_NO_WRITE, false, 16
    );

    public static final RenderPipeline CINEMATIC_GREAT_ABYSSAL_TRANSLUCENT = worldPipeline(
            "cinematic_great_abyssal_translucent", "cinematic_great_abyssal", DefaultVertexFormat.POSITION_TEX_COLOR, PrimitiveTopology.QUADS,
            false, null, COLOR_TRANSLUCENT, DEPTH_TEST_NO_WRITE, false, 16
    );

    public static final RenderPipeline CINEMATIC_GREAT_ABYSSAL_ADDITIVE = worldPipeline(
            "cinematic_great_abyssal_additive", "cinematic_great_abyssal", DefaultVertexFormat.POSITION_TEX_COLOR, PrimitiveTopology.QUADS,
            false, null, COLOR_ADDITIVE, DEPTH_TEST_NO_WRITE, false, 16
    );

    public static final RenderPipeline CINEMATIC_PLASMA_PLUME = worldPipeline(
            "cinematic_plasma_plume", "cinematic_plasma_plume", DefaultVertexFormat.POSITION_TEX_COLOR, PrimitiveTopology.QUADS,
            false, null, COLOR_TRANSLUCENT, DEPTH_TEST_NO_WRITE, false, 16
    );

    public static final RenderPipeline DEFENSE_BARRIER = worldPipeline(
            "defense_barrier", "defense_barrier", DefaultVertexFormat.POSITION_TEX_COLOR, PrimitiveTopology.TRIANGLES,
            true, null, COLOR_TRANSLUCENT, DEPTH_TEST_NO_WRITE, false, 80
    );

    public static final RenderPipeline MIRROR_CLONE = worldPipeline(
            "mirror_clone", "mirror_clone", DefaultVertexFormat.ENTITY, PrimitiveTopology.QUADS,
            true, BindGroupLayouts.SAMPLER0_SAMPLER1_SAMPLER2, COLOR_TRANSLUCENT, DEPTH_TEST_WRITE, false, 32
    );

    public static final RenderPipeline MIRROR_REFRACTION = worldPipeline(
            "mirror_refraction", "mirror_refraction", DefaultVertexFormat.POSITION_TEX_COLOR, PrimitiveTopology.QUADS,
            true, null, COLOR_TRANSLUCENT, DEPTH_TEST_NO_WRITE, false, 16
    );

    public static final RenderPipeline SPIEGEL_CORE_SDF = worldPipeline(
            "spiegel_core_sdf", "spiegel_core_sdf", DefaultVertexFormat.POSITION_TEX_COLOR, PrimitiveTopology.QUADS,
            false, null, COLOR_TRANSLUCENT, DEPTH_TEST_NO_WRITE, false, 112
    );

    // =========================================================================
    // Tier-3 Fullscreen Post-Process RenderPipelines (6 Shaders, std140 UBOs)
    // =========================================================================
    public static final RenderPipeline GARGANTUA = postPipeline("gargantua", BGL_GARGANTUA);
    public static final RenderPipeline GARGANTUA_BLOOM_DOWN = postPipeline("gargantua_bloom_down", BGL_GARGANTUA_BLOOM_DOWN);
    public static final RenderPipeline GARGANTUA_BLOOM_UP = postPipeline("gargantua_bloom_up", BGL_GARGANTUA_BLOOM_UP);
    public static final RenderPipeline GARGANTUA_COMPOSITE = postPipeline("gargantua_composite", BGL_GARGANTUA_COMPOSITE);
    public static final RenderPipeline EXPLOSION_POST = postPipeline("explosion_post", BGL_EXPLOSION_POST);
    public static final RenderPipeline ZOLTRAAK_IMPACT_FRAME = postPipeline("zoltraak_impact_frame", BGL_ZOLTRAAK_IMPACT_FRAME);

    // =========================================================================
    // Auxiliary Vanilla-Backed World Pipelines (for RenderType helpers)
    // =========================================================================
    public static final RenderPipeline POSITION_COLOR_ADDITIVE = RenderPipeline.builder(WORLD_BASE_SNIPPET)
            .withLocation(pipelineId("position_color_additive"))
            .withVertexShader("core/position_color")
            .withFragmentShader("core/position_color")
            .withVertexBinding(0, DefaultVertexFormat.POSITION_COLOR)
            .withPrimitiveTopology(PrimitiveTopology.TRIANGLES)
            .withColorTargetState(COLOR_ADDITIVE)
            .withDepthStencilState(DEPTH_TEST_NO_WRITE)
            .withCull(false)
            .build();

    public static final RenderPipeline POSITION_COLOR_TRANSLUCENT = RenderPipeline.builder(WORLD_BASE_SNIPPET)
            .withLocation(pipelineId("position_color_translucent"))
            .withVertexShader("core/position_color")
            .withFragmentShader("core/position_color")
            .withVertexBinding(0, DefaultVertexFormat.POSITION_COLOR)
            .withPrimitiveTopology(PrimitiveTopology.TRIANGLES)
            .withColorTargetState(COLOR_TRANSLUCENT)
            .withDepthStencilState(DEPTH_TEST_NO_WRITE)
            .withCull(false)
            .build();

    public static final RenderPipeline MAGIC_TEX_ADDITIVE = RenderPipeline.builder(WORLD_BASE_SNIPPET)
            .withLocation(pipelineId("magic_tex_additive"))
            .withVertexShader("core/position_tex_color")
            .withFragmentShader("core/position_tex_color")
            .withBindGroupLayout(BindGroupLayouts.SAMPLER0)
            .withVertexBinding(0, DefaultVertexFormat.POSITION_TEX_COLOR)
            .withPrimitiveTopology(PrimitiveTopology.QUADS)
            .withColorTargetState(COLOR_ADDITIVE)
            .withDepthStencilState(DEPTH_TEST_NO_WRITE)
            .withCull(false)
            .build();

    public static final RenderPipeline MAGIC_TEX_TRANSLUCENT = RenderPipeline.builder(WORLD_BASE_SNIPPET)
            .withLocation(pipelineId("magic_tex_translucent"))
            .withVertexShader("core/position_tex_color")
            .withFragmentShader("core/position_tex_color")
            .withBindGroupLayout(BindGroupLayouts.SAMPLER0)
            .withVertexBinding(0, DefaultVertexFormat.POSITION_TEX_COLOR)
            .withPrimitiveTopology(PrimitiveTopology.QUADS)
            .withColorTargetState(COLOR_TRANSLUCENT)
            .withDepthStencilState(DEPTH_TEST_NO_WRITE)
            .withCull(false)
            .build();

    private ZoltraakRenderPipelines() {}

    /**
     * Registers all 32 Zoltraak core shader pipelines (plus blend variants and auxiliary world pipelines)
     * with NeoForge 26.4's {@link RegisterRenderPipelinesEvent}.
     */
    public static void onRegisterRenderPipelines(RegisterRenderPipelinesEvent event) {
        // Tier-1 World Pipelines (17 shaders, 22 blend variants)
        event.registerStaticPipeline(BARRAGE_FX, WORLD_COLOR_DEPTH);
        event.registerStaticPipeline(BLACK_MAGIC_CIRCLE, WORLD_COLOR_DEPTH);
        event.registerStaticPipeline(CINEMATIC_FLARE_ADDITIVE, WORLD_COLOR_DEPTH);
        event.registerStaticPipeline(CINEMATIC_FLARE_TRANSLUCENT, WORLD_COLOR_DEPTH);
        event.registerStaticPipeline(CINEMATIC_SINGULARITY_CORONA, WORLD_COLOR_DEPTH);
        event.registerStaticPipeline(EXPLOSION_DOME_TRANSLUCENT, WORLD_COLOR_DEPTH);
        event.registerStaticPipeline(EXPLOSION_DOME_ADDITIVE, WORLD_COLOR_DEPTH);
        event.registerStaticPipeline(EXPLOSION_DUST_WAVE, WORLD_COLOR_DEPTH);
        event.registerStaticPipeline(EXPLOSION_PYROCLAST, WORLD_COLOR_DEPTH);
        event.registerStaticPipeline(EXPLOSION_VORTEX_RING, WORLD_COLOR_DEPTH);
        event.registerStaticPipeline(GARGANTUA_DISK_PREVIEW, WORLD_COLOR_DEPTH);
        event.registerStaticPipeline(GARGANTUA_SPHERE_PREVIEW, WORLD_COLOR_DEPTH);
        event.registerStaticPipeline(MAGIC_CIRCLE, WORLD_COLOR_DEPTH);
        event.registerStaticPipeline(RAPID_ZOLTRAAK_BULLET_TRANSLUCENT, WORLD_COLOR_DEPTH);
        event.registerStaticPipeline(RAPID_ZOLTRAAK_BULLET_ADDITIVE, WORLD_COLOR_DEPTH);
        event.registerStaticPipeline(UNSEALING_FIRE_COLUMN, WORLD_COLOR_DEPTH);
        event.registerStaticPipeline(UNSEALING_MAGIC_CIRCLE, WORLD_COLOR_DEPTH);
        event.registerStaticPipeline(ZOLTRAAK_BLAST_DOME_ADDITIVE, WORLD_COLOR_DEPTH);
        event.registerStaticPipeline(ZOLTRAAK_BLAST_DOME_TRANSLUCENT, WORLD_COLOR_DEPTH);
        event.registerStaticPipeline(ZOLTRAAK_IMPACT_ADDITIVE, WORLD_COLOR_DEPTH);
        event.registerStaticPipeline(ZOLTRAAK_IMPACT_TRANSLUCENT, WORLD_COLOR_DEPTH);
        event.registerStaticPipeline(ZOLTRAAK_PYROCLAST, WORLD_COLOR_DEPTH);

        // Tier-2 Push-Constant World Pipelines (9 shaders, 11 blend variants)
        event.registerStaticPipeline(CINEMATIC_PHOTON_BEAM, WORLD_COLOR_DEPTH);
        event.registerStaticPipeline(CINEMATIC_ABYSSAL_BEAM_TRANSLUCENT, WORLD_COLOR_DEPTH);
        event.registerStaticPipeline(CINEMATIC_ABYSSAL_BEAM_ADDITIVE, WORLD_COLOR_DEPTH);
        event.registerStaticPipeline(CINEMATIC_GREAT_PHOTON, WORLD_COLOR_DEPTH);
        event.registerStaticPipeline(CINEMATIC_GREAT_ABYSSAL_TRANSLUCENT, WORLD_COLOR_DEPTH);
        event.registerStaticPipeline(CINEMATIC_GREAT_ABYSSAL_ADDITIVE, WORLD_COLOR_DEPTH);
        event.registerStaticPipeline(CINEMATIC_PLASMA_PLUME, WORLD_COLOR_DEPTH);
        event.registerStaticPipeline(DEFENSE_BARRIER, WORLD_COLOR_DEPTH);
        event.registerStaticPipeline(MIRROR_CLONE, WORLD_COLOR_DEPTH);
        event.registerStaticPipeline(MIRROR_REFRACTION, WORLD_COLOR_DEPTH);
        event.registerStaticPipeline(SPIEGEL_CORE_SDF, WORLD_COLOR_DEPTH);

        // Tier-3 Fullscreen Post-Process Pipelines (6 shaders)
        // Gargantua HDR passes also register against LDR_COLOR_ONLY for safe RGBA8_UNORM fallback.
        event.registerStaticPipeline(GARGANTUA, HDR_COLOR_ONLY, LDR_COLOR_ONLY);
        event.registerStaticPipeline(GARGANTUA_BLOOM_DOWN, HDR_COLOR_ONLY, LDR_COLOR_ONLY);
        event.registerStaticPipeline(GARGANTUA_BLOOM_UP, HDR_COLOR_ONLY, LDR_COLOR_ONLY);
        event.registerStaticPipeline(GARGANTUA_COMPOSITE, LDR_COLOR_ONLY);
        event.registerStaticPipeline(EXPLOSION_POST, LDR_COLOR_ONLY);
        event.registerStaticPipeline(ZOLTRAAK_IMPACT_FRAME, LDR_COLOR_ONLY);

        // Auxiliary vanilla-backed world pipelines
        event.registerStaticPipeline(POSITION_COLOR_ADDITIVE, WORLD_COLOR_DEPTH);
        event.registerStaticPipeline(POSITION_COLOR_TRANSLUCENT, WORLD_COLOR_DEPTH);
        event.registerStaticPipeline(MAGIC_TEX_ADDITIVE, WORLD_COLOR_DEPTH);
        event.registerStaticPipeline(MAGIC_TEX_TRANSLUCENT, WORLD_COLOR_DEPTH);
    }

    /** Looks up a precompiled pipeline for subpass 0 of {@code layout}, or {@code null} if unavailable. */
    @Nullable
    public static CompiledRenderPipeline getCompiled(RenderPipeline pipeline, RenderPassLayout layout) {
        if (pipeline == null || layout == null) {
            return null;
        }
        return RenderSystem.getCompiledPipelineNullable(pipeline, layout.subpass(0));
    }

    /** Looks up a precompiled pipeline for an explicit {@code subpass}, or {@code null} if unavailable. */
    @Nullable
    public static CompiledRenderPipeline getCompiled(RenderPipeline pipeline, RenderPassLayout.Subpass subpass) {
        if (pipeline == null || subpass == null) {
            return null;
        }
        return RenderSystem.getCompiledPipelineNullable(pipeline, subpass);
    }

    private static RenderPipeline worldPipeline(
            String pipelineName,
            String shaderStem,
            VertexFormat vertexFormat,
            PrimitiveTopology topology,
            boolean usesGlobals,
            @Nullable BindGroupLayout extraLayout,
            ColorTargetState colorTarget,
            DepthStencilState depthState,
            boolean cull,
            int pushConstantBytes
    ) {
        RenderPipeline.Builder builder = RenderPipeline.builder(
                        usesGlobals ? WORLD_GLOBALS_SNIPPET : WORLD_BASE_SNIPPET
                )
                .withLocation(pipelineId(pipelineName))
                .withVertexShader(coreShaderId(shaderStem))
                .withFragmentShader(coreShaderId(shaderStem))
                .withVertexBinding(0, vertexFormat)
                .withPrimitiveTopology(topology)
                .withColorTargetState(colorTarget)
                .withDepthStencilState(depthState)
                .withCull(cull);

        if (extraLayout != null) {
            builder.withBindGroupLayout(extraLayout);
        }
        if (pushConstantBytes > 0) {
            if (pushConstantBytes > 128) {
                throw new IllegalArgumentException(
                        "Push constant size " + pushConstantBytes + "B exceeds Vulkan 128B minimum guarantee for " + shaderStem
                );
            }
            builder.withPushConstantSize(pushConstantBytes);
        }
        return builder.build();
    }

    private static RenderPipeline postPipeline(String shaderStem, BindGroupLayout bindGroupLayout) {
        return RenderPipeline.builder()
                .withLocation(pipelineId(shaderStem))
                .withVertexShader(coreShaderId(shaderStem))
                .withFragmentShader(coreShaderId(shaderStem))
                .withBindGroupLayout(bindGroupLayout)
                .withPrimitiveTopology(PrimitiveTopology.TRIANGLES)
                .withColorTargetState(COLOR_OPAQUE)
                .withDepthStencilState(Optional.empty())
                .withCull(false)
                .build();
    }

    private static Identifier pipelineId(String name) {
        return Identifier.fromNamespaceAndPath(ZoltraakCinematicMod.MODID, "pipeline/" + name);
    }

    private static Identifier coreShaderId(String stem) {
        return Identifier.fromNamespaceAndPath(ZoltraakCinematicMod.MODID, "core/" + stem);
    }
}
