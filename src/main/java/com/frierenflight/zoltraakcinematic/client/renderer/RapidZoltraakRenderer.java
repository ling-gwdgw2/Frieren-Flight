// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.client.renderer;

import com.frierenflight.zoltraakcinematic.ZoltraakCinematicMod;
import com.frierenflight.zoltraakcinematic.entity.IZoltraakVisualEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.ArrayList;
import java.util.List;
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

public final class RapidZoltraakRenderer<T extends Entity & IZoltraakVisualEntity> extends EntityRenderer<T> {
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

   public void render(T e, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
      if (com.frierenflight.zoltraakcinematic.config.ZoltraakCinematicClientConfig.getBarrageGlow() <= 0.004F) {
         return;
      }
      float raw = e.rawAge(partial);
      if (!(raw < 0.0F)) {
         Vec3 origin = e.visualOrigin(partial);
         Vec3 dir = e.visualDirection(partial);
         Vec3 shift = origin.subtract(e.getPosition(partial));
         pose.pushPose();
         pose.translate(shift.x, shift.y, shift.z);
         Matrix4f m = pose.last().pose();
         Vec3 camera = this.entityRenderDispatcher.camera.getPosition().subtract(origin);
         Vec3 u = dir.cross(new Vec3(0.0, 1.0, 0.0));
         u = u.lengthSqr() < 0.001 ? new Vec3(1.0, 0.0, 0.0) : u.normalize();
         Vec3 v = u.cross(dir).normalize();
         Vec3 right = new Vec3(new Vector3f(1.0F, 0.0F, 0.0F).rotate(this.entityRenderDispatcher.cameraOrientation()));
         Vec3 up = new Vec3(new Vector3f(0.0F, 1.0F, 0.0F).rotate(this.entityRenderDispatcher.cameraOrientation()));
         float fade = e.guidedFade(partial);
         List<Vec3> path = e.guidedPath(partial);
         if (path.size() > 1 && fade > 0.001F) {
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
            if (totalPathLen > 0.001F) {
               // 1:1 Anime Continuous Laser Beam Length (Up to 28m continuous beam connecting circle to target)
               float targetNeedleLen = 28.0F * (e.scale() / 0.6F);

               // On impact, keep the beam gracefully elongated while it pinches & breaks into plasma beads over 11 ticks
               if (e.impact()) {
                  float dt = Math.max(0.0F, raw - e.impactAge());
                  float collapse = Mth.clamp(1.0F - (dt / 11.0F) * 0.65F, 0.35F, 1.0F);
                  targetNeedleLen = Math.max(1.20F, targetNeedleLen * collapse);
               }

               float effectiveNeedleLen = Math.min(totalPathLen, targetNeedleLen);
               float startDist = Math.max(0.0F, totalPathLen - effectiveNeedleLen);

               // Extract aerodynamic needle path points from startDist to totalPathLen
               List<Vec3> needlePts = new ArrayList<>();
               List<Float> needleDistances = new ArrayList<>();

               int startIdx = 0;
               while (startIdx < n - 1 && cumDist[startIdx + 1] <= startDist) {
                  startIdx++;
               }

               if (startIdx < n - 1 && cumDist[startIdx + 1] > startDist) {
                  float segLen = cumDist[startIdx + 1] - cumDist[startIdx];
                  float frac = segLen > 0.0001F ? (startDist - cumDist[startIdx]) / segLen : 0.0F;
                  Vec3 tailPos = rawPoints[startIdx].lerp(rawPoints[startIdx + 1], frac);
                  needlePts.add(tailPos);
                  needleDistances.add(0.0F);
               } else {
                  needlePts.add(rawPoints[0]);
                  needleDistances.add(0.0F);
               }

               for (int i = startIdx + 1; i < n; i++) {
                  needlePts.add(rawPoints[i]);
                  needleDistances.add(cumDist[i] - startDist);
               }

               int rawCount = needlePts.size();
               if (rawCount > 1) {
                  Vec3[] rawArr = needlePts.toArray(new Vec3[0]);
                  float[] rawDists = new float[rawCount];
                  for (int i = 0; i < rawCount; i++) rawDists[i] = needleDistances.get(i);
                  float actualNeedleLen = Math.max(0.001F, rawDists[rawCount - 1]);

                  // Evenly resample 12 aerodynamic points along curved wide-wing homing arcs for silky-smooth 3D ribbons
                  int SAMPLES = 12;
                  Vec3[] pts = new Vec3[SAMPLES];
                  float[] dists = new float[SAMPLES];
                  for (int s = 0; s < SAMPLES; s++) {
                     float d = (actualNeedleLen * s) / (float) (SAMPLES - 1);
                     pts[s] = samplePathAtDistance(rawArr, rawDists, d);
                     dists[s] = d;
                  }

                  Vec3[] primaryEdges = new Vec3[SAMPLES];

                  // 1:1 Anime Volumetric Laser Width: 135% launch smear burst -> crisp shaft -> Exponential Ease-Out Pinch on impact
                  float launchSmear = 1.0F + 0.35F * (float) Math.exp(-raw * 2.2F);
                  float decayPinch = e.impact()
                     ? (float) Math.exp(-Math.max(0.0F, raw - e.impactAge()) * 0.28F)
                     : (float) Math.sqrt(fade);
                  double baseWidth = (e.black() ? 0.22 : 0.20) * launchSmear * Mth.clamp(decayPinch, 0.12F, 1.0F) * (e.scale() / 0.6F);

                  for (int i = 0; i < SAMPLES; i++) {
                     Vec3 tangent;
                     if (i == 0) {
                        tangent = pts[1].subtract(pts[0]).normalize();
                     } else if (i == SAMPLES - 1) {
                        tangent = pts[SAMPLES - 1].subtract(pts[SAMPLES - 2]).normalize();
                     } else {
                        tangent = pts[i + 1].subtract(pts[i - 1]).normalize();
                     }
                     if (tangent.lengthSqr() < 0.001) tangent = dir;

                     Vec3 edge = tangent.cross(camera.subtract(pts[i]));
                     edge = edge.lengthSqr() < 1.0E-4 ? u : edge.normalize();
                     if (i > 0 && edge.dot(primaryEdges[i - 1]) < 0.0) {
                        edge = edge.scale(-1.0);
                     }
                     primaryEdges[i] = edge.scale(baseWidth);
                  }

                  float darkVal = e.black() ? 1.0F : 0.0F;
                  // Per-bolt phase seed combined with continuous GameTime in rapid_zoltraak_bullet.vsh (zero 20Hz stutter)
                  float ageVal = (float) ((Math.abs(e.getId() * 37) % 256) / 255.0F);

                  if (e.black()) {
                     // Pass 1 (Normal Blend): Analytical Fresnel Void Black Core (#050208) devouring background light (passMode = 0.0)
                     // Pure camera-facing billboard ribbon eliminates oblique cross-plane rim seams down the black core.
                     VertexConsumer darkCoreMesh = buffers.getBuffer(ZoltraakRenderTypes.BLACK_RAPID_BULLET);
                     for (int i = 0; i < SAMPLES - 1; i++) {
                        float uA = dists[i] / actualNeedleLen;
                        float uB = dists[i + 1] / actualNeedleLen;

                        vertex(darkCoreMesh, m, pts[i].subtract(primaryEdges[i]), uA, 0.0F, ageVal, 1.0F, 0.0F, fade);
                        vertex(darkCoreMesh, m, pts[i + 1].subtract(primaryEdges[i + 1]), uB, 0.0F, ageVal, 1.0F, 0.0F, fade);
                        vertex(darkCoreMesh, m, pts[i + 1].add(primaryEdges[i + 1]), uB, 1.0F, ageVal, 1.0F, 0.0F, fade);
                        vertex(darkCoreMesh, m, pts[i].add(primaryEdges[i]), uA, 1.0F, ageVal, 1.0F, 0.0F, fade);
                     }
                     flush(buffers, ZoltraakRenderTypes.BLACK_RAPID_BULLET);

                     // Pass 2 (Additive Blend): Electric Violet Rim (#8A2BE2 -> #C86DD7) + Deep Indigo/Magenta Outer Aura (passMode = 1.0)
                     VertexConsumer darkAuraMesh = buffers.getBuffer(ZoltraakRenderTypes.BLACK_RAPID_BULLET_AURA);
                     for (int i = 0; i < SAMPLES - 1; i++) {
                        float uA = dists[i] / actualNeedleLen;
                        float uB = dists[i + 1] / actualNeedleLen;
                        Vec3 pA = primaryEdges[i].scale(1.22);
                        Vec3 pB = primaryEdges[i + 1].scale(1.22);

                        vertex(darkAuraMesh, m, pts[i].subtract(pA), uA, 0.0F, ageVal, 1.0F, 1.0F, fade);
                        vertex(darkAuraMesh, m, pts[i + 1].subtract(pB), uB, 0.0F, ageVal, 1.0F, 1.0F, fade);
                        vertex(darkAuraMesh, m, pts[i + 1].add(pB), uB, 1.0F, ageVal, 1.0F, 1.0F, fade);
                        vertex(darkAuraMesh, m, pts[i].add(pA), uA, 1.0F, ageVal, 1.0F, 1.0F, fade);
                     }
                     flush(buffers, ZoltraakRenderTypes.BLACK_RAPID_BULLET_AURA);
                  } else {
                     VertexConsumer bulletMesh = buffers.getBuffer(ZoltraakRenderTypes.RAPID_BULLET);
                     for (int i = 0; i < SAMPLES - 1; i++) {
                        float uA = dists[i] / actualNeedleLen;
                        float uB = dists[i + 1] / actualNeedleLen;

                        // Pure camera-facing billboard ribbon (Normal Blend, zero oblique indigo seam across white core)
                        vertex(bulletMesh, m, pts[i].subtract(primaryEdges[i]), uA, 0.0F, ageVal, darkVal, 1.0F, fade);
                        vertex(bulletMesh, m, pts[i + 1].subtract(primaryEdges[i + 1]), uB, 0.0F, ageVal, darkVal, 1.0F, fade);
                        vertex(bulletMesh, m, pts[i + 1].add(primaryEdges[i + 1]), uB, 1.0F, ageVal, darkVal, 1.0F, fade);
                        vertex(bulletMesh, m, pts[i].add(primaryEdges[i]), uA, 1.0F, ageVal, darkVal, 1.0F, fade);
                     }
                     flush(buffers, ZoltraakRenderTypes.RAPID_BULLET);
                  }

                  // Tip glint for Fern's & Qual's rapid shots
                  Vec3 tip = pts[SAMPLES - 1];
                  boolean lensFlares = com.frierenflight.zoltraakcinematic.config.ZoltraakCinematicClientConfig.isLensFlaresEnabled();
                  if (lensFlares) {
                     VertexConsumer glow = buffers.getBuffer(ZoltraakRenderTypes.ZOL_GLOW);
                     double glintSize = 0.14 * Math.sqrt(fade) * (e.scale() / 0.6F);
                     if (e.black()) {
                        quad(glow, m, tip, right.scale(glintSize * 2.5), up.scale(glintSize * 0.20), 0.784F, 0.427F, 0.843F, fade * 0.85F);
                        quad(glow, m, tip, right.scale(glintSize * 0.20), up.scale(glintSize * 2.5), 0.600F, 0.000F, 0.302F, fade * 0.72F);
                     } else {
                        quad(glow, m, tip, right.scale(glintSize * 2.6), up.scale(glintSize * 0.20), 0.682F, 0.886F, 1.000F, fade * 0.90F);
                        quad(glow, m, tip, right.scale(glintSize * 0.20), up.scale(glintSize * 2.6), 1.000F, 0.992F, 0.941F, fade * 0.90F);
                     }
                     flush(buffers, ZoltraakRenderTypes.ZOL_GLOW);
                  }

                  // Impact burst and sparks only on hit (avoids floating orb in flight)
                  float isBlack = e.black() ? 1.0F : 0.0F;
                  if (e.impact()) {
                     float dt = Math.max(0.0F, raw - e.impactAge());
                     if (dt < 6.0F) {
                        float impactFade = (1.0F - (dt / 6.0F)) * fade;
                        float impactProgress = Mth.clamp(dt / 6.0F, 0.0F, 1.0F);

                        Vec3 norm = e.normal();
                        if (norm.lengthSqr() < 1.0E-4) {
                           norm = dir.scale(-1.0);
                        } else {
                           norm = norm.normalize();
                        }

                        Vec3 iu = Math.abs(norm.y) > 0.95 ? norm.cross(new Vec3(1.0, 0.0, 0.0)) : norm.cross(new Vec3(0.0, 1.0, 0.0));
                        if (iu.lengthSqr() < 1.0E-4) {
                           iu = new Vec3(1.0, 0.0, 0.0);
                        } else {
                           iu = iu.normalize();
                        }
                        Vec3 iv = iu.cross(norm).normalize();

                        RenderType impactType = e.black() ? ZoltraakRenderTypes.BLACK_IMPACT : ZoltraakRenderTypes.ZOL_IMPACT;
                        VertexConsumer impact = buffers.getBuffer(impactType);

                        // 1. Ground shockwave ring and scorch cracks
                        double surfRadius = (0.75 + dt * 0.18) * (e.scale() / 0.6F);
                        Vec3 surfCenter = tip.add(norm.scale(0.02));
                        quad(impact, m, surfCenter, iu.scale(surfRadius), iv.scale(surfRadius), impactProgress, isBlack, 1.0F, impactFade);

                        // 2. Camera-facing impact smoke and shockwave cloud
                        double billowSize = (0.70 + dt * 0.16) * (e.scale() / 0.6F);
                        Vec3 billowCenter = tip.add(norm.scale(billowSize * 0.32));
                        quad(impact, m, billowCenter, right.scale(billowSize), up.scale(billowSize), impactProgress, isBlack, 0.0F, impactFade);

                        flush(buffers, impactType);

                        // 3. Initial hit flash glint
                        if (dt < 2.0F) {
                           float flashBurst = (1.0F - dt / 2.0F) * fade;
                           double flashSize = 0.50 * (e.scale() / 0.6F);
                           if (e.black()) {
                              VertexConsumer darkGlow = buffers.getBuffer(ZoltraakRenderTypes.BLACK_GLOW);
                              quad(darkGlow, m, tip.add(norm.scale(0.03)), right.scale(flashSize * 0.70), up.scale(flashSize * 0.70), 0.020F, 0.008F, 0.031F, flashBurst * 0.85F);
                              flush(buffers, ZoltraakRenderTypes.BLACK_GLOW);

                              VertexConsumer addGlow = buffers.getBuffer(ZoltraakRenderTypes.ZOL_GLOW);
                              quad(addGlow, m, tip.add(norm.scale(0.045)), right.scale(flashSize * 1.10), up.scale(flashSize * 1.10), 0.541F, 0.169F, 0.886F, flashBurst * 0.82F);
                              if (lensFlares) {
                                 quad(addGlow, m, tip.add(norm.scale(0.05)), right.scale(flashSize * 1.6), up.scale(flashSize * 0.14), 0.784F, 0.427F, 0.843F, flashBurst * 0.92F);
                                 quad(addGlow, m, tip.add(norm.scale(0.05)), right.scale(flashSize * 0.14), up.scale(flashSize * 1.6), 0.600F, 0.000F, 0.302F, flashBurst * 0.72F);
                              }
                              flush(buffers, ZoltraakRenderTypes.ZOL_GLOW);
                           } else {
                              VertexConsumer glow = buffers.getBuffer(ZoltraakRenderTypes.ZOL_GLOW);
                              if (lensFlares) {
                                 quad(glow, m, tip.add(norm.scale(0.04)), right.scale(flashSize * 1.6), up.scale(flashSize * 0.14), 0.682F, 0.886F, 1.000F, flashBurst);
                                 quad(glow, m, tip.add(norm.scale(0.04)), right.scale(flashSize * 0.14), up.scale(flashSize * 1.6), 1.000F, 0.992F, 0.941F, flashBurst);
                              }
                              quad(glow, m, tip.add(norm.scale(0.04)), right.scale(flashSize * 0.85), up.scale(flashSize * 0.85), 1.000F, 1.000F, 1.000F, flashBurst);
                              flush(buffers, ZoltraakRenderTypes.ZOL_GLOW);
                           }
                        }
                     }
                  }
               }
            }
         }

         if (this.renderSeal) {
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
            flush(buffers, circleType);
            if (!e.fired()) {
               double size = 0.12 + 0.28 * Mth.clamp(raw / 10.0F, 0.0F, 1.0F);
               if (e.black()) {
                  VertexConsumer glow = buffers.getBuffer(ZoltraakRenderTypes.BLACK_GLOW);
                  quad(glow, m, Vec3.ZERO, right.scale(size), up.scale(size), 0.020F, 0.008F, 0.031F, circle * 0.80F);
                  flush(buffers, ZoltraakRenderTypes.BLACK_GLOW);
                  VertexConsumer addGlow = buffers.getBuffer(ZoltraakRenderTypes.ZOL_GLOW);
                  quad(addGlow, m, Vec3.ZERO, right.scale(size * 1.4), up.scale(size * 1.4), 0.541F, 0.169F, 0.886F, circle * 0.65F);
                  flush(buffers, ZoltraakRenderTypes.ZOL_GLOW);
               } else {
                  VertexConsumer glow = buffers.getBuffer(ZoltraakRenderTypes.ZOL_GLOW);
                  quad(glow, m, Vec3.ZERO, right.scale(size), up.scale(size), 0.682F, 0.886F, 1.000F, circle);
                  flush(buffers, ZoltraakRenderTypes.ZOL_GLOW);
               }
            }
         }

         pose.popPose();
      }
   }

   private static Vec3 samplePathAtDistance(Vec3[] pts, float[] dists, float targetD) {
      int count = pts.length;
      if (count == 0) return Vec3.ZERO;
      if (count == 1 || targetD <= 0.0F) return pts[0];
      if (targetD >= dists[count - 1]) return pts[count - 1];

      for (int i = 0; i < count - 1; i++) {
         if (targetD <= dists[i + 1]) {
            float span = dists[i + 1] - dists[i];
            float frac = span > 0.0001F ? (targetD - dists[i]) / span : 0.0F;
            return pts[i].lerp(pts[i + 1], frac);
         }
      }
      return pts[count - 1];
   }

   private static void quad(VertexConsumer b, Matrix4f m, Vec3 c, Vec3 u, Vec3 v, float r, float g, float blue, float a) {
      vertex(b, m, c.subtract(u).subtract(v), 0.0F, 1.0F, r, g, blue, a);
      vertex(b, m, c.add(u).subtract(v), 1.0F, 1.0F, r, g, blue, a);
      vertex(b, m, c.add(u).add(v), 1.0F, 0.0F, r, g, blue, a);
      vertex(b, m, c.subtract(u).add(v), 0.0F, 0.0F, r, g, blue, a);
   }

   private static void vertex(VertexConsumer b, Matrix4f m, Vec3 p, float u, float v, float r, float g, float blue, float a) {
      b.addVertex(m, (float)p.x, (float)p.y, (float)p.z)
         .setUv(u, v)
         .setColor(Mth.clamp(r, 0.0F, 1.0F), Mth.clamp(g, 0.0F, 1.0F), Mth.clamp(blue, 0.0F, 1.0F), Mth.clamp(a, 0.0F, 1.0F));
   }

   private static void flush(MultiBufferSource b, RenderType t) {
      ZoltraakRenderPass.endBatchWithBloom(b, t,
         com.frierenflight.zoltraakcinematic.config.ZoltraakCinematicClientConfig.getBarrageGlow());
   }
}
