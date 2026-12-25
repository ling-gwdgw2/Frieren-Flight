// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.client.renderer;

import com.frierenflight.zoltraakcinematic.ZoltraakCinematicMod;
import com.frierenflight.zoltraakcinematic.entity.IZoltraakVisualEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.ShaderInstance;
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

public final class GreatZoltraakRenderer<T extends Entity & IZoltraakVisualEntity> extends EntityRenderer<T> {
   public GreatZoltraakRenderer(Context c) {
      super(c);
      this.shadowRadius = 0.0F;
   }

   public ResourceLocation getTextureLocation(T e) {
      return ResourceLocation.fromNamespaceAndPath(ZoltraakCinematicMod.MODID, "textures/spell/zoltraak_magic_circle.png");
   }

   private static float ease(double a) {
      float x = Mth.clamp((float)a, 0.0F, 1.0F);
      return x * x * (3.0F - 2.0F * x);
   }

   private static Vec3 radial(Vec3 u, Vec3 v, double a, double r) {
      return u.scale(Math.cos(a) * r).add(v.scale(Math.sin(a) * r));
   }

   @Override
   public boolean shouldRender(T e, Frustum frustum, double camX, double camY, double camZ) {
      return e.shouldRender(camX, camY, camZ);
   }

   public void render(T e, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
      if (com.frierenflight.zoltraakcinematic.config.ZoltraakCinematicClientConfig.getGreatZoltraakGlow() <= 0.004F) {
         return;
      }
      float t = e.rawAge(partial);
      float release = t - 20.0F;
      float charge = ease(t / 18.0F);
      float fade = 1.0F - ease((t - 100.0F) / 26.0F);
      if (!(t < 0.0F) && !(fade <= 0.0F)) {
         Vec3 origin = e.visualOrigin(partial);
         Vec3 dir = e.visualDirection(partial);
         Vec3 u = dir.cross(new Vec3(0.0, 1.0, 0.0));
         u = u.lengthSqr() < 0.01 ? new Vec3(1.0, 0.0, 0.0) : u.normalize();
         Vec3 v = u.cross(dir).normalize();
         Vec3 shift = origin.subtract(e.getPosition(partial));
         pose.pushPose();
         pose.translate(shift.x, shift.y, shift.z);
         Matrix4f mat = pose.last().pose();
         Vec3 camera = this.entityRenderDispatcher.camera.getPosition().subtract(origin);
         Vec3 side = dir.cross(camera);
         side = side.lengthSqr() < 0.01 ? u : side.normalize();
         Vec3 cameraRight = new Vec3(new Vector3f(1.0F, 0.0F, 0.0F).rotate(this.entityRenderDispatcher.cameraOrientation()));
         Vec3 cameraUp = new Vec3(new Vector3f(0.0F, 1.0F, 0.0F).rotate(this.entityRenderDispatcher.cameraOrientation()));
         boolean black = e.black();
         RenderType glowType = black ? ZoltraakRenderTypes.BLACK_GLOW : ZoltraakRenderTypes.ZOL_GLOW;
         VertexConsumer haze = buffers.getBuffer(glowType);
         // MADHOUSE Outer Aura Haze: Royal Periwinkle-Cobalt (#6376C5) vs Electric Violet (#8A2BE2)
         float hazeR = black ? 0.541F : 0.388F;
         float hazeG = black ? 0.169F : 0.463F;
         float hazeB = black ? 0.886F : 0.773F;

         for (int k = 0; k < 14; k++) {
            double phase = (t * 0.009 + k * 0.618) % 1.0;
            double a = k * 2.399;
            Vec3 p = radial(u, v, a, 3.0 + phase * 4.0).add(v.scale(-3.8)).add(dir.scale(-1.0 - phase * 2.0));
            double size = 1.7 + phase * 2.0;
            quad(
               haze, mat, p, cameraRight.scale(size), cameraUp.scale(size * 0.65), hazeR, hazeG, hazeB, charge * fade * (float)Math.sin(phase * Math.PI) * 0.22F
            );
         }

         flush(buffers, glowType);
         double sealRadius = 9.3 * (0.65 + 0.35 * ease(t / 13.0F));
         double baseRot = t * 0.03;
         float sealStageT = ProceduralMagicCircleEmitter.greatStageT(t, release);
         float sealAlpha = ease(t / 3.0F) * fade;
         boolean behindSeal = camera.dot(dir) < -0.08;
         if (!behindSeal) {
            seal(buffers, mat, dir, u, v, sealRadius, baseRot, sealStageT, sealAlpha, black, false);
         }

         double inflate = ease((t - 10.0F) / 10.0F);
         double front = e.fired() ? e.beamFront(partial) : 0.025;
         double tail = release > 80.0F ? (release - 80.0F) * 2.5 : 0.0;
         float bodyFade = 1.0F - ease((release - 80.0F) / 12.0F);
         if (inflate > 0.0 && front > tail && bodyFade > 0.0F) {
            double beamFront = Math.max(tail + 0.51, front);
            double beamWidth = 22.5 * inflate;
            float beamSpan = (float) Math.max(0.025, beamFront - tail);
            RenderType type = black ? ZoltraakRenderTypes.GREAT_BLACK : ZoltraakRenderTypes.GREAT_WHITE;
            ShaderInstance beamShader = black ? ZoltraakCinematicShaders.greatBlack : ZoltraakCinematicShaders.greatWhite;
            if (beamShader != null) {
               beamShader.safeGetUniform("BeamParams").set(t, beamSpan, (float) beamWidth, 1.0F);
            }
            VertexConsumer beam = buffers.getBuffer(type);
            if (black) {
               // Pass 1 (Normal Blend): Outer shadow wrap (uv.y 0..1) + 3D Fresnel Void Core Cylinder (uv.y 2..3)
               rimBeam(beam, mat, dir.scale(tail), dir.scale(beamFront), side, beamWidth, t, bodyFade, 0.0F);
               volumeBeam(beam, mat, dir, u, v, camera, tail, beamFront, beamWidth, t, bodyFade);
               flush(buffers, type);

               // Pass 2 (Additive Blend): Blazing Electric Violet Rim + Wide Deep Indigo/Magenta Outer Aura (uv.y 4..5)
               if (beamShader != null) {
                  beamShader.safeGetUniform("BeamParams").set(t, beamSpan, (float) (beamWidth * 1.15), 1.0F);
               }
               VertexConsumer auraBeam = buffers.getBuffer(ZoltraakRenderTypes.GREAT_BLACK_AURA);
               rimBeam(auraBeam, mat, dir.scale(tail), dir.scale(beamFront), side, beamWidth * 1.15, t, bodyFade, 4.0F);
               flush(buffers, ZoltraakRenderTypes.GREAT_BLACK_AURA);
            } else {
               volumeBeam(beam, mat, dir, u, v, camera, tail, beamFront, beamWidth, t, bodyFade);
               rimBeam(beam, mat, dir.scale(tail), dir.scale(beamFront), side, beamWidth, t, bodyFade, 0.0F);
               flush(buffers, type);
            }
         }

         if (release >= 0.0F && release < 10.0F) {
            float power = (float)Math.exp(-release * 0.38);
            if (black) {
               // Additive Electric Violet/Orchid/Crimson rays FIRST, then Void Black singularity (#050208) ON TOP
               VertexConsumer burst = buffers.getBuffer(ZoltraakRenderTypes.ZOL_GLOW);
               quad(burst, mat, dir.scale(0.08), u.scale(14.5), v.scale(14.5), 0.541F, 0.169F, 0.886F, power * 0.82F);
               if (com.frierenflight.zoltraakcinematic.config.ZoltraakCinematicClientConfig.isLensFlaresEnabled()) {
                  quad(burst, mat, dir.scale(0.10), u.scale(20.0), v.scale(0.38), 0.784F, 0.427F, 0.843F, power * 0.92F);
                  quad(burst, mat, dir.scale(0.105), u.scale(0.32), v.scale(12.0), 0.600F, 0.000F, 0.302F, power * 0.68F);
               }
               flush(buffers, ZoltraakRenderTypes.ZOL_GLOW);

               VertexConsumer darkBurst = buffers.getBuffer(ZoltraakRenderTypes.BLACK_GLOW);
               quad(darkBurst, mat, dir.scale(0.13), u.scale(6.8), v.scale(6.8), 0.020F, 0.008F, 0.031F, power * 0.92F);
               flush(buffers, ZoltraakRenderTypes.BLACK_GLOW);
            } else {
               VertexConsumer burst = buffers.getBuffer(ZoltraakRenderTypes.ZOL_GLOW);
               quad(burst, mat, dir.scale(0.09), u.scale(14.5), v.scale(14.5), 0.255F, 0.298F, 0.647F, power * 0.62F);
               quad(burst, mat, dir.scale(0.11), u.scale(10.5), v.scale(10.5), 0.388F, 0.463F, 0.773F, power * 0.88F);
               if (com.frierenflight.zoltraakcinematic.config.ZoltraakCinematicClientConfig.isLensFlaresEnabled()) {
                  quad(burst, mat, dir.scale(0.12), u.scale(19.5), v.scale(0.36), 0.960F, 0.985F, 1.000F, power);
               }
               flush(buffers, ZoltraakRenderTypes.ZOL_GLOW);
            }
         }

         VertexConsumer lightBuffer = buffers.getBuffer(ZoltraakRenderTypes.LIGHT);
         if (!behindSeal) {
            ProceduralMagicCircleEmitter.emitFloatingSparks(
               lightBuffer, mat, dir.scale(-0.08), dir, u, v, side,
               sealRadius, t, sealStageT, sealAlpha, black, ZoltraakRenderPass.FirstPersonCircleView.INACTIVE
            );
         }
         if (release >= 0.0F && release < 86.0F) {
            // Shockwave rings: MADHOUSE Ice Cyan (#AEE2FF) + Warm White-Gold (#FFFDF0) vs Electric Violet (#8A2BE2) + Bright Violet (#E0A3FF)
            float ringR1 = black ? 0.541F : 0.682F;
            float ringG1 = black ? 0.169F : 0.886F;
            float ringB1 = black ? 0.886F : 1.000F;
            float ringR2 = black ? 0.878F : 1.000F;
            float ringG2 = black ? 0.639F : 0.992F;
            float ringB2 = black ? 1.000F : 0.941F;
            for (int k = 0; k < 3; k++) {
               double z = (release * 2.5 - k * 12) % (e.length() + 12.0);
               if (!(z < 0.2) && !(z > front - 0.1) && !(z > e.length())) {
                  float a = (1.0F - ease((release - 76.0F) / 10.0F)) * 0.9F;
                  ring(lightBuffer, mat, dir.scale(z), u, v, 7.125 + 0.255 * Math.sin(t * 0.35 + k), 0.0825F, a, ringR1, ringG1, ringB1);
                  ring(lightBuffer, mat, dir.scale(z + 0.11), u, v, 7.23, 0.024F, a * 0.7F, ringR2, ringG2, ringB2);
               }
            }
         }

         flush(buffers, ZoltraakRenderTypes.LIGHT);
         float impact = t - e.largeImpactTime();
         if (e.fired() && e.impact() && impact >= 0.0F) {
            Vec3 normal = e.normal();
            Vec3 center = e.end().subtract(origin).add(normal.scale(0.18));
            Vec3 iu = normal.cross(new Vec3(0.0, 1.0, 0.0));
            iu = iu.lengthSqr() < 0.01 ? u : iu.normalize();
            Vec3 iv = iu.cross(normal).normalize();
            float spread = ease(impact / 13.0F);
            float impactFade = fade * ease(impact / 2.0F);

            if (impactFade >= 0.002F) {
               if (ZoltraakCinematicShaders.greatPlume != null) {
                  ZoltraakCinematicShaders.greatPlume.safeGetUniform("PlumeParams").set(t, 1.0F, 0.0F, 0.0F);
               }
               VertexConsumer plumeMesh = buffers.getBuffer(ZoltraakRenderTypes.GREAT_PLUME);
               for (int k = 0; k < 10; k++) {
                  double a = k * Math.PI * 2.0 / 10.0 + 0.08 * Math.sin(t * 0.13 + k);
                  double r = (13.5 + k % 3 * 1.95) * spread;
                  Vec3 axis = radial(iu, iv, a, 1.0);
                  Vec3 curl = radial(iu, iv, a + 0.85, 1.0);
                  Vec3 p = center.subtract(dir.scale(5.0)).add(axis.scale(2.475));
                  Vec3 q = p.add(dir.scale(5.0));
                  Vec3 r2 = center.add(curl.scale(r * 0.7)).add(normal.scale(2.4 + 0.3 * Math.sin(t * 0.2 + k)));
                  Vec3 end = center.add(radial(iu, iv, a + 0.65, r)).add(normal.scale(4.8));
                  plume(plumeMesh, mat, p, q, r2, end, camera, t, k * 9.0F, 4.2F, impactFade, black, true);
               }
               flush(buffers, ZoltraakRenderTypes.GREAT_PLUME);
            }

            lightBuffer = buffers.getBuffer(ZoltraakRenderTypes.LIGHT);

            // Dual-tone MADHOUSE impact sparks: #FFFDF0 + #B8E8FF (Human) vs #E0A3FF + #99004D (Demon)
            for (int k = 0; k < 84; k++) {
               double p = (t * 0.027 + k * 0.618) % 1.0;
               double a = k * 2.399;
               double r = (1.5 + p * 13.5) * spread;
               Vec3 at = center.add(radial(iu, iv, a, r)).add(normal.scale(p * 4.0));
               boolean alt = (k % 3 == 0);
               float ribR = black ? (alt ? 0.600F : 0.878F) : (alt ? 1.000F : 0.722F);
               float ribG = black ? (alt ? 0.000F : 0.639F) : (alt ? 0.992F : 0.910F);
               float ribB = black ? (alt ? 0.302F : 1.000F) : (alt ? 0.941F : 1.000F);
               ribbon(
                  lightBuffer, mat, at, at.add(radial(iu, iv, a, 0.225 + p * 1.2)), side, 0.027F, (float)Math.sin(p * Math.PI) * impactFade, ribR, ribG, ribB
               );
            }

            flush(buffers, ZoltraakRenderTypes.LIGHT);
            float flash = (float)Math.exp(-impact * 0.15) * fade;
            if (black) {
               VertexConsumer darkGlow = buffers.getBuffer(ZoltraakRenderTypes.BLACK_GLOW);
               quad(darkGlow, mat, center, iu.scale(8.5), iv.scale(8.5), 0.020F, 0.008F, 0.031F, flash * 0.75F);
               flush(buffers, ZoltraakRenderTypes.BLACK_GLOW);

               VertexConsumer glow = buffers.getBuffer(ZoltraakRenderTypes.ZOL_GLOW);
               quad(glow, mat, center.add(normal.scale(0.05)), iu.scale(14.0), iv.scale(14.0), 0.541F, 0.169F, 0.886F, flash * 0.86F);
               if (com.frierenflight.zoltraakcinematic.config.ZoltraakCinematicClientConfig.isLensFlaresEnabled()) {
                  quad(glow, mat, center.add(normal.scale(0.08)), iu.scale(18.5), iv.scale(0.34), 0.784F, 0.427F, 0.843F, flash * 0.95F);
               }
               flush(buffers, ZoltraakRenderTypes.ZOL_GLOW);
            } else {
               VertexConsumer glow = buffers.getBuffer(ZoltraakRenderTypes.ZOL_GLOW);
               quad(glow, mat, center, iu.scale(14.0), iv.scale(14.0), 0.255F, 0.298F, 0.647F, flash * 0.78F);
               quad(glow, mat, center.add(normal.scale(0.04)), iu.scale(9.0), iv.scale(9.0), 0.388F, 0.463F, 0.773F, flash * 0.88F);
               if (com.frierenflight.zoltraakcinematic.config.ZoltraakCinematicClientConfig.isLensFlaresEnabled()) {
                  quad(glow, mat, center.add(normal.scale(0.06)), iu.scale(18.0), iv.scale(0.33), 0.960F, 0.985F, 1.000F, flash);
               }
               flush(buffers, ZoltraakRenderTypes.ZOL_GLOW);
            }
         }

         if (behindSeal) {
            seal(buffers, mat, dir, u, v, sealRadius, baseRot, sealStageT, sealAlpha, black, true);
            VertexConsumer sealSparks = buffers.getBuffer(ZoltraakRenderTypes.LIGHT);
            ProceduralMagicCircleEmitter.emitFloatingSparks(
               sealSparks, mat, dir.scale(-0.08), dir, u, v, side,
               sealRadius, t, sealStageT, sealAlpha, black, ZoltraakRenderPass.FirstPersonCircleView.INACTIVE
            );
            flush(buffers, ZoltraakRenderTypes.LIGHT);
         }

         pose.popPose();
      }
   }

   private static Vec3 bez(Vec3 a, Vec3 b, Vec3 c, Vec3 d, double t) {
      double s = 1.0 - t;
      return a.scale(s * s * s).add(b.scale(3.0 * s * s * t)).add(c.scale(3.0 * s * t * t)).add(d.scale(t * t * t));
   }

   private static void plume(
      VertexConsumer mesh, Matrix4f m, Vec3 a, Vec3 b, Vec3 c, Vec3 d, Vec3 camera, float t, float phaseOffset, float width, float alpha, boolean black, boolean attached
   ) {
      if (!(alpha < 0.002)) {
         Vec3[] points = new Vec3[49];

         for (int i = 0; i <= 48; i++) {
            points[i] = bez(a, b, c, d, i / 48.0);
         }

         streamMesh(mesh, m, points, camera, t, phaseOffset, width, alpha, black, attached);
      }
   }

   private static void streamMesh(
      VertexConsumer mesh, Matrix4f m, Vec3[] points, Vec3 camera, float t, float phaseOffset, float width, float alpha, boolean black, boolean attached
   ) {
      Vec3[] edges = new Vec3[49];
      float fullT = t + phaseOffset;

      for (int i = 0; i <= 48; i++) {
         double p = i / 48.0;
         Vec3 x = points[i];
         Vec3 tangent = points[Math.min(48, i + 1)].subtract(points[Math.max(0, i - 1)]);
         Vec3 edge = tangent.cross(camera.subtract(x));
         edge = edge.lengthSqr() < 1.0E-5 ? new Vec3(1.0, 0.0, 0.0) : edge.normalize();
         if (i > 0 && edge.dot(edges[i - 1]) < 0.0) {
            edge = edge.scale(-1.0);
         }
         double profile = attached ? (0.82 + 0.25 * Math.sin(Math.PI * p)) * (1.0F - ease((p - 0.58) / 0.42)) : 0.025 + Math.pow(Math.sin(Math.PI * p), 0.7);
         double w = width * profile * (0.95 + 0.05 * Math.sin(p * 31.0 - fullT * 0.22));
         edges[i] = edge.scale(w);
      }

      float offsetNorm = Mth.clamp((phaseOffset + 0.25F) / 255.0F, 0.0F, 1.0F);
      float darkVal = black ? 1.0F : 0.0F;
      float lumVal = attached ? 0.5F : (width < 0.3 ? 0.0F : 1.0F);

      for (int i = 0; i < 48; i++) {
         float p = i / 48.0F;
         float q = (i + 1) / 48.0F;
         vertex(mesh, m, points[i].subtract(edges[i]), p, 0.0F, offsetNorm, darkVal, lumVal, alpha);
         vertex(mesh, m, points[i + 1].subtract(edges[i + 1]), q, 0.0F, offsetNorm, darkVal, lumVal, alpha);
         vertex(mesh, m, points[i + 1].add(edges[i + 1]), q, 1.0F, offsetNorm, darkVal, lumVal, alpha);
         vertex(mesh, m, points[i].add(edges[i]), p, 1.0F, offsetNorm, darkVal, lumVal, alpha);
      }
   }

   private static void volumeBeam(
      VertexConsumer b, Matrix4f m, Vec3 axis, Vec3 u, Vec3 v, Vec3 camera, double tail, double front, double width, float t, float alpha
   ) {
      int sides = 64;
      int body = 32;
      int cap = 12;
      double length = front - tail;
      double endRadius = width * 0.29;
      Vec3[][] rings = new Vec3[body + cap + 1][sides + 1];
      float[] xs = new float[rings.length];

      for (int j = 0; j < rings.length; j++) {
         double p = Math.min(1.0, (double)j / body);
         double z = tail + length * p;
         double radius = width * (0.255 + 0.105 * (1.0F - ease((p - 0.01) / 0.19)) + 0.035 * ease((p - 0.55) / 0.45));
         if (j > body) {
            double a = (j - body) * Math.PI / (2 * cap);
            z = front + endRadius * Math.sin(a);
            radius = endRadius * Math.cos(a);
         }

         xs[j] = (float)((z - tail) / length);

         for (int k = 0; k <= sides; k++) {
            double angle = k * Math.PI * 2.0 / sides;
            double ripple = 1.0 + 0.012 * Math.sin(p * 31.0 - t * 0.21 + Math.cos(angle) * 2.0) + 0.007 * Math.cos(angle * 5.0 + p * 19.0 - t * 0.17);
            rings[j][k] = axis.scale(z).add(radial(u, v, angle, radius * ripple));
         }
      }

      float ageNorm = Mth.clamp(t / 255.0F, 0.0F, 1.0F);
      float spanNorm = Mth.clamp((float) Math.sqrt(Math.max(length, 0.0) / 512.0) + (0.5F / 255.0F), 1.0F / 255.0F, 1.0F);
      float widthNorm = Mth.clamp((float)width / 32.0F, 0.0F, 1.0F);

      for (int j = 0; j < rings.length - 1; j++) {
         for (int k = 0; k < sides; k++) {
            Vec3 a = rings[j][k];
            Vec3 c = rings[j + 1][k];
            Vec3 d = rings[j + 1][k + 1];
            Vec3 e = rings[j][k + 1];
            Vec3 normal = c.subtract(a).cross(e.subtract(a));
            Vec3 center = a.add(c).add(d).add(e).scale(0.25);
            Vec3 rad = center.subtract(axis.scale(center.dot(axis)));
            if (normal.dot(rad) < 0.0) {
               normal = normal.scale(-1.0);
            }

            if (!(normal.dot(camera.subtract(center)) <= 0.0)) {
               float y = 2.0F + (float)k / sides;
               float q = 2.0F + (float)(k + 1) / sides;
               vertex(b, m, a, xs[j], y, ageNorm, spanNorm, widthNorm, alpha);
               vertex(b, m, c, xs[j + 1], y, ageNorm, spanNorm, widthNorm, alpha);
               vertex(b, m, d, xs[j + 1], q, ageNorm, spanNorm, widthNorm, alpha);
               vertex(b, m, e, xs[j], q, ageNorm, spanNorm, widthNorm, alpha);
            }
         }
      }

      if (camera.subtract(axis.scale(tail)).dot(axis) < 0.0) {
         Vec3 center = axis.scale(tail);

         for (int k = 0; k < sides; k++) {
            float y = 2.0F + (k + 0.5F) / sides;
            vertex(b, m, center, 0.0F, y, ageNorm, spanNorm, widthNorm, alpha);
            vertex(b, m, rings[0][k], 0.0F, 2.0F + (float)k / sides, ageNorm, spanNorm, widthNorm, alpha);
            vertex(b, m, rings[0][k + 1], 0.0F, 2.0F + (float)(k + 1) / sides, ageNorm, spanNorm, widthNorm, alpha);
            vertex(b, m, center, 0.0F, y, ageNorm, spanNorm, widthNorm, alpha);
         }
      }
   }

   private static void rimBeam(VertexConsumer b, Matrix4f m, Vec3 a, Vec3 c, Vec3 side, double width, float t, float alpha, float vOffset) {
      Vec3 axis = c.subtract(a).normalize();
      float length = (float)a.distanceTo(c);
      float extent = (float)(width / Math.max(0.025, length));
      float ageNorm = Mth.clamp(t / 255.0F, 0.0F, 1.0F);
      float spanNorm = Mth.clamp((float) Math.sqrt(Math.max(length, 0.0F) / 512.0F) + (0.5F / 255.0F), 1.0F / 255.0F, 1.0F);
      float widthNorm = Mth.clamp((float)width / 32.0F, 0.0F, 1.0F);
      Vec3 w = side.scale(width);
      Vec3 end = c.add(axis.scale(width));
      vertex(b, m, a.subtract(w), 0.0F, vOffset, ageNorm, spanNorm, widthNorm, alpha);
      vertex(b, m, end.subtract(w), 1.0F + extent, vOffset, ageNorm, spanNorm, widthNorm, alpha);
      vertex(b, m, end.add(w), 1.0F + extent, vOffset + 1.0F, ageNorm, spanNorm, widthNorm, alpha);
      vertex(b, m, a.add(w), 0.0F, vOffset + 1.0F, ageNorm, spanNorm, widthNorm, alpha);
   }

   private static void seal(MultiBufferSource buffers, Matrix4f m, Vec3 dir, Vec3 u, Vec3 v, double radius, double baseRot, float stageT, float alpha, boolean black, boolean viewedFromBehind) {
      RenderType circleType = black ? ZoltraakRenderTypes.BLACK_CIRCLE : ZoltraakRenderTypes.ZOL_CIRCLE;
      VertexConsumer b = buffers.getBuffer(circleType);
      ProceduralMagicCircleEmitter.emit3DStack(
         b, m, dir.scale(-0.08), dir, u, v,
         radius, baseRot, stageT, alpha, black,
         false, true, ZoltraakRenderPass.FirstPersonCircleView.INACTIVE, viewedFromBehind
      );
      flush(buffers, circleType);
   }

   private static void ring(VertexConsumer b, Matrix4f m, Vec3 c, Vec3 u, Vec3 v, double r, float w, float alpha, float red, float green, float blue) {
      for (int i = 0; i < 128; i++) {
         double a = i * Math.PI / 64.0;
         double z = (i + 1) * Math.PI / 64.0;
         ribbon(b, m, c.add(radial(u, v, a, r)), c.add(radial(u, v, z, r)), radial(u, v, (a + z) / 2.0, 1.0), w, alpha, red, green, blue);
      }
   }

   private static void ribbon(VertexConsumer b, Matrix4f m, Vec3 a, Vec3 c, Vec3 side, float w, float alpha, float r, float g, float blue) {
      Vec3 s = side.scale(w);
      tri(b, m, a.subtract(s), a.add(s), c.add(s), r, g, blue, alpha);
      tri(b, m, a.subtract(s), c.add(s), c.subtract(s), r, g, blue, alpha);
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
         com.frierenflight.zoltraakcinematic.config.ZoltraakCinematicClientConfig.getGreatZoltraakGlow());
   }
}
