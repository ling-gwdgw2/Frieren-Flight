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
      double beamHead = (e.fired() && shot >= 0.0F) ? Math.min(e.length(), e.beamFront(partial)) : 0.0;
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
         beamHead = fpFrame.beamHead();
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
      float drawnCircleAlpha = circleAlpha * (e.mode() == ZoltraakMode.SINGLE ? fpCircle.phase2CircleAlphaScale() : 1.0F);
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

      VertexConsumer glow = buffers.getBuffer(ZoltraakRenderTypes.ZOL_GLOW);
      double muzzleSizeScale = fpMuzzleScale;
      muzzle *= e.mode() == ZoltraakMode.SINGLE ? fpCircle.phase2MuzzleAlphaScale() : (first ? 0.75F : 1.0F);

      if (muzzle > 0.003F && muzzleSizeScale > 0.01) {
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
      }

      flush(buffers, ZoltraakRenderTypes.ZOL_GLOW);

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

            // Twin razor-thin expanding 3D Mach shock rings flying downrange from the magic circle (visible in both 1st & 3rd person!)
            for (int k = 0; k < 2; k++) {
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

      float dt = t - e.impactAge();
      float impactDur = SpellMath.computeZoltraakImpactDuration(false);
      if (e.fired() && e.impact() && dt >= 0.0F && dt < impactDur) {
         ZoltraakImpactFx.renderImpact(
            buffers, mat, lines, origin, e.end(), e.normal(), u, camera, camRight, camUp,
            t, dt, e.scale(), false, false, impactDur
         );
      } else {
         flush(buffers, ZoltraakRenderTypes.LIGHT);
      }

      pose.popPose();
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

      Matrix4f mvTotal = new Matrix4f(RenderSystem.getModelViewMatrix()).mul(mat);
      Vector3f startEye = mvTotal.transformPosition((float) beamStart.x, (float) beamStart.y, (float) beamStart.z, new Vector3f());
      Vector3f endEye = mvTotal.transformPosition((float) beamEnd.x, (float) beamEnd.y, (float) beamEnd.z, new Vector3f());

      if (ZoltraakCinematicShaders.zoltraak != null) {
         ZoltraakCinematicShaders.zoltraak.safeGetUniform("BeamOptions").set(fpComfortFade, actualLen, t, 2.0F);
         ZoltraakCinematicShaders.zoltraak.safeGetUniform("BeamStartEye").set(startEye.x, startEye.y, startEye.z, (float) beamHalfWidth);
         ZoltraakCinematicShaders.zoltraak.safeGetUniform("BeamEndEye").set(endEye.x, endEye.y, endEye.z, (float) beamHalfWidth);
      }

      VertexConsumer beam = buffers.getBuffer(ZoltraakRenderTypes.ZOL_BEAM);
      emitBeamBoundingBox(beam, mat, beamStart, beamEnd, dir, u, v, camera, beamHalfWidth, actualLen, energy);
      flush(buffers, ZoltraakRenderTypes.ZOL_BEAM);
   }

   /**
    * Emits a 6-quad (12-triangle) right-handed CCW oriented bounding box enclosing the 3D beam capsule [a, b]
    * with radius {@code radius}, packing {@code camInside ? 1.0 : 0.0} into {@code Color.r}.
    */
   static void emitBeamBoundingBox(
      VertexConsumer vc, Matrix4f mat, Vec3 a, Vec3 b, Vec3 dir, Vec3 u, Vec3 v, Vec3 camera,
      double radius, float actualLen, float alpha
   ) {
      double backPad = Math.min(0.18, radius * 0.16);
      double boxR = radius * 1.04;
      Vec3 zStart = a.subtract(dir.scale(backPad));
      Vec3 zEnd = b.add(dir.scale(boxR));
      Vec3 center = zStart.lerp(zEnd, 0.5);
      double halfZ = zStart.distanceTo(zEnd) * 0.5;

      // Guaranteed right-handed basis (X x Y == Z): X = u, Y = v, Z = -dir (since u = dir x up, v = u x dir => u x v = -dir)
      Vec3 axZ = dir.scale(-1.0);
      Vec3 relCam = camera.subtract(center);
      boolean inside = Math.abs(relCam.dot(u)) <= boxR + 0.42
         && Math.abs(relCam.dot(v)) <= boxR + 0.42
         && Math.abs(relCam.dot(axZ)) <= halfZ + 0.42;

      float insideFlag = inside ? 1.0F : 0.0F;
      float spanNorm = Mth.clamp((float) Math.sqrt(Math.max(actualLen, 0.01F) / 256.0F) + (0.5F / 255.0F), 1.0F / 255.0F, 1.0F);
      float widthNorm = Mth.clamp((float) radius / 16.0F, 0.0F, 1.0F);

      Vec3 ex = u.scale(boxR);
      Vec3 ey = v.scale(boxR);
      Vec3 ez = axZ.scale(halfZ);

      Vec3 p000 = center.subtract(ex).subtract(ey).subtract(ez);
      Vec3 p100 = center.add(ex).subtract(ey).subtract(ez);
      Vec3 p110 = center.add(ex).add(ey).subtract(ez);
      Vec3 p010 = center.subtract(ex).add(ey).subtract(ez);

      Vec3 p001 = center.subtract(ex).subtract(ey).add(ez);
      Vec3 p101 = center.add(ex).subtract(ey).add(ez);
      Vec3 p111 = center.add(ex).add(ey).add(ez);
      Vec3 p011 = center.subtract(ex).add(ey).add(ez);

      // +Z face (near magic circle plane)
      boxQuad(vc, mat, p001, p101, p111, p011, insideFlag, spanNorm, widthNorm, alpha);
      // -Z face (far tip cap)
      boxQuad(vc, mat, p100, p000, p010, p110, insideFlag, spanNorm, widthNorm, alpha);
      // +X face
      boxQuad(vc, mat, p101, p100, p110, p111, insideFlag, spanNorm, widthNorm, alpha);
      // -X face
      boxQuad(vc, mat, p000, p001, p011, p010, insideFlag, spanNorm, widthNorm, alpha);
      // +Y face
      boxQuad(vc, mat, p011, p111, p110, p010, insideFlag, spanNorm, widthNorm, alpha);
      // -Y face
      boxQuad(vc, mat, p000, p100, p101, p001, insideFlag, spanNorm, widthNorm, alpha);
   }

   private static void boxQuad(
      VertexConsumer vc, Matrix4f mat, Vec3 p0, Vec3 p1, Vec3 p2, Vec3 p3,
      float r, float g, float b, float a
   ) {
      tex(vc, mat, p0, 0.0F, 0.0F, r, g, b, a);
      tex(vc, mat, p1, 1.0F, 0.0F, r, g, b, a);
      tex(vc, mat, p2, 1.0F, 1.0F, r, g, b, a);
      tex(vc, mat, p3, 0.0F, 1.0F, r, g, b, a);
   }

   private static void fastRing40(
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
    * Emits Studio MADHOUSE charge-up mana gathering VFX into the already-open LIGHT buffer.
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
               (float) (0.020 * radiusScale * Math.sin(p * Math.PI)),
               (0.45F + 0.45F * charge) * alphaScale, spiralR, spiralG, spiralB
            );
         }
      }

      // 2. Swirling 3D Mana Dust Motes & 4-Point Anime Sparkles accelerating into anchorCenter
      int moteCount = singleFp && fpCircle.reduceVisuals() ? 28 : 56;
      Vec3 camFwd = camRight.cross(camUp);
      for (int k = 0; k < moteCount; k++) {
         double speed = 0.058 + (k % 5) * 0.014 + tremor * 0.028;
         double p = (rawAge * speed + k * 0.6180339887) % 1.0;
         double inv = 1.0 - p;
         double radEase = inv * inv;
         double zEase = inv * Math.sqrt(inv);

         double rMax = (1.55 + (k % 7) * 0.27) * scale * radiusScale;
         double zMax = (((k * 17) % 11) / 10.0 - 0.45) * 1.95 * scale * radiusScale;
         double swirl = -spinSign * p * (1.15 + (k % 3) * 0.32);
         double ang = k * 2.3999632 + swirl;

         Vec3 pos = anchorCenter.add(ring(u, v, ang, rMax * radEase)).add(dir.scale(zMax * zEase));

         double pPrev = Math.max(0.0, p - 0.065);
         double invPrev = 1.0 - pPrev;
         double angPrev = k * 2.3999632 + (-spinSign * pPrev * (1.15 + (k % 3) * 0.32));
         Vec3 tailPos = anchorCenter.add(ring(u, v, angPrev, rMax * invPrev * invPrev)).add(dir.scale(zMax * invPrev * Math.sqrt(invPrev)));

         float env = (float) Math.sin(p * Math.PI);
         float moteAlpha = Mth.clamp(env * (0.48F + 0.52F * charge) * (0.88F + 0.32F * tremor) * alphaScale, 0.0F, 1.0F);
         if (moteAlpha <= 0.015F) continue;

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

         Vec3 motionDir = pos.subtract(tailPos);
         if (motionDir.lengthSqr() > 1.0E-5) {
            Vec3 tailSide = motionDir.cross(camFwd);
            tailSide = tailSide.lengthSqr() > 1.0E-5 ? tailSide.normalize() : side;
            ribbon(lines, mat, tailPos, pos, tailSide, (float) (moteSize * 0.42), moteAlpha * 0.55F, mr, mg, mb);
         }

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
            (float) ((0.010 + 0.005 * tremor) * radiusScale * scale),
            (float) (Math.sin(p * Math.PI) * (0.45 + 0.45 * charge) * (0.85 + 0.30 * tremor)) * alphaScale,
            streamR, streamG, streamB
         );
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
      Vec3 hl = c.subtract(right.scale(armLen)), hr = c.add(right.scale(armLen));
      Vec3 ht = c.add(up.scale(armHalfW)), hb = c.subtract(up.scale(armHalfW));
      tri(b, m, hl, ht, hr, r, g, blue, alpha);
      tri(b, m, hl, hr, hb, r, g, blue, alpha);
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
