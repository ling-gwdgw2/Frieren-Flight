// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.client.renderer;

import com.frierenflight.zoltraakcinematic.ZoltraakCinematicMod;
import com.frierenflight.zoltraakcinematic.client.cinematic.CinematicRigController;
import com.frierenflight.zoltraakcinematic.config.ZoltraakCinematicClientConfig;
import com.frierenflight.zoltraakcinematic.entity.IZoltraakVisualEntity;
import com.frierenflight.zoltraakcinematic.entity.ZoltraakBarrageProjectileEntity;
import com.frierenflight.zoltraakcinematic.entity.ZoltraakMode;
import com.frierenflight.zoltraakcinematic.logic.SpellMath;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexSorting;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.MultiBufferSource.BufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;
import org.joml.Matrix4fStack;
import org.joml.Vector3f;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL14;
import org.lwjgl.opengl.GL30;

public final class ZoltraakRenderPass {
   public static final ResourceLocation PROXY_TEX = ResourceLocation.fromNamespaceAndPath(ZoltraakCinematicMod.MODID, "textures/spell/zoltraak_glow.png");
   private static final Map<Integer, ZoltraakRenderPass.Draw> DRAWS = new LinkedHashMap<>();
   private static final List<ZoltraakRenderPass.Draw> BARRAGE_BATCH = new ArrayList<>(32);
   private static final BufferSource BUFFERS = MultiBufferSource.immediate(new ByteBufferBuilder(262144));
   private static boolean replaying;
   private static boolean inLevelRender;
   private static float activeIrisBloomScale = 1.0F;

   public static boolean isReplaying() {
      return replaying;
   }

   /**
    * Returns {@code true} during main world rendering (both Vanilla and Iris/Oculus) so all
    * translucent/additive spell VFX defer to {@code AFTER_LEVEL} — after water, translucent blocks,
    * particles, clouds, weather, and Fabulous! Graphics transparency compositing — while keeping
    * off-world GUI entity previews rendering immediately.
    */
   public static boolean shouldDefer() {
      return !replaying && inLevelRender && !ShaderCompatibility.isShadowPass();
   }

   public static float getSpellBloomScale(IZoltraakVisualEntity visual) {
      if (visual == null) {
         return 1.0F;
      }
      return switch (visual.mode()) {
         case LARGE -> ZoltraakCinematicClientConfig.getGreatZoltraakGlow();
         case RAPID -> ZoltraakCinematicClientConfig.getBarrageGlow();
         default -> ZoltraakCinematicClientConfig.getZoltraakGlow();
      };
   }

   public static float[] beginBloomColorScale(float scale) {
      return beginBloomColorScale(scale, 0.0F);
   }

   public static float[] beginBloomColorScale(float scale, float minAlphaFloor) {
      float[] prev = RenderSystem.getShaderColor().clone();
      float clamped = Mth.clamp(scale, 0.0F, 2.0F);
      if (Math.abs(clamped - 1.0F) > 0.002F) {
         float rgbMod = clamped > 1.0F ? clamped : 1.0F;
         float alphaMod = clamped >= 1.0F ? 1.0F : Mth.clamp(Mth.lerp(clamped, minAlphaFloor, 1.0F), 0.0F, 1.0F);
         RenderSystem.setShaderColor(prev[0] * rgbMod, prev[1] * rgbMod, prev[2] * rgbMod, prev[3] * alphaMod);
      }
      return prev;
   }

   public static void restoreShaderColor(float[] prev) {
      if (prev != null && prev.length >= 4) {
         RenderSystem.setShaderColor(prev[0], prev[1], prev[2], prev[3]);
      }
   }

   public static void endBatchWithBloom(MultiBufferSource buffers, RenderType type, float bloomScale) {
      endBatchWithBloom(buffers, type, bloomScale, 0.0F);
   }

   public static void endBatchWithBloom(MultiBufferSource buffers, RenderType type, float bloomScale, float minAlphaFloor) {
      if (buffers instanceof BufferSource bufferSource) {
         float clamped = Mth.clamp(bloomScale, 0.0F, 2.0F);
         if (Math.abs(clamped - 1.0F) <= 0.002F) {
            bufferSource.endBatch(type);
            return;
         }
         float[] cur = RenderSystem.getShaderColor();
         float r0 = cur[0], g0 = cur[1], b0 = cur[2], a0 = cur[3];
         float rgbMod = clamped > 1.0F ? clamped : 1.0F;
         float alphaMod = clamped >= 1.0F ? 1.0F : Mth.clamp(Mth.lerp(clamped, minAlphaFloor, 1.0F), 0.0F, 1.0F);
         RenderSystem.setShaderColor(r0 * rgbMod, g0 * rgbMod, b0 * rgbMod, a0 * alphaMod);
         try {
            bufferSource.endBatch(type);
         } finally {
            RenderSystem.setShaderColor(r0, g0, b0, a0);
         }
      }
   }

   public static void renderIrisScaled(BufferSource buffers, float bloomScale, Runnable emitCall) {
      float clamped = Mth.clamp(bloomScale, 0.0F, 2.0F);
      if (clamped <= 0.004F) {
         return;
      }
      activeIrisBloomScale = Math.min(clamped, 1.0F);
      try {
         emitCall.run();
         buffers.endBatch();
         if (clamped > 1.005F) {
            // Second additive pass boosts glow brightness above 100% under shaderpacks.
            activeIrisBloomScale = clamped - 1.0F;
            emitCall.run();
            buffers.endBatch();
         }
      } finally {
         activeIrisBloomScale = 1.0F;
      }
   }

   public static void begin() {
      inLevelRender = false;
      DRAWS.clear();
      BARRAGE_BATCH.clear();
      ZoltraakImpactFx.resetFrameBudget();
      ZoltraakBarrageArrayRenderer.clearDeferred();
      ZoltraakChargeCircleRenderer.clearDeferred();
      QualSealingStoneRenderer.clearDeferred();
      GargantuaPreviewRenderer.clearDeferred();
      DefenseBarrierRenderer.clearDeferred();
      MirrorRefractionRenderer.clearDeferred();
      SpiegelCoreRenderer.clearDeferred();
      QualBossRenderer.clearDeferred();
      ExplosionMagicRenderer.clearDeferred();
      ExplosionChargeRenderer.clearDeferred();
      GargantuaPostProcessor.clearDeferredIrisPass();
      ExplosionPostProcessor.clearDeferredIrisPass();
      ZoltraakImpactPostProcessor.clearDeferredIrisPass();
   }

   @SuppressWarnings("unchecked")
   public static <T extends Entity & IZoltraakVisualEntity> boolean defer(
      EntityRenderer<T> renderer, T entity, float yaw, float partial, PoseStack pose, int light
   ) {
      if (replaying) {
         return false;
      }

      if (ShaderCompatibility.isShadowPass()) {
         return true;
      }

      if (!inLevelRender) {
         return false;
      }

      // Record draw transforms; Iris Phase 1 runs at AFTER_WEATHER (shaderpacks only) and full-detail
      // replay runs at AFTER_LEVEL (both Vanilla & Iris/Oculus) after water, clouds, weather & Fabulous!.
      PoseStack copy = new PoseStack();
      copy.last().pose().set(pose.last().pose());
      copy.last().normal().set(pose.last().normal());
      DRAWS.put(
         entity.getId(),
         new ZoltraakRenderPass.Draw(
            (EntityRenderer)renderer, entity, yaw, partial, copy, new Matrix4f(RenderSystem.getModelViewMatrix()), new Matrix4f(RenderSystem.getProjectionMatrix()), light
         )
      );
      return true;
   }

   public static void onRenderLevelStage(RenderLevelStageEvent event) {
      if (event.getStage() == RenderLevelStageEvent.Stage.AFTER_SKY) {
         if (!ShaderCompatibility.isShadowPass()) {
            inLevelRender = true;
         }
         return;
      }
      if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_WEATHER) {
         return;
      }
      if (!ShaderCompatibility.useFullDetailPass()
         || ShaderCompatibility.isShadowPass()
         || !ZoltraakCinematicClientConfig.isWorldGlowActive(true)) {
         return;
      }

      boolean hasBarrage = ZoltraakBarrageArrayRenderer.hasDeferredDraw();
      boolean hasChargeCircle = ZoltraakChargeCircleRenderer.hasDeferredDraw();
      boolean hasSealing = QualSealingStoneRenderer.hasDeferredDraw();
      boolean hasPreview = GargantuaPreviewRenderer.hasDeferredDraw();
      boolean hasBarrier = DefenseBarrierRenderer.hasDeferredDraw();
      boolean hasMirrorRefraction = MirrorRefractionRenderer.hasDeferredDraw();
      boolean hasSpiegelCore = SpiegelCoreRenderer.hasDeferredDraw();
      boolean hasQual = QualBossRenderer.hasDeferredDraw();
      boolean hasExplosionCharge = ExplosionChargeRenderer.hasDeferredDraw();
      boolean hasExplosionMagic = ExplosionMagicRenderer.hasDeferredDraw();
      if (DRAWS.isEmpty() && !hasBarrage && !hasChargeCircle && !hasSealing && !hasPreview && !hasBarrier && !hasMirrorRefraction && !hasSpiegelCore && !hasQual && !hasExplosionCharge && !hasExplosionMagic) {
         return;
      }

      Minecraft mc = Minecraft.getInstance();
      if (mc.level == null) {
         return;
      }

      ShaderInstance previousShader = RenderSystem.getShader();
      float[] color = (float[])RenderSystem.getShaderColor().clone();
      RenderSystem.backupProjectionMatrix();
      Matrix4fStack modelView = RenderSystem.getModelViewStack();
      modelView.pushMatrix();

      int prevReadFbo = GL30.glGetInteger(GL30.GL_READ_FRAMEBUFFER_BINDING);
      int prevDrawFbo = GL30.glGetInteger(GL30.GL_DRAW_FRAMEBUFFER_BINDING);
      boolean prevDepthTest = GL11.glIsEnabled(GL11.GL_DEPTH_TEST);
      boolean prevDepthMask = GL11.glGetBoolean(GL11.GL_DEPTH_WRITEMASK);
      boolean prevCull = GL11.glIsEnabled(GL11.GL_CULL_FACE);
      boolean prevBlend = GL11.glIsEnabled(GL11.GL_BLEND);
      int prevBlendSrcRgb = GL11.glGetInteger(GL14.GL_BLEND_SRC_RGB);
      int prevBlendDstRgb = GL11.glGetInteger(GL14.GL_BLEND_DST_RGB);
      int prevBlendSrcAlpha = GL11.glGetInteger(GL14.GL_BLEND_SRC_ALPHA);
      int prevBlendDstAlpha = GL11.glGetInteger(GL14.GL_BLEND_DST_ALPHA);

      try {
         RenderSystem.enableDepthTest();
         RenderSystem.depthMask(false);
         RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);

         for (ZoltraakRenderPass.Draw draw : DRAWS.values()) {
            if (!draw.entity.isRemoved()) {
               modelView.set(draw.modelView);
               RenderSystem.applyModelViewMatrix();
               RenderSystem.setProjectionMatrix(draw.projection, VertexSorting.DISTANCE_TO_ORIGIN);
               float bloomScale = draw.entity instanceof IZoltraakVisualEntity visual
                  ? getSpellBloomScale(visual)
                  : 1.0F;
               renderIrisScaled(BUFFERS, bloomScale, () -> emitIrisEmissiveProxy(draw.entity, draw.partial, draw.pose, BUFFERS));
            }
         }

         if (hasBarrage) {
            ZoltraakBarrageArrayRenderer.renderIrisPhase1(BUFFERS, modelView);
            BUFFERS.endBatch();
         }
         if (hasChargeCircle) {
            ZoltraakChargeCircleRenderer.renderIrisPhase1(BUFFERS, modelView);
            BUFFERS.endBatch();
         }
         if (hasSealing) {
            QualSealingStoneRenderer.renderIrisPhase1(BUFFERS, modelView);
            BUFFERS.endBatch();
         }
         if (hasPreview) {
            GargantuaPreviewRenderer.renderIrisPhase1(BUFFERS, modelView);
            BUFFERS.endBatch();
         }
         if (hasBarrier) {
            DefenseBarrierRenderer.renderIrisPhase1(BUFFERS, modelView);
            BUFFERS.endBatch();
         }
         if (hasMirrorRefraction) {
            MirrorRefractionRenderer.renderIrisPhase1(BUFFERS, modelView);
            BUFFERS.endBatch();
         }
         if (hasSpiegelCore) {
            SpiegelCoreRenderer.renderIrisPhase1(BUFFERS, modelView);
            BUFFERS.endBatch();
         }
         if (hasQual) {
            QualBossRenderer.renderIrisPhase1(BUFFERS, modelView);
            BUFFERS.endBatch();
         }
         if (hasExplosionCharge) {
            ExplosionChargeRenderer.renderIrisPhase1(BUFFERS, modelView);
            BUFFERS.endBatch();
         }
         if (hasExplosionMagic) {
            ExplosionMagicRenderer.renderIrisPhase1(BUFFERS, modelView);
            BUFFERS.endBatch();
         }
      } finally {
         GlStateManager._glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, prevDrawFbo);
         GlStateManager._glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, prevReadFbo);
         modelView.popMatrix();
         RenderSystem.applyModelViewMatrix();
         RenderSystem.restoreProjectionMatrix();
         RenderSystem.setShaderColor(color[0], color[1], color[2], color[3]);
         RenderSystem.setShader(() -> previousShader);
         if (prevDepthTest) RenderSystem.enableDepthTest(); else RenderSystem.disableDepthTest();
         RenderSystem.depthMask(prevDepthMask);
         if (prevCull) RenderSystem.enableCull(); else RenderSystem.disableCull();
         if (prevBlend) RenderSystem.enableBlend(); else RenderSystem.disableBlend();
         RenderSystem.blendFuncSeparate(prevBlendSrcRgb, prevBlendDstRgb, prevBlendSrcAlpha, prevBlendDstAlpha);
      }
   }

   @SuppressWarnings("unchecked")
   private static <T extends Entity & IZoltraakVisualEntity> void emitIrisEmissiveProxy(
      Entity rawEntity, float partial, PoseStack pose, MultiBufferSource.BufferSource buffers
   ) {
      T entity = (T) rawEntity;
      Minecraft mc = Minecraft.getInstance();
      if (mc.level == null) return;
      Vec3 entPos = entity.getPosition(partial);
      Vec3 origin = entity.visualOrigin(partial);
      Vec3 dir = entity.visualDirection(partial);
      if (dir.lengthSqr() < 1.0E-6) {
         dir = new Vec3(0.0, 0.0, 1.0);
      } else {
         dir = dir.normalize();
      }

      Vec3 u = dir.cross(new Vec3(0.0, 1.0, 0.0));
      u = u.lengthSqr() < 0.01 ? new Vec3(1.0, 0.0, 0.0) : u.normalize();
      Vec3 v = u.cross(dir).normalize();

      ZoltraakRenderer.ChargedBeamAnchor chargedAnchor = ZoltraakRenderer.resolveChargedBeamAnchor(entity, partial, origin, dir, u, v);
      origin = chargedAnchor.origin();
      dir = chargedAnchor.dir();
      u = chargedAnchor.u();
      v = chargedAnchor.v();

      Vec3 relOrigin = origin.subtract(entPos);
      Vec3 camPos = mc.gameRenderer.getMainCamera().getPosition();
      Vec3 camVec = camPos.subtract(origin);
      Vec3 side = dir.cross(camVec);
      side = side.lengthSqr() < 1.0E-5 ? u : side.normalize();

      Vec3 camRight = new Vec3(new Vector3f(1.0F, 0.0F, 0.0F).rotate(mc.getEntityRenderDispatcher().cameraOrientation()));
      Vec3 camUp = new Vec3(new Vector3f(0.0F, 1.0F, 0.0F).rotate(mc.getEntityRenderDispatcher().cameraOrientation()));

      pose.pushPose();
      pose.translate(relOrigin.x, relOrigin.y, relOrigin.z);
      Matrix4f mat = pose.last().pose();

      try {
         if (entity.mode() == ZoltraakMode.LARGE) {
            emitLargeIris(entity, partial, mat, dir, u, v, side, camVec, camRight, camUp, origin, buffers);
         } else if (entity.mode() == ZoltraakMode.RAPID) {
            emitRapidIris(entity, partial, mat, dir, u, v, origin, camPos, camRight, camUp, buffers);
         } else {
            emitSingleOrBlackIris(entity, partial, mc, mat, dir, u, v, side, camRight, camUp, origin, chargedAnchor, buffers);
         }
         ZoltraakRenderTypes.endIrisBatch(buffers, ZoltraakRenderTypes.IRIS_EMISSIVE_QUAD);
      } finally {
         pose.popPose();
      }
   }

   private static <T extends Entity & IZoltraakVisualEntity> void emitSingleOrBlackIris(
      T entity, float partial, Minecraft mc, Matrix4f mat,
      Vec3 dir, Vec3 u, Vec3 v, Vec3 side, Vec3 camRight, Vec3 camUp,
      Vec3 origin, ZoltraakRenderer.ChargedBeamAnchor chargedAnchor, MultiBufferSource.BufferSource buffers
   ) {
      float rawAge = entity.rawAge(partial);
      float chargeTicks = (float) entity.chargeTicks();
      float t = entity.age(partial);
      if (t < 0.0F) return;

      float shot = t - 14.0F;
      boolean first = mc.player != null
         && entity.casterId() == mc.player.getId()
         && mc.getCameraEntity() == mc.player
         && mc.options.getCameraType().isFirstPerson()
         && !CinematicRigController.isPlaying();
      FirstPersonCircleView fpCircle = FirstPersonCircleView.resolve(entity);

      boolean black = entity.black();
      float circleAlpha = SpellMath.animeResidualCircleAlpha(rawAge, shot);
      double radius = (black ? 1.85 : 1.65) * entity.scale() * SpellMath.animeCircleSnapScale(rawAge, chargeTicks);
      Vec3 primaryCenter = dir.scale(0.03);
      Vec3 beamDir = dir;
      Vec3 beamU = u;
      Vec3 beamV = v;
      Vec3 beamSide = side;
      double head = (entity.fired() && shot >= 0.0F) ? chargedAnchor.weldedHead(entity.beamFront(partial)) : 0.0;
      double beamHalfWidthBase = black ? 1.55 : 1.60;
      double fpMuzzleScale = entity.mode() == ZoltraakMode.SINGLE ? fpCircle.irisMuzzleSizeScale() : (first ? 0.56 : 1.0);
      if (first && entity.mode() == ZoltraakMode.SINGLE) {
         Vec3 camLocal = mc.gameRenderer.getMainCamera().getPosition().subtract(origin);
         ZoltraakRenderer.FirstPersonBeamFrame fpFrame = ZoltraakRenderer.resolveFirstPersonBeamFrame(
            entity, partial, shot, origin, dir, u, v, camLocal, camRight, camUp, fpCircle
         );
         primaryCenter = fpFrame.primaryCenter();
         beamDir = fpFrame.beamDir();
         beamU = fpFrame.beamU();
         beamV = fpFrame.beamV();
         if (entity.chargeRatio() < 0.0F) {
            head = fpFrame.beamHead();
         }
         radius *= fpFrame.circleRadiusScale();
         beamHalfWidthBase = fpFrame.beamHalfWidthBase();
         fpMuzzleScale = fpFrame.muzzleSizeScale();
         Vec3 sVec = beamDir.cross(camLocal.subtract(primaryCenter));
         beamSide = sVec.lengthSqr() < 1.0E-4 ? beamU : sVec.normalize();
      }
      float tremor = SpellMath.animeAnticipationTremor(rawAge, chargeTicks);
      Vec3 circleCenter = primaryCenter;
      if (tremor > 0.001F && !fpCircle.reduceVisuals()) {
         double jitU = (Math.sin(rawAge * 29.0) * 0.022 + Math.cos(rawAge * 47.0) * 0.014) * tremor * entity.scale();
         double jitV = (Math.cos(rawAge * 33.0) * 0.022 + Math.sin(rawAge * 53.0) * 0.014) * tremor * entity.scale();
         circleCenter = primaryCenter.add(beamU.scale(jitU)).add(beamV.scale(jitV));
      }
      double snapRot = SpellMath.animeCircleSnapRotation(rawAge) / 0.38;

      // Unified MADHOUSE Iris Phase 1 Bloom Colors: Ice Cyan (#B7EBF9) vs Cold Periwinkle-Indigo & Ice-Cyan (#697BC1/#8072D1/#B7EBF9)
      float cr = black ? 0.620F : 0.718F;
      float cg = black ? 0.780F : 0.922F;
      float cb = black ? 1.000F : 0.976F;

      if (!entity.skipMagicCircle() && circleAlpha > 0.015F) {
         float stageT = ProceduralMagicCircleEmitter.singleStageT(rawAge, chargeTicks, shot);
         ProceduralMagicCircleEmitter.emitIris3DProxy(
            buffers, mat, circleCenter, beamDir, beamU, beamV,
            radius, snapRot, stageT, circleAlpha, black,
            first && entity.mode() == ZoltraakMode.SINGLE, false, false, fpCircle
         );
      }

      float charge = ease(t / 14.0F);
      float widthScale = entity.fired() && shot >= 0.0F ? SpellMath.animeBeamWidthScale(shot) : 0.0F;
      float energy = entity.fired() && shot >= 0.0F ? SpellMath.animeBeamEnergy(shot) : 0.0F;
      float muzzle = shot < 0.0F ? charge * (0.55F + 0.25F * tremor) : Math.max((float) Math.exp(-Math.max(0.0F, shot) * 0.28), energy * 0.85F);

      double beamStartOffset = (first || entity.chargeRatio() >= 0.0F) ? 0.0 : (black ? 0.10 : 0.0);
      boolean hasBeam = entity.fired() && shot >= 0.0F && head > beamStartOffset + 0.08 && energy > 0.01F && widthScale > 0.005F;
      float irisMuzzleScale = entity.mode() == ZoltraakMode.SINGLE ? fpCircle.irisMuzzleAlphaScale() : 1.0F;
      boolean hasMuzzle = muzzle > 0.02F && irisMuzzleScale > 0.005F;
      float impactDt = (entity.chargeRatio() >= 0.0F)
         ? ((t - entity.impactAge()) * entity.beamDurationScale())
         : (t - entity.impactAge());
      float impactDur = entity.impactDuration();
      boolean hasImpact = entity.fired() && entity.impact() && impactDt >= 0.0F && impactDt < impactDur;

      if (!hasBeam && !hasMuzzle && !hasImpact) return;

      VertexConsumer quadVc = buffers.getBuffer(ZoltraakRenderTypes.IRIS_EMISSIVE_QUAD);

      if (hasMuzzle) {
         double mSizeScale = fpMuzzleScale;
         double pinch = shot < 0.0F ? (1.0 - 0.30 * tremor) : 1.0;
         double mSize = (0.55 + charge * 0.85 + (shot >= 0.0F ? 1.35 * Math.exp(-shot * 0.22) : 0.0)) * mSizeScale * entity.scale() * pinch;
         Vec3 focalPos = shot < 0.0F ? circleCenter : primaryCenter;
         float mg = irisFadeGuard(muzzle);
         float ma = Mth.clamp(muzzle * irisMuzzleScale * (black && shot >= 0.0F ? 0.52F : 0.74F), 0.0F, 0.78F);
         if (black) {
            emitFeatheredStarBurst(quadVc, mat, focalPos, camRight, camUp, mSize * 1.25, 0.480F * mg, 0.450F * mg, 0.860F * mg, ma * 0.74F);
            emitFeatheredStarBurst(quadVc, mat, focalPos, camRight, camUp, mSize * 0.52, 0.718F * mg, 0.922F * mg, 0.976F * mg, ma * 0.84F);
         } else {
            emitFeatheredStarBurst(quadVc, mat, focalPos, camRight, camUp, mSize * 0.58, 0.302F * mg, 0.651F * mg, 1.000F * mg, ma * 0.48F);
            emitFeatheredStarBurst(quadVc, mat, focalPos, camRight, camUp, mSize * 0.32, 0.839F * mg, 0.941F * mg, 1.000F * mg, ma * 0.78F);
         }

         // Iris Phase 1 HDR bloom halos on swirling inward mana dust motes during charge-up
         if (shot < 0.0F && irisMuzzleScale > 0.02F && !fpCircle.reduceVisuals()) {
            double spinSign = black ? 1.0 : -1.0;
            for (int k = 0; k < 16; k++) {
               double speed = 0.058 + (k % 5) * 0.014 + tremor * 0.028;
               double p = (rawAge * speed + k * 0.6180339887) % 1.0;
               double inv = 1.0 - p;
               double rMax = (1.55 + (k % 7) * 0.27) * entity.scale();
               double zMax = (((k * 17) % 11) / 10.0 - 0.45) * 1.95 * entity.scale();
               double ang = k * 2.3999632 - spinSign * p * (1.15 + (k % 3) * 0.32);
               Vec3 motePos = circleCenter
                  .add(beamU.scale(Math.cos(ang) * rMax * inv * inv))
                  .add(beamV.scale(Math.sin(ang) * rMax * inv * inv))
                  .add(beamDir.scale(zMax * inv * Math.sqrt(inv)));
               float env = (float) Math.sin(p * Math.PI);
               float moteA = Mth.clamp(env * charge * 0.46F * irisMuzzleScale, 0.0F, 0.54F);
               if (moteA > 0.015F) {
                  emitFeatheredStarBurst(quadVc, mat, motePos, camRight, camUp, (0.14 + (k % 3) * 0.06) * entity.scale(), cr * mg, cg * mg, cb * mg, moteA);
               }
            }
         }
      }

      if (hasBeam) {
         Vec3 beamStart = primaryCenter.add(beamDir.scale(beamStartOffset));
         Vec3 beamEnd = primaryCenter.add(beamDir.scale(head));
         double widthMult = entity.scale() * Math.max(0.18F, widthScale);
         double beamHalfWidth = beamHalfWidthBase * widthMult;
         float eg = irisFadeGuard(energy);
         FirstPersonCircleView beamIrisFp = (first && entity.mode() == ZoltraakMode.SINGLE
               && "STAFF_BEAM".equals(ZoltraakCinematicClientConfig.getFirstPersonBeamStyle()))
            ? FirstPersonCircleView.INACTIVE
            : fpCircle;

         if (black) {
            // Hollow Void Black center (#05030A) flanked by Cold Indigo-Periwinkle (#697BC1/#8072D1) & Luminous Ice-Cyan (#B7EBF9)
            float sheathOuterA = Mth.clamp(energy * 0.82F, 0.0F, 0.90F);
            float sheathInnerA = Mth.clamp(energy * 0.96F, 0.0F, 0.98F);
            float voidCoreA = Mth.clamp(energy * 0.05F, 0.0F, 0.07F);
            double outerCoreRatio = beamIrisFp.reduceVisuals() ? 0.36 : 0.42;
            double outerHaloRatio = beamIrisFp.reduceVisuals() ? 1.65 : (first ? 1.85 : 3.00);
            double innerCoreRatio = beamIrisFp.reduceVisuals() ? 0.32 : 0.38;
            double innerHaloRatio = beamIrisFp.reduceVisuals() ? 1.05 : (first ? 1.35 : 1.72);
            emitTaperedIrisBeamSegment(
               quadVc, mat, beamStart, beamEnd, beamSide, beamIrisFp,
               beamHalfWidth * outerCoreRatio, beamHalfWidth * outerHaloRatio,
               0.020F * eg, 0.012F * eg, 0.039F * eg, voidCoreA,
               0.360F * eg, 0.460F * eg, 0.840F * eg, sheathOuterA
            );
            emitTaperedIrisBeamSegment(
               quadVc, mat, beamStart, beamEnd, beamSide, beamIrisFp,
               beamHalfWidth * innerCoreRatio, beamHalfWidth * innerHaloRatio,
               0.020F * eg, 0.012F * eg, 0.039F * eg, voidCoreA,
               0.680F * eg, 0.880F * eg, 1.000F * eg, sheathInnerA
            );
         } else {
            emitIrisAnimeBeam(quadVc, mat, beamStart, beamEnd, beamSide, beamIrisFp, beamHalfWidth, energy, eg, 0.26, 0.42, 0.72, 0.94F);
         }
      }

      if (hasImpact) {
         float impScale = entity.impactScale();
         float safeImpactDur = Math.max(1.0F, impactDur);
         float fade = 1.0F - ease(impactDt / safeImpactDur);
         float progress = Mth.clamp(impactDt / safeImpactDur, 0.0F, 1.0F);
         float flash = (float) Math.exp(-impactDt * 0.22) * fade;
         float domeBloom = fade * (float) Math.exp(-progress * 2.15);
         if (flash > 0.015F || domeBloom > 0.015F) {
            Vec3 normal = entity.normal().lengthSqr() > 1.0E-4 ? entity.normal().normalize() : new Vec3(0.0, 1.0, 0.0);
            Vec3 center = entity.end().subtract(origin).add(normal.scale(0.06));
            Vec3 iu = normal.cross(new Vec3(1.0, 0.0, 0.0));
            iu = iu.lengthSqr() < 0.01 ? normal.cross(new Vec3(0.0, 0.0, 1.0)).normalize() : iu.normalize();
            Vec3 iv = normal.cross(iu).normalize();

            // A. Ground supersonic crater shockwave ring
            double ringR = (2.4 + Math.pow(progress, 0.52) * 5.6) * impScale;
            if (flash > 0.015F) {
               float fg = irisFadeGuard(flash);
               emitFeatheredRing(
                  quadVc, mat, center, iu, iv,
                  Math.max(0.25, ringR - 1.15 * impScale), ringR, ringR + 1.55 * impScale, 28,
                  cr * fg, cg * fg, cb * fg, Mth.clamp(flash * 0.72F, 0.0F, 0.76F)
               );
            }

            // B. Upright supersonic dome silhouette bloom halo matching ZoltraakImpactFx outerR
            if (domeBloom > 0.018F) {
               float dg = irisFadeGuard(domeBloom);
               double domeR = (2.4 + Math.pow(progress, 0.48) * 9.8) * impScale;
               Vec3 domeHaloCenter = center.add(normal.scale(domeR * 0.16));
               emitFeatheredRing(
                  quadVc, mat, domeHaloCenter, camRight, camUp,
                  Math.max(0.4, domeR - 1.10 * impScale), domeR, domeR + 1.30 * impScale, 28,
                  cr * dg, cg * dg, cb * dg, Mth.clamp(domeBloom * 0.46F, 0.0F, 0.54F)
               );
            }

            // C. Core plasma eruption HDR starburst
            if (flash > 0.02F) {
               float fg = irisFadeGuard(flash);
               Vec3 flashPos = center.add(normal.scale(0.32 * impScale));
               emitFeatheredStarBurst(
                  quadVc, mat, flashPos, camRight, camUp, (3.2 + impactDt * 0.16) * impScale,
                  cr * fg, cg * fg, cb * fg, Mth.clamp(flash * 0.68F, 0.0F, 0.72F)
               );
               emitFeatheredStarBurst(
                  quadVc, mat, flashPos, camRight, camUp, (1.6 + impactDt * 0.07) * impScale,
                  (black ? 0.76F : 0.86F) * fg, (black ? 0.92F : 0.98F) * fg, 1.00F * fg, Mth.clamp(flash * 0.78F, 0.0F, 0.82F)
               );
            }
         }
      }
   }

   private static <T extends Entity & IZoltraakVisualEntity> void emitLargeIris(
      T entity, float partial, Matrix4f mat,
      Vec3 dir, Vec3 u, Vec3 v, Vec3 side, Vec3 camVec, Vec3 camRight, Vec3 camUp,
      Vec3 origin, MultiBufferSource.BufferSource buffers
   ) {
      float t = entity.rawAge(partial);
      float release = t - 20.0F;
      float fade = 1.0F - ease((t - 100.0F) / 26.0F);
      if (t < 0.0F || fade <= 0.01F) return;

      boolean black = entity.black();
      float cr = black ? 0.620F : 0.718F;
      float cg = black ? 0.780F : 0.922F;
      float cb = black ? 1.000F : 0.976F;

      float sealAlpha = Mth.clamp(t / 1.5F, 0.0F, 1.0F) * fade;
      double sealRadius = 9.3 * SpellMath.animeCircleSnapScale(t, 20.0F);
      if (sealAlpha > 0.015F && sealRadius > 0.01) {
         double baseRot = SpellMath.animeCircleSnapRotation(t);
         float sealStageT = ProceduralMagicCircleEmitter.greatStageT(t, release);
         ProceduralMagicCircleEmitter.emitIris3DProxy(
            buffers, mat, dir.scale(-0.08), dir, u, v,
            sealRadius, baseRot, sealStageT, sealAlpha, black,
            false, true, false, FirstPersonCircleView.INACTIVE
         );
      }

      double front = (entity.fired() && release >= 0.0F) ? entity.beamFront(partial) : 0.0;
      double tail = release > 80.0F ? (release - 80.0F) * 2.5 : 0.0;
      float widthScale = (entity.fired() && release >= 0.0F) ? SpellMath.animeGreatBeamWidthScale(release) : 0.0F;
      float bodyFade = (entity.fired() && release >= 0.0F) ? SpellMath.animeGreatBeamEnergy(release) : 0.0F;
      float beamPower = bodyFade * fade;
      float chargePinch = SpellMath.computeGreatZoltraakChargePinch(t);
      float impactTime = entity.largeImpactTime();
      float largeImpactDur = SpellMath.computeGreatZoltraakImpactDuration(impactTime);
      float impactAge = t - impactTime;

      boolean hasCharge = release < 0.0F && chargePinch > 0.01F;
      boolean hasBeam = entity.fired() && release >= 0.0F && widthScale > 0.01F && front > tail + 0.15 && beamPower > 0.01F;
      boolean hasImpact = entity.fired() && entity.impact() && impactTime >= 0.0F && impactAge >= 0.0F && impactAge < largeImpactDur;
      if (!hasCharge && !hasBeam && !hasImpact) return;

      VertexConsumer quadVc = buffers.getBuffer(ZoltraakRenderTypes.IRIS_EMISSIVE_QUAD);

      if (hasCharge) {
         float charge = ease(t / 18.0F);
         float cgGuard = irisFadeGuard(charge);
         double orbR = 1.8 + 4.0 * chargePinch;
         Vec3 focalPos = dir.scale(0.06);
         emitFeatheredStarBurst(
            quadVc, mat, focalPos, camRight, camUp, orbR * 1.45,
            cr * cgGuard, cg * cgGuard, cb * cgGuard, Mth.clamp(charge * 0.56F, 0.0F, 0.64F)
         );
         if (!black) {
            emitFeatheredStarBurst(
               quadVc, mat, focalPos, camRight, camUp, orbR * 0.72,
               0.92F * cgGuard, 0.98F * cgGuard, 1.00F * cgGuard, Mth.clamp(charge * 0.72F, 0.0F, 0.78F)
            );
         }
      }

      if (hasBeam) {
         Vec3 a = dir.scale(tail);
         Vec3 b = dir.scale(front);
         double rimHalfW = 22.5 * widthScale * 0.62;
         float bg = irisFadeGuard(beamPower);
         if (black) {
            float voidCoreA = Mth.clamp(beamPower * 0.06F, 0.0F, 0.09F);
            emitFeatheredBeamSegment(
               quadVc, mat, a, b, side,
               rimHalfW * 0.44, rimHalfW * 1.56,
               0.020F * bg, 0.012F * bg, 0.039F * bg, voidCoreA,
               0.320F * bg, 0.440F * bg, 0.820F * bg, Mth.clamp(beamPower * 0.64F, 0.0F, 0.70F)
            );
            emitFeatheredBeamSegment(
               quadVc, mat, a, b, side,
               rimHalfW * 0.36, rimHalfW * 0.98,
               0.020F * bg, 0.012F * bg, 0.039F * bg, voidCoreA,
               0.680F * bg, 0.880F * bg, 1.000F * bg, Mth.clamp(beamPower * 0.78F, 0.0F, 0.86F)
            );
         } else {
            emitIrisAnimeBeam(quadVc, mat, a, b, side, rimHalfW, beamPower, bg, 0.22, 0.40, 0.72, 0.92F);
         }
      }

      if (hasImpact) {
         float progress = Mth.clamp(impactAge / largeImpactDur, 0.0F, 1.0F);
         float impFade = (1.0F - ease(progress)) * fade;
         float flash = (float) Math.exp(-impactAge * 0.15) * impFade;
         float domeBloom = impFade * (float) Math.exp(-progress * 1.95);
         if (flash > 0.015F || domeBloom > 0.015F) {
            Vec3 center = entity.end().subtract(origin);
            Vec3 normal = entity.normal().lengthSqr() > 1.0E-4 ? entity.normal().normalize() : new Vec3(0.0, 1.0, 0.0);
            Vec3 iu = normal.cross(new Vec3(1.0, 0.0, 0.0));
            iu = iu.lengthSqr() < 0.01 ? normal.cross(new Vec3(0.0, 0.0, 1.0)).normalize() : iu.normalize();
            Vec3 iv = iu.cross(normal).normalize();

            double ringMid = (2.8 + Math.pow(progress, 0.52) * 7.2) * 2.55;
            if (flash > 0.015F) {
               float fg = irisFadeGuard(flash);
               emitFeatheredRing(
                  quadVc, mat, center.add(normal.scale(0.08)), iu, iv,
                  Math.max(0.5, ringMid - 2.8), ringMid, ringMid + 5.2, 28,
                  cr * fg, cg * fg, cb * fg, Mth.clamp(flash * 0.72F, 0.0F, 0.76F)
               );
               emitFeatheredStarBurst(
                  quadVc, mat, center, camRight, camUp, 15.5,
                  cr * fg, cg * fg, cb * fg, Mth.clamp(flash * 0.66F, 0.0F, 0.72F)
               );
               emitFeatheredStarBurst(
                  quadVc, mat, center, camRight, camUp, 8.2,
                  (black ? 0.76F : 0.80F) * fg, (black ? 0.92F : 0.98F) * fg, 1.00F * fg, Mth.clamp(flash * 0.78F, 0.0F, 0.84F)
               );
            }

            // Synchronized upright supersonic dome silhouette HDR halo matching ZoltraakImpactFx outerR
            if (domeBloom > 0.018F) {
               float dg = irisFadeGuard(domeBloom);
               double domeR = (2.4 + Math.pow(progress, 0.48) * 10.0) * 2.55;
               Vec3 domeHaloCenter = center.add(normal.scale(domeR * 0.16));
               emitFeatheredRing(
                  quadVc, mat, domeHaloCenter, camRight, camUp,
                  Math.max(1.0, domeR - 2.4), domeR, domeR + 2.8, 28,
                  cr * dg, cg * dg, cb * dg, Mth.clamp(domeBloom * 0.46F, 0.0F, 0.54F)
               );
            }
         }
      }
   }

   private static <T extends Entity & IZoltraakVisualEntity> void emitRapidIris(
      T entity, float partial, Matrix4f mat,
      Vec3 dir, Vec3 u, Vec3 v, Vec3 origin, Vec3 camPos, Vec3 camRight, Vec3 camUp,
      MultiBufferSource.BufferSource buffers
   ) {
      float raw = entity.rawAge(partial);
      if (raw < 0.0F) return;

      boolean black = entity.black();
      float cr = black ? 0.620F : 0.718F;
      float cg = black ? 0.780F : 0.922F;
      float cb = black ? 1.000F : 0.976F;

      if (!(entity instanceof ZoltraakBarrageProjectileEntity)) {
         float circle = Mth.clamp(raw / 4.0F, 0.0F, 1.0F) * (1.0F - Mth.clamp((raw - 13.0F) / 10.0F, 0.0F, 1.0F));
         float circleAlpha = circle * (black ? 0.95F : 0.85F);
         if (circleAlpha > 0.015F) {
            double sealRadius = 1.15 * (0.3 + 0.7 * Mth.clamp(raw / 9.0F, 0.0F, 1.0F));
            float stageT = ProceduralMagicCircleEmitter.rapidStageT(raw);
            double rot = black ? -raw * 0.06 : raw * 0.06;
            emitRapidIrisUnifiedSeal(buffers, mat, dir.scale(-0.04), u, v, sealRadius, rot, stageT, circleAlpha, black);
         }
      }

      boolean impacted = entity.impact();
      float impactDt = impacted ? Math.max(0.0F, raw - entity.impactAge()) : -1.0F;
      float entityGuidedFade = entity.guidedFade(partial);
      float visualFade = SpellMath.computeBarrageVisualFade(impacted, impactDt, entityGuidedFade);
      boolean hasMicroImpact = impacted && impactDt >= 0.0F && impactDt < SpellMath.BARRAGE_MICRO_IMPACT_DURATION && entityGuidedFade > 0.015F;
      List<Vec3> path = entity.guidedPath(partial);
      if ((visualFade <= 0.015F && !hasMicroImpact) || path == null || path.size() < 2) return;

      int n = path.size();
      Vec3[] rawPoints = new Vec3[n];
      float[] cumDist = new float[n];
      for (int i = 0; i < n; i++) {
         rawPoints[i] = path.get(i).subtract(origin);
         if (i > 0) {
            cumDist[i] = cumDist[i - 1] + (float) rawPoints[i].distanceTo(rawPoints[i - 1]);
         }
      }

      float totalPathLen = cumDist[n - 1];
      if (totalPathLen <= 0.001F) return;

      VertexConsumer quadVc = buffers.getBuffer(ZoltraakRenderTypes.IRIS_EMISSIVE_QUAD);

      if (visualFade > 0.015F) {
         float targetNeedleLen = SpellMath.BARRAGE_LANCE_LENGTH * (entity.scale() / 0.6F);
         if (impacted) {
            float collapse = Mth.clamp(1.0F - (impactDt / SpellMath.BARRAGE_IMPACT_VISUAL_TICKS) * 0.82F, 0.18F, 1.0F);
            targetNeedleLen = Math.max(0.85F, targetNeedleLen * collapse);
         }

         float effectiveNeedleLen = Math.min(totalPathLen, targetNeedleLen);
         float startDist = Math.max(0.0F, totalPathLen - effectiveNeedleLen);

         List<Vec3> needlePts = new ArrayList<>();
         List<Float> needleDistances = new ArrayList<>();
         int startIdx = 0;
         while (startIdx < n - 1 && cumDist[startIdx + 1] <= startDist) {
            startIdx++;
         }
         if (startIdx < n - 1 && cumDist[startIdx + 1] > startDist) {
            float segLen = cumDist[startIdx + 1] - cumDist[startIdx];
            float frac = segLen > 0.0001F ? (startDist - cumDist[startIdx]) / segLen : 0.0F;
            needlePts.add(rawPoints[startIdx].lerp(rawPoints[startIdx + 1], frac));
            needleDistances.add(0.0F);
         } else {
            needlePts.add(rawPoints[0]);
            needleDistances.add(0.0F);
         }
         for (int i = startIdx + 1; i < n; i++) {
            needlePts.add(rawPoints[i]);
            needleDistances.add(cumDist[i] - startDist);
         }

         if (needlePts.size() >= 2) {
            Vec3[] rawArr = needlePts.toArray(new Vec3[0]);
            float[] rawDists = new float[needlePts.size()];
            for (int i = 0; i < rawArr.length; i++) rawDists[i] = needleDistances.get(i);
            float actualNeedleLen = Math.max(0.001F, rawDists[rawArr.length - 1]);

            int samples = 10;
            Vec3[] pts = new Vec3[samples];
            for (int s = 0; s < samples; s++) {
               pts[s] = samplePathAtDistance(rawArr, rawDists, (actualNeedleLen * s) / (float) (samples - 1));
            }

            Vec3 relCam = camPos.subtract(origin);
            float launchSmear = 1.0F + 0.30F * (float) Math.exp(-raw * 2.6F);
            float decayPinch = impacted
               ? (float) Math.exp(-impactDt * 0.55F)
               : (float) Math.sqrt(visualFade);
            double baseWidth = (black ? 0.165 : 0.145) * launchSmear * Mth.clamp(decayPinch, 0.14F, 1.0F) * (entity.scale() / 0.6F);
            float rg = irisFadeGuard(visualFade);
            float coreA = Mth.clamp(visualFade * 0.78F, 0.0F, 0.84F);
            float haloA = Mth.clamp(visualFade * 0.50F, 0.0F, 0.56F);

            Vec3[] sideUnits = new Vec3[samples];
            for (int i = 0; i < samples; i++) {
               Vec3 tangent;
               if (i == 0) {
                  tangent = pts[1].subtract(pts[0]);
               } else if (i == samples - 1) {
                  tangent = pts[samples - 1].subtract(pts[samples - 2]);
               } else {
                  tangent = pts[i + 1].subtract(pts[i - 1]);
               }
               tangent = tangent.lengthSqr() < 1.0E-5 ? dir : tangent.normalize();
               Vec3 side = tangent.cross(relCam.subtract(pts[i]));
               side = side.lengthSqr() < 1.0E-5 ? u : side.normalize();
               if (i > 0 && side.dot(sideUnits[i - 1]) < 0.0) {
                  side = side.scale(-1.0);
               }
               sideUnits[i] = side;
            }

            for (int i = 0; i < samples - 1; i++) {
               if (pts[i + 1].subtract(pts[i]).lengthSqr() < 1.0E-6) continue;
               if (black) {
                  // Unified MADHOUSE Corrupted Reversed Border: Void Black Core (#05030A) + Cold Indigo-Periwinkle (#4D62D6) & Ice-Cyan (#ADECFC)
                  emitMiteredFeatheredBeamSegment(
                     quadVc, mat, pts[i], pts[i + 1], sideUnits[i], sideUnits[i + 1],
                     baseWidth * 0.48, baseWidth * 2.45,
                     0.020F * rg, 0.012F * rg, 0.039F * rg, coreA * 0.06F,
                     0.380F * rg, 0.460F * rg, 0.840F * rg, haloA * 0.96F
                  );
                  emitMiteredFeatheredBeamSegment(
                     quadVc, mat, pts[i], pts[i + 1], sideUnits[i], sideUnits[i + 1],
                     baseWidth * 0.44, baseWidth * 1.48,
                     0.020F * rg, 0.012F * rg, 0.039F * rg, coreA * 0.05F,
                     0.678F * rg, 0.925F * rg, 0.990F * rg, haloA * 1.08F
                  );
               } else {
                  // Unified MADHOUSE Human: Pure White Core (#FFFFFF) + Ice-Cyan (#B7EBF9) + Royal Periwinkle-Cobalt (#4762C9 -> #26368B)
                  emitMiteredFeatheredBeamSegment(
                     quadVc, mat, pts[i], pts[i + 1], sideUnits[i], sideUnits[i + 1],
                     0.0, baseWidth * 2.55,
                     0.278F * rg, 0.384F * rg, 0.788F * rg, haloA * 0.78F,
                     0.149F * rg, 0.212F * rg, 0.545F * rg, 0.0F
                  );
                  emitMiteredFeatheredBeamSegment(
                     quadVc, mat, pts[i], pts[i + 1], sideUnits[i], sideUnits[i + 1],
                     baseWidth * 0.56, baseWidth * 1.50,
                     1.000F * rg, 1.000F * rg, 1.000F * rg, coreA,
                     0.718F * rg, 0.922F * rg, 0.976F * rg, haloA * 0.95F
                  );
               }
            }
         }
      }

      if (hasMicroImpact) {
         float flash = (float) Math.exp(-impactDt * 0.58) * (1.0F - impactDt / SpellMath.BARRAGE_MICRO_IMPACT_DURATION) * entityGuidedFade;
         if (flash > 0.02F) {
            Vec3 endRel = entity.end().subtract(origin);
            float fg = irisFadeGuard(flash);
            emitFeatheredStarBurst(
               quadVc, mat, endRel, camRight, camUp, 0.95 * entity.scale(),
               cr * fg, cg * fg, cb * fg, Mth.clamp(flash * 0.68F, 0.0F, 0.72F)
            );
         }
      }
   }

   private static void emitRapidIrisUnifiedSeal(
      MultiBufferSource.BufferSource buffers, Matrix4f mat, Vec3 center, Vec3 u, Vec3 v,
      double radius, double rot, float stageT, float alpha, boolean black
   ) {
      if (alpha <= 0.015F || radius <= 0.01) {
         return;
      }
      float safeStage = Mth.clamp(stageT, 0.0F, 1.0F);
      float flashNorm = Mth.clamp(safeStage / 0.24F, 0.0F, 2.0F);
      float spawnFlashBoost = 1.0F + 0.75F * (float) Math.exp(-(flashNorm * flashNorm));
      float guard = irisFadeGuard(alpha);

      float cr = (black ? 0.660F : 0.718F) * guard;
      float cg = (black ? 0.860F : 0.922F) * guard;
      float cb = (black ? 1.000F : 0.976F) * guard;
      float haloR = (black ? 0.460F : 0.302F) * guard;
      float haloG = (black ? 0.480F : 0.651F) * guard;
      float haloB = (black ? 0.860F : 1.000F) * guard;

      VertexConsumer quadVc = buffers.getBuffer(ZoltraakRenderTypes.IRIS_EMISSIVE_QUAD);

      // Single unified plane matching RapidZoltraakRenderer's emitUnified (zero Z-parallax, 1.0x spin)
      float ringReveal = ease((safeStage - 0.08F) / 0.38F);
      float outerA = Mth.clamp(alpha * 0.42F * ringReveal * spawnFlashBoost, 0.0F, 0.62F);
      if (outerA > 0.006F) {
         emitFeatheredRing(
            quadVc, mat, center, u, v,
            radius * 0.82, radius * 0.92, radius * 1.06, 28,
            haloR, haloG, haloB, outerA
         );
      }

      float hubA = Mth.clamp(alpha * 0.54F * ease(safeStage / 0.12F) * spawnFlashBoost, 0.0F, 0.72F);
      if (hubA > 0.008F) {
         emitFeatheredStarBurst(
            quadVc, mat, center, u, v, radius * (0.24 + 0.16 * (spawnFlashBoost - 1.0)),
            cr, cg, cb, hubA
         );
      }

      float medReveal = ease((safeStage - 0.04F) / 0.20F);
      float medA = Mth.clamp(alpha * 0.34F * medReveal, 0.0F, 0.44F);
      if (medA > 0.008F) {
         double cosR = Math.cos(rot);
         double sinR = Math.sin(rot);
         Vec3 ruUnit = u.scale(cosR).add(v.scale(sinR));
         Vec3 rvUnit = v.scale(cosR).subtract(u.scale(sinR));
         double orbitR = radius * 0.505;
         double nodeSize = radius * 0.18;
         for (int i = 0; i < 6; i++) {
            double ang = i * (Math.PI / 3.0);
            Vec3 nodePos = center.add(ruUnit.scale(Math.cos(ang) * orbitR)).add(rvUnit.scale(Math.sin(ang) * orbitR));
            emitFeatheredStarBurst(
               quadVc, mat, nodePos, ruUnit, rvUnit, nodeSize,
               cr, cg, cb, medA
            );
         }
      }

      float frontReveal = ease((safeStage - 0.08F) / 0.20F);
      float recoil = (float) Math.sin(Mth.clamp((safeStage - 0.75F) / 0.11F, 0.0F, 1.0F) * Math.PI);
      float frontA = Mth.clamp(alpha * (0.28F * frontReveal + 0.38F * recoil), 0.0F, 0.56F);
      if (frontA > 0.008F) {
         emitFeatheredRing(
            quadVc, mat, center, u, v,
            radius * 0.62, radius * 0.72, radius * 0.84, 24,
            cr, cg, cb, frontA
         );
      }
   }

   private static Vec3 samplePathAtDistance(Vec3[] points, float[] cumDist, float targetDist) {
      int n = points.length;
      if (targetDist <= cumDist[0]) return points[0];
      if (targetDist >= cumDist[n - 1]) return points[n - 1];
      for (int i = 0; i < n - 1; i++) {
         if (cumDist[i + 1] >= targetDist) {
            float seg = cumDist[i + 1] - cumDist[i];
            float f = seg > 0.0001F ? (targetDist - cumDist[i]) / seg : 0.0F;
            return points[i].lerp(points[i + 1], Mth.clamp(f, 0.0F, 1.0F));
         }
      }
      return points[n - 1];
   }

   private static float ease(double a) {
      float x = Mth.clamp((float) a, 0.0F, 1.0F);
      return x * x * (3.0F - 2.0F * x);
   }

   public static void emitTexturedDisc(VertexConsumer vc, Matrix4f mat, Vec3 center, Vec3 uAxis, Vec3 vAxis, float r, float g, float b, float a) {
      Vec3 n = uAxis.cross(vAxis);
      if (n.lengthSqr() < 1.0E-8) {
         n = new Vec3(0.0, 1.0, 0.0);
      } else {
         n = n.normalize();
      }
      float nx = (float) n.x;
      float ny = (float) n.y;
      float nz = (float) n.z;
      addProxyVertex(vc, mat, center.subtract(uAxis).subtract(vAxis), 0.0F, 1.0F, r, g, b, a, nx, ny, nz);
      addProxyVertex(vc, mat, center.add(uAxis).subtract(vAxis), 1.0F, 1.0F, r, g, b, a, nx, ny, nz);
      addProxyVertex(vc, mat, center.add(uAxis).add(vAxis), 1.0F, 0.0F, r, g, b, a, nx, ny, nz);
      addProxyVertex(vc, mat, center.subtract(uAxis).add(vAxis), 0.0F, 0.0F, r, g, b, a, nx, ny, nz);
   }

   /** Emits a smooth 2-pass anime beam proxy (soft royal-indigo tent glow + tight white-hot core) without flat rectangular cutoffs. */
   private static void emitIrisAnimeBeam(
      VertexConsumer quadVc, Matrix4f mat, Vec3 a, Vec3 b, Vec3 side,
      double halfWidth, float power, float guard,
      double coreRatio, double innerHaloRatio, double outerTentRatio, float intensityScale
   ) {
      emitIrisAnimeBeam(quadVc, mat, a, b, side, FirstPersonCircleView.INACTIVE, halfWidth, power, guard, coreRatio, innerHaloRatio, outerTentRatio, intensityScale);
   }

   private static void emitIrisAnimeBeam(
      VertexConsumer quadVc, Matrix4f mat, Vec3 a, Vec3 b, Vec3 side, FirstPersonCircleView fpCircle,
      double halfWidth, float power, float guard,
      double coreRatio, double innerHaloRatio, double outerTentRatio, float intensityScale
   ) {
      // Luminous Iris Phase 1 HDR Emissive Proxy so shaderpacks (Complementary/BSL/Photon/Solas) trigger
      // genuine bloom & water reflections without washing out Phase 2's deep royal-indigo core color
      float outerTentA = Mth.clamp(power * 0.62F * intensityScale, 0.0F, 0.72F);
      float coreA = Mth.clamp(power * 0.96F * intensityScale, 0.0F, 0.98F);
      float innerHaloA = Mth.clamp(power * 0.74F * intensityScale, 0.0F, 0.82F);

      emitTaperedIrisBeamSegment(
         quadVc, mat, a, b, side, fpCircle,
         0.0, halfWidth * outerTentRatio * 1.18,
         0.380F * guard, 0.560F * guard, 1.000F * guard, outerTentA,
         0.240F * guard, 0.360F * guard, 0.880F * guard, 0.0F
      );
      emitTaperedIrisBeamSegment(
         quadVc, mat, a, b, side, fpCircle,
         halfWidth * coreRatio, halfWidth * innerHaloRatio * 1.12,
         1.000F * guard, 1.000F * guard, 1.000F * guard, coreA,
         0.620F * guard, 0.840F * guard, 1.000F * guard, innerHaloA
      );
   }

   /** Tapers the launch section near the first-person magic circle so Iris bloom leaves the crosshair clear while keeping full bloom downrange. */
   private static void emitTaperedIrisBeamSegment(
      VertexConsumer vc, Matrix4f mat, Vec3 a, Vec3 b, Vec3 sideUnit, FirstPersonCircleView fpCircle,
      double coreHalfWidth, double haloHalfWidth,
      float coreR, float coreG, float coreB, float coreA,
      float haloR, float haloG, float haloB, float haloA
   ) {
      if (!fpCircle.reduceVisuals()) {
         emitFeatheredBeamSegment(vc, mat, a, b, sideUnit, coreHalfWidth, haloHalfWidth, coreR, coreG, coreB, coreA, haloR, haloG, haloB, haloA);
         return;
      }
      Vec3 delta = b.subtract(a);
      double span = delta.length();
      if (span <= 0.30) {
         float s = fpCircle.irisBeamStartAlphaScale();
         double ws = fpCircle.irisBeamStartWidthScale();
         emitFeatheredBeamSegment(vc, mat, a, b, sideUnit, coreHalfWidth * ws, haloHalfWidth * ws, coreR, coreG, coreB, coreA * s, haloR, haloG, haloB, haloA * s);
         return;
      }

      double taperLen = Math.min(1.45, span * 0.45);
      Vec3 beamDir = delta.scale(1.0 / span);
      Vec3 pMid = a.add(beamDir.scale(taperLen * 0.45));
      Vec3 pFull = a.add(beamDir.scale(taperLen));

      float a0 = fpCircle.irisBeamStartAlphaScale();
      double w0 = fpCircle.irisBeamStartWidthScale();
      float a1 = 0.56F;
      double w1 = 0.78;

      emitFeatheredBeamSegment(
         vc, mat, a, pMid, sideUnit,
         coreHalfWidth * w0, haloHalfWidth * w0, coreHalfWidth * w1, haloHalfWidth * w1,
         coreR, coreG, coreB, coreA * a0, haloR, haloG, haloB, haloA * a0,
         coreR, coreG, coreB, coreA * a1, haloR, haloG, haloB, haloA * a1
      );
      emitFeatheredBeamSegment(
         vc, mat, pMid, pFull, sideUnit,
         coreHalfWidth * w1, haloHalfWidth * w1, coreHalfWidth, haloHalfWidth,
         coreR, coreG, coreB, coreA * a1, haloR, haloG, haloB, haloA * a1,
         coreR, coreG, coreB, coreA, haloR, haloG, haloB, haloA
      );
      if (span - taperLen > 0.04) {
         emitFeatheredBeamSegment(vc, mat, pFull, b, sideUnit, coreHalfWidth, haloHalfWidth, coreR, coreG, coreB, coreA, haloR, haloG, haloB, haloA);
      }
   }

   public static void emitFeatheredBeamSegment(
      VertexConsumer vc, Matrix4f mat, Vec3 a, Vec3 b, Vec3 sideUnit,
      double coreHalfWidth, double haloHalfWidth,
      float coreR, float coreG, float coreB, float coreA,
      float haloR, float haloG, float haloB, float haloA
   ) {
      emitFeatheredBeamSegment(
         vc, mat, a.x, a.y, a.z, b.x, b.y, b.z, sideUnit.x, sideUnit.y, sideUnit.z,
         coreHalfWidth, haloHalfWidth, coreHalfWidth, haloHalfWidth,
         coreR, coreG, coreB, coreA, haloR, haloG, haloB, haloA,
         coreR, coreG, coreB, coreA, haloR, haloG, haloB, haloA
      );
   }

   public static void emitFeatheredBeamSegment(
      VertexConsumer vc, Matrix4f mat,
      double ax, double ay, double az,
      double bx, double by, double bz,
      double sx, double sy, double sz,
      double coreHalfWidth, double haloHalfWidth,
      float coreR, float coreG, float coreB, float coreA,
      float haloR, float haloG, float haloB, float haloA
   ) {
      emitFeatheredBeamSegment(
         vc, mat, ax, ay, az, bx, by, bz, sx, sy, sz,
         coreHalfWidth, haloHalfWidth, coreHalfWidth, haloHalfWidth,
         coreR, coreG, coreB, coreA, haloR, haloG, haloB, haloA,
         coreR, coreG, coreB, coreA, haloR, haloG, haloB, haloA
      );
   }

   /** Emits a symmetric streak or ray whose width and alpha taper smoothly to 0 at both endpoints. */
   public static void emitFeatheredLensStreak(
      VertexConsumer vc, Matrix4f mat, Vec3 center, Vec3 axisDir, Vec3 perpDir,
      double halfLen, double coreHalfWidth, double haloHalfWidth,
      float coreR, float coreG, float coreB, float coreA,
      float haloR, float haloG, float haloB, float haloA
   ) {
      if (halfLen <= 1.0E-4 || haloHalfWidth <= 1.0E-4 || coreA <= 0.002F) {
         return;
      }
      Vec3 innerLeft = center.subtract(axisDir.scale(halfLen * 0.25));
      Vec3 innerRight = center.add(axisDir.scale(halfLen * 0.25));
      Vec3 outerLeft = center.subtract(axisDir.scale(halfLen));
      Vec3 outerRight = center.add(axisDir.scale(halfLen));

      emitFeatheredBeamSegment(
         vc, mat, innerLeft, innerRight, perpDir,
         coreHalfWidth, haloHalfWidth, coreHalfWidth, haloHalfWidth,
         coreR, coreG, coreB, coreA, haloR, haloG, haloB, haloA,
         coreR, coreG, coreB, coreA, haloR, haloG, haloB, haloA
      );
      emitFeatheredBeamSegment(
         vc, mat, outerLeft, innerLeft, perpDir,
         0.0, haloHalfWidth * 0.18, coreHalfWidth, haloHalfWidth,
         0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F,
         coreR, coreG, coreB, coreA, haloR, haloG, haloB, haloA
      );
      emitFeatheredBeamSegment(
         vc, mat, innerRight, outerRight, perpDir,
         coreHalfWidth, haloHalfWidth, 0.0, haloHalfWidth * 0.18,
         coreR, coreG, coreB, coreA, haloR, haloG, haloB, haloA,
         0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F
      );
   }

   private static void emitFeatheredBeamSegment(
      VertexConsumer vc, Matrix4f mat, Vec3 a, Vec3 b, Vec3 sideUnit,
      double coreHalfWidthA, double haloHalfWidthA, double coreHalfWidthB, double haloHalfWidthB,
      float coreRA, float coreGA, float coreBA, float coreAA,
      float haloRA, float haloGA, float haloBA, float haloAA,
      float coreRB, float coreGB, float coreBB, float coreAB,
      float haloRB, float haloGB, float haloBB, float haloAB
   ) {
      emitFeatheredBeamSegment(
         vc, mat, a.x, a.y, a.z, b.x, b.y, b.z, sideUnit.x, sideUnit.y, sideUnit.z,
         coreHalfWidthA, haloHalfWidthA, coreHalfWidthB, haloHalfWidthB,
         coreRA, coreGA, coreBA, coreAA, haloRA, haloGA, haloBA, haloAA,
         coreRB, coreGB, coreBB, coreAB, haloRB, haloGB, haloBB, haloAB
      );
   }

   private static void emitFeatheredBeamSegment(
      VertexConsumer vc, Matrix4f mat,
      double ax, double ay, double az,
      double bx, double by, double bz,
      double sx, double sy, double sz,
      double coreHalfWidthA, double haloHalfWidthA, double coreHalfWidthB, double haloHalfWidthB,
      float coreRA, float coreGA, float coreBA, float coreAA,
      float haloRA, float haloGA, float haloBA, float haloAA,
      float coreRB, float coreGB, float coreBB, float coreAB,
      float haloRB, float haloGB, float haloBB, float haloAB
   ) {
      double hsaX = sx * haloHalfWidthA, hsaY = sy * haloHalfWidthA, hsaZ = sz * haloHalfWidthA;
      double hsbX = sx * haloHalfWidthB, hsbY = sy * haloHalfWidthB, hsbZ = sz * haloHalfWidthB;
      if (Math.max(coreHalfWidthA, coreHalfWidthB) > 1.0E-5 && Math.min(haloHalfWidthA - coreHalfWidthA, haloHalfWidthB - coreHalfWidthB) > 1.0E-5) {
         double csaX = sx * coreHalfWidthA, csaY = sy * coreHalfWidthA, csaZ = sz * coreHalfWidthA;
         double csbX = sx * coreHalfWidthB, csbY = sy * coreHalfWidthB, csbZ = sz * coreHalfWidthB;
         // Left outer feather (-halo -> -core)
         addColorVertex(vc, mat, ax - hsaX, ay - hsaY, az - hsaZ, 0.0F, 0.0F, 0.0F, 0.0F);
         addColorVertex(vc, mat, ax - csaX, ay - csaY, az - csaZ, haloRA, haloGA, haloBA, haloAA);
         addColorVertex(vc, mat, bx - csbX, by - csbY, bz - csbZ, haloRB, haloGB, haloBB, haloAB);
         addColorVertex(vc, mat, bx - hsbX, by - hsbY, bz - hsbZ, 0.0F, 0.0F, 0.0F, 0.0F);
         // Core ribbon (-core -> +core)
         addColorVertex(vc, mat, ax - csaX, ay - csaY, az - csaZ, coreRA, coreGA, coreBA, coreAA);
         addColorVertex(vc, mat, ax + csaX, ay + csaY, az + csaZ, coreRA, coreGA, coreBA, coreAA);
         addColorVertex(vc, mat, bx + csbX, by + csbY, bz + csbZ, coreRB, coreGB, coreBB, coreAB);
         addColorVertex(vc, mat, bx - csbX, by - csbY, bz - csbZ, coreRB, coreGB, coreBB, coreAB);
         // Right outer feather (+core -> +halo)
         addColorVertex(vc, mat, ax + csaX, ay + csaY, az + csaZ, haloRA, haloGA, haloBA, haloAA);
         addColorVertex(vc, mat, ax + hsaX, ay + hsaY, az + hsaZ, 0.0F, 0.0F, 0.0F, 0.0F);
         addColorVertex(vc, mat, bx + hsbX, by + hsbY, bz + hsbZ, 0.0F, 0.0F, 0.0F, 0.0F);
         addColorVertex(vc, mat, bx + csbX, by + csbY, bz + csbZ, haloRB, haloGB, haloBB, haloAB);
      } else {
         // 2-strip tent fade (-halo -> spine -> +halo) for crisp hairlines/seams
         addColorVertex(vc, mat, ax - hsaX, ay - hsaY, az - hsaZ, 0.0F, 0.0F, 0.0F, 0.0F);
         addColorVertex(vc, mat, ax, ay, az, coreRA, coreGA, coreBA, coreAA);
         addColorVertex(vc, mat, bx, by, bz, coreRB, coreGB, coreBB, coreAB);
         addColorVertex(vc, mat, bx - hsbX, by - hsbY, bz - hsbZ, 0.0F, 0.0F, 0.0F, 0.0F);

         addColorVertex(vc, mat, ax, ay, az, coreRA, coreGA, coreBA, coreAA);
         addColorVertex(vc, mat, ax + hsaX, ay + hsaY, az + hsaZ, 0.0F, 0.0F, 0.0F, 0.0F);
         addColorVertex(vc, mat, bx + hsbX, by + hsbY, bz + hsbZ, 0.0F, 0.0F, 0.0F, 0.0F);
         addColorVertex(vc, mat, bx, by, bz, coreRB, coreGB, coreBB, coreAB);
      }
   }

   private static void emitMiteredFeatheredBeamSegment(
      VertexConsumer vc, Matrix4f mat, Vec3 a, Vec3 b, Vec3 sideUnitA, Vec3 sideUnitB,
      double coreHalfWidth, double haloHalfWidth,
      float coreR, float coreG, float coreB, float coreA,
      float haloR, float haloG, float haloB, float haloA
   ) {
      double hsaX = sideUnitA.x * haloHalfWidth, hsaY = sideUnitA.y * haloHalfWidth, hsaZ = sideUnitA.z * haloHalfWidth;
      double hsbX = sideUnitB.x * haloHalfWidth, hsbY = sideUnitB.y * haloHalfWidth, hsbZ = sideUnitB.z * haloHalfWidth;
      if (coreHalfWidth > 1.0E-5 && (haloHalfWidth - coreHalfWidth) > 1.0E-5) {
         double csaX = sideUnitA.x * coreHalfWidth, csaY = sideUnitA.y * coreHalfWidth, csaZ = sideUnitA.z * coreHalfWidth;
         double csbX = sideUnitB.x * coreHalfWidth, csbY = sideUnitB.y * coreHalfWidth, csbZ = sideUnitB.z * coreHalfWidth;
         // Left outer feather (-halo -> -core)
         addColorVertex(vc, mat, a.x - hsaX, a.y - hsaY, a.z - hsaZ, 0.0F, 0.0F, 0.0F, 0.0F);
         addColorVertex(vc, mat, a.x - csaX, a.y - csaY, a.z - csaZ, haloR, haloG, haloB, haloA);
         addColorVertex(vc, mat, b.x - csbX, b.y - csbY, b.z - csbZ, haloR, haloG, haloB, haloA);
         addColorVertex(vc, mat, b.x - hsbX, b.y - hsbY, b.z - hsbZ, 0.0F, 0.0F, 0.0F, 0.0F);
         // Core ribbon (-core -> +core)
         addColorVertex(vc, mat, a.x - csaX, a.y - csaY, a.z - csaZ, coreR, coreG, coreB, coreA);
         addColorVertex(vc, mat, a.x + csaX, a.y + csaY, a.z + csaZ, coreR, coreG, coreB, coreA);
         addColorVertex(vc, mat, b.x + csbX, b.y + csbY, b.z + csbZ, coreR, coreG, coreB, coreA);
         addColorVertex(vc, mat, b.x - csbX, b.y - csbY, b.z - csbZ, coreR, coreG, coreB, coreA);
         // Right outer feather (+core -> +halo)
         addColorVertex(vc, mat, a.x + csaX, a.y + csaY, a.z + csaZ, haloR, haloG, haloB, haloA);
         addColorVertex(vc, mat, a.x + hsaX, a.y + hsaY, a.z + hsaZ, 0.0F, 0.0F, 0.0F, 0.0F);
         addColorVertex(vc, mat, b.x + hsbX, b.y + hsbY, b.z + hsbZ, 0.0F, 0.0F, 0.0F, 0.0F);
         addColorVertex(vc, mat, b.x + csbX, b.y + csbY, b.z + csbZ, haloR, haloG, haloB, haloA);
      } else {
         addColorVertex(vc, mat, a.x - hsaX, a.y - hsaY, a.z - hsaZ, 0.0F, 0.0F, 0.0F, 0.0F);
         addColorVertex(vc, mat, a.x, a.y, a.z, coreR, coreG, coreB, coreA);
         addColorVertex(vc, mat, b.x, b.y, b.z, coreR, coreG, coreB, coreA);
         addColorVertex(vc, mat, b.x - hsbX, b.y - hsbY, b.z - hsbZ, 0.0F, 0.0F, 0.0F, 0.0F);

         addColorVertex(vc, mat, a.x, a.y, a.z, coreR, coreG, coreB, coreA);
         addColorVertex(vc, mat, a.x + hsaX, a.y + hsaY, a.z + hsaZ, 0.0F, 0.0F, 0.0F, 0.0F);
         addColorVertex(vc, mat, b.x + hsbX, b.y + hsbY, b.z + hsbZ, 0.0F, 0.0F, 0.0F, 0.0F);
         addColorVertex(vc, mat, b.x, b.y, b.z, coreR, coreG, coreB, coreA);
      }
   }

   private static final double[] RING28_COS = buildCircleCos(28);
   private static final double[] RING28_SIN = buildCircleSin(28);
   private static final double[] RING24_COS = buildCircleCos(24);
   private static final double[] RING24_SIN = buildCircleSin(24);
   private static final double[] RING20_COS = buildCircleCos(20);
   private static final double[] RING20_SIN = buildCircleSin(20);
   private static final double[] RING16_COS = buildCircleCos(16);
   private static final double[] RING16_SIN = buildCircleSin(16);
   private static final double[] STAR12_COS = buildCircleCos(12);
   private static final double[] STAR12_SIN = buildCircleSin(12);
   private static final double[] STAR8_COS = buildCircleCos(8);
   private static final double[] STAR8_SIN = buildCircleSin(8);
   private static final double[] STAR6_COS = buildCircleCos(6);
   private static final double[] STAR6_SIN = buildCircleSin(6);

   private static double[] buildCircleCos(int n) {
      double[] arr = new double[n + 1];
      for (int i = 0; i <= n; i++) {
         arr[i] = Math.cos((i * Math.PI * 2.0) / n);
      }
      return arr;
   }

   private static double[] buildCircleSin(int n) {
      double[] arr = new double[n + 1];
      for (int i = 0; i <= n; i++) {
         arr[i] = Math.sin((i * Math.PI * 2.0) / n);
      }
      return arr;
   }

   public static void emitFeatheredRing(
      VertexConsumer vc, Matrix4f mat, Vec3 center, Vec3 uAxis, Vec3 vAxis,
      double innerR, double midR, double outerR, int segments,
      float r, float g, float b, float a
   ) {
      boolean hasInner = midR > innerR + 1.0E-4;
      boolean hasOuter = outerR > midR + 1.0E-4;
      if (!hasInner && !hasOuter || segments <= 0) {
         return;
      }
      double[] cosLut = null;
      double[] sinLut = null;
      if (segments == 28) { cosLut = RING28_COS; sinLut = RING28_SIN; }
      else if (segments == 24) { cosLut = RING24_COS; sinLut = RING24_SIN; }
      else if (segments == 20) { cosLut = RING20_COS; sinLut = RING20_SIN; }
      else if (segments == 16) { cosLut = RING16_COS; sinLut = RING16_SIN; }

      double cx = center.x, cy = center.y, cz = center.z;
      double ux = uAxis.x, uy = uAxis.y, uz = uAxis.z;
      double vx = vAxis.x, vy = vAxis.y, vz = vAxis.z;

      double c1 = cosLut != null ? cosLut[0] : 1.0;
      double s1 = sinLut != null ? sinLut[0] : 0.0;
      double d1x = ux * c1 + vx * s1;
      double d1y = uy * c1 + vy * s1;
      double d1z = uz * c1 + vz * s1;

      for (int i = 0; i < segments; i++) {
         double c2;
         double s2;
         if (cosLut != null) {
            c2 = cosLut[i + 1];
            s2 = sinLut[i + 1];
         } else {
            double th2 = ((i + 1) * Math.PI * 2.0) / segments;
            c2 = Math.cos(th2);
            s2 = Math.sin(th2);
         }
         double d2x = ux * c2 + vx * s2;
         double d2y = uy * c2 + vy * s2;
         double d2z = uz * c2 + vz * s2;

         double m1x = cx + d1x * midR, m1y = cy + d1y * midR, m1z = cz + d1z * midR;
         double m2x = cx + d2x * midR, m2y = cy + d2y * midR, m2z = cz + d2z * midR;

         if (hasInner) {
            addColorVertex(vc, mat, cx + d1x * innerR, cy + d1y * innerR, cz + d1z * innerR, 0.0F, 0.0F, 0.0F, 0.0F);
            addColorVertex(vc, mat, m1x, m1y, m1z, r, g, b, a);
            addColorVertex(vc, mat, m2x, m2y, m2z, r, g, b, a);
            addColorVertex(vc, mat, cx + d2x * innerR, cy + d2y * innerR, cz + d2z * innerR, 0.0F, 0.0F, 0.0F, 0.0F);
         }
         if (hasOuter) {
            addColorVertex(vc, mat, m1x, m1y, m1z, r, g, b, a);
            addColorVertex(vc, mat, cx + d1x * outerR, cy + d1y * outerR, cz + d1z * outerR, 0.0F, 0.0F, 0.0F, 0.0F);
            addColorVertex(vc, mat, cx + d2x * outerR, cy + d2y * outerR, cz + d2z * outerR, 0.0F, 0.0F, 0.0F, 0.0F);
            addColorVertex(vc, mat, m2x, m2y, m2z, r, g, b, a);
         }
         d1x = d2x;
         d1y = d2y;
         d1z = d2z;
      }
   }

   public static void emitFeatheredStarBurst(
      VertexConsumer vc, Matrix4f mat, Vec3 center, Vec3 right, Vec3 up,
      double radius, float r, float g, float b, float a
   ) {
      emitFeatheredStarBurstRaw(vc, mat, center.x, center.y, center.z, right.x, right.y, right.z, up.x, up.y, up.z, radius, 12, r, g, b, a);
   }

   public static void emitFeatheredStarBurst(
      VertexConsumer vc, Matrix4f mat, Vec3 center, Vec3 right, Vec3 up,
      double radius, int segments, float r, float g, float b, float a
   ) {
      emitFeatheredStarBurstRaw(vc, mat, center.x, center.y, center.z, right.x, right.y, right.z, up.x, up.y, up.z, radius, segments, r, g, b, a);
   }

   public static void emitFeatheredStarBurstRaw(
      VertexConsumer vc, Matrix4f mat,
      double cx, double cy, double cz,
      double rx, double ry, double rz,
      double ux, double uy, double uz,
      double radius, int segments, float r, float g, float b, float a
   ) {
      double[] cosLut;
      double[] sinLut;
      int segs;
      if (segments <= 6) {
         segs = 6; cosLut = STAR6_COS; sinLut = STAR6_SIN;
      } else if (segments <= 8) {
         segs = 8; cosLut = STAR8_COS; sinLut = STAR8_SIN;
      } else {
         segs = 12; cosLut = STAR12_COS; sinLut = STAR12_SIN;
      }
      double rrx = rx * radius, rry = ry * radius, rrz = rz * radius;
      double rux = ux * radius, ruy = uy * radius, ruz = uz * radius;
      double p1x = cx + rrx * cosLut[0] + rux * sinLut[0];
      double p1y = cy + rry * cosLut[0] + ruy * sinLut[0];
      double p1z = cz + rrz * cosLut[0] + ruz * sinLut[0];
      for (int i = 0; i < segs; i++) {
         double c2 = cosLut[i + 1];
         double s2 = sinLut[i + 1];
         double p2x = cx + rrx * c2 + rux * s2;
         double p2y = cy + rry * c2 + ruy * s2;
         double p2z = cz + rrz * c2 + ruz * s2;
         addColorVertex(vc, mat, cx, cy, cz, r, g, b, a);
         addColorVertex(vc, mat, p1x, p1y, p1z, 0.0F, 0.0F, 0.0F, 0.0F);
         addColorVertex(vc, mat, p2x, p2y, p2z, 0.0F, 0.0F, 0.0F, 0.0F);
         addColorVertex(vc, mat, cx, cy, cz, r, g, b, a);
         p1x = p2x;
         p1y = p2y;
         p1z = p2z;
      }
   }

   public static float irisFadeGuard(float fade) {
      return Mth.clamp(fade * 5.0F, 0.0F, 1.00F);
   }

   private static final float[] POLAR_CIRCLE_BANDS = {0.0F, 0.28F, 0.54F, 0.74F, 1.01F};

   /** First-person framing, fade, and bloom profile for Standard and Black Zoltraak (SINGLE mode). */
   public record FirstPersonCircleView(
      boolean reduceVisuals,
      boolean beamClamped,
      String mode,
      float opacity,
      double offsetForward,
      double radiusScale,
      float irisDiscAlphaScale,
      float irisHaloAlphaScale,
      float irisMuzzleAlphaScale,
      double irisMuzzleSizeScale,
      float phase2CircleAlphaScale,
      float phase2MuzzleAlphaScale,
      double phase2MuzzleSizeScale,
      float shaderCenterKeep,
      float shaderInnerCut
   ) {
      public static final FirstPersonCircleView INACTIVE = new FirstPersonCircleView(
         false, false, "FULL", 1.0F, 0.03, 1.0,
         1.0F, 1.0F, 1.0F, 1.0,
         1.0F, 1.0F, 1.0,
         1.0F, 1.0F
      );

      public static FirstPersonCircleView resolve(IZoltraakVisualEntity entity) {
         if (entity.mode() != ZoltraakMode.SINGLE) {
            return INACTIVE;
         }
         return resolveForOwner(entity.casterId(), entity.length());
      }

      public static FirstPersonCircleView resolveForOwner(int ownerId, double reachEstimate) {
         Minecraft mc = Minecraft.getInstance();
         boolean first = mc.player != null
            && mc.options != null
            && ownerId == mc.player.getId()
            && mc.getCameraEntity() == mc.player
            && mc.options.getCameraType().isFirstPerson()
            && !CinematicRigController.isPlaying();
         if (!first) {
            return INACTIVE;
         }

         String viewMode = ZoltraakCinematicClientConfig.getCircleView();
         double safeLength = Math.max(0.25, reachEstimate);
         if ("FULL".equals(viewMode)) {
            return new FirstPersonCircleView(
               false, true, "FULL", 1.0F, Math.min(0.70, Math.max(0.15, safeLength * 0.45)), 0.75,
               1.0F, 1.0F, 1.0F, 0.78,
               1.0F, 0.75F, 0.72,
               1.0F, 1.0F
            );
         }

         float op = ZoltraakCinematicClientConfig.getCircleOpacity();
         double forward = Math.min(1.15, Math.max(0.22, safeLength * 0.50));

         return switch (viewMode) {
            case "MINIMAL" -> new FirstPersonCircleView(
               true, true, viewMode, op, forward, 0.46,
               op * 0.22F, op * 0.12F, op * 0.14F, 0.36,
               Mth.clamp(op * 0.58F, 0.0F, 1.0F), op * 0.25F, 0.40,
               0.35F, 1.0F
            );
            case "EDGE_ONLY" -> new FirstPersonCircleView(
               true, true, viewMode, op, forward, 0.55,
               op * 0.42F, op * 0.24F, 0.0F, 0.0,
               Mth.clamp(op * 1.25F, 0.0F, 1.0F), 0.0F, 0.0,
               0.0F, 0.56F
            );
            default -> new FirstPersonCircleView(
               true, true, "CENTER_FADE", op, forward, 0.50,
               op * 0.38F, op * 0.20F, op * 0.22F, 0.42,
               Mth.clamp(op * 1.15F, 0.0F, 1.0F), op * 0.40F, 0.45,
               Mth.clamp(0.10F + op * 0.25F, 0.0F, 1.0F), 1.0F
            );
         };
      }

      public double maxBeamReach(double entityLength) {
         return beamClamped ? Math.max(0.12, entityLength - offsetForward) : entityLength;
      }

      float irisBeamStartAlphaScale() {
         if (!reduceVisuals) {
            return 1.0F;
         }
         return switch (mode) {
            case "EDGE_ONLY" -> 0.10F;
            case "MINIMAL" -> 0.10F + 0.06F * opacity;
            default -> 0.12F + 0.12F * opacity;
         };
      }

      double irisBeamStartWidthScale() {
         if (!reduceVisuals) {
            return 1.0;
         }
         return switch (mode) {
            case "EDGE_ONLY" -> 0.42;
            case "MINIMAL" -> 0.46;
            default -> 0.54;
         };
      }

      float radialIrisWeight(float rNorm) {
         if (!reduceVisuals) {
            return 1.0F;
         }
         return switch (mode) {
            case "EDGE_ONLY" -> {
               float t = Mth.clamp((rNorm - 0.54F) / 0.24F, 0.0F, 1.0F);
               yield t * t * (3.0F - 2.0F * t);
            }
            case "MINIMAL" -> Mth.lerp(Mth.clamp(rNorm, 0.0F, 1.0F), 0.45F, 1.00F);
            default -> {
               float t = Mth.clamp((rNorm - 0.14F) / 0.62F, 0.0F, 1.0F);
               yield Mth.lerp(t * t * (3.0F - 2.0F * t), 0.05F, 1.00F);
            }
         };
      }
   }

   /** Emits a polar ring mesh with per-ring alpha attenuation so Iris Bloom clears the crosshair. */
   private static void emitTexturedPolarCircle(
      VertexConsumer vc, Matrix4f mat, Vec3 center, Vec3 uAxis, Vec3 vAxis,
      float r, float g, float b, float a, FirstPersonCircleView fpCircle
   ) {
      Vec3 n = uAxis.cross(vAxis);
      if (n.lengthSqr() < 1.0E-8) {
         n = new Vec3(0.0, 1.0, 0.0);
      } else {
         n = n.normalize();
      }
      float nx = (float) n.x;
      float ny = (float) n.y;
      float nz = (float) n.z;
      int segments = 28;

      for (int bi = 0; bi < POLAR_CIRCLE_BANDS.length - 1; bi++) {
         float r0 = POLAR_CIRCLE_BANDS[bi];
         float r1 = POLAR_CIRCLE_BANDS[bi + 1];
         float w0 = fpCircle.radialIrisWeight(r0);
         float w1 = fpCircle.radialIrisWeight(r1);
         if (w0 <= 0.002F && w1 <= 0.002F) {
            continue;
         }
         float cScale0 = 0.35F + 0.65F * w0;
         float cScale1 = 0.35F + 0.65F * w1;
         float a0 = a * w0;
         float a1 = a * w1;

         for (int i = 0; i < segments; i++) {
            double aAng0 = i * (Math.PI * 2.0) / segments;
            double aAng1 = (i + 1) * (Math.PI * 2.0) / segments;
            float cos0 = (float) Math.cos(aAng0);
            float sin0 = (float) Math.sin(aAng0);
            float cos1 = (float) Math.cos(aAng1);
            float sin1 = (float) Math.sin(aAng1);

            float dx00 = r0 * cos0;
            float dy00 = r0 * sin0;
            float dx10 = r1 * cos0;
            float dy10 = r1 * sin0;
            float dx11 = r1 * cos1;
            float dy11 = r1 * sin1;
            float dx01 = r0 * cos1;
            float dy01 = r0 * sin1;

            addProxyVertex(vc, mat, center.add(uAxis.scale(dx00)).add(vAxis.scale(dy00)),
               0.5F + 0.5F * dx00, 0.5F - 0.5F * dy00, r * cScale0, g * cScale0, b * cScale0, a0, nx, ny, nz);
            addProxyVertex(vc, mat, center.add(uAxis.scale(dx10)).add(vAxis.scale(dy10)),
               0.5F + 0.5F * dx10, 0.5F - 0.5F * dy10, r * cScale1, g * cScale1, b * cScale1, a1, nx, ny, nz);
            addProxyVertex(vc, mat, center.add(uAxis.scale(dx11)).add(vAxis.scale(dy11)),
               0.5F + 0.5F * dx11, 0.5F - 0.5F * dy11, r * cScale1, g * cScale1, b * cScale1, a1, nx, ny, nz);
            addProxyVertex(vc, mat, center.add(uAxis.scale(dx01)).add(vAxis.scale(dy01)),
               0.5F + 0.5F * dx01, 0.5F - 0.5F * dy01, r * cScale0, g * cScale0, b * cScale0, a0, nx, ny, nz);
         }
      }
   }

   /** Emits stacked rune discs plus a soft outer feathered ring and radial corona for HDR Iris bloom. */
   public static void emitIrisMagicCircleWithAura(
      MultiBufferSource buffers, Matrix4f mat, Vec3 center, Vec3 ru, Vec3 rv,
      float r, float g, float b, float alpha, boolean black, int discStacks, boolean flushBatches
   ) {
      emitIrisMagicCircleWithAura(buffers, mat, center, ru, rv, r, g, b, alpha, black, discStacks, flushBatches, FirstPersonCircleView.INACTIVE);
   }

   public static void emitIrisMagicCircleWithAura(
      MultiBufferSource buffers, Matrix4f mat, Vec3 center, Vec3 ru, Vec3 rv,
      float r, float g, float b, float alpha, boolean black, int discStacks, boolean flushBatches,
      FirstPersonCircleView fpCircle
   ) {
      if (alpha <= 0.015F) return;
      float guard = irisFadeGuard(alpha);
      float aDisc = Mth.clamp(alpha * 0.72F * fpCircle.irisDiscAlphaScale(), 0.0F, 0.78F);
      if (aDisc > 0.004F) {
         RenderType circleType = ZoltraakRenderTypes.irisEmissiveTextured(ZoltraakRenderTypes.TEX_MAGIC_CIRCLE);
         VertexConsumer circleVc = buffers.getBuffer(circleType);
         // Single crisp stack prevents shaderpack spidereyes over-blooming from smearing rune lines
         if (fpCircle.reduceVisuals()) {
            emitTexturedPolarCircle(circleVc, mat, center, ru, rv, r * guard, g * guard, b * guard, aDisc, fpCircle);
         } else {
            emitTexturedDisc(circleVc, mat, center, ru, rv, r * guard, g * guard, b * guard, aDisc);
         }
         if (flushBatches) {
            ZoltraakRenderTypes.endIrisBatch(buffers, circleType);
         }
      }

      double rad = ru.length();
      float haloAlpha = Mth.clamp(alpha * 0.34F * fpCircle.irisHaloAlphaScale(), 0.0F, 0.42F);
      if (rad > 0.01 && haloAlpha > 0.004F) {
         Vec3 uUnit = ru.scale(1.0 / rad);
         Vec3 vUnit = rv.lengthSqr() > 1.0E-8 ? rv.normalize() : uUnit;
         float haloR = (black ? 0.460F : 0.302F) * guard;
         float haloG = (black ? 0.480F : 0.651F) * guard;
         float haloB = (black ? 0.860F : 1.000F) * guard;
         double innerFactor = fpCircle.reduceVisuals() ? 0.88 : 0.84;
         double outerFactor = fpCircle.reduceVisuals() ? 1.12 : 1.18;
         VertexConsumer quadVc = buffers.getBuffer(ZoltraakRenderTypes.IRIS_EMISSIVE_QUAD);
         emitFeatheredRing(
            quadVc, mat, center, uUnit, vUnit,
            rad * innerFactor, rad * 1.00, rad * outerFactor, 28,
            haloR, haloG, haloB, haloAlpha
         );
         if (flushBatches) {
            ZoltraakRenderTypes.endIrisBatch(buffers, ZoltraakRenderTypes.IRIS_EMISSIVE_QUAD);
         }
      }
   }

   public static void addColorVertex(VertexConsumer vc, Matrix4f mat, Vec3 p, float r, float g, float b, float a) {
      addColorVertex(vc, mat, p.x, p.y, p.z, r, g, b, a);
   }

   public static void addColorVertex(VertexConsumer vc, Matrix4f mat, double x, double y, double z, float r, float g, float b, float a) {
      float scaledA = Mth.clamp(a * activeIrisBloomScale, 0.0F, 1.0F);
      vc.addVertex(mat, (float) x, (float) y, (float) z).setColor(Mth.clamp(r, 0.0F, 1.0F), Mth.clamp(g, 0.0F, 1.0F), Mth.clamp(b, 0.0F, 1.0F), scaledA).setUv(0.5F, 0.5F).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(0.0F, 1.0F, 0.0F);
   }

   public static void addProxyVertex(VertexConsumer vc, Matrix4f mat, Vec3 p, float u, float v, float r, float g, float b, float a) {
      addProxyVertex(vc, mat, p, u, v, r, g, b, a, 0.0F, 1.0F, 0.0F);
   }

   public static void addProxyVertex(VertexConsumer vc, Matrix4f mat, Vec3 p, float u, float v, float r, float g, float b, float a, float nx, float ny, float nz) {
      addProxyVertex(vc, mat, p.x, p.y, p.z, u, v, r, g, b, a, nx, ny, nz);
   }

   public static void addProxyVertex(VertexConsumer vc, Matrix4f mat, double x, double y, double z, float u, float v, float r, float g, float b, float a, float nx, float ny, float nz) {
      float scaledA = Mth.clamp(a * activeIrisBloomScale, 0.0F, 1.0F);
      vc.addVertex(mat, (float) x, (float) y, (float) z).setColor(r, g, b, scaledA).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(nx, ny, nz);
   }

   public static void finish() {
      try {
         // Composite Gargantua AFTER water/clouds/weather/Fabulous & Iris final tonemapping,
         // but BEFORE deferred spell renders so barriers/beams always layer cleanly on top of the black hole.
         GargantuaPostProcessor.renderDeferredIrisPass();

         boolean hasBarrageDeferred = ZoltraakBarrageArrayRenderer.hasDeferredDraw();
         boolean hasChargeCircleDeferred = ZoltraakChargeCircleRenderer.hasDeferredDraw();
         boolean hasSealingDeferred = QualSealingStoneRenderer.hasDeferredDraw();
         boolean hasGargantuaPreviewDeferred = GargantuaPreviewRenderer.hasDeferredDraw();
         boolean hasBarrierDeferred = DefenseBarrierRenderer.hasDeferredDraw();
         boolean hasMirrorRefractionDeferred = MirrorRefractionRenderer.hasDeferredDraw();
         boolean hasSpiegelCoreDeferred = SpiegelCoreRenderer.hasDeferredDraw();
         boolean hasQualVfxDeferred = QualBossRenderer.hasDeferredDraw();
         boolean hasExplosionChargeDeferred = ExplosionChargeRenderer.hasDeferredDraw();
         boolean hasExplosionMagicDeferred = ExplosionMagicRenderer.hasDeferredDraw();
         if (!DRAWS.isEmpty() || hasBarrageDeferred || hasChargeCircleDeferred || hasSealingDeferred || hasGargantuaPreviewDeferred || hasBarrierDeferred || hasMirrorRefractionDeferred || hasSpiegelCoreDeferred || hasQualVfxDeferred || hasExplosionChargeDeferred || hasExplosionMagicDeferred) {
            Minecraft mc = Minecraft.getInstance();
            if (mc.level == null) {
               DRAWS.clear();
               ZoltraakBarrageArrayRenderer.clearDeferred();
               ZoltraakChargeCircleRenderer.clearDeferred();
               QualSealingStoneRenderer.clearDeferred();
               GargantuaPreviewRenderer.clearDeferred();
               DefenseBarrierRenderer.clearDeferred();
               MirrorRefractionRenderer.clearDeferred();
               SpiegelCoreRenderer.clearDeferred();
               QualBossRenderer.clearDeferred();
               ExplosionMagicRenderer.clearDeferred();
               ExplosionChargeRenderer.clearDeferred();
            } else {
               ShaderInstance previousShader = RenderSystem.getShader();
               float[] color = (float[])RenderSystem.getShaderColor().clone();
               RenderSystem.backupProjectionMatrix();
               Matrix4fStack modelView = RenderSystem.getModelViewStack();
               modelView.pushMatrix();

               int prevReadFbo = GL30.glGetInteger(GL30.GL_READ_FRAMEBUFFER_BINDING);
               int prevDrawFbo = GL30.glGetInteger(GL30.GL_DRAW_FRAMEBUFFER_BINDING);
               boolean prevDepthTest = GL11.glIsEnabled(GL11.GL_DEPTH_TEST);
               boolean prevDepthMask = GL11.glGetBoolean(GL11.GL_DEPTH_WRITEMASK);
               boolean prevCull = GL11.glIsEnabled(GL11.GL_CULL_FACE);
               boolean prevBlend = GL11.glIsEnabled(GL11.GL_BLEND);
               int prevBlendSrcRgb = GL11.glGetInteger(GL14.GL_BLEND_SRC_RGB);
               int prevBlendDstRgb = GL11.glGetInteger(GL14.GL_BLEND_DST_RGB);
               int prevBlendSrcAlpha = GL11.glGetInteger(GL14.GL_BLEND_SRC_ALPHA);
               int prevBlendDstAlpha = GL11.glGetInteger(GL14.GL_BLEND_DST_ALPHA);

               try {
                  replaying = true;
                  int targetFbo = (prevDrawFbo != 0) ? prevDrawFbo : mc.getMainRenderTarget().frameBufferId;
                  GlStateManager._glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, targetFbo);
                  RenderSystem.enableDepthTest();
                  RenderSystem.depthMask(false);
                  RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);

                  BARRAGE_BATCH.clear();
                  for (ZoltraakRenderPass.Draw draw : DRAWS.values()) {
                     if (!draw.entity.isRemoved()) {
                        if (draw.entity instanceof ZoltraakBarrageProjectileEntity) {
                           BARRAGE_BATCH.add(draw);
                           continue;
                        }
                        modelView.set(draw.modelView);
                        RenderSystem.applyModelViewMatrix();
                        RenderSystem.setProjectionMatrix(draw.projection, VertexSorting.DISTANCE_TO_ORIGIN);
                        draw.renderer.render(draw.entity, draw.yaw, draw.partial, draw.pose, BUFFERS, draw.light);
                     }
                  }

                  if (!BARRAGE_BATCH.isEmpty()) {
                     ZoltraakRenderPass.Draw firstBarrage = BARRAGE_BATCH.get(0);
                     modelView.set(firstBarrage.modelView);
                     RenderSystem.applyModelViewMatrix();
                     RenderSystem.setProjectionMatrix(firstBarrage.projection, VertexSorting.DISTANCE_TO_ORIGIN);
                     Vec3 camPos = mc.gameRenderer.getMainCamera().getPosition();
                     Vec3 camRight = new Vec3(new Vector3f(1.0F, 0.0F, 0.0F).rotate(mc.getEntityRenderDispatcher().cameraOrientation()));
                     Vec3 camUp = new Vec3(new Vector3f(0.0F, 1.0F, 0.0F).rotate(mc.getEntityRenderDispatcher().cameraOrientation()));
                     RapidZoltraakRenderer.beginBatch();
                     for (int bi = 0; bi < BARRAGE_BATCH.size(); bi++) {
                        ZoltraakRenderPass.Draw bDraw = BARRAGE_BATCH.get(bi);
                        RapidZoltraakRenderer.addToBatch((ZoltraakBarrageProjectileEntity) bDraw.entity, bDraw.partial, bDraw.pose, camPos);
                     }
                     RapidZoltraakRenderer.flushBatch(BUFFERS, camRight, camUp);
                     BARRAGE_BATCH.clear();
                  }

                  if (hasBarrageDeferred) {
                     ZoltraakBarrageArrayRenderer.renderDeferred(BUFFERS, modelView);
                  }

                  if (hasChargeCircleDeferred) {
                     ZoltraakChargeCircleRenderer.renderDeferred(BUFFERS, modelView);
                  }

                  if (hasSealingDeferred) {
                     QualSealingStoneRenderer.renderDeferred(BUFFERS, modelView);
                  }

                  if (hasGargantuaPreviewDeferred) {
                     GargantuaPreviewRenderer.renderDeferred(BUFFERS, modelView);
                  }

                  if (hasBarrierDeferred) {
                     DefenseBarrierRenderer.renderDeferred(BUFFERS, modelView);
                  }

                  if (hasMirrorRefractionDeferred) {
                     MirrorRefractionRenderer.renderDeferred(BUFFERS, modelView);
                  }

                  if (hasSpiegelCoreDeferred) {
                     SpiegelCoreRenderer.renderDeferred(BUFFERS, modelView);
                  }

                  if (hasQualVfxDeferred) {
                     QualBossRenderer.renderDeferred(BUFFERS, modelView);
                  }

                  if (hasExplosionChargeDeferred) {
                     ExplosionChargeRenderer.renderDeferred(BUFFERS, modelView);
                  }

                  if (hasExplosionMagicDeferred) {
                     ExplosionMagicRenderer.renderDeferred(BUFFERS, modelView);
                  }

                  BUFFERS.endBatch();
               } finally {
                  replaying = false;
                  DRAWS.clear();
                  BARRAGE_BATCH.clear();
                  ZoltraakBarrageArrayRenderer.clearDeferred();
                  ZoltraakChargeCircleRenderer.clearDeferred();
                  QualSealingStoneRenderer.clearDeferred();
                  GargantuaPreviewRenderer.clearDeferred();
                  DefenseBarrierRenderer.clearDeferred();
                  MirrorRefractionRenderer.clearDeferred();
                  SpiegelCoreRenderer.clearDeferred();
                  QualBossRenderer.clearDeferred();
                  ExplosionMagicRenderer.clearDeferred();
                  ExplosionChargeRenderer.clearDeferred();
                  GlStateManager._glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, prevDrawFbo);
                  GlStateManager._glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, prevReadFbo);
                  modelView.popMatrix();
                  RenderSystem.applyModelViewMatrix();
                  RenderSystem.restoreProjectionMatrix();
                  RenderSystem.setShaderColor(color[0], color[1], color[2], color[3]);
                  RenderSystem.setShader(() -> previousShader);
                  if (prevDepthTest) RenderSystem.enableDepthTest(); else RenderSystem.disableDepthTest();
                  RenderSystem.depthMask(prevDepthMask);
                  if (prevCull) RenderSystem.enableCull(); else RenderSystem.disableCull();
                  if (prevBlend) RenderSystem.enableBlend(); else RenderSystem.disableBlend();
                  RenderSystem.blendFuncSeparate(prevBlendSrcRgb, prevBlendDstRgb, prevBlendSrcAlpha, prevBlendDstAlpha);
               }
            }
         }

         // Run Iris-deferred post-processors AFTER deferred spells (in Vanilla, their AFTER_LEVEL NORMAL
         // listeners run immediately after this HIGHEST-priority finish() call).
         ExplosionPostProcessor.renderDeferredIrisPass();
         ZoltraakImpactPostProcessor.renderDeferredIrisPass();
      } finally {
         inLevelRender = false;
      }
   }

   private ZoltraakRenderPass() {}

   private record Draw(
      EntityRenderer renderer, Entity entity, float yaw, float partial, PoseStack pose, Matrix4f modelView, Matrix4f projection, int light
   ) {}
}
