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
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;

public final class ZoltraakRenderer<T extends Entity & IZoltraakVisualEntity> extends EntityRenderer<T> {

   private static final int MACH_RING_SEGS = 40;
   private static final float[] RING40_COS = new float[MACH_RING_SEGS + 1];
   private static final float[] RING40_SIN = new float[MACH_RING_SEGS + 1];
   private static final Matrix4f SCRATCH_MV_TOTAL = new Matrix4f();
   private static final Vector3f SCRATCH_START_EYE = new Vector3f();
   private static final Vector3f SCRATCH_END_EYE = new Vector3f();

   static {
      for (int i = 0; i <= MACH_RING_SEGS; i++) {
         double a = i * (Math.PI * 2.0 / MACH_RING_SEGS);
         RING40_COS[i] = (float) Math.cos(a);
         RING40_SIN[i] = (float) Math.sin(a);
      }
   }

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
      if (ZoltraakRenderPass.defer(this, e, yaw, partial, pose, light)) {
         return;
      }

      if (e.mode() == ZoltraakMode.LARGE) {
         this.greatRenderer.render(e, yaw, partial, pose, buffers, light);
         return;
      }
      if (e.mode() == ZoltraakMode.RAPID) {
         this.rapidRenderer.render(e, yaw, partial, pose, buffers, light);
         return;
      }
      if (e.black()) {
         this.blackRenderer.render(e, yaw, partial, pose, buffers, light);
         return;
      }

      if (ZoltraakCinematicClientConfig.getZoltraakGlow() <= 0.004F) {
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

      ChargedBeamAnchor chargedAnchor = resolveChargedBeamAnchor(e, partial, origin, dir, u, v);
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
      double radius = 1.65 * e.scale() * SpellMath.animeCircleSnapScale(rawAge, chargeTicks);
      ZoltraakRenderPass.FirstPersonCircleView fpCircle = ZoltraakRenderPass.FirstPersonCircleView.resolve(e);

      Vec3 primaryCenter = dir.scale(0.03);
      Vec3 beamDir = dir;
      Vec3 beamU = u;
      Vec3 beamV = v;
      double beamHead = (e.fired() && shot >= 0.0F) ? chargedAnchor.weldedHead(e.beamFront(partial)) : 0.0;
      double beamHalfWidthBase = 1.88;
      double fpMuzzleScale = e.mode() == ZoltraakMode.SINGLE ? fpCircle.phase2MuzzleSizeScale() : (first ? 0.56 : 1.0);
      float fpComfortFade = 0.0F;

      if (first && e.mode() == ZoltraakMode.SINGLE) {
         FirstPersonBeamFrame fpFrame = resolveFirstPersonBeamFrame(
            e, partial, shot, origin, dir, u, v, camera, camRight, camUp, fpCircle
         );
         primaryCenter = fpFrame.primaryCenter();
         beamDir = fpFrame.beamDir();
         beamU = fpFrame.beamU();
         beamV = fpFrame.beamV();
         if (e.chargeRatio() < 0.0F) {
            beamHead = fpFrame.beamHead();
         }
         radius *= fpFrame.circleRadiusScale();
         beamHalfWidthBase = fpFrame.beamHalfWidthBase();
         fpMuzzleScale = fpFrame.muzzleSizeScale();
         fpComfortFade = fpFrame.fpComfortFade();
      }

      Vec3 side = beamDir.cross(camera.subtract(primaryCenter));
      side = side.lengthSqr() < 1.0E-4 ? beamU : side.normalize();

      // Phase 2 Anticipation micro-shake across final 0.35s before firing
      float tremor = SpellMath.animeAnticipationTremor(rawAge, chargeTicks);
      Vec3 circleCenter = primaryCenter;
      if (tremor > 0.001F && !fpCircle.reduceVisuals()) {
         double jitU = (Math.sin(rawAge * 29.0) * 0.020 + Math.cos(rawAge * 47.0) * 0.012) * tremor * e.scale();
         double jitV = (Math.cos(rawAge * 33.0) * 0.020 + Math.sin(rawAge * 53.0) * 0.012) * tremor * e.scale();
         circleCenter = primaryCenter.add(beamU.scale(jitU)).add(beamV.scale(jitV));
      }

      double snapRot = SpellMath.animeCircleSnapRotation(rawAge) / 0.38;
      float charge = ease(t / 14.0F);
      float widthScale = e.fired() && shot >= 0.0F ? SpellMath.animeBeamWidthScale(shot) : 0.0F;
      float energy = e.fired() && shot >= 0.0F ? SpellMath.animeBeamEnergy(shot) : 0.0F;
      float muzzle = shot < 0.0F
         ? charge * (0.55F + 0.25F * tremor)
         : Math.max((float) Math.exp(-Math.max(0.0F, shot) * 0.30), energy * 0.80F);

      boolean hasBeam = e.fired() && shot >= 0.0F && beamHead > 0.05 && energy > 0.0F && widthScale > 0.005F;
      float drawnCircleAlpha = e.skipMagicCircle()
         ? 0.0F
         : (circleAlpha * (e.mode() == ZoltraakMode.SINGLE ? fpCircle.phase2CircleAlphaScale() : 1.0F));
      boolean viewedFromBehind = camera.subtract(primaryCenter).dot(beamDir) < 0.0;

      if (viewedFromBehind && hasBeam) {
         emitAnalyticWhiteBeam(buffers, mat, primaryCenter, beamDir, beamU, beamV, camera, fpComfortFade, beamHalfWidthBase, e.scale(), widthScale, beamHead, t, energy);
      }

      if (drawnCircleAlpha > 0.001F) {
         VertexConsumer b = buffers.getBuffer(ZoltraakRenderTypes.ZOL_CIRCLE);
         float stageT = ProceduralMagicCircleEmitter.singleStageT(rawAge, chargeTicks, shot);
         ProceduralMagicCircleEmitter.emit3DStack(
            b, mat, circleCenter, beamDir, beamU, beamV,
            radius, snapRot, stageT, drawnCircleAlpha, false,
            first && e.mode() == ZoltraakMode.SINGLE, false, fpCircle, viewedFromBehind
         );
         flush(buffers, ZoltraakRenderTypes.ZOL_CIRCLE);
      }

      if (!viewedFromBehind && hasBeam) {
         emitAnalyticWhiteBeam(buffers, mat, primaryCenter, beamDir, beamU, beamV, camera, fpComfortFade, beamHalfWidthBase, e.scale(), widthScale, beamHead, t, energy);
      }

      double muzzleSizeScale = fpMuzzleScale;
      muzzle *= e.mode() == ZoltraakMode.SINGLE ? fpCircle.phase2MuzzleAlphaScale() : (first ? 0.75F : 1.0F);

      if (muzzle > 0.003F && muzzleSizeScale > 0.01) {
         VertexConsumer glow = buffers.getBuffer(ZoltraakRenderTypes.ZOL_GLOW);
         double size = (0.17 + charge * 0.34 + (shot >= 0.0F ? 0.54 * Math.exp(-shot * 0.24) : 0.0)) * muzzleSizeScale * e.scale();
         boolean lensFlares = ZoltraakCinematicClientConfig.isLensFlaresEnabled();

         if (shot >= 0.0F) {
            // Surgical flush circular aperture bloom lying flat on the magic circle plane
            quad(glow, mat, primaryCenter, beamU.scale(size * 0.92), beamV.scale(size * 0.92), 0.306F, 0.431F, 0.949F, muzzle * 0.36F);
            quad(glow, mat, primaryCenter.add(beamDir.scale(0.04)), beamU.scale(size * 0.50), beamV.scale(size * 0.50), 0.960F, 0.990F, 1.000F, muzzle * 0.64F);
         } else {
            // Condensing focal pinpoint compressing sharply right before discharge
            float pinch = 1.0F - 0.34F * tremor;
            Vec3 focalPos = circleCenter.add(beamDir.scale(0.025));
            quad(glow, mat, focalPos, camRight.scale(size * 0.84 * pinch), camUp.scale(size * 0.84 * pinch), 0.369F, 0.560F, 0.960F, muzzle * (0.44F + 0.26F * tremor));
            quad(glow, mat, focalPos.add(beamDir.scale(0.01)), camRight.scale(size * 0.40 * pinch), camUp.scale(size * 0.40 * pinch), 0.960F, 0.990F, 1.000F, muzzle * (0.74F + 0.24F * tremor));
            if (lensFlares && charge > 0.22F) {
               double glintLen = size * (0.92 + 0.90 * tremor);
               double glintW = size * (0.088 - 0.028 * tremor);
               float glintA = muzzle * (0.36F + 0.50F * tremor);
               quad(glow, mat, focalPos.add(beamDir.scale(0.015)), camRight.scale(glintLen), camUp.scale(glintW), 0.698F, 0.886F, 1.000F, glintA);
               quad(glow, mat, focalPos.add(beamDir.scale(0.015)), camRight.scale(glintW), camUp.scale(glintLen * 0.82), 1.000F, 0.992F, 0.941F, glintA * 0.88F);
            }
         }
         flush(buffers, ZoltraakRenderTypes.ZOL_GLOW);
      }

      VertexConsumer lines = buffers.getBuffer(ZoltraakRenderTypes.LIGHT);

      if (drawnCircleAlpha > 0.001F) {
         ProceduralMagicCircleEmitter.emitFloatingSparks(
            lines, mat, circleCenter, beamDir, beamU, beamV, side,
            radius, rawAge, ProceduralMagicCircleEmitter.singleStageT(rawAge, chargeTicks, shot), drawnCircleAlpha, false, fpCircle
         );
      }

      if (shot < 0.0F) {
         emitChargeConvergenceSpirals(
            lines, mat, circleCenter, beamDir, beamU, beamV, side, camRight, camUp, rawAge, charge, tremor, e.scale(), fpCircle, first, e.mode(), false,
            0.839F, 0.941F, 1.000F, 0.369F, 0.651F, 1.000F
         );
      }

      if (e.fired() && shot >= 0.0F) {
         if (hasBeam) {
            Vec3 a = primaryCenter;
            double beamHalfW = beamHalfWidthBase * e.scale() * Math.max(0.18F, widthScale);
            double localCoreR = beamHalfW * 0.37;

            // 6 Ultra-fine, ruler-straight high-speed mana light threads hugging the cobalt shoulder
            for (int k = 0; k < 6; k++) {
               double z = (shot * 9.5F + k * 6.27) % Math.max(1.0, beamHead);
               double r = localCoreR * 1.18 + 0.03 * Math.sin(t * 0.8 + k);
               Vec3 radial = ring(beamU, beamV, k * 2.094 + t * 0.10, r);
               boolean iceTint = (k % 2 == 0);
               ribbon(
                  lines, mat,
                  a.add(beamDir.scale(Math.max(0.0, z - 3.0))).add(radial),
                  a.add(beamDir.scale(z)).add(radial),
                  side,
                  0.0055F * e.scale(),
                  energy * 0.28F,
                  iceTint ? 0.820F : 0.306F,
                  iceTint ? 0.915F : 0.431F,
                  iceTint ? 1.000F : 0.949F
               );
            }

            // Razor-thin expanding 3D Mach shock rings flying downrange from the magic circle (2 standard, up to 4 on charged shots)
            int machRingCount = e.chargeRatio() >= 0.70F ? 4 : (e.chargeRatio() >= 0.30F ? 3 : 2);
            for (int k = 0; k < machRingCount; k++) {
               float ringAge = shot - k * 1.5F;
               double z = ringAge * 4.4;
               if (ringAge > 0.08F && z > 0.30 && z < beamHead) {
                  float ringFade = (1.0F - ease(ringAge / 8.5F)) * energy;
                  if (ringFade > 0.015F) {
                     double baseRingR = Math.max(0.28, beamHalfWidthBase * 0.37);
                     double r = (baseRingR + ringAge * 0.095) * e.scale();
                     float rWidth = (0.011F * (1.0F - 0.35F * ease(ringAge / 8.5F))) * e.scale();
                     fastRing40(lines, mat, a.add(beamDir.scale(z)), beamU, beamV, r, rWidth, ringFade * 0.46F, 0.722F, 0.863F, 1.000F);
                  }
               }
            }
         }

         double spineStart = fpCircle.reduceVisuals() ? Math.min(beamHead * 0.5, 0.95) : 0.2;
         if (shot > 5.0F && shot < 18.0F && beamHead > spineStart + 0.05) {
            float aRibbon = (1.0F - ease((shot - 5.0F) / 13.0F)) * 0.20F * energy;
            ribbon(lines, mat, primaryCenter.add(beamDir.scale(spineStart)), primaryCenter.add(beamDir.scale(beamHead)), side, 0.013F * e.scale(), aRibbon, 0.306F, 0.431F, 0.949F);
         }
      }

      float dt = (e.chargeRatio() >= 0.0F)
         ? ((t - e.impactAge()) * e.beamDurationScale())
         : (t - e.impactAge());
      float impactDur = e.impactDuration();
      if (e.fired() && e.impact() && dt >= 0.0F && dt < impactDur) {
         ZoltraakImpactFx.renderImpact(
            buffers, mat, lines, origin, e.end(), e.normal(), u, camera, camRight, camUp,
            t, dt, e.impactScale(), false, false, impactDur
         );
      } else {
         flush(buffers, ZoltraakRenderTypes.LIGHT);
      }

      pose.popPose();
   }

   record ChargedBeamAnchor(
      Vec3 origin,
      Vec3 dir,
      Vec3 u,
      Vec3 v,
      double length,
      double baseLength
   ) {
      double weldedHead(double rawBeamFront) {
         if (rawBeamFront <= 0.0 || baseLength <= 1.0E-4) {
            return 0.0;
         }
         double frac = Mth.clamp(rawBeamFront / baseLength, 0.0, 1.0);
         return length * frac;
      }
   }

   /**
    * Welds a Convergent charged beam's visual emergence origin flush onto the caster's active
    * {@link com.frierenflight.zoltraakcinematic.entity.ZoltraakChargeCircleEntity} during knockback
    * recoil so zero air gap opens between the circle and beam while keeping the far target/impact locked.
    */
   static ChargedBeamAnchor resolveChargedBeamAnchor(
      IZoltraakVisualEntity e, float partial, Vec3 baseOrigin, Vec3 baseDir, Vec3 baseU, Vec3 baseV
   ) {
      double baseLen = Math.max(0.05, e.length());
      if (e.chargeRatio() < 0.0F
            || !(e instanceof com.frierenflight.zoltraakcinematic.entity.ZoltraakCinematicBeamEntity beam)) {
         return new ChargedBeamAnchor(baseOrigin, baseDir, baseU, baseV, baseLen, baseLen);
      }

      Vec3 fixedEnd = baseOrigin.add(baseDir.scale(baseLen));
      Vec3 weldedOrigin;
      if (beam.isClientWeldDetached()) {
         weldedOrigin = beam.getCachedClientWeldedOrigin(baseOrigin);
      } else {
         com.frierenflight.zoltraakcinematic.entity.ZoltraakChargeCircleEntity circle =
            com.frierenflight.zoltraakcinematic.client.ZoltraakCinematicClientEvents.findClientChargeCircleForOwner(e.casterId(), true);
         Vec3 circlePos = circle != null ? circle.getVisualOrigin(partial) : null;
         Vec3 circleDir = circle != null ? circle.getVisualDirection(partial) : null;
         boolean dispersing = circle != null && circle.isDispersing();
         weldedOrigin = beam.updateClientWeldedOrigin(circlePos, circleDir, dispersing, baseOrigin, baseDir, fixedEnd);
      }
      if (weldedOrigin.distanceToSqr(baseOrigin) <= 1.0E-6) {
         return new ChargedBeamAnchor(baseOrigin, baseDir, baseU, baseV, baseLen, baseLen);
      }

      Vec3 toEnd = fixedEnd.subtract(weldedOrigin);
      double weldedLen = toEnd.length();
      if (weldedLen <= 0.05) {
         return new ChargedBeamAnchor(baseOrigin, baseDir, baseU, baseV, baseLen, baseLen);
      }
      Vec3 weldedDir = toEnd.scale(1.0 / weldedLen);
      Vec3 weldedU = weldedDir.cross(new Vec3(0.0, 1.0, 0.0));
      weldedU = weldedU.lengthSqr() < 0.01 ? new Vec3(1.0, 0.0, 0.0) : weldedU.normalize();
      Vec3 weldedV = weldedU.cross(weldedDir).normalize();
      return new ChargedBeamAnchor(weldedOrigin, weldedDir, weldedU, weldedV, weldedLen, baseLen);
   }

   record FirstPersonBeamFrame(
      Vec3 primaryCenter,
      Vec3 beamDir,
      Vec3 beamU,
      Vec3 beamV,
      double beamHead,
      double circleRadiusScale,
      double beamHalfWidthBase,
      double muzzleSizeScale,
      float fpComfortFade
   ) {}

   /**
    * Computes the shared 1st-person beam visual frame according to {@code visuals.firstPersonBeamStyle}:
    * <ul>
    *   <li>{@code STAFF_BEAM}: True constant-radius 3D beam from the right-hand staff tapering naturally into the crosshair/horizon.</li>
    *   <li>{@code WORLD_POV} (also pre-detach fallback for {@code OVER_SHOULDER}): True world-space scale & position with subtle near-mouth sightline clarity.</li>
    * </ul>
    * Always preserves true constant-radius 3D perspective ({@code rNear == rFar}) so distant beams shrink naturally instead of floating.
    */
   static FirstPersonBeamFrame resolveFirstPersonBeamFrame(
      IZoltraakVisualEntity e, float partial, float shot, Vec3 origin, Vec3 dir, Vec3 u, Vec3 v,
      Vec3 camera, Vec3 camRight, Vec3 camUp, ZoltraakRenderPass.FirstPersonCircleView fpCircle
   ) {
      String beamStyle = ZoltraakCinematicClientConfig.getFirstPersonBeamStyle();
      double targetReach = e.impact() ? e.end().distanceTo(origin) : e.length();

      // Convergent charged shots launch straight out of the persistent forward-pushed magic circle plane:
      // 0% instant-fire respects the active 1st-person beam style (~53-57% of standard Zoltraak) and
      // swells smoothly to full world-scale (1.88 * 4.85) at 5.0s charge.
      if (e.chargeRatio() >= 0.0F) {
         float r = Mth.clamp(e.chargeRatio(), 0.0F, 1.0F);
         double beamHead = (e.fired() && shot >= 0.0F) ? Math.min(e.length(), e.beamFront(partial)) : 0.0;
         boolean worldPovStyle = "WORLD_POV".equals(beamStyle) || "OVER_SHOULDER".equals(beamStyle);
         double minHalfW = worldPovStyle
            ? (fpCircle.reduceVisuals() ? 1.32 : 1.76)
            : (fpCircle.reduceVisuals() ? 0.54 : 0.62);
         double beamHalfW = Mth.lerp(r, minHalfW, 1.88);
         double muzzleScale = Mth.lerp(r, fpCircle.reduceVisuals() ? 0.48 : 0.60, 0.95);
         float comfort = fpCircle.reduceVisuals() ? Mth.lerp(r, 0.24F, 0.38F) : 0.0F;
         return new FirstPersonBeamFrame(dir.scale(0.03), dir, u, v, beamHead, 1.0, beamHalfW, muzzleScale, comfort);
      }

      if ("WORLD_POV".equals(beamStyle) || "OVER_SHOULDER".equals(beamStyle)) {
         double beamHead = (e.fired() && shot >= 0.0F) ? Math.min(e.length(), e.beamFront(partial)) : 0.0;
         double circleScale = fpCircle.reduceVisuals() ? 0.85 : 1.0;
         double beamHalfW = fpCircle.reduceVisuals() ? 1.32 : 1.76;
         double muzzleScale = fpCircle.reduceVisuals() ? fpCircle.phase2MuzzleSizeScale() : 0.85;
         float comfort = fpCircle.reduceVisuals()
            ? ("EDGE_ONLY".equals(fpCircle.mode()) ? 0.92F : Mth.clamp(0.95F - fpCircle.opacity() * 0.50F, 0.42F, 0.88F))
            : 0.0F;
         return new FirstPersonBeamFrame(dir.scale(0.03), dir, u, v, beamHead, circleScale, beamHalfW, muzzleScale, comfort);
      }

      // STAFF_BEAM: True-perspective constant-radius 3D laser launching from the right-hand staff toward crosshair / distant horizon
      double fpStaffScale = SpellMath.computeFirstPersonStaffOffsetScale(targetReach);
      double fpForward = Math.min(0.32, Math.max(0.12, targetReach * 0.20));
      Vec3 desiredLocal = dir.scale(fpForward)
         .add(camRight.scale(0.36 * fpStaffScale))
         .add(camUp.scale(-0.18 * fpStaffScale));

      Minecraft mc = Minecraft.getInstance();
      if (mc.level != null && mc.player != null) {
         Vec3 camWorld = origin.add(camera);
         Vec3 desiredWorld = origin.add(desiredLocal);
         BlockHitResult hit = mc.level.clip(new ClipContext(
            camWorld, desiredWorld, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, mc.player
         ));
         if (hit.getType() != HitResult.Type.MISS) {
            desiredLocal = camera.lerp(hit.getLocation().subtract(origin), 0.78);
         }
      }

      Vec3 aimTarget = e.impact()
         ? e.end().subtract(origin)
         : camera.add(dir.scale(Math.max(e.length(), 128.0)));
      Vec3 toAim = aimTarget.subtract(desiredLocal);
      double aimDist = toAim.length();
      Vec3 beamDir = dir;
      Vec3 beamU = u;
      Vec3 beamV = v;
      double beamHead = (e.fired() && shot >= 0.0F) ? Math.min(Math.max(0.12, targetReach - fpForward), e.beamFront(partial)) : 0.0;
      if (aimDist > 0.25) {
         beamDir = toAim.scale(1.0 / aimDist);
         beamU = beamDir.cross(new Vec3(0.0, 1.0, 0.0));
         beamU = beamU.lengthSqr() < 0.01 ? new Vec3(1.0, 0.0, 0.0) : beamU.normalize();
         beamV = beamU.cross(beamDir).normalize();
         if (e.fired() && shot >= 0.0F) {
            double progressFrac = Mth.clamp(e.beamFront(partial) / Math.max(0.25, targetReach), 0.0, 1.0);
            beamHead = aimDist * progressFrac;
         }
      }

      double circleScale = fpCircle.reduceVisuals() ? (fpCircle.radiusScale() * 0.76) : 0.46;
      double beamHalfW = fpCircle.reduceVisuals() ? 0.50 : 0.58;
      double muzzleScale = fpCircle.reduceVisuals() ? Math.min(0.55, fpCircle.phase2MuzzleSizeScale() * 0.85) : 0.58;
      float comfort = fpCircle.reduceVisuals() && "EDGE_ONLY".equals(fpCircle.mode()) ? 0.25F : 0.0F;
      return new FirstPersonBeamFrame(desiredLocal, beamDir, beamU, beamV, beamHead, circleScale, beamHalfW, muzzleScale, comfort);
   }

   /**
    * Renders the Human Zoltraak beam as a 12-triangle oriented bounding box evaluated by an
    * Exact Analytic 3D Volumetric Ray-Capsule shader clipped flush to the magic circle plane (z >= 0).
    * Uses true constant world radius ({@code rNear == rFar}) across every view mode for natural 3D perspective.
    */
   private static void emitAnalyticWhiteBeam(
      MultiBufferSource buffers, Matrix4f mat, Vec3 beamStart, Vec3 dir, Vec3 u, Vec3 v, Vec3 camera,
      float fpComfortFade, double beamHalfWidthBase, float scale, float widthScale, double beamHead, float t, float energy
   ) {
      double beamHalfWidth = beamHalfWidthBase * scale * Math.max(0.18F, widthScale);
      Vec3 beamEnd = beamStart.add(dir.scale(beamHead));
      float actualLen = (float) Math.max(0.05, beamHead);

      SCRATCH_MV_TOTAL.set(RenderSystem.getModelViewMatrix()).mul(mat);
      SCRATCH_START_EYE.set((float) beamStart.x, (float) beamStart.y, (float) beamStart.z);
      SCRATCH_MV_TOTAL.transformPosition(SCRATCH_START_EYE);
      SCRATCH_END_EYE.set((float) beamEnd.x, (float) beamEnd.y, (float) beamEnd.z);
      SCRATCH_MV_TOTAL.transformPosition(SCRATCH_END_EYE);

      ZoltraakCinematicShaders.setZoltraakBeamUniforms(
         fpComfortFade, actualLen, t, 2.0F,
         SCRATCH_START_EYE.x, SCRATCH_START_EYE.y, SCRATCH_START_EYE.z, (float) beamHalfWidth,
         SCRATCH_END_EYE.x, SCRATCH_END_EYE.y, SCRATCH_END_EYE.z, (float) beamHalfWidth
      );

      VertexConsumer beam = buffers.getBuffer(ZoltraakRenderTypes.ZOL_BEAM);
      emitBeamBoundingBox(beam, mat, beamStart, beamEnd, dir, u, v, camera, beamHalfWidth, actualLen, energy);
      flush(buffers, ZoltraakRenderTypes.ZOL_BEAM);
   }

   /**
    * Emits a 6-quad (12-triangle) hardware-CULL-ready oriented bounding box enclosing the 3D beam capsule
    * [a, b] with radius {@code radius}, flipping quad winding cleanly when {@code camInside} so hardware
    * backface culling eliminates 50% of fragment dispatches in both outside and inside views.
    */
   static void emitBeamBoundingBox(
      VertexConsumer vc, Matrix4f mat, Vec3 a, Vec3 b, Vec3 dir, Vec3 u, Vec3 v, Vec3 camera,
      double radius, float actualLen, float alpha
   ) {
      double backPad = Math.min(0.18, radius * 0.16);
      double boxR = radius * 1.04;
      double zStartX = a.x - dir.x * backPad, zStartY = a.y - dir.y * backPad, zStartZ = a.z - dir.z * backPad;
      double zEndX = b.x + dir.x * boxR,      zEndY = b.y + dir.y * boxR,      zEndZ = b.z + dir.z * boxR;
      double cx = (zStartX + zEndX) * 0.5;
      double cy = (zStartY + zEndY) * 0.5;
      double cz = (zStartZ + zEndZ) * 0.5;
      double dzx = zEndX - zStartX, dzy = zEndY - zStartY, dzz = zEndZ - zStartZ;
      double halfZ = Math.sqrt(dzx * dzx + dzy * dzy + dzz * dzz) * 0.5;

      // Guaranteed right-handed basis (X x Y == Z): X = u, Y = v, Z = -dir
      double axZx = -dir.x, axZy = -dir.y, axZz = -dir.z;
      double rcx = camera.x - cx, rcy = camera.y - cy, rcz = camera.z - cz;
      boolean inside = Math.abs(rcx * u.x + rcy * u.y + rcz * u.z) <= boxR + 0.42
         && Math.abs(rcx * v.x + rcy * v.y + rcz * v.z) <= boxR + 0.42
         && Math.abs(rcx * axZx + rcy * axZy + rcz * axZz) <= halfZ + 0.42;

      float insideFlag = inside ? 1.0F : 0.0F;
      float spanNorm = Mth.clamp((float) Math.sqrt(Math.max(actualLen, 0.01F) / 256.0F) + (0.5F / 255.0F), 1.0F / 255.0F, 1.0F);
      float widthNorm = Mth.clamp((float) radius / 16.0F, 0.0F, 1.0F);
      float ac = Mth.clamp(alpha, 0.0F, 1.0F);

      double exx = u.x * boxR, exy = u.y * boxR, exz = u.z * boxR;
      double eyx = v.x * boxR, eyy = v.y * boxR, eyz = v.z * boxR;
      double ezx = axZx * halfZ, ezy = axZy * halfZ, ezz = axZz * halfZ;

      float p000x = (float) (cx - exx - eyx - ezx), p000y = (float) (cy - exy - eyy - ezy), p000z = (float) (cz - exz - eyz - ezz);
      float p100x = (float) (cx + exx - eyx - ezx), p100y = (float) (cy + exy - eyy - ezy), p100z = (float) (cz + exz - eyz - ezz);
      float p110x = (float) (cx + exx + eyx - ezx), p110y = (float) (cy + exy + eyy - ezy), p110z = (float) (cz + exz + eyz - ezz);
      float p010x = (float) (cx - exx + eyx - ezx), p010y = (float) (cy - exy + eyy - ezy), p010z = (float) (cz - exz + eyz - ezz);

      float p001x = (float) (cx - exx - eyx + ezx), p001y = (float) (cy - exy - eyy + ezy), p001z = (float) (cz - exz - eyz + ezz);
      float p101x = (float) (cx + exx - eyx + ezx), p101y = (float) (cy + exy - eyy + ezy), p101z = (float) (cz + exz - eyz + ezz);
      float p111x = (float) (cx + exx + eyx + ezx), p111y = (float) (cy + exy + eyy + ezy), p111z = (float) (cz + exz + eyz + ezz);
      float p011x = (float) (cx - exx + eyx + ezx), p011y = (float) (cy - exy + eyy + ezy), p011z = (float) (cz - exz + eyz + ezz);

      // +Z face (near magic circle plane)
      boxQuadRaw(vc, mat, inside, p001x, p001y, p001z, p101x, p101y, p101z, p111x, p111y, p111z, p011x, p011y, p011z, insideFlag, spanNorm, widthNorm, ac);
      // -Z face (far tip cap)
      boxQuadRaw(vc, mat, inside, p100x, p100y, p100z, p000x, p000y, p000z, p010x, p010y, p010z, p110x, p110y, p110z, insideFlag, spanNorm, widthNorm, ac);
      // +X face
      boxQuadRaw(vc, mat, inside, p101x, p101y, p101z, p100x, p100y, p100z, p110x, p110y, p110z, p111x, p111y, p111z, insideFlag, spanNorm, widthNorm, ac);
      // -X face
      boxQuadRaw(vc, mat, inside, p000x, p000y, p000z, p001x, p001y, p001z, p011x, p011y, p011z, p010x, p010y, p010z, insideFlag, spanNorm, widthNorm, ac);
      // +Y face
      boxQuadRaw(vc, mat, inside, p011x, p011y, p011z, p111x, p111y, p111z, p110x, p110y, p110z, p010x, p010y, p010z, insideFlag, spanNorm, widthNorm, ac);
      // -Y face
      boxQuadRaw(vc, mat, inside, p000x, p000y, p000z, p100x, p100y, p100z, p101x, p101y, p101z, p001x, p001y, p001z, insideFlag, spanNorm, widthNorm, ac);
   }

   private static void boxQuadRaw(
      VertexConsumer vc, Matrix4f mat, boolean flipWinding,
      float x0, float y0, float z0,
      float x1, float y1, float z1,
      float x2, float y2, float z2,
      float x3, float y3, float z3,
      float r, float g, float b, float a
   ) {
      if (flipWinding) {
         vc.addVertex(mat, x0, y0, z0).setUv(0.0F, 0.0F).setColor(r, g, b, a);
         vc.addVertex(mat, x3, y3, z3).setUv(0.0F, 1.0F).setColor(r, g, b, a);
         vc.addVertex(mat, x2, y2, z2).setUv(1.0F, 1.0F).setColor(r, g, b, a);
         vc.addVertex(mat, x1, y1, z1).setUv(1.0F, 0.0F).setColor(r, g, b, a);
      } else {
         vc.addVertex(mat, x0, y0, z0).setUv(0.0F, 0.0F).setColor(r, g, b, a);
         vc.addVertex(mat, x1, y1, z1).setUv(1.0F, 0.0F).setColor(r, g, b, a);
         vc.addVertex(mat, x2, y2, z2).setUv(1.0F, 1.0F).setColor(r, g, b, a);
         vc.addVertex(mat, x3, y3, z3).setUv(0.0F, 1.0F).setColor(r, g, b, a);
      }
   }

   static void fastRing40(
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

      for (int i = 0; i < MACH_RING_SEGS; i++) {
         float c0 = RING40_COS[i], s0 = RING40_SIN[i];
         float c1 = RING40_COS[i + 1], s1 = RING40_SIN[i + 1];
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

   /**
    * Emits Studio MADHOUSE charge-up mana gathering VFX into the already-open LIGHT buffer (zero heap allocations).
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
      float introFade = Mth.clamp(rawAge / 2.5F, 0.0F, 1.0F);
      alphaScale *= introFade * introFade * (3.0F - 2.0F * introFade);
      if (alphaScale <= 0.004F) {
         return;
      }

      final double radiusScale = singleFp ? fpCircle.radiusScale() : 1.0;
      final double spinSign = black ? 1.0 : -1.0;
      final double ax = anchorCenter.x, ay = anchorCenter.y, az = anchorCenter.z;
      final double dx = dir.x, dy = dir.y, dz = dir.z;
      final double ux = u.x, uy = u.y, uz = u.z;
      final double vx = v.x, vy = v.y, vz = v.z;
      final double sx = side.x, sy = side.y, sz = side.z;
      final double crx = camRight.x, cry = camRight.y, crz = camRight.z;
      final double cux = camUp.x, cuy = camUp.y, cuz = camUp.z;

      // 1. 5 Tightening Helical Mana Spirals drawing energy inward to the focal point
      final double collapse = (0.82 - 0.36 * charge - 0.16 * tremor) * scale * radiusScale;
      final double baseRadOffset = 0.04 * radiusScale;
      final float spiralAlpha = (0.45F + 0.45F * charge) * alphaScale;
      for (int k = 0; k < 5; k++) {
         double a = k * (Math.PI * 2.0 / 5.0) + spinSign * rawAge * 0.14;
         double a0 = a;
         double c0 = Math.cos(a0), s0 = Math.sin(a0);
         double r0 = collapse + baseRadOffset;
         double pax = ax + (ux * c0 + vx * s0) * r0;
         double pay = ay + (uy * c0 + vy * s0) * r0;
         double paz = az + (uz * c0 + vz * s0) * r0;
         for (int j = 0; j < 18; j++) {
            double p = j / 18.0;
            double q = (j + 1) / 18.0;
            double aq = a + q * 1.55 * -spinSign;
            double cq = Math.cos(aq), sq = Math.sin(aq);
            double rq = collapse * (1.0 - q) + baseRadOffset;
            double pbx = ax + (ux * cq + vx * sq) * rq;
            double pby = ay + (uy * cq + vy * sq) * rq;
            double pbz = az + (uz * cq + vz * sq) * rq;

            double sideX = ux * c0 + vx * s0;
            double sideY = uy * c0 + vy * s0;
            double sideZ = uz * c0 + vz * s0;
            ribbonRaw(
               lines, mat, pax, pay, paz, pbx, pby, pbz, sideX, sideY, sideZ,
               (float) (0.020 * radiusScale * Math.sin(p * Math.PI)),
               spiralAlpha, spiralR, spiralG, spiralB
            );
            c0 = cq;
            s0 = sq;
            pax = pbx;
            pay = pby;
            paz = pbz;
         }
      }

      // 2. Swirling 3D Mana Dust Motes & 4-Point Anime Sparkles accelerating into anchorCenter
      int moteCount = singleFp && fpCircle.reduceVisuals() ? 28 : 56;
      double cfx = cry * cuz - crz * cuy;
      double cfy = crz * cux - crx * cuz;
      double cfz = crx * cuy - cry * cux;
      for (int k = 0; k < moteCount; k++) {
         double speed = 0.058 + (k % 5) * 0.014 + tremor * 0.028;
         double p = (rawAge * speed + k * 0.6180339887) % 1.0;
         double inv = 1.0 - p;
         double radEase = inv * inv;
         double zEase = inv * Math.sqrt(inv);

         double rMax = (1.55 + (k % 7) * 0.27) * scale * radiusScale;
         double zMax = (((k * 17) % 11) / 10.0 - 0.45) * 1.95 * scale * radiusScale;
         double swirlRate = -spinSign * (1.15 + (k % 3) * 0.32);
         double baseAng = k * 2.3999632;
         double ang = baseAng + p * swirlRate;

         double rNow = rMax * radEase;
         double ca = Math.cos(ang) * rNow, sa = Math.sin(ang) * rNow;
         double zNow = zMax * zEase;
         double px = ax + ux * ca + vx * sa + dx * zNow;
         double py = ay + uy * ca + vy * sa + dy * zNow;
         double pz = az + uz * ca + vz * sa + dz * zNow;

         float env = (float) Math.sin(p * Math.PI);
         float moteAlpha = Mth.clamp(env * (0.48F + 0.52F * charge) * (0.88F + 0.32F * tremor) * alphaScale, 0.0F, 1.0F);
         if (moteAlpha <= 0.015F) continue;

         double pPrev = Math.max(0.0, p - 0.065);
         double invPrev = 1.0 - pPrev;
         double angPrev = baseAng + pPrev * swirlRate;
         double rPrev = rMax * invPrev * invPrev;
         double cap = Math.cos(angPrev) * rPrev, sap = Math.sin(angPrev) * rPrev;
         double zPrev = zMax * invPrev * Math.sqrt(invPrev);
         double tpx = ax + ux * cap + vx * sap + dx * zPrev;
         double tpy = ay + uy * cap + vy * sap + dy * zPrev;
         double tpz = az + uz * cap + vz * sap + dz * zPrev;

         float mr, mg, mb;
         int tone = k & 3;
         if (black) {
            if (tone == 0) { mr = 0.867F; mg = 0.886F; mb = 1.000F; }
            else if (tone == 1) { mr = 0.718F; mg = 0.922F; mb = 0.976F; }
            else if (tone == 2) { mr = 0.502F; mg = 0.447F; mb = 0.820F; }
            else { mr = 0.412F; mg = 0.482F; mb = 0.757F; }
         } else {
            if (tone == 0) { mr = 1.000F; mg = 1.000F; mb = 1.000F; }
            else if (tone == 1) { mr = 1.000F; mg = 0.992F; mb = 0.941F; }
            else if (tone == 2) { mr = 0.682F; mg = 0.886F; mb = 1.000F; }
            else { mr = 0.306F; mg = 0.431F; mb = 0.949F; }
         }

         double moteSize = (0.016 + (k % 4) * 0.0085) * scale * radiusScale * (0.55 + 0.65 * env);

         double mdx = px - tpx, mdy = py - tpy, mdz = pz - tpz;
         if (mdx * mdx + mdy * mdy + mdz * mdz > 1.0E-5) {
            double tsx = mdy * cfz - mdz * cfy;
            double tsy = mdz * cfx - mdx * cfz;
            double tsz = mdx * cfy - mdy * cfx;
            double tsLenSq = tsx * tsx + tsy * tsy + tsz * tsz;
            if (tsLenSq > 1.0E-5) {
               double invTs = 1.0 / Math.sqrt(tsLenSq);
               tsx *= invTs;
               tsy *= invTs;
               tsz *= invTs;
            } else {
               tsx = sx;
               tsy = sy;
               tsz = sz;
            }
            ribbonRaw(lines, mat, tpx, tpy, tpz, px, py, pz, tsx, tsy, tsz, (float) (moteSize * 0.42), moteAlpha * 0.55F, mr, mg, mb);
         }

         if (k % 3 == 0) {
            emitSparkleStarRaw(lines, mat, px, py, pz, crx, cry, crz, cux, cuy, cuz, moteSize * 2.15, moteSize * 0.36, moteAlpha, mr, mg, mb);
         } else {
            emitDiamondMoteRaw(lines, mat, px, py, pz, crx, cry, crz, cux, cuy, cuz, moteSize, moteAlpha * 0.95F, mr, mg, mb);
         }
      }

      // 3. 28 Curved Inward Mana Suction Streams accelerating straight into anchorCenter
      final float streamW = (float) ((0.010 + 0.005 * tremor) * radiusScale * scale);
      final float streamAlphaScale = (0.45F + 0.45F * charge) * (0.85F + 0.30F * tremor) * alphaScale;
      for (int k = 0; k < 28; k++) {
         double p = (rawAge * (0.068 + tremor * 0.024) + k * 0.6180339) % 1.0;
         double inv = 1.0 - p;
         double a = k * 2.3999632 - spinSign * p * 0.65;
         double r = (Math.pow(inv, 1.55) * 2.15 + 0.05) * scale * radiusScale;
         double rTail = r + (0.14 + 0.34 * p) * scale * radiusScale;
         double zOff = (((k % 5) - 2) * 0.16 - 0.20) * scale * radiusScale * inv;
         double ca = Math.cos(a) * r, sa = Math.sin(a) * r;
         double hx = ax + ux * ca + vx * sa + dx * zOff;
         double hy = ay + uy * ca + vy * sa + dy * zOff;
         double hz = az + uz * ca + vz * sa + dz * zOff;

         double aTail = a + spinSign * 0.08;
         double cat = Math.cos(aTail) * rTail, sat = Math.sin(aTail) * rTail;
         double zTail = zOff * 1.15;
         double tx = ax + ux * cat + vx * sat + dx * zTail;
         double ty = ay + uy * cat + vy * sat + dy * zTail;
         double tz = az + uz * cat + vz * sat + dz * zTail;

         ribbonRaw(lines, mat, tx, ty, tz, hx, hy, hz, sx, sy, sz, streamW, (float) Math.sin(p * Math.PI) * streamAlphaScale, streamR, streamG, streamB);
      }

      // 4. Final 0.35s Breath-Holding Focal Collapse Ring pinching tightly onto the center point
      if (tremor > 0.02F) {
         double rCollapse = (0.64 - 0.54 * tremor) * scale * radiusScale;
         float ringAlpha = (float) Math.sin(tremor * Math.PI) * 0.62F * alphaScale;
         if (ringAlpha > 0.015F && rCollapse > 0.04) {
            fastRing40(lines, mat, anchorCenter.add(dir.scale(0.02)), u, v, rCollapse, (float) (0.011 * scale * radiusScale), ringAlpha, spiralR, spiralG, spiralB);
         }
      }
   }

   private static void emitDiamondMoteRaw(
      VertexConsumer b, Matrix4f m,
      double cx, double cy, double cz,
      double rx, double ry, double rz,
      double ux, double uy, double uz,
      double size, float alpha, float r, float g, float blue
   ) {
      double prx = rx * size, pry = ry * size, prz = rz * size;
      double pux = ux * size, puy = uy * size, puz = uz * size;
      float topX = (float) (cx + pux), topY = (float) (cy + puy), topZ = (float) (cz + puz);
      float botX = (float) (cx - pux), botY = (float) (cy - puy), botZ = (float) (cz - puz);
      float lftX = (float) (cx - prx), lftY = (float) (cy - pry), lftZ = (float) (cz - prz);
      float rgtX = (float) (cx + prx), rgtY = (float) (cy + pry), rgtZ = (float) (cz + prz);
      float rc = Mth.clamp(r, 0.0F, 1.0F), gc = Mth.clamp(g, 0.0F, 1.0F), bc = Mth.clamp(blue, 0.0F, 1.0F), ac = Mth.clamp(alpha, 0.0F, 1.0F);
      b.addVertex(m, topX, topY, topZ).setColor(rc, gc, bc, ac);
      b.addVertex(m, rgtX, rgtY, rgtZ).setColor(rc, gc, bc, ac);
      b.addVertex(m, botX, botY, botZ).setColor(rc, gc, bc, ac);
      b.addVertex(m, topX, topY, topZ).setColor(rc, gc, bc, ac);
      b.addVertex(m, botX, botY, botZ).setColor(rc, gc, bc, ac);
      b.addVertex(m, lftX, lftY, lftZ).setColor(rc, gc, bc, ac);
   }

   private static void emitSparkleStarRaw(
      VertexConsumer b, Matrix4f m,
      double cx, double cy, double cz,
      double rx, double ry, double rz,
      double ux, double uy, double uz,
      double armLen, double armHalfW, float alpha, float r, float g, float blue
   ) {
      float rc = Mth.clamp(r, 0.0F, 1.0F), gc = Mth.clamp(g, 0.0F, 1.0F), bc = Mth.clamp(blue, 0.0F, 1.0F), ac = Mth.clamp(alpha, 0.0F, 1.0F);
      double rlx = rx * armLen, rly = ry * armLen, rlz = rz * armLen;
      double uwX = ux * armHalfW, uwY = uy * armHalfW, uwZ = uz * armHalfW;
      float hlX = (float) (cx - rlx), hlY = (float) (cy - rly), hlZ = (float) (cz - rlz);
      float hrX = (float) (cx + rlx), hrY = (float) (cy + rly), hrZ = (float) (cz + rlz);
      float htX = (float) (cx + uwX), htY = (float) (cy + uwY), htZ = (float) (cz + uwZ);
      float hbX = (float) (cx - uwX), hbY = (float) (cy - uwY), hbZ = (float) (cz - uwZ);
      b.addVertex(m, hlX, hlY, hlZ).setColor(rc, gc, bc, ac);
      b.addVertex(m, htX, htY, htZ).setColor(rc, gc, bc, ac);
      b.addVertex(m, hrX, hrY, hrZ).setColor(rc, gc, bc, ac);
      b.addVertex(m, hlX, hlY, hlZ).setColor(rc, gc, bc, ac);
      b.addVertex(m, hrX, hrY, hrZ).setColor(rc, gc, bc, ac);
      b.addVertex(m, hbX, hbY, hbZ).setColor(rc, gc, bc, ac);

      double ulx = ux * armLen, uly = uy * armLen, ulz = uz * armLen;
      double rwX = rx * armHalfW, rwY = ry * armHalfW, rwZ = rz * armHalfW;
      float vtX = (float) (cx + ulx), vtY = (float) (cy + uly), vtZ = (float) (cz + ulz);
      float vbX = (float) (cx - ulx), vbY = (float) (cy - uly), vbZ = (float) (cz - ulz);
      float vlX = (float) (cx - rwX), vlY = (float) (cy - rwY), vlZ = (float) (cz - rwZ);
      float vrX = (float) (cx + rwX), vrY = (float) (cy + rwY), vrZ = (float) (cz + rwZ);
      b.addVertex(m, vtX, vtY, vtZ).setColor(rc, gc, bc, ac);
      b.addVertex(m, vrX, vrY, vrZ).setColor(rc, gc, bc, ac);
      b.addVertex(m, vbX, vbY, vbZ).setColor(rc, gc, bc, ac);
      b.addVertex(m, vtX, vtY, vtZ).setColor(rc, gc, bc, ac);
      b.addVertex(m, vbX, vbY, vbZ).setColor(rc, gc, bc, ac);
      b.addVertex(m, vlX, vlY, vlZ).setColor(rc, gc, bc, ac);
   }

   private static void ribbonRaw(
      VertexConsumer b, Matrix4f m,
      double ax, double ay, double az,
      double cx, double cy, double cz,
      double sideX, double sideY, double sideZ,
      float width, float alpha, float r, float g, float blue
   ) {
      double wx = sideX * width, wy = sideY * width, wz = sideZ * width;
      float rc = Mth.clamp(r, 0.0F, 1.0F), gc = Mth.clamp(g, 0.0F, 1.0F), bc = Mth.clamp(blue, 0.0F, 1.0F), ac = Mth.clamp(alpha, 0.0F, 1.0F);
      float a0x = (float) (ax - wx), a0y = (float) (ay - wy), a0z = (float) (az - wz);
      float a1x = (float) (ax + wx), a1y = (float) (ay + wy), a1z = (float) (az + wz);
      float c1x = (float) (cx + wx), c1y = (float) (cy + wy), c1z = (float) (cz + wz);
      float c0x = (float) (cx - wx), c0y = (float) (cy - wy), c0z = (float) (cz - wz);
      b.addVertex(m, a0x, a0y, a0z).setColor(rc, gc, bc, ac);
      b.addVertex(m, a1x, a1y, a1z).setColor(rc, gc, bc, ac);
      b.addVertex(m, c1x, c1y, c1z).setColor(rc, gc, bc, ac);
      b.addVertex(m, a0x, a0y, a0z).setColor(rc, gc, bc, ac);
      b.addVertex(m, c1x, c1y, c1z).setColor(rc, gc, bc, ac);
      b.addVertex(m, c0x, c0y, c0z).setColor(rc, gc, bc, ac);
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
