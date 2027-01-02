// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.client.renderer;

import com.frierenflight.zoltraakcinematic.ZoltraakCinematicMod;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * MC 26.4 Renderpearl {@link RenderSetup} / {@link RenderType} registry for all 17 Tier-1
 * standard-uniform world shaders and auxiliary vanilla-backed spell geometry helpers.
 *
 * <p>NOTE for Phase 4 renderers: The 9 Tier-2 custom-uniform world shaders ({@code cinematic_photon_beam},
 * {@code cinematic_abyssal_beam}, {@code cinematic_great_photon}, {@code cinematic_great_abyssal},
 * {@code cinematic_plasma_plume}, {@code defense_barrier}, {@code mirror_clone},
 * {@code mirror_refraction}, {@code spiegel_core_sdf}) use Vulkan {@code layout(push_constant)}
 * blocks and MUST be submitted through {@link ZoltraakRenderPass#submitDeferredDraw} (since
 * MC 26.4 {@code PreparedRenderType} does not push custom push constants).</p>
 */
public final class ZoltraakRenderTypes {

    public static final Identifier TEX_GLOW = ZoltraakCinematicMod.id("textures/spell/zoltraak_glow.png");
    public static final Identifier TEX_MAGIC_CIRCLE = ZoltraakCinematicMod.id("textures/spell/zoltraak_magic_circle.png");
    public static final Identifier TEX_WHITE = ZoltraakCinematicMod.id("textures/spell/zoltraak_white.png");
    public static final Identifier TEX_UNSEALING_CIRCLE = ZoltraakCinematicMod.id("textures/spell/unsealing_magic_circle.png");
    public static final Identifier TEX_UNSEALING_FIRE_BEAM = ZoltraakCinematicMod.id("textures/spell/unsealing_fire_beam.png");
    public static final Identifier TEX_UNSEALING_RUNE_RING = ZoltraakCinematicMod.id("textures/spell/unsealing_rune_ring.png");

    private static final Map<Identifier, RenderType> MAGIC_ADDITIVE_CACHE = new ConcurrentHashMap<>();
    private static final Map<Identifier, RenderType> MAGIC_TRANSLUCENT_CACHE = new ConcurrentHashMap<>();
    private static final Map<Identifier, RenderType> UNSEALING_CIRCLE_CACHE = new ConcurrentHashMap<>();
    private static final Map<Identifier, RenderType> UNSEALING_FIRE_CACHE = new ConcurrentHashMap<>();
    private static final Map<Identifier, RenderType> IRIS_EMISSIVE_TEXTURED_CACHE = new ConcurrentHashMap<>();

    // =========================================================================
    // Auxiliary Vanilla-Backed RenderTypes (POSITION_COLOR)
    // =========================================================================
    public static final RenderType LIGHT = createNonOit(
            "zol_light", ZoltraakRenderPipelines.POSITION_COLOR_ADDITIVE
    );

    public static final RenderType BLACK_CORE = createNonOit(
            "black_zol_core", ZoltraakRenderPipelines.POSITION_COLOR_TRANSLUCENT
    );

    // =========================================================================
    // Tier-1 Custom Shader World RenderTypes (17 Shaders, 22 Blend Variants)
    // =========================================================================
    public static final RenderType BARRAGE_ATLAS = createTextured(
            "zol_barrage_atlas", ZoltraakRenderPipelines.BARRAGE_FX, TEX_GLOW
    );

    public static final RenderType BLACK_CIRCLE = createNonOit(
            "black_zol_circle", ZoltraakRenderPipelines.BLACK_MAGIC_CIRCLE
    );

    public static final RenderType ZOL_GLOW = createTextured(
            "zol_glow", ZoltraakRenderPipelines.CINEMATIC_FLARE_ADDITIVE, TEX_GLOW
    );

    public static final RenderType BLACK_GLOW = createTextured(
            "black_zol_glow", ZoltraakRenderPipelines.CINEMATIC_FLARE_TRANSLUCENT, TEX_GLOW
    );

    public static final RenderType CORONA = createNonOit(
            "zol_corona", ZoltraakRenderPipelines.CINEMATIC_SINGULARITY_CORONA
    );

    public static final RenderType EXPLOSION_DOME = createNonOit(
            "explosion_dome", ZoltraakRenderPipelines.EXPLOSION_DOME_TRANSLUCENT
    );

    public static final RenderType EXPLOSION_DOME_HALO = createNonOit(
            "explosion_dome_halo", ZoltraakRenderPipelines.EXPLOSION_DOME_ADDITIVE
    );

    public static final RenderType EXPLOSION_DUST_WAVE = createNonOit(
            "explosion_dust_wave", ZoltraakRenderPipelines.EXPLOSION_DUST_WAVE
    );

    public static final RenderType EXPLOSION_PYROCLAST = createNonOit(
            "explosion_pyroclast", ZoltraakRenderPipelines.EXPLOSION_PYROCLAST
    );

    public static final RenderType EXPLOSION_VORTEX_RING = createNonOit(
            "explosion_vortex_ring", ZoltraakRenderPipelines.EXPLOSION_VORTEX_RING
    );

    public static final RenderType GARGANTUA_DISK_PREVIEW = createNonOit(
            "gargantua_disk_preview", ZoltraakRenderPipelines.GARGANTUA_DISK_PREVIEW
    );

    public static final RenderType GARGANTUA_SPHERE_PREVIEW = createNonOit(
            "gargantua_sphere_preview", ZoltraakRenderPipelines.GARGANTUA_SPHERE_PREVIEW
    );

    public static final RenderType ZOL_CIRCLE = createNonOit(
            "zol_circle", ZoltraakRenderPipelines.MAGIC_CIRCLE
    );

    public static final RenderType BARRAGE_CIRCLE = ZOL_CIRCLE;

    public static final RenderType RAPID_BULLET = createNonOit(
            "rapid_zol_bullet", ZoltraakRenderPipelines.RAPID_ZOLTRAAK_BULLET_TRANSLUCENT
    );

    public static final RenderType BLACK_RAPID_BULLET = RAPID_BULLET;

    public static final RenderType BLACK_RAPID_BULLET_AURA = createNonOit(
            "black_rapid_zol_bullet_aura", ZoltraakRenderPipelines.RAPID_ZOLTRAAK_BULLET_ADDITIVE
    );

    public static final RenderType ZOL_BLAST_DOME = createNonOit(
            "zol_blast_dome", ZoltraakRenderPipelines.ZOLTRAAK_BLAST_DOME_ADDITIVE
    );

    public static final RenderType BLACK_BLAST_DOME = createNonOit(
            "black_zol_blast_dome", ZoltraakRenderPipelines.ZOLTRAAK_BLAST_DOME_TRANSLUCENT
    );

    public static final RenderType ZOL_IMPACT = createTextured(
            "zol_impact", ZoltraakRenderPipelines.ZOLTRAAK_IMPACT_ADDITIVE, TEX_GLOW
    );

    public static final RenderType BLACK_IMPACT = createTextured(
            "black_zol_impact", ZoltraakRenderPipelines.ZOLTRAAK_IMPACT_TRANSLUCENT, TEX_GLOW
    );

    public static final RenderType ZOL_PYROCLAST = createNonOit(
            "zol_pyroclast", ZoltraakRenderPipelines.ZOLTRAAK_PYROCLAST
    );

    // =========================================================================
    // Iris / Vanilla Emissive Proxy Helpers (uses MC 26.4 RenderTypes.eyes)
    // =========================================================================
    public static final RenderType IRIS_EMISSIVE_QUAD = RenderTypes.eyes(TEX_WHITE);

    public static RenderType irisEmissiveTextured(Identifier texture) {
        return IRIS_EMISSIVE_TEXTURED_CACHE.computeIfAbsent(texture, RenderTypes::eyes);
    }

    public static RenderType magicAdditive(Identifier texture) {
        return MAGIC_ADDITIVE_CACHE.computeIfAbsent(
                texture,
                tex -> createTextured("zol_magic_additive", ZoltraakRenderPipelines.MAGIC_TEX_ADDITIVE, tex)
        );
    }

    public static RenderType magicTranslucent(Identifier texture) {
        return MAGIC_TRANSLUCENT_CACHE.computeIfAbsent(
                texture,
                tex -> createTextured("zol_magic_translucent", ZoltraakRenderPipelines.MAGIC_TEX_TRANSLUCENT, tex)
        );
    }

    public static RenderType unsealingCircle(Identifier texture) {
        return UNSEALING_CIRCLE_CACHE.computeIfAbsent(
                texture,
                tex -> createTextured("zol_unsealing_circle", ZoltraakRenderPipelines.UNSEALING_MAGIC_CIRCLE, tex)
        );
    }

    public static RenderType unsealingFireBeam(Identifier texture) {
        return UNSEALING_FIRE_CACHE.computeIfAbsent(
                texture,
                tex -> createTextured("zol_unsealing_fire_beam", ZoltraakRenderPipelines.UNSEALING_FIRE_COLUMN, tex)
        );
    }

    public static void clearCaches() {
        MAGIC_ADDITIVE_CACHE.clear();
        MAGIC_TRANSLUCENT_CACHE.clear();
        UNSEALING_CIRCLE_CACHE.clear();
        UNSEALING_FIRE_CACHE.clear();
        IRIS_EMISSIVE_TEXTURED_CACHE.clear();
    }

    private static RenderType createNonOit(String name, RenderPipeline pipeline) {
        RenderSetup setup = RenderSetup.nonOitBuilder(pipeline).createRenderSetup();
        return RenderType.create(name, setup);
    }

    private static RenderType createTextured(String name, RenderPipeline pipeline, Identifier texture) {
        RenderSetup setup = RenderSetup.nonOitBuilder(pipeline)
                .withTexture("Sampler0", texture)
                .createRenderSetup();
        return RenderType.create(name, setup);
    }

    private ZoltraakRenderTypes() {}
}
