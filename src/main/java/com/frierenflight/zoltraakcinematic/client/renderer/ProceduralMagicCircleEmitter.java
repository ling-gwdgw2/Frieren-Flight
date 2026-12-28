// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.client.renderer;

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

/**
 * Shared 100% Procedural SDF Magic Circle emitter for all Zoltraak spell modes.
 * Emits 3-plane (Single/Black) or 4-plane (Great Zoltraak) Z-parallax stacks into a single
 * batched VertexConsumer (1 draw call), plus fast single-quad Unified LOD for 24-circle Barrage
 * and Rapid Zoltraak, and depth-synced procedural Iris Phase 1 emissive proxies.
 */
public final class ProceduralMagicCircleEmitter {

   // Base layer codes packed into vColor.b (8-bit quantization safe):
   // [0.00..0.48] = First-Person EDGE_ONLY innerCut enabled
   // [0.50..1.00] = Full View (legacy b=1.0 maps cleanly into Unified LOD Full View)
   public static final float LAYER_BACK    = 0.06F;
   public static final float LAYER_CORE    = 0.18F;
   public static final float LAYER_FRONT   = 0.30F;
   public static final float LAYER_UNIFIED = 0.42F;

   private static final double[] HEX_COS = new double[6];
   private static final double[] HEX_SIN = new double[6];

   static {
      for (int i = 0; i < 6; i++) {
         double a = i * (Math.PI / 3.0);
         HEX_COS[i] = Math.cos(a);
         HEX_SIN[i] = Math.sin(a);
      }
   }

   private ProceduralMagicCircleEmitter() {}

   public static float encodeLayerMode(float baseLayer, boolean fpEdgeOnly) {
      return fpEdgeOnly ? baseLayer : (baseLayer + 0.50F);
   }

   private static float smoothstep(float edge0, float edge1, float x) {
      float t = Mth.clamp((x - edge0) / Math.max(edge1 - edge0, 1.0E-5F), 0.0F, 1.0F);
      return t * t * (3.0F - 2.0F * t);
   }

   /** Maps standard Zoltraak / Black Zoltraak timeline using real-time 0.20s Snap-In (0..4.2t -> 0..0.48) + Anticipation Hold (4.2..chargeTicks -> 0.48..0.75) + Residual Dissolve (shot 19.0..26.8 -> 0.86..1.00). */
   public static float singleStageT(float rawAgeTicks, float chargeTicks, float shotTicks) {
      if (shotTicks < 0.0F) {
         float snapEnd = Math.min(4.2F, Math.max(2.0F, chargeTicks * 0.45F));
         if (rawAgeTicks < snapEnd) {
            return Mth.clamp(rawAgeTicks / snapEnd, 0.0F, 1.0F) * 0.48F;
         }
         float holdSpan = Math.max(1.0F, chargeTicks - snapEnd);
         return 0.48F + Mth.clamp((rawAgeTicks - snapEnd) / holdSpan, 0.0F, 1.0F) * 0.27F;
      }
      if (shotTicks < 19.0F) {
         return 0.75F + Mth.clamp(shotTicks / 8.0F, 0.0F, 1.0F) * 0.11F;
      }
      return 0.86F + Mth.clamp((shotTicks - 19.0F) / 7.8F, 0.0F, 1.0F) * 0.14F;
   }

   /** Legacy overload preserved for compatibility. */
   public static float singleStageT(float ageTicks, float shotTicks) {
      return singleStageT(ageTicks, 14.0F, shotTicks);
   }

   /** Maps Great Zoltraak timeline (0..5t MADHOUSE Snap-In angular wipe -> 0..0.48, 5..20t Anticipation Hold -> 0.48..0.75, 20..100t release/sustain -> 0.75..0.86, 100..126t residual dissolve -> 0.86..1.00) to master stageT [0..1]. */
   public static float greatStageT(float rawAgeTicks, float releaseTicks) {
      if (releaseTicks < 0.0F) {
         if (rawAgeTicks < 5.0F) {
            return Mth.clamp(rawAgeTicks / 5.0F, 0.0F, 1.0F) * 0.48F;
         }
         return 0.48F + Mth.clamp((rawAgeTicks - 5.0F) / 15.0F, 0.0F, 1.0F) * 0.27F;
      }
      if (rawAgeTicks < 100.0F) {
         float fireKick = Mth.clamp(releaseTicks / 12.0F, 0.0F, 1.0F);
         return 0.75F + fireKick * 0.11F;
      }
      return 0.86F + Mth.clamp((rawAgeTicks - 100.0F) / 26.0F, 0.0F, 1.0F) * 0.14F;
   }

   /** Maps Rapid Zoltraak timeline (fast 0..4t snap assembly -> discharge/fade) to master stageT [0..1]. */
   public static float rapidStageT(float rawAgeTicks) {
      if (rawAgeTicks < 4.0F) {
         return 0.22F + Mth.clamp(rawAgeTicks / 4.0F, 0.0F, 1.0F) * 0.53F;
      }
      if (rawAgeTicks < 13.0F) {
         return 0.75F + Mth.clamp((rawAgeTicks - 4.0F) / 9.0F, 0.0F, 1.0F) * 0.11F;
      }
      return 0.86F + Mth.clamp((rawAgeTicks - 13.0F) / 10.0F, 0.0F, 1.0F) * 0.14F;
   }

   /**
    * Maps Pop-In-On-Fire Barrage circle age [0..8t] + instant discharge progress into master stageT [0..1]
    * for the full original {@link #LAYER_UNIFIED} SDF magic circle:
    *   - Pop-in (0..1.2t): starts fully inscribed (0.50..0.72) so every rune/medallion snaps in crisply
    *   - Firing (fireProg >= 0): drives the 0.75..0.86 radial circuitWave & recoil pulse
    *   - Dissolve (4.2..8.0t): drives organic per-rune 0.86..1.00 dissipation
    */
   public static float barragePopInStageT(float ageTicks, float fireProg) {
      if (fireProg >= 0.0F) {
         return 0.75F + Mth.clamp(fireProg, 0.0F, 1.0F) * 0.11F;
      }
      if (ageTicks < 1.2F) {
         return 0.50F + Mth.clamp(ageTicks / 1.2F, 0.0F, 1.0F) * 0.22F;
      }
      if (ageTicks <= 4.2F) {
         return 0.72F;
      }
      float dissolveSpan = Math.max(0.5F, com.frierenflight.zoltraakcinematic.logic.SpellMath.BARRAGE_MINI_SIGIL_LIFE_TICKS - 4.2F);
      return 0.86F + Mth.clamp((ageTicks - 4.2F) / dissolveSpan, 0.0F, 1.0F) * 0.14F;
   }

   /** Maps Fern / Corrupted Barrage individual circle bloom, muzzle fire recoil, and closing dissolve to stageT [0..1]. */
   public static float barrageStageT(float circleBloom, float muzzleFrac, boolean closing) {
      if (muzzleFrac > 0.001F) {
         return 0.75F + (1.0F - Mth.clamp(muzzleFrac, 0.0F, 1.0F)) * 0.11F;
      }
      float b = Mth.clamp(circleBloom, 0.0F, 1.0F);
      if (closing) {
         return 0.86F + (1.0F - b) * 0.14F;
      }
      return b * 0.65F;
   }

   /** Legacy overload preserved for compatibility. */
   public static float barrageStageT(float introProgress, int circleIndex, float muzzleFrac) {
      float stagger = (circleIndex % 6) * 0.032F;
      float bloom = Mth.clamp((introProgress - stagger) / Math.max(1.0F - stagger, 0.25F), 0.0F, 1.0F);
      return barrageStageT(bloom, muzzleFrac, false);
   }

   /**
    * Emits a tight 3-plane (or 4-plane mega) 3D Z-parallax procedural SDF magic circle into a single
    * open VertexConsumer. Tuned for UE VFX solidity (tight 4-6% thickness during hold, crisp recoil kick
    * on fire, slow majestic spin, and 40% Z compression in first-person).
    */
   public static void emit3DStack(
      VertexConsumer vc, Matrix4f mat, Vec3 center, Vec3 dir, Vec3 u, Vec3 v,
      double radius, double baseRot, float stageT, float alpha, boolean black,
      boolean firstPerson, boolean megaStack, ZoltraakRenderPass.FirstPersonCircleView fpCircle
   ) {
      emit3DStack(vc, mat, center, dir, u, v, radius, baseRot, stageT, alpha, black, firstPerson, megaStack, fpCircle, firstPerson);
   }

   public static void emit3DStack(
      VertexConsumer vc, Matrix4f mat, Vec3 center, Vec3 dir, Vec3 u, Vec3 v,
      double radius, double baseRot, float stageT, float alpha, boolean black,
      boolean firstPerson, boolean megaStack, ZoltraakRenderPass.FirstPersonCircleView fpCircle,
      boolean viewedFromBehind
   ) {
      if (alpha <= 0.001F || radius <= 0.001) {
         return;
      }
      float safeStage = Mth.clamp(stageT, 0.0F, 1.0F);
      float zSpread = smoothstep(0.06F, 0.48F, safeStage);
      float recoil = (float) Math.sin(Mth.clamp((safeStage - 0.75F) / 0.11F, 0.0F, 1.0F) * Math.PI);
      float fpZScale = firstPerson ? 0.40F : 1.0F;
      double dirSign = black ? -1.0 : 1.0;
      double slowRot = baseRot * 0.38;

      boolean fpEdgeOnly = fpCircle != null && fpCircle.shaderInnerCut() < 0.96F;
      float centerKeep = fpCircle != null ? fpCircle.shaderCenterKeep() : 1.0F;

      double zMega = -radius * (0.040 + 0.065 * zSpread) * fpZScale;
      double rMega = radius * 1.13;
      double rotMega = -slowRot * 0.55 * dirSign;

      double zBack = -radius * (0.015 + 0.032 * zSpread) * fpZScale;
      // Outer rune ring counter-rotates opposite to inner star & crests (MADHOUSE Snap-In opposing whip -> brake)
      double rotBack = -slowRot * 0.92 * dirSign;

      // Layer 1 & Layer 2 share exact rotCore so crests stay locked on spokes and synced with Iris medallion blooms
      double rotCore = slowRot * dirSign;
      double zFront = radius * (0.015 + 0.038 * zSpread + 0.078 * recoil) * fpZScale;
      double rotFront = rotCore;

      float backMode = encodeLayerMode(LAYER_BACK, fpEdgeOnly);
      float coreMode = encodeLayerMode(LAYER_CORE, fpEdgeOnly);
      float frontMode = encodeLayerMode(LAYER_FRONT, fpEdgeOnly);

      // For translucent circles viewed from behind, reverse plane order (far-to-near: Front -> Core -> Back -> Mega)
      if (viewedFromBehind) {
         emitQuad(
            vc, mat, center.add(dir.scale(zFront)),
            rotAxisU(u, v, rotFront, radius), rotAxisV(u, v, rotFront, radius),
            safeStage, centerKeep, frontMode, alpha
         );
         emitQuad(
            vc, mat, center,
            rotAxisU(u, v, rotCore, radius), rotAxisV(u, v, rotCore, radius),
            safeStage, centerKeep, coreMode, alpha
         );
         emitQuad(
            vc, mat, center.add(dir.scale(zBack)),
            rotAxisU(u, v, rotBack, radius), rotAxisV(u, v, rotBack, radius),
            safeStage, centerKeep, backMode, alpha
         );
         if (megaStack) {
            emitQuad(
               vc, mat, center.add(dir.scale(zMega)),
               rotAxisU(u, v, rotMega, rMega), rotAxisV(u, v, rotMega, rMega),
               safeStage, centerKeep, backMode, alpha * 0.70F
            );
         }
         return;
      }

      if (megaStack) {
         emitQuad(
            vc, mat, center.add(dir.scale(zMega)),
            rotAxisU(u, v, rotMega, rMega), rotAxisV(u, v, rotMega, rMega),
            safeStage, centerKeep, backMode, alpha * 0.70F
         );
      }

      emitQuad(
         vc, mat, center.add(dir.scale(zBack)),
         rotAxisU(u, v, rotBack, radius), rotAxisV(u, v, rotBack, radius),
         safeStage, centerKeep, backMode, alpha
      );

      emitQuad(
         vc, mat, center,
         rotAxisU(u, v, rotCore, radius), rotAxisV(u, v, rotCore, radius),
         safeStage, centerKeep, coreMode, alpha
      );

      emitQuad(
         vc, mat, center.add(dir.scale(zFront)),
         rotAxisU(u, v, rotFront, radius), rotAxisV(u, v, rotFront, radius),
         safeStage, centerKeep, frontMode, alpha
      );
   }

   /**
    * Emits 3D ignition spark burst (stageT < 0.28) and slow drifting mana motes off the magic circle
    * plane directly into an already-open ZoltraakRenderTypes.LIGHT VertexConsumer (zero extra draw calls).
    */
   public static void emitFloatingSparks(
      VertexConsumer lines, Matrix4f mat, Vec3 center, Vec3 dir, Vec3 u, Vec3 v, Vec3 side,
      double radius, float ageTicks, float stageT, float alpha, boolean black,
      ZoltraakRenderPass.FirstPersonCircleView fpCircle
   ) {
      if (alpha <= 0.015F || radius <= 0.05) {
         return;
      }
      boolean reduceFp = fpCircle != null && fpCircle.reduceVisuals();
      boolean fpEdgeOnly = fpCircle != null && fpCircle.shaderInnerCut() < 0.96F;
      float fpZScale = reduceFp ? 0.40F : 1.0F;
      // Unified MADHOUSE Dual-Tone Particles: Human (#FFFDF0 warm white-gold + #B7EBF9 ice-cyan) vs Demon (#B7EBF9 ice-cyan + #8072D1 cold indigo-violet)
      float rPri = black ? 0.718F : 0.718F;
      float gPri = black ? 0.922F : 0.922F;
      float bPri = black ? 0.976F : 0.976F;
      float rAlt = black ? 0.502F : 1.000F;
      float gAlt = black ? 0.447F : 0.992F;
      float bAlt = black ? 0.820F : 0.941F;

      // 1. Explosive radial ignition sparks bursting off the circle rim during opening (00:00.58 UE VFX)
      if (stageT < 0.34F) {
         float burstT = Mth.clamp(stageT / 0.30F, 0.0F, 1.0F);
         float burstFade = (1.0F - burstT) * (1.0F - burstT) * alpha;
         if (burstFade > 0.015F) {
            int sparkCount = reduceFp ? 8 : 14;
            for (int k = 0; k < sparkCount; k++) {
               double ang = k * (Math.PI * 2.0 / sparkCount) + (k % 3) * 0.17;
               double rStart;
               if (fpEdgeOnly) {
                  rStart = radius * (0.74 + 0.32 * burstT + (k % 3) * 0.06);
               } else if (reduceFp) {
                  rStart = radius * (0.62 + 0.42 * burstT + (k % 3) * 0.08);
               } else {
                  rStart = radius * (0.35 + 0.62 * burstT + (k % 3) * 0.09);
               }
               double rLen = radius * (0.14 + 0.12 * (1.0 - burstT));
               double zSign = reduceFp ? 1.0 : ((k & 1) == 0 ? 1.0 : -0.55);
               double zDrift = radius * (0.04 + 0.24 * burstT) * zSign * fpZScale;
               Vec3 radDir = u.scale(Math.cos(ang)).add(v.scale(Math.sin(ang)));
               Vec3 p0 = center.add(radDir.scale(rStart)).add(dir.scale(zDrift));
               Vec3 p1 = p0.add(radDir.scale(rLen)).add(dir.scale(radius * 0.06 * fpZScale));
               Vec3 sparkSide = radDir.cross(dir);
               sparkSide = sparkSide.lengthSqr() > 1.0E-5 ? sparkSide.normalize() : side;
               boolean useAlt = (k % 3 == 0);
               emitSparkRibbon(lines, mat, p0, p1, sparkSide, (float) Math.max(0.010, radius * 0.012), burstFade * 0.92F,
                  useAlt ? rAlt : rPri, useAlt ? gAlt : gPri, useAlt ? bAlt : bPri);
            }
         }
      }

      // 2. Slow drifting 3D mana motes floating continuously off the circle face during hold
      float moteFade = smoothstep(0.08F, 0.26F, stageT) * (1.0F - smoothstep(0.84F, 1.00F, stageT)) * alpha;
      if (moteFade > 0.015F) {
         int moteCount = reduceFp ? 6 : 12;
         Vec3 drift = dir.scale(radius * 0.045 * fpZScale).add(v.scale(radius * 0.030));
         Vec3 driftDir = drift.lengthSqr() > 1.0E-8 ? drift.normalize() : dir;
         Vec3 moteSide = side.subtract(driftDir.scale(side.dot(driftDir)));
         if (moteSide.lengthSqr() < 0.04) {
            moteSide = driftDir.cross(u);
            moteSide = moteSide.lengthSqr() > 1.0E-5 ? moteSide.normalize() : u;
         } else {
            moteSide = moteSide.normalize();
         }
         for (int k = 0; k < moteCount; k++) {
            float phase = ((ageTicks * 0.022F + k * 0.6180339F) % 1.0F);
            float env = (float) Math.sin(phase * Math.PI) * moteFade;
            if (env <= 0.012F) continue;
            double ang = k * 2.39996 + ageTicks * 0.015;
            double rMote;
            if (fpEdgeOnly) {
               rMote = radius * (0.78 + 0.28 * phase);
            } else if (reduceFp) {
               rMote = radius * (0.72 + 0.34 * phase);
            } else {
               rMote = radius * (0.32 + 0.72 * ((k * 0.37) % 1.0) + 0.10 * phase);
            }
            double zSign = reduceFp ? 1.0 : ((k % 3 == 0) ? -0.65 : 1.0);
            double zOff = radius * (0.04 + 0.32 * phase) * zSign * fpZScale;
            Vec3 radDir = u.scale(Math.cos(ang)).add(v.scale(Math.sin(ang)));
            Vec3 p0 = center.add(radDir.scale(rMote)).add(dir.scale(zOff));
            boolean useAlt = (k % 3 == 0);
            emitSparkRibbon(lines, mat, p0, p0.add(drift), moteSide, (float) Math.max(0.008, radius * 0.010), env * 0.82F,
               useAlt ? rAlt : rPri, useAlt ? gAlt : gPri, useAlt ? bAlt : bPri);
         }
      }
   }

   private static void emitSparkRibbon(
      VertexConsumer b, Matrix4f m, Vec3 p0, Vec3 p1, Vec3 side,
      float halfW, float alpha, float r, float g, float blue
   ) {
      Vec3 s = side.scale(halfW);
      float rc = Mth.clamp(r, 0.0F, 1.0F);
      float gc = Mth.clamp(g, 0.0F, 1.0F);
      float bc = Mth.clamp(blue, 0.0F, 1.0F);
      float ac = Mth.clamp(alpha, 0.0F, 1.0F);
      Vec3 a0 = p0.subtract(s), a1 = p0.add(s), b1 = p1.add(s), b0 = p1.subtract(s);
      b.addVertex(m, (float) a0.x, (float) a0.y, (float) a0.z).setColor(rc, gc, bc, ac);
      b.addVertex(m, (float) a1.x, (float) a1.y, (float) a1.z).setColor(rc, gc, bc, ac);
      b.addVertex(m, (float) b1.x, (float) b1.y, (float) b1.z).setColor(rc, gc, bc, ac * 0.25F);
      b.addVertex(m, (float) a0.x, (float) a0.y, (float) a0.z).setColor(rc, gc, bc, ac);
      b.addVertex(m, (float) b1.x, (float) b1.y, (float) b1.z).setColor(rc, gc, bc, ac * 0.25F);
      b.addVertex(m, (float) b0.x, (float) b0.y, (float) b0.z).setColor(rc, gc, bc, ac * 0.25F);
   }

   /** Emits a single fast Unified LOD procedural SDF quad (used by Rapid Zoltraak and 24-circle Barrage). */
   public static void emitUnified(
      VertexConsumer vc, Matrix4f mat, Vec3 center, Vec3 ru, Vec3 rv,
      float stageT, float alpha, ZoltraakRenderPass.FirstPersonCircleView fpCircle
   ) {
      if (alpha <= 0.001F) {
         return;
      }
      boolean fpEdgeOnly = fpCircle != null && fpCircle.shaderInnerCut() < 0.96F;
      float centerKeep = fpCircle != null ? fpCircle.shaderCenterKeep() : 1.0F;
      emitQuad(
         vc, mat, center, ru, rv,
         Mth.clamp(stageT, 0.0F, 1.0F), centerKeep, encodeLayerMode(LAYER_UNIFIED, fpEdgeOnly), alpha
      );
   }

   /**
    * Emits depth-synced procedural Iris Phase 1 HDR bloom proxies on IRIS_EMISSIVE_QUAD matching the
    * 3D Z-parallax planes, 6 medallion nodes, and outer rune ring (zero PNG misalignment).
    */
   public static void emitIris3DProxy(
      MultiBufferSource buffers, Matrix4f mat, Vec3 center, Vec3 dir, Vec3 u, Vec3 v,
      double radius, double baseRot, float stageT, float alpha, boolean black,
      boolean firstPerson, boolean megaStack, boolean flushBatch,
      ZoltraakRenderPass.FirstPersonCircleView fpCircle
   ) {
      if (alpha <= 0.015F || radius <= 0.01) {
         return;
      }
      float safeStage = Mth.clamp(stageT, 0.0F, 1.0F);
      float zSpread = smoothstep(0.06F, 0.48F, safeStage);
      float recoil = (float) Math.sin(Mth.clamp((safeStage - 0.75F) / 0.11F, 0.0F, 1.0F) * Math.PI);
      float flashNorm = Mth.clamp(safeStage / 0.24F, 0.0F, 2.0F);
      float spawnFlashBoost = 1.0F + 0.75F * (float) Math.exp(-(flashNorm * flashNorm));
      float fpZScale = firstPerson ? 0.40F : 1.0F;
      float guard = ZoltraakRenderPass.irisFadeGuard(alpha);

      ZoltraakRenderPass.FirstPersonCircleView fp = fpCircle != null ? fpCircle : ZoltraakRenderPass.FirstPersonCircleView.INACTIVE;
      float discScale = fp.irisDiscAlphaScale();
      float haloScale = fp.irisHaloAlphaScale();
      float centerKeep = fp.shaderCenterKeep();
      boolean fpEdgeOnly = fp.shaderInnerCut() < 0.96F;

      // Luminous Iris Phase 1 Magic Circle Emissive Proxy: unified Ice-Cyan outer rim (#B7EBF9) + Cold Indigo-Periwinkle inner bloom (#697BC1/#8072D1)
      float cr = (black ? 0.660F : 0.660F) * guard;
      float cg = (black ? 0.860F : 0.930F) * guard;
      float cb = (black ? 1.000F : 1.000F) * guard;
      float haloR = (black ? 0.460F : 0.340F) * guard;
      float haloG = (black ? 0.480F : 0.760F) * guard;
      float haloB = (black ? 0.860F : 1.000F) * guard;

      VertexConsumer quadVc = buffers.getBuffer(ZoltraakRenderTypes.IRIS_EMISSIVE_QUAD);

      // 1. Back Plane Outer Rune Ring Bloom (sweeps open 0.08..0.46, flashes bright on spawn then settles)
      float ringReveal = smoothstep(0.08F, 0.46F, safeStage);
      float outerA = Mth.clamp(alpha * 0.62F * ringReveal * spawnFlashBoost * haloScale, 0.0F, 0.82F);
      if (outerA > 0.006F) {
         double zBack = -radius * (0.015 + 0.032 * zSpread) * fpZScale;
         Vec3 backPos = center.add(dir.scale(zBack));
         ZoltraakRenderPass.emitFeatheredRing(
            quadVc, mat, backPos, u, v,
            radius * 0.82, radius * 0.92, radius * 1.06, 28,
            haloR, haloG, haloB, outerA
         );
         if (megaStack) {
            double zMega = -radius * (0.040 + 0.065 * zSpread) * fpZScale;
            ZoltraakRenderPass.emitFeatheredRing(
               quadVc, mat, center.add(dir.scale(zMega)), u, v,
               radius * 0.98, radius * 1.11, radius * 1.22, 28,
               haloR, haloG, haloB, outerA * 0.62F
            );
         }
      }

      // 2. Mid Core Plane: Core Ignition Flash + 6 Medallion Node Blooms (skipped near crosshair in FP edge-only)
      float coreVis = fpEdgeOnly ? 0.0F : centerKeep;
      float hubA = Mth.clamp(alpha * 0.54F * smoothstep(0.0F, 0.12F, safeStage) * spawnFlashBoost * discScale * coreVis, 0.0F, 0.72F);
      if (hubA > 0.008F) {
         ZoltraakRenderPass.emitFeatheredStarBurst(
            quadVc, mat, center, u, v, radius * (0.24 + 0.16 * (spawnFlashBoost - 1.0)),
            cr, cg, cb, hubA
         );
      }

      float medReveal = smoothstep(0.04F, 0.24F, safeStage);
      float medA = fpEdgeOnly ? 0.0F : Mth.clamp(alpha * 0.18F * medReveal * discScale, 0.0F, 0.24F);
      if (medA > 0.008F) {
         double rotCore = baseRot * 0.38 * (black ? -1.0 : 1.0);
         double cosR = Math.cos(rotCore);
         double sinR = Math.sin(rotCore);
         Vec3 ruUnit = u.scale(cosR).add(v.scale(sinR));
         Vec3 rvUnit = v.scale(cosR).subtract(u.scale(sinR));
         double orbitR = radius * 0.505;
         double nodeSize = radius * 0.15;
         for (int i = 0; i < 6; i++) {
            Vec3 nodePos = center.add(ruUnit.scale(HEX_COS[i] * orbitR)).add(rvUnit.scale(HEX_SIN[i] * orbitR));
            ZoltraakRenderPass.emitFeatheredStarBurst(
               quadVc, mat, nodePos, ruUnit, rvUnit, nodeSize,
               cr, cg, cb, medA
            );
         }
      }

      // 3. Front Lock Plane: Crisp Orbital Lock Ring + Fire Recoil Flash
      float frontReveal = smoothstep(0.08F, 0.28F, safeStage);
      float frontA = Mth.clamp(alpha * (0.12F * frontReveal + 0.34F * recoil) * haloScale, 0.0F, 0.42F);
      if (frontA > 0.008F) {
         double zFront = radius * (0.015 + 0.038 * zSpread + 0.078 * recoil) * fpZScale;
         Vec3 frontPos = center.add(dir.scale(zFront));
         ZoltraakRenderPass.emitFeatheredRing(
            quadVc, mat, frontPos, u, v,
            radius * 0.66, radius * 0.72, radius * 0.78, 24,
            cr, cg, cb, frontA
         );
      }

      if (flushBatch) {
         ZoltraakRenderTypes.endIrisBatch(buffers, ZoltraakRenderTypes.IRIS_EMISSIVE_QUAD);
      }
   }

   private static Vec3 rotAxisU(Vec3 u, Vec3 v, double angle, double radius) {
      return u.scale(Math.cos(angle) * radius).add(v.scale(Math.sin(angle) * radius));
   }

   private static Vec3 rotAxisV(Vec3 u, Vec3 v, double angle, double radius) {
      return v.scale(Math.cos(angle) * radius).subtract(u.scale(Math.sin(angle) * radius));
   }

   private static void emitQuad(
      VertexConsumer b, Matrix4f m, Vec3 c, Vec3 u, Vec3 v,
      float r, float g, float blue, float a
   ) {
      float rc = Mth.clamp(r, 0.0F, 1.0F);
      float gc = Mth.clamp(g, 0.0F, 1.0F);
      float bc = Mth.clamp(blue, 0.0F, 1.0F);
      float ac = Mth.clamp(a, 0.0F, 1.0F);
      addVert(b, m, c.subtract(u).subtract(v), 0.0F, 1.0F, rc, gc, bc, ac);
      addVert(b, m, c.add(u).subtract(v), 1.0F, 1.0F, rc, gc, bc, ac);
      addVert(b, m, c.add(u).add(v), 1.0F, 0.0F, rc, gc, bc, ac);
      addVert(b, m, c.subtract(u).add(v), 0.0F, 0.0F, rc, gc, bc, ac);
   }

   private static void addVert(
      VertexConsumer b, Matrix4f m, Vec3 p, float u, float v,
      float r, float g, float blue, float a
   ) {
      b.addVertex(m, (float) p.x, (float) p.y, (float) p.z)
         .setUv(u, v)
         .setColor(r, g, blue, a);
   }
}
