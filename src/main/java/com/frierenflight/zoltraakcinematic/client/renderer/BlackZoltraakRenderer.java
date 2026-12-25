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
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider.Context;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;

public final class BlackZoltraakRenderer<T extends Entity & IZoltraakVisualEntity> extends EntityRenderer<T> {
   public BlackZoltraakRenderer(Context c) {
      super(c);
      this.shadowRadius = 0.0F;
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
      if (ZoltraakRenderPass.getSpellBloomScale(e) <= 0.004F) {
         return;
      }
      float rawAge = e.rawAge(partial);
      float chargeTicks = (float) e.chargeTicks();
      float t = e.age(partial);
      float shot = t - 14.0F;
      Minecraft mc = Minecraft.getInstance();
      boolean first = mc.player != null && e.casterId() == mc.player.getId() && mc.getCameraEntity() == mc.player && mc.options.getCameraType().isFirstPerson();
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

      double radius = (e.mode() == ZoltraakMode.LARGE ? 6.2 : (e.mode() == ZoltraakMode.RAPID ? 1.15 : 1.85 * e.scale())) * SpellMath.animeCircleSnapScale(rawAge, chargeTicks);
      ZoltraakRenderPass.FirstPersonCircleView fpCircle = ZoltraakRenderPass.FirstPersonCircleView.resolve(e);
      if (first && e.mode() == ZoltraakMode.SINGLE) {
         radius *= fpCircle.radiusScale();
      }

      if (first && e.mode() == ZoltraakMode.RAPID) {
         radius *= 0.6;
      }

      Vec3 primaryCenter = dir.scale(first && e.mode() == ZoltraakMode.SINGLE ? fpCircle.offsetForward() : 0.03);
      float tremor = SpellMath.animeAnticipationTremor(rawAge, chargeTicks);
      Vec3 circleCenter = primaryCenter;
      if (tremor > 0.001F && !fpCircle.reduceVisuals()) {
         double jitU = (Math.sin(rawAge * 29.0) * 0.024 + Math.cos(rawAge * 47.0) * 0.015) * tremor * e.scale();
         double jitV = (Math.cos(rawAge * 33.0) * 0.024 + Math.sin(rawAge * 53.0) * 0.015) * tremor * e.scale();
         circleCenter = primaryCenter.add(u.scale(jitU)).add(v.scale(jitV));
      }
      double snapRot = SpellMath.animeCircleSnapRotation(rawAge) / 0.38;
      boolean viewedFromBehind = camera.subtract(primaryCenter).dot(dir) < 0.0;
      float charge = ease(t / 14.0F);
      float widthScale = e.fired() && shot >= 0.0F ? SpellMath.animeBeamWidthScale(shot) : 0.0F;
      float energy = e.fired() && shot >= 0.0F ? SpellMath.animeBeamEnergy(shot) : 0.0F;
      float muzzle = shot < 0.0F ? charge * (0.85F + 0.25F * tremor) : Math.max((float)Math.exp(-Math.max(0.0F, shot) * 0.28), energy * 0.85F);
      double head = (e.fired() && shot >= 0.0F) ? Math.min(fpCircle.maxBeamReach(e.length()), e.beamFront(partial)) : 0.0;
      double halfWidth = (first ? 1.12 : 1.55) * e.scale() * Math.max(0.18F, widthScale);
      double startAdvance = fpCircle.reduceVisuals() ? Math.min(0.24, head * 0.35) : (first ? 0.50 : 0.06);
      boolean hasBeam = e.fired() && shot >= 0.0F && head > 0.0 && energy > 0.0F && widthScale > 0.005F;
      boolean canDrawBeamQuad = hasBeam && head > startAdvance + 0.05;

      // When viewed from behind (including first-person), render translucent/additive Dark Beam BEFORE BLACK_CIRCLE
      // so the farther Void Core never paints over the closer magic circle.
      if (viewedFromBehind && canDrawBeamQuad) {
         emitTwoPassDarkBeam(buffers, mat, primaryCenter, dir, u, v, side, camera, startAdvance, head, halfWidth, t, energy);
      }

      float drawnCircleAlpha = circleAlpha * (e.mode() == ZoltraakMode.SINGLE ? fpCircle.phase2CircleAlphaScale() : 1.0F);
      if (drawnCircleAlpha > 0.001F) {
         float stageT = ProceduralMagicCircleEmitter.singleStageT(rawAge, chargeTicks, shot);
         VertexConsumer b = buffers.getBuffer(ZoltraakRenderTypes.BLACK_CIRCLE);
         ProceduralMagicCircleEmitter.emit3DStack(
            b, mat, circleCenter, dir, u, v,
            radius, snapRot, stageT, drawnCircleAlpha, true,
            first && e.mode() == ZoltraakMode.SINGLE, false, fpCircle, viewedFromBehind
         );
         flush(buffers, ZoltraakRenderTypes.BLACK_CIRCLE);
      }

      // Muzzle flash: Additive Electric Violet/Orchid/Crimson rays FIRST, then Normal-Blend Void Black singularity (#050208) ON TOP
      double muzzleSizeScale = e.mode() == ZoltraakMode.SINGLE ? fpCircle.phase2MuzzleSizeScale() : (first ? 0.72 : 1.0);
      muzzle *= e.mode() == ZoltraakMode.SINGLE ? fpCircle.phase2MuzzleAlphaScale() : (first ? 0.75F : 1.0F);
      if (muzzle > 0.003F && muzzleSizeScale > 0.01) {
         double size = (0.17 + charge * 0.35 + (shot >= 0.0F ? 0.6 * Math.exp(-shot * 0.22) : 0.0)) * muzzleSizeScale * e.scale();

         // 1. Additive Electric Violet (#8A2BE2), Bright Orchid (#C86DD7), and Crimson-Magenta (#99004D) rays & outer halo
         VertexConsumer addGlow = buffers.getBuffer(ZoltraakRenderTypes.ZOL_GLOW);
         if (shot >= 0.0F) {
            quad(addGlow, mat, primaryCenter, camRight.scale(size * 2.35), camUp.scale(size * 2.35), 0.361F, 0.086F, 0.306F, muzzle * 0.42F);
            quad(addGlow, mat, primaryCenter.add(dir.scale(0.035)), camRight.scale(size * 1.15), camUp.scale(size * 1.15), 0.541F, 0.169F, 0.886F, muzzle * 0.72F);
            if (com.frierenflight.zoltraakcinematic.config.ZoltraakCinematicClientConfig.isLensFlaresEnabled()) {
               quad(addGlow, mat, primaryCenter.add(dir.scale(0.04)), camRight.scale(size * 3.5), camUp.scale(size * 0.14), 0.784F, 0.427F, 0.843F, muzzle * 0.76F);
               quad(addGlow, mat, primaryCenter.add(dir.scale(0.04)), camRight.scale(size * 0.11), camUp.scale(size * 2.0), 0.600F, 0.000F, 0.302F, muzzle * 0.58F);
            }
         } else {
            // Condensing abyssal accretion aura + 4-point violet/crimson glint compressing tightly right before discharge
            float pinch = 1.0F - 0.30F * tremor;
            Vec3 focalPos = circleCenter.add(dir.scale(0.025));
            quad(addGlow, mat, focalPos, camRight.scale(size * 0.95 * pinch), camUp.scale(size * 0.95 * pinch), 0.541F, 0.169F, 0.886F, muzzle * (0.52F + 0.28F * tremor));
            if (com.frierenflight.zoltraakcinematic.config.ZoltraakCinematicClientConfig.isLensFlaresEnabled() && charge > 0.22F) {
               double glintLen = size * (1.05 + 0.95 * tremor);
               double glintW = size * (0.095 - 0.03 * tremor);
               float glintA = muzzle * (0.42F + 0.48F * tremor);
               quad(addGlow, mat, focalPos.add(dir.scale(0.008)), camRight.scale(glintLen), camUp.scale(glintW), 0.784F, 0.427F, 0.843F, glintA);
               quad(addGlow, mat, focalPos.add(dir.scale(0.008)), camRight.scale(glintW), camUp.scale(glintLen * 0.85), 0.600F, 0.000F, 0.302F, glintA * 0.82F);
            }
         }
         flush(buffers, ZoltraakRenderTypes.ZOL_GLOW);

         // 2. Normal-Blend Pitch Void Black (#050208) Singularity Core ON TOP so muzzle center eats light instead of turning white
         VertexConsumer darkCoreGlow = buffers.getBuffer(ZoltraakRenderTypes.BLACK_GLOW);
         if (shot >= 0.0F) {
            quad(darkCoreGlow, mat, primaryCenter.add(dir.scale(0.055)), camRight.scale(size * 0.62), camUp.scale(size * 0.62), 0.020F, 0.008F, 0.031F, muzzle * 0.94F);
         } else {
            float pinch = 1.0F - 0.28F * tremor;
            quad(darkCoreGlow, mat, circleCenter.add(dir.scale(0.04)), camRight.scale(size * 0.44 * pinch), camUp.scale(size * 0.44 * pinch), 0.020F, 0.008F, 0.031F, muzzle * (0.82F + 0.16F * tremor));
         }
         flush(buffers, ZoltraakRenderTypes.BLACK_GLOW);
      }

      if (!viewedFromBehind && canDrawBeamQuad) {
         emitTwoPassDarkBeam(buffers, mat, primaryCenter, dir, u, v, side, camera, startAdvance, head, halfWidth, t, energy);
      }

      VertexConsumer lines = buffers.getBuffer(ZoltraakRenderTypes.LIGHT);

      if (drawnCircleAlpha > 0.001F) {
         ProceduralMagicCircleEmitter.emitFloatingSparks(
            lines, mat, circleCenter, dir, u, v, side,
            radius, rawAge, ProceduralMagicCircleEmitter.singleStageT(rawAge, chargeTicks, shot), drawnCircleAlpha, true, fpCircle
         );
      }

      if (shot < 0.0F) {
         // Charge convergence: swirling 3D abyssal mana motes, 4-point violet/crimson sparkles & inward suction streams
         ZoltraakRenderer.emitChargeConvergenceSpirals(
            lines, mat, circleCenter, dir, u, v, side, camRight, camUp, rawAge, charge, tremor, e.scale(), fpCircle, first, e.mode(), true,
            0.541F, 0.169F, 0.886F, 0.784F, 0.427F, 0.843F
         );
      }

      if (e.fired() && shot >= 0.0F) {
         if (hasBeam) {
            Vec3 a = primaryCenter;
            double outerCylR = halfWidth * 0.31;

            // Layer 4 Dual-Tone Perimeter Sparks orbiting STRICTLY OUTSIDE the Void Black cylinder (never cutting across the black core!)
            for (int k = 0; k < 10; k++) {
               double z = (shot * 7.8F + k * 5.83) % Math.max(1.0, head);
               double r = outerCylR + (0.20 + 0.14 * Math.sin(t * 0.8 + k)) * e.scale();
               Vec3 radial = ring(u, v, k * 2.4 + t * 0.14, r);
               // Only emit perimeter sparks along the cylinder silhouette flanks (away from camera-facing center line)
               double sideAlign = Math.abs(radial.normalize().dot(side));
               if (sideAlign < 0.48) continue;
               boolean crimson = (k % 3 == 0);
               float sr = crimson ? 0.600F : 0.878F;
               float sg = crimson ? 0.000F : 0.639F;
               float sb = crimson ? 0.302F : 1.000F;
               ribbon(
                  lines, mat,
                  a.add(dir.scale(Math.max(0.0, z - 2.1))).add(radial),
                  a.add(dir.scale(z)).add(radial),
                  side, (crimson ? 0.011F : 0.009F) * e.scale(), energy * 0.68F * (float) sideAlign, sr, sg, sb
               );
            }

            // Travelling Electric Violet (#8A2BE2) compression shock rings strictly wrapping OUTSIDE the black cylinder
            for (int k = 0; k < 3; k++) {
               double z = shot * 3.4 - k * 6.5;
               if (!(z < 0.35) && !(z > head)) {
                  double r = outerCylR + (0.24 + Math.max(0.0F, shot - k * 2.0F) * 0.08) * e.scale();
                  arc(lines, mat, a.add(dir.scale(z)), u, v, r, 0.014F * e.scale(), energy * 0.48F, 0.541F, 0.169F, 0.886F, Math.PI * 2);
               }
            }
         }
      }

      float dt = t - e.impactAge();
      if (e.fired() && e.impact() && dt >= 0.0F && dt < ZoltraakImpactFx.IMPACT_DURATION) {
         ZoltraakImpactFx.renderImpact(
            buffers, mat, lines, origin, e.end(), e.normal(), u, camera, camRight, camUp,
            t, dt, e.scale(), true, e.mode() == ZoltraakMode.LARGE
         );
      } else {
         flush(buffers, ZoltraakRenderTypes.LIGHT);
      }

      pose.popPose();
   }

   /**
    * Renders Qual's 2-Pass MADHOUSE Dark Beam:
    *   Pass 1 (BLACK_BEAM, Normal Blend): Subtle Deep Indigo shadow veil + True 3D Fresnel Cylinder
    *     whose facing center is opaque Void Black (#050208) devouring background light.
    *   Pass 2 (BLACK_BEAM_AURA, Additive Blend): Blazing HDR Electric Violet (#8A2BE2 -> #C86DD7)
    *     Fresnel Rim + Wide Deep Indigo/Magenta (#2E0854 -> #5C164E) Outer Aura + Voronoi Sparks.
    */
   private static void emitTwoPassDarkBeam(
      MultiBufferSource buffers, Matrix4f mat, Vec3 primaryCenter, Vec3 dir, Vec3 u, Vec3 v, Vec3 side, Vec3 camera,
      double startAdvance, double head, double halfWidth, float t, float energy
   ) {
      double tipOver = Math.min(halfWidth * 0.20, (head - startAdvance) * 0.15);
      Vec3 beamStart = primaryCenter.add(dir.scale(startAdvance));
      Vec3 beamEnd = primaryCenter.add(dir.scale(head + tipOver));
      float ageNorm = Mth.clamp(t / 64.0F, 0.0F, 1.0F);
      double actualLen = Math.max(0.05, head - startAdvance);

      // Pass 1 (Normal Blend): Outer shadow wrap (uv.y 0..1) + 3D Fresnel Void Cylinder (uv.y 2..3)
      VertexConsumer darkCore = buffers.getBuffer(ZoltraakRenderTypes.BLACK_BEAM);
      beamQuad(darkCore, mat, beamStart, beamEnd, side.scale(halfWidth), ageNorm, energy, (float) halfWidth, 0.0F);
      volumeCylinder(darkCore, mat, primaryCenter, dir, u, v, camera, startAdvance, head, halfWidth, t, energy);
      flush(buffers, ZoltraakRenderTypes.BLACK_BEAM);

      // Pass 2 (Additive Blend): Electric Violet Rim + Wide Deep Indigo/Magenta Aura + Voronoi Sparks (uv.y 4..5)
      if (actualLen > 0.05) {
         VertexConsumer aura = buffers.getBuffer(ZoltraakRenderTypes.BLACK_BEAM_AURA);
         beamQuad(aura, mat, beamStart, beamEnd, side.scale(halfWidth * 1.18), ageNorm, energy, (float) (halfWidth * 1.18), 4.0F);
         flush(buffers, ZoltraakRenderTypes.BLACK_BEAM_AURA);
      }
   }

   /** Emits a smooth 3D Fresnel cylindrical column with rounded hemispherical tip cap (uv.y in [2.0, 3.0]). */
   private static void volumeCylinder(
      VertexConsumer b, Matrix4f m, Vec3 anchor, Vec3 axis, Vec3 u, Vec3 v, Vec3 camera,
      double startZ, double endZ, double halfWidth, float t, float energy
   ) {
      double length = endZ - startZ;
      if (length <= 0.08) {
         return;
      }
      int sides = 48;
      int bodySegs = 12;
      int capSegs = 5;
      float decayPinch = 1.0F - Mth.clamp(energy / 0.72F, 0.0F, 1.0F);
      double pinchScale = Mth.lerp(decayPinch, 1.0F, 0.56F);
      double cylRadius = halfWidth * 0.295 * pinchScale;
      double capRadius = Math.min(cylRadius, length * 0.28);

      Vec3[][] rings = new Vec3[bodySegs + capSegs + 1][sides + 1];
      float[] xs = new float[rings.length];

      for (int j = 0; j < rings.length; j++) {
         double p = Math.min(1.0, (double) j / bodySegs);
         double z = startZ + length * p;
         double rad = cylRadius * (0.94 + 0.06 * Math.min(1.0, p * 6.0));
         if (j > bodySegs) {
            double a = (j - bodySegs) * (Math.PI * 0.5) / capSegs;
            z = endZ + capRadius * Math.sin(a);
            rad = cylRadius * Math.cos(a);
         }
         xs[j] = (float) ((z - startZ) / Math.max(length, 0.01));

         for (int k = 0; k <= sides; k++) {
            double ang = k * Math.PI * 2.0 / sides;
            double ripple = 1.0 + 0.008 * Math.sin(p * 24.0 - t * 0.45 + Math.cos(ang) * 2.0);
            rings[j][k] = anchor.add(axis.scale(z)).add(ring(u, v, ang, rad * ripple));
         }
      }

      float ageNorm = Mth.clamp(t / 64.0F, 0.0F, 1.0F);
      float spanNorm = Mth.clamp((float) Math.sqrt(Math.max(length, 0.01) / 256.0) + (0.5F / 255.0F), 1.0F / 255.0F, 1.0F);
      float widthNorm = Mth.clamp((float) halfWidth / 16.0F, 0.0F, 1.0F);

      for (int j = 0; j < rings.length - 1; j++) {
         for (int k = 0; k < sides; k++) {
            Vec3 pA = rings[j][k];
            Vec3 pC = rings[j + 1][k];
            Vec3 pD = rings[j + 1][k + 1];
            Vec3 pE = rings[j][k + 1];
            Vec3 normal = pC.subtract(pA).cross(pE.subtract(pA));
            Vec3 center = pA.add(pC).add(pD).add(pE).scale(0.25);
            Vec3 rel = center.subtract(anchor);
            Vec3 radVec = rel.subtract(axis.scale(rel.dot(axis)));
            if (normal.dot(radVec) < 0.0) {
               normal = normal.scale(-1.0);
            }
            if (normal.dot(camera.subtract(center)) <= 0.0) {
               continue;
            }
            float y0 = 2.0F + (float) k / sides;
            float y1 = 2.0F + (float) (k + 1) / sides;
            tex(b, m, pA, xs[j], y0, ageNorm, spanNorm, widthNorm, energy);
            tex(b, m, pC, xs[j + 1], y0, ageNorm, spanNorm, widthNorm, energy);
            tex(b, m, pD, xs[j + 1], y1, ageNorm, spanNorm, widthNorm, energy);
            tex(b, m, pE, xs[j], y1, ageNorm, spanNorm, widthNorm, energy);
         }
      }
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

   private static void beamQuad(VertexConsumer b, Matrix4f m, Vec3 a, Vec3 c, Vec3 w, float age, float alpha, float halfWidth, float vOffset) {
      float actualLen = (float) Math.max(0.05, a.distanceTo(c));
      float ageNorm = Mth.clamp(age, 0.0F, 1.0F);
      float spanNorm = Mth.clamp((float) Math.sqrt(actualLen / 256.0F) + (0.5F / 255.0F), 1.0F / 255.0F, 1.0F);
      float widthNorm = Mth.clamp(halfWidth / 16.0F, 0.0F, 1.0F);
      tex(b, m, a.subtract(w), 0.0F, vOffset, ageNorm, spanNorm, widthNorm, alpha);
      tex(b, m, c.subtract(w), 1.0F, vOffset, ageNorm, spanNorm, widthNorm, alpha);
      tex(b, m, c.add(w), 1.0F, vOffset + 1.0F, ageNorm, spanNorm, widthNorm, alpha);
      tex(b, m, a.add(w), 0.0F, vOffset + 1.0F, ageNorm, spanNorm, widthNorm, alpha);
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
