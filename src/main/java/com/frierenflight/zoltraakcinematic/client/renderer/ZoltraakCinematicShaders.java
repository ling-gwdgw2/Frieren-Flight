// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.client.renderer;

import com.frierenflight.zoltraakcinematic.ZoltraakCinematicMod;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.client.event.RegisterShadersEvent;

import java.io.IOException;

public final class ZoltraakCinematicShaders {

   public static ShaderInstance corona;
   public static ShaderInstance zoltraak;
   public static ShaderInstance blackZoltraak;
   public static ShaderInstance greatBlack;
   public static ShaderInstance greatWhite;
   public static ShaderInstance greatPlume;
   public static ShaderInstance magicCircle;
   public static ShaderInstance blackMagicCircle;
   public static ShaderInstance defenseBarrier;
   public static ShaderInstance unsealingMagicCircle;
   public static ShaderInstance unsealingFireColumn;
   public static ShaderInstance cinematicFlare;
   public static ShaderInstance zoltraakImpact;
   public static ShaderInstance zoltraakImpactFrame;
   public static ShaderInstance zoltraakBlastDome;
   public static ShaderInstance zoltraakPyroclast;
   public static ShaderInstance barrageFx;
   public static ShaderInstance rapidBullet;
   public static ShaderInstance gargantua;
   public static ShaderInstance gargantuaBloomDown;
   public static ShaderInstance gargantuaBloomUp;
   public static ShaderInstance gargantuaComposite;
   public static ShaderInstance gargantuaDiskPreview;
   public static ShaderInstance gargantuaSpherePreview;
   public static ShaderInstance explosionVortexRing;
   public static ShaderInstance explosionDome;
   public static ShaderInstance explosionDustWave;
   public static ShaderInstance explosionPyroclast;
   public static ShaderInstance explosionPost;
   public static ShaderInstance mirrorClone;
   public static ShaderInstance mirrorRefraction;
   public static ShaderInstance spiegelCoreSdf;

   private static com.mojang.blaze3d.shaders.AbstractUniform uZolBeamOptions;
   private static com.mojang.blaze3d.shaders.AbstractUniform uZolBeamStartEye;
   private static com.mojang.blaze3d.shaders.AbstractUniform uZolBeamEndEye;
   private static com.mojang.blaze3d.shaders.AbstractUniform uBlackBeamOptions;
   private static com.mojang.blaze3d.shaders.AbstractUniform uBlackBeamStartEye;
   private static com.mojang.blaze3d.shaders.AbstractUniform uBlackBeamEndEye;
   private static com.mojang.blaze3d.shaders.AbstractUniform uMirrorCloneState;
   private static com.mojang.blaze3d.shaders.AbstractUniform uMirrorCloneTint;
   private static com.mojang.blaze3d.shaders.AbstractUniform uMirrorRefractionState;
   private static com.mojang.blaze3d.shaders.AbstractUniform uSpiegelTime;
   private static com.mojang.blaze3d.shaders.AbstractUniform uSpiegelState;
   private static com.mojang.blaze3d.shaders.AbstractUniform uSpiegelCameraLocal;
   private static com.mojang.blaze3d.shaders.AbstractUniform uSpiegelParams;
   private static com.mojang.blaze3d.shaders.AbstractUniform uSpiegelAux;
   private static com.mojang.blaze3d.shaders.AbstractUniform uSpiegelQuadRight;
   private static com.mojang.blaze3d.shaders.AbstractUniform uSpiegelQuadUp;
   public static com.mojang.blaze3d.shaders.AbstractUniform uImpactInvProj;
   public static com.mojang.blaze3d.shaders.AbstractUniform uImpactBeamStart;
   public static com.mojang.blaze3d.shaders.AbstractUniform uImpactBeamEnd;
   public static com.mojang.blaze3d.shaders.AbstractUniform uImpactBlastPoint;
   public static com.mojang.blaze3d.shaders.AbstractUniform uImpactLightStyle;
   public static com.mojang.blaze3d.shaders.AbstractUniform uImpactLightTiming;
   public static final com.mojang.blaze3d.shaders.AbstractUniform[] uImpactAuxPos = new com.mojang.blaze3d.shaders.AbstractUniform[4];
   public static final com.mojang.blaze3d.shaders.AbstractUniform[] uImpactAuxCol = new com.mojang.blaze3d.shaders.AbstractUniform[4];
   public static com.mojang.blaze3d.shaders.AbstractUniform uImpactAuxSegStart;
   public static com.mojang.blaze3d.shaders.AbstractUniform uImpactAuxSegEnd;
   public static com.mojang.blaze3d.shaders.AbstractUniform uImpactAuxSegCol;
   public static com.mojang.blaze3d.shaders.AbstractUniform uImpactScreen;
   public static com.mojang.blaze3d.shaders.AbstractUniform uImpactParams;

   public static void setZoltraakBeamUniforms(
      float fpComfortFade, float actualLen, float t, float mode,
      float sx, float sy, float sz, float sr,
      float ex, float ey, float ez, float er
   ) {
      if (zoltraak == null) {
         return;
      }
      if (uZolBeamOptions != null) uZolBeamOptions.set(fpComfortFade, actualLen, t, mode);
      if (uZolBeamStartEye != null) uZolBeamStartEye.set(sx, sy, sz, sr);
      if (uZolBeamEndEye != null) uZolBeamEndEye.set(ex, ey, ez, er);
   }

   public static void setBlackBeamUniforms(
      float fpComfortFade, float actualLen, float t, float mode,
      float sx, float sy, float sz, float sr,
      float ex, float ey, float ez, float er
   ) {
      if (blackZoltraak == null) {
         return;
      }
      if (uBlackBeamOptions != null) uBlackBeamOptions.set(fpComfortFade, actualLen, t, mode);
      if (uBlackBeamStartEye != null) uBlackBeamStartEye.set(sx, sy, sz, sr);
      if (uBlackBeamEndEye != null) uBlackBeamEndEye.set(ex, ey, ez, er);
   }

   public static void setMirrorCloneUniforms(
      float mode, float blindspot, float telegraph, float shimmerPhase,
      float tintR, float tintG, float tintB, float tintA
   ) {
      if (mirrorClone == null) {
         return;
      }
      if (uMirrorCloneState != null) uMirrorCloneState.set(mode, blindspot, telegraph, shimmerPhase);
      if (uMirrorCloneTint != null) uMirrorCloneTint.set(tintR, tintG, tintB, tintA);
   }

   public static void setMirrorRefractionUniforms(float ageSec, float openScale, float flashStrength, float shatterProgress) {
      if (mirrorRefraction != null && uMirrorRefractionState != null) {
         uMirrorRefractionState.set(ageSec, openScale, flashStrength, shatterProgress);
      }
   }

   public static void setSpiegelCoreSharedUniforms(
      float timeSec, float spinRad, float bobOffset, float scale,
      float exposed01, float blindspot01, float deflectFlash01, float shatter01,
      float camX, float camY, float camZ, float boxHalf,
      float auraIntensity, float spikeCount, float flashSeed, float alphaScale,
      float activeCloneCount, float sealRingEnergy, float crackIntensity, float refractionStrength
   ) {
      if (spiegelCoreSdf == null) {
         return;
      }
      if (uSpiegelTime != null) uSpiegelTime.set(timeSec, spinRad, bobOffset, scale);
      if (uSpiegelState != null) uSpiegelState.set(exposed01, blindspot01, deflectFlash01, shatter01);
      if (uSpiegelCameraLocal != null) uSpiegelCameraLocal.set(camX, camY, camZ, boxHalf);
      if (uSpiegelParams != null) uSpiegelParams.set(auraIntensity, spikeCount, flashSeed, alphaScale);
      if (uSpiegelAux != null) uSpiegelAux.set(activeCloneCount, sealRingEnergy, crackIntensity, refractionStrength);
   }

   public static void setSpiegelCoreQuadUniforms(
      float rightX, float rightY, float rightZ, float quadOffset,
      float upX, float upY, float upZ, float passMode
   ) {
      if (spiegelCoreSdf == null) {
         return;
      }
      if (uSpiegelQuadRight != null) uSpiegelQuadRight.set(rightX, rightY, rightZ, quadOffset);
      if (uSpiegelQuadUp != null) uSpiegelQuadUp.set(upX, upY, upZ, passMode);
   }

   @SubscribeEvent
   /**
    * Registers all 32 custom Core GLSL 150 shaders for the Zoltraak Cinematic rendering pipeline.
    */
   public static void onRegisterShaders(RegisterShadersEvent e) {
      registerSafe(e, "cinematic_singularity_corona", s -> corona = s);
      registerSafe(e, "cinematic_photon_beam", s -> {
         zoltraak = s;
         uZolBeamOptions = s != null ? s.safeGetUniform("BeamOptions") : null;
         uZolBeamStartEye = s != null ? s.safeGetUniform("BeamStartEye") : null;
         uZolBeamEndEye = s != null ? s.safeGetUniform("BeamEndEye") : null;
      });
      registerSafe(e, "cinematic_abyssal_beam", s -> {
         blackZoltraak = s;
         uBlackBeamOptions = s != null ? s.safeGetUniform("BeamOptions") : null;
         uBlackBeamStartEye = s != null ? s.safeGetUniform("BeamStartEye") : null;
         uBlackBeamEndEye = s != null ? s.safeGetUniform("BeamEndEye") : null;
      });
      registerSafe(e, "cinematic_great_abyssal", s -> greatBlack = s);
      registerSafe(e, "cinematic_great_photon", s -> greatWhite = s);
      registerSafe(e, "cinematic_plasma_plume", s -> greatPlume = s);
      registerSafe(e, "magic_circle", s -> magicCircle = s);
      registerSafe(e, "black_magic_circle", s -> blackMagicCircle = s);
      registerSafe(e, "defense_barrier", s -> defenseBarrier = s);
      registerSafe(e, "unsealing_magic_circle", s -> unsealingMagicCircle = s);
      registerSafe(e, "unsealing_fire_column", s -> unsealingFireColumn = s);
      registerSafe(e, "cinematic_flare", s -> cinematicFlare = s);
      registerSafe(e, "zoltraak_impact", s -> zoltraakImpact = s);
      registerSafe(e, "zoltraak_impact_frame", DefaultVertexFormat.POSITION_TEX, s -> {
         zoltraakImpactFrame = s;
         uImpactInvProj = s != null ? s.safeGetUniform("InverseProjectionMat") : null;
         uImpactBeamStart = s != null ? s.safeGetUniform("BeamStart") : null;
         uImpactBeamEnd = s != null ? s.safeGetUniform("BeamEnd") : null;
         uImpactBlastPoint = s != null ? s.safeGetUniform("BlastPoint") : null;
         uImpactLightStyle = s != null ? s.safeGetUniform("LightStyle") : null;
         uImpactLightTiming = s != null ? s.safeGetUniform("LightTiming") : null;
         for (int i = 0; i < 4; i++) {
            uImpactAuxPos[i] = s != null ? s.safeGetUniform("AuxLight" + i + "Pos") : null;
            uImpactAuxCol[i] = s != null ? s.safeGetUniform("AuxLight" + i + "Col") : null;
         }
         uImpactAuxSegStart = s != null ? s.safeGetUniform("AuxSegStart") : null;
         uImpactAuxSegEnd = s != null ? s.safeGetUniform("AuxSegEnd") : null;
         uImpactAuxSegCol = s != null ? s.safeGetUniform("AuxSegCol") : null;
         uImpactScreen = s != null ? s.safeGetUniform("ImpactScreen") : null;
         uImpactParams = s != null ? s.safeGetUniform("ImpactParams") : null;
      });
      registerSafe(e, "zoltraak_blast_dome", DefaultVertexFormat.POSITION_TEX_COLOR_NORMAL, s -> zoltraakBlastDome = s);
      registerSafe(e, "zoltraak_pyroclast", DefaultVertexFormat.POSITION_TEX_COLOR_NORMAL, s -> zoltraakPyroclast = s);
      registerSafe(e, "barrage_fx", s -> barrageFx = s);
      registerSafe(e, "rapid_zoltraak_bullet", s -> rapidBullet = s);
      registerSafe(e, "gargantua", DefaultVertexFormat.POSITION_TEX, s -> gargantua = s);
      registerSafe(e, "gargantua_bloom_down", DefaultVertexFormat.POSITION_TEX, s -> gargantuaBloomDown = s);
      registerSafe(e, "gargantua_bloom_up", DefaultVertexFormat.POSITION_TEX, s -> gargantuaBloomUp = s);
      registerSafe(e, "gargantua_composite", DefaultVertexFormat.POSITION_TEX, s -> gargantuaComposite = s);
      registerSafe(e, "gargantua_disk_preview", s -> gargantuaDiskPreview = s);
      registerSafe(e, "gargantua_sphere_preview", DefaultVertexFormat.POSITION_TEX_COLOR_NORMAL, s -> gargantuaSpherePreview = s);
      registerSafe(e, "explosion_vortex_ring", s -> explosionVortexRing = s);
      registerSafe(e, "explosion_dome", DefaultVertexFormat.POSITION_TEX_COLOR_NORMAL, s -> explosionDome = s);
      registerSafe(e, "explosion_dust_wave", s -> explosionDustWave = s);
      registerSafe(e, "explosion_pyroclast", DefaultVertexFormat.POSITION_TEX_COLOR_NORMAL, s -> explosionPyroclast = s);
      registerSafe(e, "explosion_post", DefaultVertexFormat.POSITION_TEX, s -> explosionPost = s);
      registerSafe(e, "mirror_clone", DefaultVertexFormat.NEW_ENTITY, s -> {
         mirrorClone = s;
         uMirrorCloneState = s != null ? s.safeGetUniform("MirrorState") : null;
         uMirrorCloneTint = s != null ? s.safeGetUniform("MirrorTint") : null;
      });
      registerSafe(e, "mirror_refraction", DefaultVertexFormat.POSITION_TEX_COLOR, s -> {
         mirrorRefraction = s;
         uMirrorRefractionState = s != null ? s.safeGetUniform("RefractionState") : null;
      });
      registerSafe(e, "spiegel_core_sdf", DefaultVertexFormat.POSITION_TEX_COLOR, s -> {
         spiegelCoreSdf = s;
         uSpiegelTime = s != null ? s.safeGetUniform("SpiegelTime") : null;
         uSpiegelState = s != null ? s.safeGetUniform("SpiegelState") : null;
         uSpiegelCameraLocal = s != null ? s.safeGetUniform("CameraLocal") : null;
         uSpiegelParams = s != null ? s.safeGetUniform("SpiegelParams") : null;
         uSpiegelAux = s != null ? s.safeGetUniform("SpiegelAux") : null;
         uSpiegelQuadRight = s != null ? s.safeGetUniform("QuadRight") : null;
         uSpiegelQuadUp = s != null ? s.safeGetUniform("QuadUp") : null;
      });
   }

   private static void registerSafe(RegisterShadersEvent e, String name, java.util.function.Consumer<ShaderInstance> onLoaded) {
      registerSafe(e, name, DefaultVertexFormat.POSITION_TEX_COLOR, onLoaded);
   }

   private static void registerSafe(RegisterShadersEvent e, String name, com.mojang.blaze3d.vertex.VertexFormat format, java.util.function.Consumer<ShaderInstance> onLoaded) {
      try {
         e.registerShader(new ShaderInstance(e.getResourceProvider(), id(name), format), onLoaded);
      } catch (IOException ex) {
         System.err.println("[ZoltraakCinematic] Failed to register core shader '" + name + "': " + ex.getMessage());
      }
   }

   private static ResourceLocation id(String path) {
      return ResourceLocation.fromNamespaceAndPath(ZoltraakCinematicMod.MODID, path);
   }

   private ZoltraakCinematicShaders() {}
}
