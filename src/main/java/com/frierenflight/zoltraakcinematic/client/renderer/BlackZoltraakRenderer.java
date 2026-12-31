// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.client.renderer;

import com.frierenflight.zoltraakcinematic.ZoltraakCinematicMod;
import com.frierenflight.zoltraakcinematic.client.cinematic.CinematicRigController;
import com.frierenflight.zoltraakcinematic.config.ZoltraakCinematicClientConfig;
import com.frierenflight.zoltraakcinematic.entity.IZoltraakVisualEntity;
import com.frierenflight.zoltraakcinematic.entity.ZoltraakMode;
import com.frierenflight.zoltraakcinematic.logic.SpellMath;
import com.mojang.blaze3d.systems.RenderSystem;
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

   private static final int SHOCK_RING_SEGS = 44;
   private static final float[] RING44_COS = new float[SHOCK_RING_SEGS + 1];
   private static final float[] RING44_SIN = new float[SHOCK_RING_SEGS + 1];
   private static final Matrix4f SCRATCH_MV_TOTAL = new Matrix4f();
   private static final Vector3f SCRATCH_START_EYE = new Vector3f();
   private static final Vector3f SCRATCH_END_EYE = new Vector3f();

   static {
      for (int i = 0; i <= SHOCK_RING_SEGS; i++) {
         double a = i * (Math.PI * 2.0 / SHOCK_RING_SEGS);
         RING44_COS[i] = (float) Math.cos(a);
         RING44_SIN[i] = (float) Math.sin(a);
      }
   }

   public BlackZoltraakRenderer(Context c) {
      super(c);
      this.shadowRadius = 0.0F;
   }

   public ResourceLocation getTextureLocation(T e) {
      return ZoltraakRenderTypes.TEX_MAGIC_CIRCLE;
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
      boolean first = mc.player != null
         && e.casterId() == mc.player.getId()
         && mc.getCameraEntity() == mc.player
         && mc.options.getCameraType().isFirstPerson()
         && !CinematicRigController.isPlaying();
      Vec3 origin = e.visualOrigin(partial);
      Vec3 dir = e.visualDirection(partial);
      Vec3 u = dir.cross(new Vec3(0.0, 1.0, 0.0));
      u = u.lengthSqr() < 0.01 ? new Vec3(1.0, 0.0, 0.0) : u.normalize();
      Vec3 v = u.cross(dir).normalize();

      ZoltraakRenderer.ChargedBeamAnchor chargedAnchor = ZoltraakRenderer.resolveChargedBeamAnchor(e, partial, origin, dir, u, v);
      origin = chargedAnchor.origin();
      dir = chargedAnchor.dir();
      u = chargedAnchor.u();
      v = chargedAnchor.v();

      Vec3 offset = origin.subtract(e.getPosition(partial));
      pose.pushPose();
      pose.translate(offset.x, offset.y, offset.z);
      Matrix4f mat = pose.last().pose();
      Vec3 camera = this.entityRenderDispatcher.camera.getPosition().subtract(origin);
      Vec3 camRight = new Vec3(new Vector3f(1.0F, 0.0F, 0.0F).rotate(this.entityRenderDispatcher.cameraOrientation()));
      Vec3 camUp = new Vec3(new Vector3f(0.0F, 1.0F, 0.0F).rotate(this.entityRenderDispatcher.cameraOrientation()));

      float circleAlpha = SpellMath.animeResidualCircleAlpha(rawAge, shot);
      if (e.mode() == ZoltraakMode.RAPID) {
         circleAlpha = 0.72F * ease(t / 4.0F) * (1.0F - ease((shot - 2.0F) / 8.0F));
      }

      double radius = (e.mode() == ZoltraakMode.LARGE ? 6.2 : (e.mode() == ZoltraakMode.RAPID ? 1.15 : 1.85 * e.scale())) * SpellMath.animeCircleSnapScale(rawAge, chargeTicks);
      ZoltraakRenderPass.FirstPersonCircleView fpCircle = ZoltraakRenderPass.FirstPersonCircleView.resolve(e);
      if (first && e.mode() == ZoltraakMode.RAPID) {
         radius *= 0.6;
      }

      Vec3 primaryCenter = dir.scale(0.03);
      Vec3 beamDir = dir;
      Vec3 beamU = u;
      Vec3 beamV = v;
      double head = (e.fired() && shot >= 0.0F) ? chargedAnchor.weldedHead(e.beamFront(partial)) : 0.0;
      double halfWidthBase = 1.78;
      double fpMuzzleScale = e.mode() == ZoltraakMode.SINGLE ? fpCircle.phase2MuzzleSizeScale() : (first ? 0.56 : 1.0);
      float fpComfortFade = 0.0F;

      if (first && e.mode() == ZoltraakMode.SINGLE) {
         ZoltraakRenderer.FirstPersonBeamFrame fpFrame = ZoltraakRenderer.resolveFirstPersonBeamFrame(
            e, partial, shot, origin, dir, u, v, camera, camRight, camUp, fpCircle
         );
         primaryCenter = fpFrame.primaryCenter();
         beamDir = fpFrame.beamDir();
         beamU = fpFrame.beamU();
         beamV = fpFrame.beamV();
         if (e.chargeRatio() < 0.0F) {
            head = fpFrame.beamHead();
         }
         radius *= fpFrame.circleRadiusScale();
         halfWidthBase = fpFrame.beamHalfWidthBase();
         fpMuzzleScale = fpFrame.muzzleSizeScale();
         fpComfortFade = fpFrame.fpComfortFade();
      }

      Vec3 side = beamDir.cross(camera.subtract(primaryCenter));
      side = side.lengthSqr() < 1.0E-4 ? beamU : side.normalize();

      float tremor = SpellMath.animeAnticipationTremor(rawAge, chargeTicks);
      Vec3 circleCenter = primaryCenter;
      if (tremor > 0.001F && !fpCircle.reduceVisuals()) {
         double jitU = (Math.sin(rawAge * 29.0) * 0.022 + Math.cos(rawAge * 47.0) * 0.014) * tremor * e.scale();
         double jitV = (Math.cos(rawAge * 33.0) * 0.022 + Math.sin(rawAge * 53.0) * 0.014) * tremor * e.scale();
         circleCenter = primaryCenter.add(beamU.scale(jitU)).add(beamV.scale(jitV));
      }
      double snapRot = SpellMath.animeCircleSnapRotation(rawAge) / 0.38;
      boolean viewedFromBehind = camera.subtract(primaryCenter).dot(beamDir) < 0.0;
      float charge = ease(t / 14.0F);
      float widthScale = e.fired() && shot >= 0.0F ? SpellMath.animeBeamWidthScale(shot) : 0.0F;
      float energy = e.fired() && shot >= 0.0F ? SpellMath.animeBeamEnergy(shot) : 0.0F;
      float muzzle = shot < 0.0F ? charge * (0.85F + 0.25F * tremor) : Math.max((float) Math.exp(-Math.max(0.0F, shot) * 0.28), energy * 0.85F);
      double widthMult = e.scale() * Math.max(0.18F, widthScale);
      double halfWidth = halfWidthBase * widthMult;
      boolean hasBeam = e.fired() && shot >= 0.0F && head > 0.05 && energy > 0.0F && widthScale > 0.005F;

      if (viewedFromBehind && hasBeam) {
         emitTwoPassAnalyticDarkBeam(buffers, mat, primaryCenter, beamDir, beamU, beamV, camera, fpComfortFade, head, halfWidth, t, energy);
      }

      float drawnCircleAlpha = e.skipMagicCircle()
         ? 0.0F
         : (circleAlpha * (e.mode() == ZoltraakMode.SINGLE ? fpCircle.phase2CircleAlphaScale() : 1.0F));
      if (drawnCircleAlpha > 0.001F) {
         float stageT = ProceduralMagicCircleEmitter.singleStageT(rawAge, chargeTicks, shot);
         VertexConsumer b = buffers.getBuffer(ZoltraakRenderTypes.BLACK_CIRCLE);
         ProceduralMagicCircleEmitter.emit3DStack(
            b, mat, circleCenter, beamDir, beamU, beamV,
            radius, snapRot, stageT, drawnCircleAlpha, true,
            first && e.mode() == ZoltraakMode.SINGLE, false, fpCircle, viewedFromBehind
         );
         flush(buffers, ZoltraakRenderTypes.BLACK_CIRCLE);
      }

      // Muzzle flash: Additive Cold Indigo-Periwinkle & Ice-Cyan rays FIRST, then Normal-Blend Void Black singularity (#05030A) ON TOP
      double muzzleSizeScale = fpMuzzleScale;
      muzzle *= e.mode() == ZoltraakMode.SINGLE ? fpCircle.phase2MuzzleAlphaScale() : (first ? 0.75F : 1.0F);
      if (muzzle > 0.003F && muzzleSizeScale > 0.01) {
         double size = (0.17 + charge * 0.35 + (shot >= 0.0F ? 0.56 * Math.exp(-shot * 0.24) : 0.0)) * muzzleSizeScale * e.scale();
         boolean lensFlares = ZoltraakCinematicClientConfig.isLensFlaresEnabled();

         VertexConsumer addGlow = buffers.getBuffer(ZoltraakRenderTypes.ZOL_GLOW);
         if (shot >= 0.0F) {
            quad(addGlow, mat, primaryCenter, camRight.scale(size * 2.15), camUp.scale(size * 2.15), 0.153F, 0.310F, 0.522F, muzzle * 0.42F);
            quad(addGlow, mat, primaryCenter.add(beamDir.scale(0.035)), camRight.scale(size * 1.05), camUp.scale(size * 1.05), 0.502F, 0.447F, 0.820F, muzzle * 0.70F);
            if (lensFlares) {
               quad(addGlow, mat, primaryCenter.add(beamDir.scale(0.04)), camRight.scale(size * 3.1), camUp.scale(size * 0.12), 0.718F, 0.922F, 0.976F, muzzle * 0.78F);
               quad(addGlow, mat, primaryCenter.add(beamDir.scale(0.04)), camRight.scale(size * 0.09), camUp.scale(size * 1.8), 0.502F, 0.447F, 0.820F, muzzle * 0.58F);
            }
         } else {
            float pinch = 1.0F - 0.30F * tremor;
            Vec3 focalPos = circleCenter.add(beamDir.scale(0.025));
            quad(addGlow, mat, focalPos, camRight.scale(size * 0.92 * pinch), camUp.scale(size * 0.92 * pinch), 0.412F, 0.482F, 0.757F, muzzle * (0.54F + 0.28F * tremor));
            if (lensFlares && charge > 0.22F) {
               double glintLen = size * (1.02 + 0.92 * tremor);
               double glintW = size * (0.090 - 0.028 * tremor);
               float glintA = muzzle * (0.42F + 0.46F * tremor);
               quad(addGlow, mat, focalPos.add(beamDir.scale(0.008)), camRight.scale(glintLen), camUp.scale(glintW), 0.718F, 0.922F, 0.976F, glintA);
               quad(addGlow, mat, focalPos.add(beamDir.scale(0.008)), camRight.scale(glintW), camUp.scale(glintLen * 0.84), 0.502F, 0.447F, 0.820F, glintA * 0.82F);
            }
         }
         flush(buffers, ZoltraakRenderTypes.ZOL_GLOW);

         VertexConsumer darkCoreGlow = buffers.getBuffer(ZoltraakRenderTypes.BLACK_GLOW);
         if (shot >= 0.0F) {
            quad(darkCoreGlow, mat, primaryCenter.add(beamDir.scale(0.055)), camRight.scale(size * 0.60), camUp.scale(size * 0.60), 0.020F, 0.012F, 0.039F, muzzle * 0.95F);
         } else {
            float pinch = 1.0F - 0.28F * tremor;
            quad(darkCoreGlow, mat, circleCenter.add(beamDir.scale(0.04)), camRight.scale(size * 0.42 * pinch), camUp.scale(size * 0.42 * pinch), 0.020F, 0.012F, 0.039F, muzzle * (0.82F + 0.16F * tremor));
         }
         flush(buffers, ZoltraakRenderTypes.BLACK_GLOW);
      }

      if (!viewedFromBehind && hasBeam) {
         emitTwoPassAnalyticDarkBeam(buffers, mat, primaryCenter, beamDir, beamU, beamV, camera, fpComfortFade, head, halfWidth, t, energy);
      }

      VertexConsumer lines = buffers.getBuffer(ZoltraakRenderTypes.LIGHT);

      if (drawnCircleAlpha > 0.001F) {
         ProceduralMagicCircleEmitter.emitFloatingSparks(
            lines, mat, circleCenter, beamDir, beamU, beamV, side,
            radius, rawAge, ProceduralMagicCircleEmitter.singleStageT(rawAge, chargeTicks, shot), drawnCircleAlpha, true, fpCircle
         );
      }

      if (shot < 0.0F) {
         ZoltraakRenderer.emitChargeConvergenceSpirals(
            lines, mat, circleCenter, beamDir, beamU, beamV, side, camRight, camUp, rawAge, charge, tremor, e.scale(), fpCircle, first, e.mode(), true,
            0.412F, 0.482F, 0.757F, 0.502F, 0.447F, 0.820F
         );
      }

      if (e.fired() && shot >= 0.0F && hasBeam) {
         Vec3 a = primaryCenter;
         double localOuterR = halfWidth * 0.31;

         // 8 Restrained dual-tone perimeter speed threads strictly along silhouette flanks (never crossing black core)
         for (int k = 0; k < 8; k++) {
            double z = (shot * 8.6F + k * 6.41) % Math.max(1.0, head);
            double r = localOuterR + (0.14 + 0.07 * Math.sin(t * 0.75 + k)) * e.scale();
            Vec3 radial = ring(beamU, beamV, k * 2.4 + t * 0.10, r);
            double sideAlign = Math.abs(radial.normalize().dot(side));
            if (sideAlign < 0.54) continue;
            boolean iceAccent = (k % 3 == 0);
            float sr = iceAccent ? 0.718F : 0.502F;
            float sg = iceAccent ? 0.922F : 0.447F;
            float sb = iceAccent ? 0.976F : 0.820F;
            ribbon(
               lines, mat,
               a.add(beamDir.scale(Math.max(0.0, z - 2.4))).add(radial),
               a.add(beamDir.scale(z)).add(radial),
               side, (iceAccent ? 0.0085F : 0.0070F) * e.scale(), energy * 0.56F * (float) sideAlign, sr, sg, sb
            );
         }

         // Razor-thin expanding Ice-Cyan / Periwinkle 3D Mach shock rings flying downrange (2 standard, up to 4 on charged shots)
         int machRingCount = e.chargeRatio() >= 0.70F ? 4 : (e.chargeRatio() >= 0.30F ? 3 : 2);
         for (int k = 0; k < machRingCount; k++) {
            float ringAge = shot - k * 1.8F;
            double z = ringAge * 4.1;
            if (ringAge > 0.08F && z > 0.32 && z < head) {
               float ringFade = (1.0F - ease(ringAge / 9.0F)) * energy;
               if (ringFade > 0.015F) {
                  double r = localOuterR + ((first ? 0.16 : 0.22) + ringAge * 0.09) * e.scale();
                  float rWidth = (0.012F * (1.0F - 0.35F * ease(ringAge / 9.0F))) * e.scale();
                  fastRing44(lines, mat, a.add(beamDir.scale(z)), beamU, beamV, r, rWidth, ringFade * 0.50F, 0.718F, 0.922F, 0.976F);
               }
            }
         }
      }

      float dt = (e.chargeRatio() >= 0.0F)
         ? ((t - e.impactAge()) * e.beamDurationScale())
         : (t - e.impactAge());
      float impactDur = e.impactDuration();
      if (e.fired() && e.impact() && dt >= 0.0F && dt < impactDur) {
         ZoltraakImpactFx.renderImpact(
            buffers, mat, lines, origin, e.end(), e.normal(), u, camera, camRight, camUp,
            t, dt, e.impactScale(), true, e.mode() == ZoltraakMode.LARGE, impactDur
         );
      } else {
         flush(buffers, ZoltraakRenderTypes.LIGHT);
      }

      pose.popPose();
   }

   /**
    * Renders Qual's 2-Pass MADHOUSE Dark Beam using the Infinite-Resolution Analytic 3D Volumetric Ray-Capsule:
    *   Pass 1 (BLACK_BEAM, Normal Blend, rayMode = 2.0): Exact 3D Fresnel Void Black Core (#050208) + shadow veil.
    *   Pass 2 (BLACK_BEAM_AURA, Additive Blend, rayMode = 3.0): Razor Electric Violet/Orchid Rim + silky aura.
    */
   private static void emitTwoPassAnalyticDarkBeam(
      MultiBufferSource buffers, Matrix4f mat, Vec3 beamStart, Vec3 dir, Vec3 u, Vec3 v, Vec3 camera,
      float fpComfortFade, double head, double halfWidth, float t, float energy
   ) {
      Vec3 beamEnd = beamStart.add(dir.scale(head));
      float actualLen = (float) Math.max(0.05, head);
      SCRATCH_MV_TOTAL.set(RenderSystem.getModelViewMatrix()).mul(mat);
      SCRATCH_START_EYE.set((float) beamStart.x, (float) beamStart.y, (float) beamStart.z);
      SCRATCH_MV_TOTAL.transformPosition(SCRATCH_START_EYE);
      SCRATCH_END_EYE.set((float) beamEnd.x, (float) beamEnd.y, (float) beamEnd.z);
      SCRATCH_MV_TOTAL.transformPosition(SCRATCH_END_EYE);

      // Pass 1 (Normal Blend): Infinite-Resolution 3D Void Black Cylinder + shadow veil (true constant radius)
      ZoltraakCinematicShaders.setBlackBeamUniforms(
         fpComfortFade, actualLen, t, 2.0F,
         SCRATCH_START_EYE.x, SCRATCH_START_EYE.y, SCRATCH_START_EYE.z, (float) halfWidth,
         SCRATCH_END_EYE.x, SCRATCH_END_EYE.y, SCRATCH_END_EYE.z, (float) halfWidth
      );
      VertexConsumer darkCore = buffers.getBuffer(ZoltraakRenderTypes.BLACK_BEAM);
      ZoltraakRenderer.emitBeamBoundingBox(darkCore, mat, beamStart, beamEnd, dir, u, v, camera, halfWidth, actualLen, energy);
      flush(buffers, ZoltraakRenderTypes.BLACK_BEAM);

      // Pass 2 (Additive Blend): Electric Violet Rim + Silky Stippled Aura strictly outside the Void Core
      double auraRadius = halfWidth * 1.16;
      ZoltraakCinematicShaders.setBlackBeamUniforms(
         fpComfortFade, actualLen, t, 3.0F,
         SCRATCH_START_EYE.x, SCRATCH_START_EYE.y, SCRATCH_START_EYE.z, (float) auraRadius,
         SCRATCH_END_EYE.x, SCRATCH_END_EYE.y, SCRATCH_END_EYE.z, (float) auraRadius
      );
      VertexConsumer aura = buffers.getBuffer(ZoltraakRenderTypes.BLACK_BEAM_AURA);
      ZoltraakRenderer.emitBeamBoundingBox(aura, mat, beamStart, beamEnd, dir, u, v, camera, auraRadius, actualLen, energy);
      flush(buffers, ZoltraakRenderTypes.BLACK_BEAM_AURA);
   }

   private static void fastRing44(
      VertexConsumer b, Matrix4f m, Vec3 center, Vec3 u, Vec3 v, double r, float width, float alpha, float red, float green, float blue
   ) {
      float cx = (float) center.x, cy = (float) center.y, cz = (float) center.z;
      float ux = (float) u.x, uy = (float) u.y, uz = (float) u.z;
      float vx = (float) v.x, vy = (float) v.y, vz = (float) v.z;
      float rf = (float) r;
      float rc = Mth.clamp(red, 0.0F, 1.0F);
      float gc = Mth.clamp(green, 0.0F, 1.0F);
      float bc = Mth.clamp(blue, 0.0F, 1.0F);
      float ac = Mth.clamp(alpha, 0.0F, 1.0F);
      float rIn = Math.max(0.01F, rf - width);
      float rOut = rf + width;

      for (int i = 0; i < SHOCK_RING_SEGS; i++) {
         float c0 = RING44_COS[i], s0 = RING44_SIN[i];
         float c1 = RING44_COS[i + 1], s1 = RING44_SIN[i + 1];
         float d0x = ux * c0 + vx * s0, d0y = uy * c0 + vy * s0, d0z = uz * c0 + vz * s0;
         float d1x = ux * c1 + vx * s1, d1y = uy * c1 + vy * s1, d1z = uz * c1 + vz * s1;

         float p0ix = cx + d0x * rIn,  p0iy = cy + d0y * rIn,  p0iz = cz + d0z * rIn;
         float p0ox = cx + d0x * rOut, p0oy = cy + d0y * rOut, p0oz = cz + d0z * rOut;
         float p1ix = cx + d1x * rIn,  p1iy = cy + d1y * rIn,  p1iz = cz + d1z * rIn;
         float p1ox = cx + d1x * rOut, p1oy = cy + d1y * rOut, p1oz = cz + d1z * rOut;

         b.addVertex(m, p0ix, p0iy, p0iz).setColor(rc, gc, bc, ac);
         b.addVertex(m, p0ox, p0oy, p0oz).setColor(rc, gc, bc, ac);
         b.addVertex(m, p1ox, p1oy, p1oz).setColor(rc, gc, bc, ac);
         b.addVertex(m, p0ix, p0iy, p0iz).setColor(rc, gc, bc, ac);
         b.addVertex(m, p1ox, p1oy, p1oz).setColor(rc, gc, bc, ac);
         b.addVertex(m, p1ix, p1iy, p1iz).setColor(rc, gc, bc, ac);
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
      b.addVertex(m, (float) a.x, (float) a.y, (float) a.z).setColor(rc, gc, bc, ac);
      b.addVertex(m, (float) c.x, (float) c.y, (float) c.z).setColor(rc, gc, bc, ac);
      b.addVertex(m, (float) d.x, (float) d.y, (float) d.z).setColor(rc, gc, bc, ac);
   }

   private static void quad(VertexConsumer b, Matrix4f m, Vec3 c, Vec3 u, Vec3 v, float r, float g, float blue, float a) {
      tex(b, m, c.subtract(u).subtract(v), 0.0F, 1.0F, r, g, blue, a);
      tex(b, m, c.add(u).subtract(v), 1.0F, 1.0F, r, g, blue, a);
      tex(b, m, c.add(u).add(v), 1.0F, 0.0F, r, g, blue, a);
      tex(b, m, c.subtract(u).add(v), 0.0F, 0.0F, r, g, blue, a);
   }

   private static void tex(VertexConsumer b, Matrix4f m, Vec3 p, float u, float v, float r, float g, float blue, float a) {
      b.addVertex(m, (float) p.x, (float) p.y, (float) p.z)
         .setUv(u, v)
         .setColor(Mth.clamp(r, 0.0F, 1.0F), Mth.clamp(g, 0.0F, 1.0F), Mth.clamp(blue, 0.0F, 1.0F), Mth.clamp(a, 0.0F, 1.0F));
   }

   private static void flush(MultiBufferSource b, RenderType t) {
      ZoltraakRenderPass.endBatchWithBloom(b, t, ZoltraakCinematicClientConfig.getZoltraakGlow());
   }
}
