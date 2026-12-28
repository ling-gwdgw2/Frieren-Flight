// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.client.renderer;

import com.frierenflight.zoltraakcinematic.ZoltraakCinematicMod;
import com.frierenflight.zoltraakcinematic.config.ZoltraakCinematicClientConfig;
import com.frierenflight.zoltraakcinematic.entity.IZoltraakVisualEntity;
import com.frierenflight.zoltraakcinematic.logic.SpellMath;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.ArrayList;
import java.util.List;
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

/**
 * High-speed rapid-fire Zoltraak lance renderer with zero-allocation per-RenderType batching,
 * 8.5m compact Studio MADHOUSE trails, brisk 4.0-tick (0.20s) post-impact dissolution, and
 * non-occluding Micro-Impacts (surface micro-scorch + 7 tapered anime spark needles + pinpoint glint).
 */
public final class RapidZoltraakRenderer<T extends Entity & IZoltraakVisualEntity> extends EntityRenderer<T> {
   private static final int SAMPLES = 10;
   private static final int MICRO_SPARK_COUNT = 7;
   private static final float CORRUPTED_AURA_WIDTH_MULT = 1.28F;
   private static final float PINPOINT_FLASH_TICKS = 1.8F;

   private static final class PreparedBolt {
      final Matrix4f mat = new Matrix4f();
      final double[] px = new double[SAMPLES];
      final double[] py = new double[SAMPLES];
      final double[] pz = new double[SAMPLES];
      final double[] ex = new double[SAMPLES];
      final double[] ey = new double[SAMPLES];
      final double[] ez = new double[SAMPLES];
      final float[] uFrac = new float[SAMPLES];
      boolean black;
      boolean hasBeam;
      float visualFade;
      float ageSeed;
      float lenNorm;
      float scaleRatio;
      double relCamX, relCamY, relCamZ;
      double tipX, tipY, tipZ;
      boolean hasImpact;
      float impactDt;
      float impactFade;
      float impactProgress;
      double normX, normY, normZ;
      double iuX, iuY, iuZ;
      double ivX, ivY, ivZ;
      int entityId;
   }

   // Reusable client-thread scratch pool (zero ArrayList / Vec3[] / float[] heap churn during 24-circle barrages)
   private static final List<PreparedBolt> BOLT_POOL = new ArrayList<>(32);
   private static int batchCount = 0;

   private static double[] scratchRawX = new double[64];
   private static double[] scratchRawY = new double[64];
   private static double[] scratchRawZ = new double[64];
   private static float[] scratchCumDist = new float[64];
   private static double[] scratchNeedleX = new double[64];
   private static double[] scratchNeedleY = new double[64];
   private static double[] scratchNeedleZ = new double[64];
   private static float[] scratchNeedleDist = new float[64];

   private final boolean renderSeal;

   public RapidZoltraakRenderer(Context c) {
      this(c, true);
   }

   public RapidZoltraakRenderer(Context c, boolean renderSeal) {
      super(c);
      this.shadowRadius = 0.0F;
      this.renderSeal = renderSeal;
   }

   public ResourceLocation getTextureLocation(T e) {
      return ResourceLocation.fromNamespaceAndPath(ZoltraakCinematicMod.MODID, "textures/spell/zoltraak_magic_circle.png");
   }

   @Override
   public boolean shouldRender(T e, Frustum frustum, double camX, double camY, double camZ) {
      return e.shouldRender(camX, camY, camZ);
   }

   private static void ensurePathScratch(int needed) {
      if (needed <= scratchRawX.length) {
         return;
      }
      int cap = Math.max(needed, scratchRawX.length * 2);
      scratchRawX = new double[cap];
      scratchRawY = new double[cap];
      scratchRawZ = new double[cap];
      scratchCumDist = new float[cap];
      scratchNeedleX = new double[cap];
      scratchNeedleY = new double[cap];
      scratchNeedleZ = new double[cap];
      scratchNeedleDist = new float[cap];
   }

   private static PreparedBolt acquireSlot(int index) {
      while (BOLT_POOL.size() <= index) {
         BOLT_POOL.add(new PreparedBolt());
      }
      return BOLT_POOL.get(index);
   }

   /** Begins a zero-allocation batched Barrage render frame. */
   public static void beginBatch() {
      batchCount = 0;
   }

   /** Prepares a single rapid bolt into the active batch scratch pool without opening any GL draw call. */
   public static <E extends Entity & IZoltraakVisualEntity> void addToBatch(E e, float partial, PoseStack pose, Vec3 camPos) {
      if (ZoltraakCinematicClientConfig.getBarrageGlow() <= 0.004F) {
         return;
      }
      PreparedBolt slot = acquireSlot(batchCount);
      if (prepareBolt(slot, e, partial, pose, camPos)) {
         batchCount++;
      }
   }

   /** Flushes all prepared Barrage bolts grouped strictly by RenderType (4-8 draw calls total for 40+ bolts). */
   public static void flushBatch(MultiBufferSource buffers, Vec3 camRight, Vec3 camUp) {
      if (batchCount <= 0) {
         return;
      }
      float bloomScale = ZoltraakCinematicClientConfig.getBarrageGlow();
      try {
         flushPreparedBolts(batchCount, camRight, camUp, buffers, bloomScale);
      } finally {
         batchCount = 0;
      }
   }

   @Override
   public void render(T e, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
      float bloomScale = ZoltraakCinematicClientConfig.getBarrageGlow();
      if (bloomScale <= 0.004F) {
         return;
      }
      float raw = e.rawAge(partial);
      if (raw < 0.0F) {
         return;
      }

      Vec3 camPos = this.entityRenderDispatcher.camera.getPosition();
      Vec3 right = new Vec3(new Vector3f(1.0F, 0.0F, 0.0F).rotate(this.entityRenderDispatcher.cameraOrientation()));
      Vec3 up = new Vec3(new Vector3f(0.0F, 1.0F, 0.0F).rotate(this.entityRenderDispatcher.cameraOrientation()));

      PreparedBolt slot = acquireSlot(0);
      if (prepareBolt(slot, e, partial, pose, camPos)) {
         flushPreparedBolts(1, right, up, buffers, bloomScale);
      }

      if (this.renderSeal) {
         Vec3 origin = e.visualOrigin(partial);
         Vec3 dir = e.visualDirection(partial);
         if (dir.lengthSqr() < 1.0E-6) {
            dir = new Vec3(0.0, 0.0, 1.0);
         } else {
            dir = dir.normalize();
         }
         Vec3 shift = origin.subtract(e.getPosition(partial));
         pose.pushPose();
         pose.translate(shift.x, shift.y, shift.z);
         Matrix4f m = pose.last().pose();
         Vec3 u = dir.cross(new Vec3(0.0, 1.0, 0.0));
         u = u.lengthSqr() < 0.001 ? new Vec3(1.0, 0.0, 0.0) : u.normalize();
         Vec3 v = u.cross(dir).normalize();

         float circle = Mth.clamp(raw / 4.0F, 0.0F, 1.0F) * (1.0F - Mth.clamp((raw - 13.0F) / 10.0F, 0.0F, 1.0F));
         double radius = 1.15 * (0.3 + 0.7 * Mth.clamp(raw / 9.0F, 0.0F, 1.0F));
         float stageT = ProceduralMagicCircleEmitter.rapidStageT(raw);
         double rot = e.black() ? -raw * 0.06 : raw * 0.06;
         Vec3 ru = u.scale(Math.cos(rot)).add(v.scale(Math.sin(rot))).scale(radius);
         Vec3 rv = v.scale(Math.cos(rot)).subtract(u.scale(Math.sin(rot))).scale(radius);
         RenderType circleType = e.black() ? ZoltraakRenderTypes.BLACK_CIRCLE : ZoltraakRenderTypes.ZOL_CIRCLE;
         VertexConsumer seal = buffers.getBuffer(circleType);
         ProceduralMagicCircleEmitter.emitUnified(
            seal, m, dir.scale(-0.04), ru, rv, stageT, circle * (e.black() ? 0.95F : 0.85F),
            ZoltraakRenderPass.FirstPersonCircleView.INACTIVE
         );
         flush(buffers, circleType, bloomScale);
         if (!e.fired()) {
            double size = 0.12 + 0.28 * Mth.clamp(raw / 10.0F, 0.0F, 1.0F);
            if (e.black()) {
               VertexConsumer glow = buffers.getBuffer(ZoltraakRenderTypes.BLACK_GLOW);
               quad(glow, m, Vec3.ZERO, right.scale(size), up.scale(size), 0.020F, 0.012F, 0.039F, circle * 0.80F);
               flush(buffers, ZoltraakRenderTypes.BLACK_GLOW, bloomScale);
               VertexConsumer addGlow = buffers.getBuffer(ZoltraakRenderTypes.ZOL_GLOW);
               quad(addGlow, m, Vec3.ZERO, right.scale(size * 1.4), up.scale(size * 1.4), 0.455F, 0.390F, 0.835F, circle * 0.65F);
               flush(buffers, ZoltraakRenderTypes.ZOL_GLOW, bloomScale);
            } else {
               VertexConsumer glow = buffers.getBuffer(ZoltraakRenderTypes.ZOL_GLOW);
               quad(glow, m, Vec3.ZERO, right.scale(size), up.scale(size), 0.718F, 0.922F, 0.976F, circle);
               flush(buffers, ZoltraakRenderTypes.ZOL_GLOW, bloomScale);
            }
         }
         pose.popPose();
      }
   }

   private static <E extends Entity & IZoltraakVisualEntity> boolean prepareBolt(
      PreparedBolt bolt, E e, float partial, PoseStack pose, Vec3 camPos
   ) {
      float raw = e.rawAge(partial);
      if (raw < 0.0F) {
         return false;
      }

      boolean impacted = e.impact();
      float impactDt = impacted ? Math.max(0.0F, raw - e.impactAge()) : -1.0F;
      float entityGuidedFade = e.guidedFade(partial);
      float visualFade = SpellMath.computeBarrageVisualFade(impacted, impactDt, entityGuidedFade);
      boolean hasMicroImpact = impacted && impactDt >= 0.0F && impactDt < SpellMath.BARRAGE_MICRO_IMPACT_DURATION && entityGuidedFade > 0.005F;
      boolean wantBeam = visualFade > 0.003F;
      if (!wantBeam && !hasMicroImpact) {
         return false;
      }

      List<Vec3> path = e.guidedPath(partial);
      if (path == null || path.size() < 2) {
         return false;
      }

      Vec3 origin = e.visualOrigin(partial);
      Vec3 dir = e.visualDirection(partial);
      if (dir.lengthSqr() < 1.0E-6) {
         dir = new Vec3(0.0, 0.0, 1.0);
      } else {
         dir = dir.normalize();
      }
      Vec3 entPos = e.getPosition(partial);
      double shiftX = origin.x - entPos.x;
      double shiftY = origin.y - entPos.y;
      double shiftZ = origin.z - entPos.z;
      bolt.mat.set(pose.last().pose()).translate((float) shiftX, (float) shiftY, (float) shiftZ);

      double relCamX = camPos.x - origin.x;
      double relCamY = camPos.y - origin.y;
      double relCamZ = camPos.z - origin.z;
      bolt.relCamX = relCamX;
      bolt.relCamY = relCamY;
      bolt.relCamZ = relCamZ;
      bolt.black = e.black();
      bolt.scaleRatio = e.scale() / 0.6F;
      bolt.entityId = e.getId();
      bolt.ageSeed = (float) ((Math.abs(e.getId() * 37) % 256) / 255.0F);
      bolt.visualFade = visualFade;
      bolt.hasBeam = false;
      bolt.hasImpact = false;

      int n = path.size();
      ensurePathScratch(n + 2);
      scratchCumDist[0] = 0.0F;
      for (int i = 0; i < n; i++) {
         Vec3 p = path.get(i);
         double rx = p.x - origin.x;
         double ry = p.y - origin.y;
         double rz = p.z - origin.z;
         scratchRawX[i] = rx;
         scratchRawY[i] = ry;
         scratchRawZ[i] = rz;
         if (i > 0) {
            double dx = rx - scratchRawX[i - 1];
            double dy = ry - scratchRawY[i - 1];
            double dz = rz - scratchRawZ[i - 1];
            scratchCumDist[i] = scratchCumDist[i - 1] + (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
         }
      }

      float totalPathLen = scratchCumDist[n - 1];
      if (totalPathLen <= 0.001F) {
         return false;
      }

      bolt.tipX = scratchRawX[n - 1];
      bolt.tipY = scratchRawY[n - 1];
      bolt.tipZ = scratchRawZ[n - 1];

      if (wantBeam) {
         // Compact 8.5m Studio MADHOUSE lance length with brisk zip-in tail collapse on impact (4.0t = 0.20s)
         float targetNeedleLen = SpellMath.BARRAGE_LANCE_LENGTH * bolt.scaleRatio;
         if (impacted) {
            float collapse = Mth.clamp(1.0F - (impactDt / SpellMath.BARRAGE_IMPACT_VISUAL_TICKS) * 0.82F, 0.18F, 1.0F);
            targetNeedleLen = Math.max(0.85F, targetNeedleLen * collapse);
         }

         float effectiveNeedleLen = Math.min(totalPathLen, targetNeedleLen);
         float startDist = Math.max(0.0F, totalPathLen - effectiveNeedleLen);

         int startIdx = 0;
         while (startIdx < n - 1 && scratchCumDist[startIdx + 1] <= startDist) {
            startIdx++;
         }

         int needleCount = 0;
         if (startIdx < n - 1 && scratchCumDist[startIdx + 1] > startDist) {
            float segLen = scratchCumDist[startIdx + 1] - scratchCumDist[startIdx];
            float frac = segLen > 0.0001F ? (startDist - scratchCumDist[startIdx]) / segLen : 0.0F;
            scratchNeedleX[0] = Mth.lerp(frac, scratchRawX[startIdx], scratchRawX[startIdx + 1]);
            scratchNeedleY[0] = Mth.lerp(frac, scratchRawY[startIdx], scratchRawY[startIdx + 1]);
            scratchNeedleZ[0] = Mth.lerp(frac, scratchRawZ[startIdx], scratchRawZ[startIdx + 1]);
            scratchNeedleDist[0] = 0.0F;
            needleCount = 1;
         } else {
            scratchNeedleX[0] = scratchRawX[0];
            scratchNeedleY[0] = scratchRawY[0];
            scratchNeedleZ[0] = scratchRawZ[0];
            scratchNeedleDist[0] = 0.0F;
            needleCount = 1;
         }

         for (int i = startIdx + 1; i < n; i++) {
            scratchNeedleX[needleCount] = scratchRawX[i];
            scratchNeedleY[needleCount] = scratchRawY[i];
            scratchNeedleZ[needleCount] = scratchRawZ[i];
            scratchNeedleDist[needleCount] = scratchCumDist[i] - startDist;
            needleCount++;
         }

         if (needleCount > 1) {
            float actualNeedleLen = Math.max(0.001F, scratchNeedleDist[needleCount - 1]);
            bolt.lenNorm = Mth.clamp(actualNeedleLen / 16.0F, 0.02F, 1.0F);

            // Resample evenly along curved wide-wing homing arcs without allocating any temporary Vec3s
            int segCursor = 0;
            for (int s = 0; s < SAMPLES; s++) {
               float targetD = (actualNeedleLen * s) / (float) (SAMPLES - 1);
               while (segCursor < needleCount - 2 && scratchNeedleDist[segCursor + 1] < targetD) {
                  segCursor++;
               }
               float d0 = scratchNeedleDist[segCursor];
               float d1 = scratchNeedleDist[segCursor + 1];
               float span = d1 - d0;
               float f = span > 0.0001F ? Mth.clamp((targetD - d0) / span, 0.0F, 1.0F) : 0.0F;
               bolt.px[s] = Mth.lerp(f, scratchNeedleX[segCursor], scratchNeedleX[segCursor + 1]);
               bolt.py[s] = Mth.lerp(f, scratchNeedleY[segCursor], scratchNeedleY[segCursor + 1]);
               bolt.pz[s] = Mth.lerp(f, scratchNeedleZ[segCursor], scratchNeedleZ[segCursor + 1]);
               bolt.uFrac[s] = targetD / actualNeedleLen;
            }

            bolt.tipX = bolt.px[SAMPLES - 1];
            bolt.tipY = bolt.py[SAMPLES - 1];
            bolt.tipZ = bolt.pz[SAMPLES - 1];

            // Fallback orthogonal vector u = normalize(dir x (0,1,0))
            double ux = -dir.z;
            double uy = 0.0;
            double uz = dir.x;
            double uLenSq = ux * ux + uz * uz;
            if (uLenSq < 0.001) {
               ux = 1.0;
               uy = 0.0;
               uz = 0.0;
            } else {
               double invU = 1.0 / Math.sqrt(uLenSq);
               ux *= invU;
               uz *= invU;
            }

            // Sleek Studio MADHOUSE rapid lance width (0.145m Human / 0.165m Corrupted) prevents screen whiteout
            float launchSmear = 1.0F + 0.30F * (float) Math.exp(-raw * 2.6F);
            float decayPinch = impacted
               ? (float) Math.exp(-impactDt * 0.55F)
               : (float) Math.sqrt(visualFade);
            double baseWidth = (bolt.black ? 0.165 : 0.145) * launchSmear * Mth.clamp(decayPinch, 0.14F, 1.0F) * bolt.scaleRatio;

            for (int i = 0; i < SAMPLES; i++) {
               double tx, ty, tz;
               if (i == 0) {
                  tx = bolt.px[1] - bolt.px[0];
                  ty = bolt.py[1] - bolt.py[0];
                  tz = bolt.pz[1] - bolt.pz[0];
               } else if (i == SAMPLES - 1) {
                  tx = bolt.px[SAMPLES - 1] - bolt.px[SAMPLES - 2];
                  ty = bolt.py[SAMPLES - 1] - bolt.py[SAMPLES - 2];
                  tz = bolt.pz[SAMPLES - 1] - bolt.pz[SAMPLES - 2];
               } else {
                  tx = bolt.px[i + 1] - bolt.px[i - 1];
                  ty = bolt.py[i + 1] - bolt.py[i - 1];
                  tz = bolt.pz[i + 1] - bolt.pz[i - 1];
               }
               double tLenSq = tx * tx + ty * ty + tz * tz;
               if (tLenSq < 1.0E-6) {
                  tx = dir.x;
                  ty = dir.y;
                  tz = dir.z;
               } else {
                  double invT = 1.0 / Math.sqrt(tLenSq);
                  tx *= invT;
                  ty *= invT;
                  tz *= invT;
               }

               double vx = relCamX - bolt.px[i];
               double vy = relCamY - bolt.py[i];
               double vz = relCamZ - bolt.pz[i];
               double ex = ty * vz - tz * vy;
               double ey = tz * vx - tx * vz;
               double ez = tx * vy - ty * vx;
               double eLenSq = ex * ex + ey * ey + ez * ez;
               if (eLenSq < 1.0E-4) {
                  ex = ux;
                  ey = uy;
                  ez = uz;
               } else {
                  double invE = 1.0 / Math.sqrt(eLenSq);
                  ex *= invE;
                  ey *= invE;
                  ez *= invE;
               }
               if (i > 0 && (ex * bolt.ex[i - 1] + ey * bolt.ey[i - 1] + ez * bolt.ez[i - 1]) < 0.0) {
                  ex = -ex;
                  ey = -ey;
                  ez = -ez;
               }
               bolt.ex[i] = ex * baseWidth;
               bolt.ey[i] = ey * baseWidth;
               bolt.ez[i] = ez * baseWidth;
            }
            bolt.hasBeam = true;
         }
      }

      if (hasMicroImpact) {
         bolt.hasImpact = true;
         bolt.impactDt = impactDt;
         bolt.impactProgress = Mth.clamp(impactDt / SpellMath.BARRAGE_MICRO_IMPACT_DURATION, 0.0F, 1.0F);
         bolt.impactFade = (1.0F - bolt.impactProgress) * Mth.clamp(entityGuidedFade, 0.0F, 1.0F);

         Vec3 norm = e.normal();
         double nx, ny, nz;
         if (norm.lengthSqr() < 1.0E-4) {
            nx = -dir.x;
            ny = -dir.y;
            nz = -dir.z;
         } else {
            double invN = 1.0 / norm.length();
            nx = norm.x * invN;
            ny = norm.y * invN;
            nz = norm.z * invN;
         }
         bolt.normX = nx;
         bolt.normY = ny;
         bolt.normZ = nz;

         // Tangent basis (iu, iv) on impact surface
         double iux, iuy, iuz;
         if (Math.abs(ny) > 0.95) {
            // norm x (1, 0, 0) = (0, nz, -ny)
            iux = 0.0;
            iuy = nz;
            iuz = -ny;
         } else {
            // norm x (0, 1, 0) = (-nz, 0, nx)
            iux = -nz;
            iuy = 0.0;
            iuz = nx;
         }
         double iuLenSq = iux * iux + iuy * iuy + iuz * iuz;
         if (iuLenSq < 1.0E-4) {
            iux = 1.0;
            iuy = 0.0;
            iuz = 0.0;
         } else {
            double invIu = 1.0 / Math.sqrt(iuLenSq);
            iux *= invIu;
            iuy *= invIu;
            iuz *= invIu;
         }
         bolt.iuX = iux;
         bolt.iuY = iuy;
         bolt.iuZ = iuz;
         // iv = iu x norm
         double ivx = iuy * nz - iuz * ny;
         double ivy = iuz * nx - iux * nz;
         double ivz = iux * ny - iuy * nx;
         double invIv = 1.0 / Math.max(1.0E-4, Math.sqrt(ivx * ivx + ivy * ivy + ivz * ivz));
         bolt.ivX = ivx * invIv;
         bolt.ivY = ivy * invIv;
         bolt.ivZ = ivz * invIv;
      }

      return bolt.hasBeam || bolt.hasImpact;
   }

   private static void flushPreparedBolts(
      int count, Vec3 camRight, Vec3 camUp, MultiBufferSource buffers, float bloomScale
   ) {
      boolean hasBlackBeam = false;
      boolean hasHumanBeam = false;
      boolean hasBlackImpact = false;
      boolean hasHumanImpact = false;
      boolean hasBlackFlash = false;
      boolean hasAnyFlash = false;
      for (int i = 0; i < count; i++) {
         PreparedBolt b = BOLT_POOL.get(i);
         if (b.hasBeam) {
            if (b.black) hasBlackBeam = true;
            else hasHumanBeam = true;
         }
         if (b.hasImpact) {
            if (b.black) hasBlackImpact = true;
            else hasHumanImpact = true;
            if (b.impactDt < PINPOINT_FLASH_TICKS) {
               hasAnyFlash = true;
               if (b.black) hasBlackFlash = true;
            }
         }
      }

      // Pass 1 (Normal Blend): Corrupted Void Black Core + Dark Royal Blue Crystal Bed (modeCode = 0.5)
      if (hasBlackBeam) {
         VertexConsumer vc = buffers.getBuffer(ZoltraakRenderTypes.BLACK_RAPID_BULLET);
         for (int i = 0; i < count; i++) {
            PreparedBolt b = BOLT_POOL.get(i);
            if (b.hasBeam && b.black) {
               emitBoltRibbon(vc, b, 1.0, 0.5F);
            }
         }
         flush(buffers, ZoltraakRenderTypes.BLACK_RAPID_BULLET, bloomScale);

         // Pass 2 (Additive Blend, 1.28x width): Inner Crackling Indigo-Lavender Crust + Outer Aqua/Ice-Cyan Sheath (modeCode = 1.0)
         VertexConsumer auraVc = buffers.getBuffer(ZoltraakRenderTypes.BLACK_RAPID_BULLET_AURA);
         for (int i = 0; i < count; i++) {
            PreparedBolt b = BOLT_POOL.get(i);
            if (b.hasBeam && b.black) {
               emitBoltRibbon(auraVc, b, CORRUPTED_AURA_WIDTH_MULT, 1.0F);
            }
         }
         flush(buffers, ZoltraakRenderTypes.BLACK_RAPID_BULLET_AURA, bloomScale);
      }

      // Pass 3 (Normal Blend): Human Unified MADHOUSE Rapid Lances (modeCode = 0.0)
      if (hasHumanBeam) {
         VertexConsumer vc = buffers.getBuffer(ZoltraakRenderTypes.RAPID_BULLET);
         for (int i = 0; i < count; i++) {
            PreparedBolt b = BOLT_POOL.get(i);
            if (b.hasBeam && !b.black) {
               emitBoltRibbon(vc, b, 1.0, 0.0F);
            }
         }
         flush(buffers, ZoltraakRenderTypes.RAPID_BULLET, bloomScale);
      }

      // Pass 4 & 5: Non-Occluding Micro-Scorch Surface Decals ONLY (2D smoke billboard removed permanently!)
      if (hasBlackImpact) {
         VertexConsumer vc = buffers.getBuffer(ZoltraakRenderTypes.BLACK_IMPACT);
         for (int i = 0; i < count; i++) {
            PreparedBolt b = BOLT_POOL.get(i);
            if (b.hasImpact && b.black) {
               emitMicroScorch(vc, b, 1.0F);
            }
         }
         flush(buffers, ZoltraakRenderTypes.BLACK_IMPACT, bloomScale);
      }

      if (hasHumanImpact) {
         VertexConsumer vc = buffers.getBuffer(ZoltraakRenderTypes.ZOL_IMPACT);
         for (int i = 0; i < count; i++) {
            PreparedBolt b = BOLT_POOL.get(i);
            if (b.hasImpact && !b.black) {
               emitMicroScorch(vc, b, 0.0F);
            }
         }
         flush(buffers, ZoltraakRenderTypes.ZOL_IMPACT, bloomScale);
      }

      // Pass 6: Crisp Tapered Micro-Impact Spark Needles (7 needles/hit, Unified MADHOUSE palette, 1 draw call)
      if (hasBlackImpact || hasHumanImpact) {
         VertexConsumer sparkVc = buffers.getBuffer(ZoltraakRenderTypes.LIGHT);
         for (int i = 0; i < count; i++) {
            PreparedBolt b = BOLT_POOL.get(i);
            if (b.hasImpact) {
               emitMicroImpactSparks(sparkVc, b);
            }
         }
         flush(buffers, ZoltraakRenderTypes.LIGHT, bloomScale);
      }

      // Pass 7: Corrupted Pinpoint Void Flash (1.8t)
      if (hasBlackFlash) {
         VertexConsumer darkGlow = buffers.getBuffer(ZoltraakRenderTypes.BLACK_GLOW);
         for (int i = 0; i < count; i++) {
            PreparedBolt b = BOLT_POOL.get(i);
            if (b.hasImpact && b.black && b.impactDt < PINPOINT_FLASH_TICKS) {
               float flashBurst = (1.0F - b.impactDt / PINPOINT_FLASH_TICKS) * b.impactFade;
               double sz = 0.22 * b.scaleRatio;
               double cx = b.tipX + b.normX * 0.025;
               double cy = b.tipY + b.normY * 0.025;
               double cz = b.tipZ + b.normZ * 0.025;
               quadRaw(darkGlow, b.mat, cx, cy, cz,
                  camRight.x * sz, camRight.y * sz, camRight.z * sz,
                  camUp.x * sz, camUp.y * sz, camUp.z * sz,
                  0.020F, 0.012F, 0.039F, flashBurst * 0.85F);
            }
         }
         flush(buffers, ZoltraakRenderTypes.BLACK_GLOW, bloomScale);
      }

      // Pass 8: Sleek Tip Glints + Pinpoint Hit Glints (1 draw call)
      boolean lensFlares = ZoltraakCinematicClientConfig.isLensFlaresEnabled();
      if ((lensFlares && (hasBlackBeam || hasHumanBeam)) || hasAnyFlash) {
         VertexConsumer glow = buffers.getBuffer(ZoltraakRenderTypes.ZOL_GLOW);
         for (int i = 0; i < count; i++) {
            PreparedBolt b = BOLT_POOL.get(i);
            if (lensFlares && b.hasBeam) {
               double gSz = 0.11 * Math.sqrt(b.visualFade) * b.scaleRatio;
               if (b.black) {
                  quadRaw(glow, b.mat, b.tipX, b.tipY, b.tipZ,
                     camRight.x * gSz * 2.3, camRight.y * gSz * 2.3, camRight.z * gSz * 2.3,
                     camUp.x * gSz * 0.18, camUp.y * gSz * 0.18, camUp.z * gSz * 0.18,
                     0.678F, 0.925F, 0.990F, b.visualFade * 0.84F);
                  quadRaw(glow, b.mat, b.tipX, b.tipY, b.tipZ,
                     camRight.x * gSz * 0.18, camRight.y * gSz * 0.18, camRight.z * gSz * 0.18,
                     camUp.x * gSz * 2.3, camUp.y * gSz * 2.3, camUp.z * gSz * 2.3,
                     0.455F, 0.390F, 0.835F, b.visualFade * 0.72F);
               } else {
                  quadRaw(glow, b.mat, b.tipX, b.tipY, b.tipZ,
                     camRight.x * gSz * 2.4, camRight.y * gSz * 2.4, camRight.z * gSz * 2.4,
                     camUp.x * gSz * 0.18, camUp.y * gSz * 0.18, camUp.z * gSz * 0.18,
                     0.718F, 0.922F, 0.976F, b.visualFade * 0.88F);
                  quadRaw(glow, b.mat, b.tipX, b.tipY, b.tipZ,
                     camRight.x * gSz * 0.18, camRight.y * gSz * 0.18, camRight.z * gSz * 0.18,
                     camUp.x * gSz * 2.4, camUp.y * gSz * 2.4, camUp.z * gSz * 2.4,
                     1.000F, 0.992F, 0.941F, b.visualFade * 0.86F);
               }
            }

            if (b.hasImpact && b.impactDt < PINPOINT_FLASH_TICKS) {
               float flashBurst = (1.0F - b.impactDt / PINPOINT_FLASH_TICKS) * b.impactFade;
               double fSz = 0.28 * b.scaleRatio;
               double cx = b.tipX + b.normX * 0.035;
               double cy = b.tipY + b.normY * 0.035;
               double cz = b.tipZ + b.normZ * 0.035;
               if (b.black) {
                  quadRaw(glow, b.mat, cx, cy, cz,
                     camRight.x * fSz * 1.15, camRight.y * fSz * 1.15, camRight.z * fSz * 1.15,
                     camUp.x * fSz * 1.15, camUp.y * fSz * 1.15, camUp.z * fSz * 1.15,
                     0.455F, 0.390F, 0.835F, flashBurst * 0.80F);
                  if (lensFlares) {
                     quadRaw(glow, b.mat, cx, cy, cz,
                        camRight.x * fSz * 3.1, camRight.y * fSz * 3.1, camRight.z * fSz * 3.1,
                        camUp.x * fSz * 0.24, camUp.y * fSz * 0.24, camUp.z * fSz * 0.24,
                        0.678F, 0.925F, 0.990F, flashBurst * 0.90F);
                     quadRaw(glow, b.mat, cx, cy, cz,
                        camRight.x * fSz * 0.24, camRight.y * fSz * 0.24, camRight.z * fSz * 0.24,
                        camUp.x * fSz * 3.1, camUp.y * fSz * 3.1, camUp.z * fSz * 3.1,
                        0.880F, 0.905F, 1.000F, flashBurst * 0.78F);
                  }
               } else {
                  if (lensFlares) {
                     quadRaw(glow, b.mat, cx, cy, cz,
                        camRight.x * fSz * 3.2, camRight.y * fSz * 3.2, camRight.z * fSz * 3.2,
                        camUp.x * fSz * 0.24, camUp.y * fSz * 0.24, camUp.z * fSz * 0.24,
                        0.718F, 0.922F, 0.976F, flashBurst * 0.94F);
                     quadRaw(glow, b.mat, cx, cy, cz,
                        camRight.x * fSz * 0.24, camRight.y * fSz * 0.24, camRight.z * fSz * 0.24,
                        camUp.x * fSz * 3.2, camUp.y * fSz * 3.2, camUp.z * fSz * 3.2,
                        1.000F, 0.992F, 0.941F, flashBurst * 0.92F);
                  }
                  quadRaw(glow, b.mat, cx, cy, cz,
                     camRight.x * fSz * 0.95, camRight.y * fSz * 0.95, camRight.z * fSz * 0.95,
                     camUp.x * fSz * 0.95, camUp.y * fSz * 0.95, camUp.z * fSz * 0.95,
                     1.000F, 1.000F, 1.000F, flashBurst);
               }
            }
         }
         flush(buffers, ZoltraakRenderTypes.ZOL_GLOW, bloomScale);
      }
   }

   private static void emitBoltRibbon(VertexConsumer vc, PreparedBolt b, double widthMult, float modeCode) {
      Matrix4f m = b.mat;
      float seed = b.ageSeed;
      float lenNorm = b.lenNorm;
      float fade = b.visualFade;
      for (int i = 0; i < SAMPLES - 1; i++) {
         double ax = b.px[i], ay = b.py[i], az = b.pz[i];
         double bx = b.px[i + 1], by = b.py[i + 1], bz = b.pz[i + 1];
         double eax = b.ex[i] * widthMult, eay = b.ey[i] * widthMult, eaz = b.ez[i] * widthMult;
         double ebx = b.ex[i + 1] * widthMult, eby = b.ey[i + 1] * widthMult, ebz = b.ez[i + 1] * widthMult;
         float uA = b.uFrac[i];
         float uB = b.uFrac[i + 1];

         vertexRaw(vc, m, ax - eax, ay - eay, az - eaz, uA, 0.0F, seed, lenNorm, modeCode, fade);
         vertexRaw(vc, m, bx - ebx, by - eby, bz - ebz, uB, 0.0F, seed, lenNorm, modeCode, fade);
         vertexRaw(vc, m, bx + ebx, by + eby, bz + ebz, uB, 1.0F, seed, lenNorm, modeCode, fade);
         vertexRaw(vc, m, ax + eax, ay + eay, az + eaz, uA, 1.0F, seed, lenNorm, modeCode, fade);
      }
   }

   private static void emitMicroScorch(VertexConsumer vc, PreparedBolt b, float isBlack) {
      // Compact 0.34m -> 0.63m surface micro-scorch & pinpoint shock ring (never occludes target silhouette)
      double surfRadius = (0.34 + b.impactDt * 0.065) * b.scaleRatio;
      double cx = b.tipX + b.normX * 0.02;
      double cy = b.tipY + b.normY * 0.02;
      double cz = b.tipZ + b.normZ * 0.02;
      quadRaw(vc, b.mat, cx, cy, cz,
         b.iuX * surfRadius, b.iuY * surfRadius, b.iuZ * surfRadius,
         b.ivX * surfRadius, b.ivY * surfRadius, b.ivZ * surfRadius,
         b.impactProgress, isBlack, 1.0F, b.impactFade * 0.92F);
   }

   private static void emitMicroImpactSparks(VertexConsumer vc, PreparedBolt b) {
      float p = b.impactProgress;
      float env = (1.0F - p) * (1.0F - p * 0.45F) * b.impactFade;
      if (env <= 0.015F) {
         return;
      }
      float easeOut = 1.0F - (1.0F - p) * (1.0F - p);
      Matrix4f m = b.mat;
      double originX = b.tipX + b.normX * 0.03;
      double originY = b.tipY + b.normY * 0.03;
      double originZ = b.tipZ + b.normZ * 0.03;

      for (int k = 0; k < MICRO_SPARK_COUNT; k++) {
         int h = b.entityId * 73 + k * 29;
         double azim = (k * (Math.PI * 2.0 / MICRO_SPARK_COUNT)) + ((h & 15) - 7.5) * 0.065;
         double elev = 0.24 + (((h >>> 4) & 7) / 7.0) * 0.72;
         double speed = (0.72 + (((h >>> 7) & 7) / 7.0) * 0.65) * b.scaleRatio;

         double cosE = Math.cos(elev);
         double sinE = Math.sin(elev);
         double cosA = Math.cos(azim) * cosE;
         double sinA = Math.sin(azim) * cosE;

         double dx = b.iuX * cosA + b.ivX * sinA + b.normX * sinE;
         double dy = b.iuY * cosA + b.ivY * sinA + b.normY * sinE;
         double dz = b.iuZ * cosA + b.ivZ * sinA + b.normZ * sinE;

         double headDist = (0.14 + easeOut * 1.18) * speed;
         double streakLen = (0.40 - 0.24 * p) * speed;
         double tailDist = Math.max(0.02, headDist - streakLen);

         double hx = originX + dx * headDist;
         double hy = originY + dy * headDist;
         double hz = originZ + dz * headDist;
         double tx = originX + dx * tailDist;
         double ty = originY + dy * tailDist;
         double tz = originZ + dz * tailDist;

         double midX = 0.5 * (hx + tx);
         double midY = 0.5 * (hy + ty);
         double midZ = 0.5 * (hz + tz);
         double vx = b.relCamX - midX;
         double vy = b.relCamY - midY;
         double vz = b.relCamZ - midZ;
         double sx = dy * vz - dz * vy;
         double sy = dz * vx - dx * vz;
         double sz = dx * vy - dy * vx;
         double sLenSq = sx * sx + sy * sy + sz * sz;
         if (sLenSq < 1.0E-5) {
            sx = b.iuX;
            sy = b.iuY;
            sz = b.iuZ;
         } else {
            double invS = 1.0 / Math.sqrt(sLenSq);
            sx *= invS;
            sy *= invS;
            sz *= invS;
         }

         double halfW = (0.024 - 0.014 * p) * b.scaleRatio;
         sx *= halfW;
         sy *= halfW;
         sz *= halfW;

         float rHead, gHead, bHead;
         float rTail, gTail, bTail;
         if (b.black) {
            if (k % 3 == 0) {
               rHead = 0.880F; gHead = 0.905F; bHead = 1.000F; // #E0E7FF
               rTail = 0.455F; gTail = 0.390F; bTail = 0.835F; // #7463D5
            } else {
               rHead = 0.678F; gHead = 0.925F; bHead = 0.990F; // #ADECFC
               rTail = 0.380F; gTail = 0.460F; bTail = 0.800F; // #6175CC
            }
         } else {
            if (k % 3 == 0) {
               rHead = 1.000F; gHead = 0.992F; bHead = 0.941F; // #FFFDF0
               rTail = 0.718F; gTail = 0.922F; bTail = 0.976F; // #B7EBF9
            } else {
               rHead = 1.000F; gHead = 1.000F; bHead = 1.000F; // #FFFFFF
               rTail = 0.278F; gTail = 0.384F; bTail = 0.788F; // #4762C9
            }
         }

         // Tapered anime needle diamond (2 triangles): bright head tip -> wide shoulder -> fading sharp tail
         double shX = originX + dx * (headDist - streakLen * 0.28);
         double shY = originY + dy * (headDist - streakLen * 0.28);
         double shZ = originZ + dz * (headDist - streakLen * 0.28);
         float aHead = Mth.clamp(env * 0.96F, 0.0F, 1.0F);
         float aMid = Mth.clamp(env * 0.78F, 0.0F, 1.0F);
         float aTail = Mth.clamp(env * 0.12F, 0.0F, 1.0F);

         vc.addVertex(m, (float) hx, (float) hy, (float) hz).setColor(rHead, gHead, bHead, aHead);
         vc.addVertex(m, (float) (shX - sx), (float) (shY - sy), (float) (shZ - sz)).setColor(rHead, gHead, bHead, aMid);
         vc.addVertex(m, (float) (shX + sx), (float) (shY + sy), (float) (shZ + sz)).setColor(rHead, gHead, bHead, aMid);

         vc.addVertex(m, (float) (shX - sx), (float) (shY - sy), (float) (shZ - sz)).setColor(rTail, gTail, bTail, aMid);
         vc.addVertex(m, (float) tx, (float) ty, (float) tz).setColor(rTail, gTail, bTail, aTail);
         vc.addVertex(m, (float) (shX + sx), (float) (shY + sy), (float) (shZ + sz)).setColor(rTail, gTail, bTail, aMid);
      }
   }

   private static void quad(VertexConsumer vc, Matrix4f m, Vec3 c, Vec3 u, Vec3 v, float r, float g, float blue, float a) {
      quadRaw(vc, m, c.x, c.y, c.z, u.x, u.y, u.z, v.x, v.y, v.z, r, g, blue, a);
   }

   private static void quadRaw(
      VertexConsumer vc, Matrix4f m,
      double cx, double cy, double cz,
      double ux, double uy, double uz,
      double vx, double vy, double vz,
      float r, float g, float blue, float a
   ) {
      vertexRaw(vc, m, cx - ux - vx, cy - uy - vy, cz - uz - vz, 0.0F, 1.0F, r, g, blue, a);
      vertexRaw(vc, m, cx + ux - vx, cy + uy - vy, cz + uz - vz, 1.0F, 1.0F, r, g, blue, a);
      vertexRaw(vc, m, cx + ux + vx, cy + uy + vy, cz + uz + vz, 1.0F, 0.0F, r, g, blue, a);
      vertexRaw(vc, m, cx - ux + vx, cy - uy + vy, cz - uz + vz, 0.0F, 0.0F, r, g, blue, a);
   }

   private static void vertexRaw(VertexConsumer vc, Matrix4f m, double x, double y, double z, float u, float v, float r, float g, float blue, float a) {
      vc.addVertex(m, (float) x, (float) y, (float) z)
         .setUv(u, v)
         .setColor(Mth.clamp(r, 0.0F, 1.0F), Mth.clamp(g, 0.0F, 1.0F), Mth.clamp(blue, 0.0F, 1.0F), Mth.clamp(a, 0.0F, 1.0F));
   }

   private static void flush(MultiBufferSource b, RenderType t, float bloomScale) {
      ZoltraakRenderPass.endBatchWithBloom(b, t, bloomScale);
   }
}
