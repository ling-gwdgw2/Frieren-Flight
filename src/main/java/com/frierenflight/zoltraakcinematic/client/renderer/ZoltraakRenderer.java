// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.client.renderer;

import com.frierenflight.zoltraakcinematic.ZoltraakCinematicMod;

import com.frierenflight.zoltraakcinematic.entity.IZoltraakVisualEntity;

import com.frierenflight.zoltraakcinematic.entity.ZoltraakMode;
import com.frierenflight.zoltraakcinematic.logic.SpellMath;

import com.mojang.blaze3d.vertex.PoseStack;

import com.mojang.blaze3d.vertex.VertexConsumer;

import net.minecraft.client.Minecraft;

import net.minecraft.client.renderer.MultiBufferSource;

import net.minecraft.client.renderer.RenderType;

import net.minecraft.client.renderer.MultiBufferSource.BufferSource;

import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderer;

import net.minecraft.client.renderer.entity.EntityRendererProvider.Context;

import net.minecraft.resources.ResourceLocation;

import net.minecraft.util.Mth;

import net.minecraft.world.entity.Entity;

import net.minecraft.world.phys.Vec3;

import org.joml.Matrix4f;

import org.joml.Vector3f;

public final class ZoltraakRenderer<T extends Entity & IZoltraakVisualEntity> extends EntityRenderer<T> {

   private final BlackZoltraakRenderer<T> blackRenderer;

   private final GreatZoltraakRenderer<T> greatRenderer;

   private final RapidZoltraakRenderer<T> rapidRenderer;

   public ZoltraakRenderer(Context c) {

      super(c);

      this.shadowRadius = 0.0F;

      this.blackRenderer = new BlackZoltraakRenderer<>(c);

      this.greatRenderer = new GreatZoltraakRenderer<>(c);

      this.rapidRenderer = new RapidZoltraakRenderer<>(c);

   }

   public ResourceLocation getTextureLocation(T e) {

      return ResourceLocation.fromNamespaceAndPath(ZoltraakCinematicMod.MODID, "textures/spell/zoltraak_magic_circle.png");

   }

   private static float ease(float v) {

      v = Mth.clamp(v, 0.0F, 1.0F);

      return v * v * (3.0F - 2.0F * v);

   }

   private static Vec3 ring(Vec3 u, Vec3 v, double angle, double radius) {

      return u.scale(Math.cos(angle) * radius).add(v.scale(Math.sin(angle) * radius));

   }

   @Override
   public boolean shouldRender(T e, Frustum frustum, double camX, double camY, double camZ) {
      return e.shouldRender(camX, camY, camZ);
   }

   public void render(T e, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {

      if (!ZoltraakRenderPass.defer(this, e, yaw, partial, pose, light)) {

         if (e.mode() == ZoltraakMode.LARGE) {

            this.greatRenderer.render(e, yaw, partial, pose, buffers, light);

         } else if (e.mode() == ZoltraakMode.RAPID) {

            this.rapidRenderer.render(e, yaw, partial, pose, buffers, light);

         } else if (e.black()) {

            this.blackRenderer.render(e, yaw, partial, pose, buffers, light);

         } else {

            if (com.frierenflight.zoltraakcinematic.config.ZoltraakCinematicClientConfig.getZoltraakGlow() <= 0.004F) {
               return;
            }

            float rawAge = e.rawAge(partial);

            float chargeTicks = (float) e.chargeTicks();

            float t = e.age(partial);

            float shot = t - 14.0F;

            Minecraft mc = Minecraft.getInstance();

            boolean first = mc.player != null

               && e.casterId() == mc.player.getId()

               && mc.getCameraEntity() == mc.player

               && mc.options.getCameraType().isFirstPerson();

            Vec3 origin = e.visualOrigin(partial);

            Vec3 dir = e.visualDirection(partial);

            Vec3 u = dir.cross(new Vec3(0.0, 1.0, 0.0));

            if (u.lengthSqr() < 0.01) {

               u = new Vec3(1.0, 0.0, 0.0);

            } else {

               u = u.normalize();

            }

            Vec3 v = u.cross(dir).normalize();

            Vec3 offset = origin.subtract(e.getPosition(partial));

            pose.pushPose();

            pose.translate(offset.x, offset.y, offset.z);

            Matrix4f mat = pose.last().pose();

            Vec3 camera = this.entityRenderDispatcher.camera.getPosition().subtract(origin);

            Vec3 side = dir.cross(camera);

            if (side.lengthSqr() < 1.0E-4) {

               side = u;

            } else {

               side = side.normalize();

            }

            Vec3 camRight = new Vec3(new Vector3f(1.0F, 0.0F, 0.0F).rotate(this.entityRenderDispatcher.cameraOrientation()));

            Vec3 camUp = new Vec3(new Vector3f(0.0F, 1.0F, 0.0F).rotate(this.entityRenderDispatcher.cameraOrientation()));

            float circleAlpha = SpellMath.animeResidualCircleAlpha(rawAge, shot);

            if (e.mode() == ZoltraakMode.RAPID) {

               circleAlpha = 0.72F * ease(t / 4.0F) * (1.0F - ease((shot - 2.0F) / 8.0F));

            }

            double radius = (e.mode() == ZoltraakMode.LARGE ? 6.2 : (e.mode() == ZoltraakMode.RAPID ? 1.15 : 1.65 * e.scale())) * SpellMath.animeCircleSnapScale(rawAge, chargeTicks);
            ZoltraakRenderPass.FirstPersonCircleView fpCircle = ZoltraakRenderPass.FirstPersonCircleView.resolve(e);

            if (first && e.mode() == ZoltraakMode.SINGLE) {

               radius *= fpCircle.radiusScale();

            }

            if (first && e.mode() == ZoltraakMode.RAPID) {

               radius *= 0.6;

            }

            Vec3 primaryCenter = dir.scale(first && e.mode() == ZoltraakMode.SINGLE ? fpCircle.offsetForward() : 0.03);

            // Phase 2 Anticipation micro-shake (2-3 px equivalent mana-compression tremble across the final 0.35s before firing)
            float tremor = SpellMath.animeAnticipationTremor(rawAge, chargeTicks);
            Vec3 circleCenter = primaryCenter;
            if (tremor > 0.001F && !fpCircle.reduceVisuals()) {
               double jitU = (Math.sin(rawAge * 29.0) * 0.022 + Math.cos(rawAge * 47.0) * 0.014) * tremor * e.scale();
               double jitV = (Math.cos(rawAge * 33.0) * 0.022 + Math.sin(rawAge * 53.0) * 0.014) * tremor * e.scale();
               circleCenter = primaryCenter.add(u.scale(jitU)).add(v.scale(jitV));
            }

            double snapRot = SpellMath.animeCircleSnapRotation(rawAge) / 0.38;

            float charge = ease(t / 14.0F);

            float widthScale = e.fired() && shot >= 0.0F ? SpellMath.animeBeamWidthScale(shot) : 0.0F;

            float energy = e.fired() && shot >= 0.0F ? SpellMath.animeBeamEnergy(shot) : 0.0F;

            float muzzle = shot < 0.0F ? charge * (0.55F + 0.25F * tremor) : Math.max((float)Math.exp(-Math.max(0.0F, shot) * 0.28), energy * 0.85F);

            double beamHead = (e.fired() && shot >= 0.0F) ? Math.min(fpCircle.maxBeamReach(e.length()), e.beamFront(partial)) : 0.0;

            boolean hasBeam = e.fired() && shot >= 0.0F && beamHead > 0.0 && energy > 0.0F && widthScale > 0.005F;

            float drawnCircleAlpha = circleAlpha * (e.mode() == ZoltraakMode.SINGLE ? fpCircle.phase2CircleAlphaScale() : 1.0F);
            boolean viewedFromBehind = camera.subtract(primaryCenter).dot(dir) < 0.0;

            if (viewedFromBehind && hasBeam) {

               emitWhiteBeam(buffers, mat, primaryCenter, dir, side, fpCircle, first, e.scale(), widthScale, beamHead, t, energy);

            }

            if (drawnCircleAlpha > 0.001F) {

               RenderType circleType = e.black() ? ZoltraakRenderTypes.BLACK_CIRCLE : ZoltraakRenderTypes.ZOL_CIRCLE;

               VertexConsumer b = buffers.getBuffer(circleType);

               float stageT = ProceduralMagicCircleEmitter.singleStageT(rawAge, chargeTicks, shot);
               ProceduralMagicCircleEmitter.emit3DStack(
                  b, mat, circleCenter, dir, u, v,
                  radius, snapRot, stageT, drawnCircleAlpha, e.black(),
                  first && e.mode() == ZoltraakMode.SINGLE, false, fpCircle, viewedFromBehind
               );

               flush(buffers, circleType);

            }

            if (!viewedFromBehind && hasBeam) {

               emitWhiteBeam(buffers, mat, primaryCenter, dir, side, fpCircle, first, e.scale(), widthScale, beamHead, t, energy);

            }

            RenderType glowType = e.black() ? ZoltraakRenderTypes.BLACK_GLOW : ZoltraakRenderTypes.ZOL_GLOW;

            VertexConsumer glow = buffers.getBuffer(glowType);

            double muzzleSizeScale = e.mode() == ZoltraakMode.SINGLE ? fpCircle.phase2MuzzleSizeScale() : (first ? 0.72 : 1.0);

            muzzle *= e.mode() == ZoltraakMode.SINGLE ? fpCircle.phase2MuzzleAlphaScale() : (first ? 0.75F : 1.0F);

            if (muzzle > 0.003F && muzzleSizeScale > 0.01) {

               double size = (0.17 + charge * 0.35 + (shot >= 0.0F ? 0.6 * Math.exp(-shot * 0.22) : 0.0)) * muzzleSizeScale * e.scale();

               boolean lensFlares = com.frierenflight.zoltraakcinematic.config.ZoltraakCinematicClientConfig.isLensFlaresEnabled();

               if (e.black()) {

                  if (shot >= 0.0F) {

                     quad(glow, mat, primaryCenter, camRight.scale(size * 2.5), camUp.scale(size * 2.5), 0.008F, 0.006F, 0.014F, muzzle * 0.55F);

                     quad(glow, mat, primaryCenter.add(dir.scale(0.045)), camRight.scale(size), camUp.scale(size), 0.008F, 0.006F, 0.014F, muzzle);

                     if (lensFlares) {
                        quad(glow, mat, primaryCenter, camRight.scale(size * 4.0), camUp.scale(size * 0.12), 0.008F, 0.006F, 0.014F, muzzle);
                        quad(glow, mat, primaryCenter, camRight.scale(size * 0.1), camUp.scale(size * 2.0), 0.008F, 0.006F, 0.014F, muzzle * 0.7F);
                     }

                  } else {

                     quad(glow, mat, primaryCenter.add(dir.scale(0.02)), camRight.scale(size * 0.4), camUp.scale(size * 0.4), 0.25F, 0.12F, 0.35F, muzzle * 0.35F);

                  }

               } else {

                  if (shot >= 0.0F) {

                     // Clean anime muzzle bloom: Ultramarine-Periwinkle outer glow + Ice-White core (no blocky starburst clutter)
                     quad(glow, mat, primaryCenter, u.scale(size * 0.95), v.scale(size * 0.95), 0.388F, 0.463F, 0.773F, muzzle * 0.36F);

                     quad(glow, mat, primaryCenter.add(dir.scale(0.045)), u.scale(size * 0.48), v.scale(size * 0.48), 0.960F, 0.985F, 1.000F, muzzle * 0.62F);

                  } else {

                     // Condensing focal energy orb compressing sharply into a pinpoint right before discharge
                     float pinch = 1.0F - 0.34F * tremor;
                     Vec3 focalPos = circleCenter.add(dir.scale(0.025));
                     quad(glow, mat, focalPos, camRight.scale(size * 0.88 * pinch), camUp.scale(size * 0.88 * pinch), 0.369F, 0.560F, 0.960F, muzzle * (0.44F + 0.26F * tremor));
                     quad(glow, mat, focalPos.add(dir.scale(0.01)), camRight.scale(size * 0.42 * pinch), camUp.scale(size * 0.42 * pinch), 0.960F, 0.990F, 1.000F, muzzle * (0.74F + 0.24F * tremor));
                     if (lensFlares && charge > 0.22F) {
                        double glintLen = size * (0.95 + 0.95 * tremor);
                        double glintW = size * (0.095 - 0.03 * tremor);
                        float glintA = muzzle * (0.38F + 0.52F * tremor);
                        quad(glow, mat, focalPos.add(dir.scale(0.015)), camRight.scale(glintLen), camUp.scale(glintW), 0.698F, 0.886F, 1.000F, glintA);
                        quad(glow, mat, focalPos.add(dir.scale(0.015)), camRight.scale(glintW), camUp.scale(glintLen * 0.85), 1.000F, 0.992F, 0.941F, glintA * 0.90F);
                     }

                  }

               }

            }

            flush(buffers, glowType);

            VertexConsumer lines = buffers.getBuffer(ZoltraakRenderTypes.LIGHT);

            if (drawnCircleAlpha > 0.001F) {
               ProceduralMagicCircleEmitter.emitFloatingSparks(
                  lines, mat, circleCenter, dir, u, v, side,
                  radius, rawAge, ProceduralMagicCircleEmitter.singleStageT(rawAge, chargeTicks, shot), drawnCircleAlpha, e.black(), fpCircle
               );
            }

            if (shot < 0.0F) {

               // Charge convergence: swirling 3D mana dust motes, 4-point sparkles & inward suction streams
               emitChargeConvergenceSpirals(
                  lines, mat, circleCenter, dir, u, v, side, camRight, camUp, rawAge, charge, tremor, e.scale(), fpCircle, first, e.mode(), false,
                  0.839F, 0.941F, 1.000F, 0.369F, 0.651F, 1.000F
               );

            }

            if (e.fired() && shot >= 0.0F) {

               if (hasBeam) {

                  Vec3 a = primaryCenter;

                  // Delicate MADHOUSE perimeter mana wisps tinted Periwinkle-Cobalt (#6376C5) & Ice-White (#D8ECFF)

                  double coreRadius = (first ? 0.34 : 0.48) * e.scale() * Math.max(0.24F, widthScale);

                  for (int k = 0; k < 8; k++) {

                     double z = (shot * 8.5F + k * 5.43) % Math.max(1.0, beamHead);

                     double r = (coreRadius * 1.16 + 0.07 * Math.sin(t * 0.9 + k));

                     Vec3 radial = ring(u, v, k * 2.1 + t * 0.16, r);

                     boolean iceTint = (k % 2 == 0);

                     ribbon(

                        lines,

                        mat,

                        a.add(dir.scale(Math.max(0.0, z - 2.6))).add(radial),

                        a.add(dir.scale(z)).add(radial),

                        side,

                        0.008F * e.scale(),

                        energy * 0.36F,

                        iceTint ? 0.784F : 0.388F,

                        iceTint ? 0.880F : 0.463F,

                        iceTint ? 0.980F : 0.773F

                     );

                  }

                  // Twin razor-thin expanding Mach shock rings pulsing off the magic circle on launch
                  if (!fpCircle.reduceVisuals()) {
                     for (int k = 0; k < 2; k++) {
                        float ringAge = shot - k * 1.6F;
                        double z = ringAge * 4.2;
                        if (ringAge > 0.10F && z > 0.35 && z < beamHead) {
                           float ringFade = (1.0F - ease(ringAge / 9.0F)) * energy;
                           if (ringFade > 0.015F) {
                              double r = (0.68 + ringAge * 0.095) * e.scale();
                              arc(lines, mat, a.add(dir.scale(z)), u, v, r, 0.012F * e.scale(), ringFade * 0.44F, 0.650F, 0.805F, 0.960F, Math.PI * 2.0);
                           }
                        }
                     }
                  }

               }

               double spineStart = fpCircle.reduceVisuals() ? Math.min(beamHead * 0.5, 0.95) : 0.2;
               if (shot > 5.0F && shot < 18.0F && beamHead > spineStart + 0.05) {

                  float aRibbon = (1.0F - ease((shot - 5.0F) / 13.0F)) * 0.22F * energy;

                  ribbon(lines, mat, primaryCenter.add(dir.scale(spineStart)), primaryCenter.add(dir.scale(beamHead)), side, 0.016F * e.scale(), aRibbon, 0.388F, 0.463F, 0.773F);

               }

            }

            float dt = t - e.impactAge();
            if (e.fired() && e.impact() && dt >= 0.0F && dt < ZoltraakImpactFx.IMPACT_DURATION) {
               ZoltraakImpactFx.renderImpact(
                  buffers, mat, lines, origin, e.end(), e.normal(), u, camera, camRight, camUp,
                  t, dt, e.scale(), e.black(), e.mode() == ZoltraakMode.LARGE
               );
            } else {
               flush(buffers, ZoltraakRenderTypes.LIGHT);
            }

            pose.popPose();

         }

      }

   }

   private static void emitWhiteBeam(
      MultiBufferSource buffers, Matrix4f mat, Vec3 primaryCenter, Vec3 dir, Vec3 side,
      ZoltraakRenderPass.FirstPersonCircleView fpCircle, boolean first, float scale, float widthScale, double beamHead, float t, float energy
   ) {
      double startAdvance = fpCircle.reduceVisuals() ? Math.min(0.35, beamHead * 0.30) : 0.0;
      Vec3 a = primaryCenter.add(dir.scale(startAdvance));
      Vec3 b = primaryCenter.add(dir.scale(beamHead));
      float actualLen = (float) Math.max(0.05, beamHead - startAdvance);
      float fpBeamTaper = fpCircle.reduceVisuals()
         ? ("EDGE_ONLY".equals(fpCircle.mode()) ? 1.0F : Mth.clamp(1.0F - fpCircle.opacity() * 0.55F, 0.35F, 0.90F))
         : 0.0F;
      if (ZoltraakCinematicShaders.zoltraak != null) {
         ZoltraakCinematicShaders.zoltraak.safeGetUniform("BeamOptions").set(fpBeamTaper, actualLen, t, 1.0F);
      }
      VertexConsumer beam = buffers.getBuffer(ZoltraakRenderTypes.ZOL_BEAM);
      double beamHalfWidth = (fpCircle.reduceVisuals() ? 0.88 : (first ? 1.20 : 1.65)) * scale * Math.max(0.18F, widthScale);
      beamQuad(beam, mat, a, b, side.scale(beamHalfWidth), t / 64.0F, energy, actualLen, (float) beamHalfWidth);
      flush(buffers, ZoltraakRenderTypes.ZOL_BEAM);
   }

   private static void arc(

      VertexConsumer b, Matrix4f m, Vec3 center, Vec3 u, Vec3 v, double r, float width, float alpha, float red, float green, float blue, double sweep

   ) {

      for (int i = 0; i < 96; i++) {

         double a = i * sweep / 96.0;

         double c = (i + 1) * sweep / 96.0;

         Vec3 p = center.add(ring(u, v, a, r));

         Vec3 q = center.add(ring(u, v, c, r));

         ribbon(b, m, p, q, ring(u, v, (a + c) / 2.0, 1.0), width, alpha, red, green, blue);

      }

   }

   /**
    * Emits Studio MADHOUSE charge-up mana gathering VFX into the already-open LIGHT buffer:
    *   1. Tightening helical convergence spirals
    *   2. 56 swirling 3D mana dust motes & 4-point anime sparkles accelerating nonlinearly into the center
    *   3. 28 curved inward suction filaments
    *   4. Final 0.35s breath-holding focal collapse ring
    */
   static void emitChargeConvergenceSpirals(
      VertexConsumer lines, Matrix4f mat, Vec3 anchorCenter, Vec3 dir, Vec3 u, Vec3 v, Vec3 side,
      Vec3 camRight, Vec3 camUp, float rawAge, float charge, float tremor, float scale,
      ZoltraakRenderPass.FirstPersonCircleView fpCircle, boolean first, ZoltraakMode mode, boolean black,
      float spiralR, float spiralG, float spiralB,
      float streamR, float streamG, float streamB
   ) {
      boolean singleFp = first && mode == ZoltraakMode.SINGLE;
      float alphaScale = (!singleFp || !fpCircle.reduceVisuals()) ? 1.0F
         : ("EDGE_ONLY".equals(fpCircle.mode()) ? 0.0F : Mth.clamp(fpCircle.opacity() * ("MINIMAL".equals(fpCircle.mode()) ? 0.55F : 0.85F), 0.0F, 1.0F));
      if (alphaScale <= 0.004F) {
         return;
      }

      double radiusScale = singleFp ? fpCircle.radiusScale() : 1.0;
      double spinSign = black ? 1.0 : -1.0;

      // 1. 5 Tightening Helical Mana Spirals drawing energy inward to the focal point
      for (int k = 0; k < 5; k++) {
         for (int j = 0; j < 18; j++) {
            double p = j / 18.0;
            double q = (j + 1) / 18.0;
            double a = k * Math.PI * 2.0 / 5.0 + spinSign * rawAge * 0.14;
            double collapse = (0.82 - 0.36 * charge - 0.16 * tremor) * scale * radiusScale;
            Vec3 pa = anchorCenter.add(ring(u, v, a + p * 1.55 * -spinSign, collapse * (1.0 - p) + 0.04 * radiusScale));
            Vec3 pb = anchorCenter.add(ring(u, v, a + q * 1.55 * -spinSign, collapse * (1.0 - q) + 0.04 * radiusScale));
            ribbon(
               lines, mat, pa, pb, ring(u, v, a + p * 1.55 * -spinSign, 1.0),
               (float) (0.022 * radiusScale * Math.sin(p * Math.PI)),
               (0.45F + 0.45F * charge) * alphaScale, spiralR, spiralG, spiralB
            );
         }
      }

      // 2. 56 Swirling 3D Mana Dust Motes & 4-Point Anime Sparkles accelerating into anchorCenter
      int moteCount = singleFp && fpCircle.reduceVisuals() ? 28 : 56;
      Vec3 camFwd = camRight.cross(camUp);
      for (int k = 0; k < moteCount; k++) {
         double speed = 0.058 + (k % 5) * 0.014 + tremor * 0.028;
         double p = (rawAge * speed + k * 0.6180339887) % 1.0;
         double inv = 1.0 - p;
         double radEase = inv * inv; // Nonlinear suction acceleration: gentle drift outside -> swift pull into center
         double zEase = inv * Math.sqrt(inv);

         double rMax = (1.55 + (k % 7) * 0.27) * scale * radiusScale;
         double zMax = (((k * 17) % 11) / 10.0 - 0.45) * 1.95 * scale * radiusScale;
         double swirl = -spinSign * p * (1.15 + (k % 3) * 0.32);
         double ang = k * 2.3999632 + swirl;

         Vec3 pos = anchorCenter.add(ring(u, v, ang, rMax * radEase)).add(dir.scale(zMax * zEase));

         // Previous point along the spiral path for crisp micro-comet suction tail
         double pPrev = Math.max(0.0, p - 0.065);
         double invPrev = 1.0 - pPrev;
         double angPrev = k * 2.3999632 + (-spinSign * pPrev * (1.15 + (k % 3) * 0.32));
         Vec3 tailPos = anchorCenter.add(ring(u, v, angPrev, rMax * invPrev * invPrev)).add(dir.scale(zMax * invPrev * Math.sqrt(invPrev)));

         float env = (float) Math.sin(p * Math.PI);
         float moteAlpha = Mth.clamp(env * (0.48F + 0.52F * charge) * (0.88F + 0.32F * tremor) * alphaScale, 0.0F, 1.0F);
         if (moteAlpha <= 0.015F) continue;

         // Studio MADHOUSE 4-tone sparkle palette
         float mr, mg, mb;
         int tone = k & 3;
         if (black) {
            if (tone == 0) { mr = 0.878F; mg = 0.639F; mb = 1.000F; }       // #E0A3FF Spark Violet
            else if (tone == 1) { mr = 0.784F; mg = 0.427F; mb = 0.843F; }  // #C86DD7 Bright Orchid
            else if (tone == 2) { mr = 0.541F; mg = 0.169F; mb = 0.886F; }  // #8A2BE2 Electric Violet
            else { mr = 0.600F; mg = 0.000F; mb = 0.302F; }                 // #99004D Crimson-Magenta
         } else {
            if (tone == 0) { mr = 1.000F; mg = 1.000F; mb = 1.000F; }       // #FFFFFF Pure White
            else if (tone == 1) { mr = 1.000F; mg = 0.992F; mb = 0.941F; }  // #FFFDF0 Warm White-Gold
            else if (tone == 2) { mr = 0.682F; mg = 0.886F; mb = 1.000F; }  // #AEE2FF Electric Sky-Cyan
            else { mr = 0.369F; mg = 0.471F; mb = 0.816F; }                 // #5E78D0 Periwinkle-Cobalt
         }

         double moteSize = (0.016 + (k % 4) * 0.0085) * scale * radiusScale * (0.55 + 0.65 * env);

         // Micro-comet suction tail showing inward flow direction
         Vec3 motionDir = pos.subtract(tailPos);
         if (motionDir.lengthSqr() > 1.0E-5) {
            Vec3 tailSide = motionDir.cross(camFwd);
            tailSide = tailSide.lengthSqr() > 1.0E-5 ? tailSide.normalize() : side;
            ribbon(lines, mat, tailPos, pos, tailSide, (float) (moteSize * 0.42), moteAlpha * 0.55F, mr, mg, mb);
         }

         // Crisp camera-aligned 4-point anime sparkle (every 3rd mote) or luminous diamond dust speck
         if (k % 3 == 0) {
            emitSparkleStar(lines, mat, pos, camRight, camUp, moteSize * 2.15, moteSize * 0.36, moteAlpha, mr, mg, mb);
         } else {
            emitDiamondMote(lines, mat, pos, camRight, camUp, moteSize, moteAlpha * 0.95F, mr, mg, mb);
         }
      }

      // 3. 28 Curved Inward Mana Suction Streams accelerating straight into anchorCenter
      for (int k = 0; k < 28; k++) {
         double p = (rawAge * (0.068 + tremor * 0.024) + k * 0.6180339) % 1.0;
         double inv = 1.0 - p;
         double a = k * 2.3999632 - spinSign * p * 0.65;
         double r = (Math.pow(inv, 1.55) * 2.15 + 0.05) * scale * radiusScale;
         double rTail = r + (0.14 + 0.34 * p) * scale * radiusScale;
         double zOff = (((k % 5) - 2) * 0.16 - 0.20) * scale * radiusScale * inv;
         Vec3 head = anchorCenter.add(ring(u, v, a, r)).add(dir.scale(zOff));
         Vec3 tail = anchorCenter.add(ring(u, v, a + spinSign * 0.08, rTail)).add(dir.scale(zOff * 1.15));
         ribbon(
            lines, mat, tail, head, side,
            (float) ((0.011 + 0.005 * tremor) * radiusScale * scale),
            (float) (Math.sin(p * Math.PI) * (0.45 + 0.45 * charge) * (0.85 + 0.30 * tremor)) * alphaScale,
            streamR, streamG, streamB
         );
      }

      // 4. Final 0.35s Breath-Holding Focal Collapse Ring pinching tightly onto the center point
      if (tremor > 0.02F) {
         double rCollapse = (0.64 - 0.54 * tremor) * scale * radiusScale;
         float ringAlpha = (float) Math.sin(tremor * Math.PI) * 0.62F * alphaScale;
         if (ringAlpha > 0.015F && rCollapse > 0.04) {
            arc(lines, mat, anchorCenter.add(dir.scale(0.02)), u, v, rCollapse, (float) (0.011 * scale * radiusScale), ringAlpha, spiralR, spiralG, spiralB, Math.PI * 2.0);
         }
      }
   }

   private static void emitDiamondMote(
      VertexConsumer b, Matrix4f m, Vec3 c, Vec3 right, Vec3 up,
      double size, float alpha, float r, float g, float blue
   ) {
      Vec3 pr = right.scale(size);
      Vec3 pu = up.scale(size);
      Vec3 top = c.add(pu), bot = c.subtract(pu), lft = c.subtract(pr), rgt = c.add(pr);
      tri(b, m, top, rgt, bot, r, g, blue, alpha);
      tri(b, m, top, bot, lft, r, g, blue, alpha);
   }

   private static void emitSparkleStar(
      VertexConsumer b, Matrix4f m, Vec3 c, Vec3 right, Vec3 up,
      double armLen, double armHalfW, float alpha, float r, float g, float blue
   ) {
      // Horizontal slender diamond spike
      Vec3 hl = c.subtract(right.scale(armLen)), hr = c.add(right.scale(armLen));
      Vec3 ht = c.add(up.scale(armHalfW)), hb = c.subtract(up.scale(armHalfW));
      tri(b, m, hl, ht, hr, r, g, blue, alpha);
      tri(b, m, hl, hr, hb, r, g, blue, alpha);
      // Vertical slender diamond spike
      Vec3 vt = c.add(up.scale(armLen)), vb = c.subtract(up.scale(armLen));
      Vec3 vl = c.subtract(right.scale(armHalfW)), vr = c.add(right.scale(armHalfW));
      tri(b, m, vt, vr, vb, r, g, blue, alpha);
      tri(b, m, vt, vb, vl, r, g, blue, alpha);
   }

   private static void ribbon(VertexConsumer b, Matrix4f m, Vec3 a, Vec3 c, Vec3 side, float width, float alpha, float r, float g, float blue) {

      Vec3 w = side.scale(width);

      tri(b, m, a.subtract(w), a.add(w), c.add(w), r, g, blue, alpha);

      tri(b, m, a.subtract(w), c.add(w), c.subtract(w), r, g, blue, alpha);

   }

   private static void tri(VertexConsumer b, Matrix4f m, Vec3 a, Vec3 c, Vec3 d, float r, float g, float blue, float alpha) {
      float rc = Mth.clamp(r, 0.0F, 1.0F);
      float gc = Mth.clamp(g, 0.0F, 1.0F);
      float bc = Mth.clamp(blue, 0.0F, 1.0F);
      float ac = Mth.clamp(alpha, 0.0F, 1.0F);
      b.addVertex(m, (float)a.x, (float)a.y, (float)a.z).setColor(rc, gc, bc, ac);
      b.addVertex(m, (float)c.x, (float)c.y, (float)c.z).setColor(rc, gc, bc, ac);
      b.addVertex(m, (float)d.x, (float)d.y, (float)d.z).setColor(rc, gc, bc, ac);
   }

   private static void quad(VertexConsumer b, Matrix4f m, Vec3 c, Vec3 u, Vec3 v, float r, float g, float blue, float a) {

      tex(b, m, c.subtract(u).subtract(v), 0.0F, 1.0F, r, g, blue, a);

      tex(b, m, c.add(u).subtract(v), 1.0F, 1.0F, r, g, blue, a);

      tex(b, m, c.add(u).add(v), 1.0F, 0.0F, r, g, blue, a);

      tex(b, m, c.subtract(u).add(v), 0.0F, 0.0F, r, g, blue, a);

   }

   private static void beamQuad(VertexConsumer b, Matrix4f m, Vec3 a, Vec3 c, Vec3 w, float age, float alpha, float span, float halfWidth) {
      float ageNorm = Mth.clamp(age, 0.0F, 1.0F);
      float spanNorm = Mth.clamp((float) Math.sqrt(Math.max(span, 0.0F) / 256.0F) + (0.5F / 255.0F), 1.0F / 255.0F, 1.0F);
      float widthNorm = Mth.clamp(halfWidth / 16.0F, 0.0F, 1.0F);

      tex(b, m, a.subtract(w), 0.0F, 0.0F, ageNorm, spanNorm, widthNorm, alpha);
      tex(b, m, c.subtract(w), 1.0F, 0.0F, ageNorm, spanNorm, widthNorm, alpha);
      tex(b, m, c.add(w), 1.0F, 1.0F, ageNorm, spanNorm, widthNorm, alpha);
      tex(b, m, a.add(w), 0.0F, 1.0F, ageNorm, spanNorm, widthNorm, alpha);
   }

   private static void tex(VertexConsumer b, Matrix4f m, Vec3 p, float u, float v, float r, float g, float blue, float a) {
      b.addVertex(m, (float)p.x, (float)p.y, (float)p.z)
         .setUv(u, v)
         .setColor(Mth.clamp(r, 0.0F, 1.0F), Mth.clamp(g, 0.0F, 1.0F), Mth.clamp(blue, 0.0F, 1.0F), Mth.clamp(a, 0.0F, 1.0F));
   }

   private static void flush(MultiBufferSource b, RenderType t) {

      ZoltraakRenderPass.endBatchWithBloom(b, t,
         com.frierenflight.zoltraakcinematic.config.ZoltraakCinematicClientConfig.getZoltraakGlow());

   }

}

