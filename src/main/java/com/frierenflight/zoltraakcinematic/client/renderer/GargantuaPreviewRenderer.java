// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.client.renderer;

import com.frierenflight.zoltraakcinematic.arcane.ArcaneServices;
import com.frierenflight.zoltraakcinematic.arcane.data.ArcanePlayerData;
import com.frierenflight.zoltraakcinematic.arcane.data.SpellContainerData;
import com.frierenflight.zoltraakcinematic.arcane.data.SpellScrollData;
import com.frierenflight.zoltraakcinematic.arcane.data.SpellSlotEntry;
import com.frierenflight.zoltraakcinematic.config.ZoltraakCinematicClientConfig;
import com.frierenflight.zoltraakcinematic.entity.GargantuaEntity;
import com.frierenflight.zoltraakcinematic.item.GargantuaScrollItem;
import com.frierenflight.zoltraakcinematic.item.SpellScrollItem;
import com.frierenflight.zoltraakcinematic.registry.ModCinematicDataComponents;
import com.frierenflight.zoltraakcinematic.spell.GargantuaSpell;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.renderpearl.api.commands.RenderPass;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;
import org.joml.Vector3f;
import org.joml.Vector4f;
import org.jspecify.annotations.Nullable;

import java.util.Optional;

/**
 * 3D aiming ring, vertical landing laser, holographic Keplerian ground horizon disk
 * ({@code gargantua_disk_preview}), and Kerr spacetime metric sphere ({@code gargantua_sphere_preview})
 * preview renderer for Gargantua (MC 26.4 Renderpearl + Standalone {@link ArcanePlayerData}, ZERO Iron's Spells).
 */
public final class GargantuaPreviewRenderer {

    private static int fadeTicks = 0;
    private static final int MAX_FADE_TICKS = 8;

    private static boolean wasCastingGargantua = false;
    private static float maxCastCompletionSeen = 0.0F;
    private static boolean suppressedAfterCast = false;

    private static int lastHotbarSlot = -1;
    private static int lastSpellSelectionIndex = -999;
    private static boolean wasSelectedLastTick = false;

    private static Vec3 smoothedTargetPos = null;
    private static Vec3 smoothedGroundTarget = null;
    private static Vec3 smoothedSpinAxis = null;
    private static long lastSmoothNanos = 0L;

    private GargantuaPreviewRenderer() {}

    /** Supplies active Gargantua aiming/casting preview light to {@link ZoltraakClientLightCollector#setGargantuaPreviewProvider}. */
    public static ZoltraakClientLightCollector.@Nullable ActiveCastingLight getActiveCastingLight() {
        if (fadeTicks <= 0) {
            return null;
        }
        Minecraft mc = Minecraft.getInstance();
        Player player = mc != null ? mc.player : null;
        boolean casting = wasCastingGargantua || isCurrentlyCastingGargantua(player);
        Vec3 target = smoothedTargetPos;
        Vec3 ground = smoothedGroundTarget;
        Vec3 axis = smoothedSpinAxis;
        if (target == null && mc != null && mc.level != null && player != null) {
            target = GargantuaSpell.computeTargetPosition(mc.level, player, 1.0F);
            axis = GargantuaSpell.computeSpinAxis(player, target, 1.0F);
            ground = computeGroundTarget(mc, target);
            smoothedTargetPos = target;
            smoothedGroundTarget = ground;
            smoothedSpinAxis = axis;
        }
        if (target == null) {
            return null;
        }
        if (ground == null) {
            ground = target.subtract(0.0D, 8.0D, 0.0D);
        }
        if (axis == null || axis.lengthSqr() < 1.0E-6) {
            axis = new Vec3(0.0, 1.0, 0.0);
        }
        float rawFade = Math.clamp((float) fadeTicks / (float) MAX_FADE_TICKS, 0.0F, 1.0F);
        float smoothFade = rawFade * rawFade * (3.0F - 2.0F * rawFade);
        if (smoothFade <= 0.01F) {
            return null;
        }
        float progress = casting ? Math.max(0.15F, computeCastCompletion(player, 0.0F)) : 0.0F;
        return new ZoltraakClientLightCollector.ActiveCastingLight(ground, target, axis, progress, smoothFade, casting);
    }

    /** Updates preview arm/suppression/fade state once per client tick. */
    public static void clientTick() {
        Minecraft mc = Minecraft.getInstance();
        if (mc == null || mc.level == null || mc.player == null) {
            resetState();
            return;
        }

        Player player = mc.player;
        boolean isCastingGargantua = isCurrentlyCastingGargantua(player);
        boolean hasActiveBlackHole = hasActiveGargantuaEntity(mc);

        if (isCastingGargantua) {
            if (!wasCastingGargantua) {
                suppressedAfterCast = false;
                maxCastCompletionSeen = 0.0F;
            }
            wasCastingGargantua = true;
            maxCastCompletionSeen = Math.max(maxCastCompletionSeen, computeCastCompletion(player, 0.0F));
        } else if (wasCastingGargantua) {
            wasCastingGargantua = false;
            if (maxCastCompletionSeen >= 0.80F || hasActiveBlackHole) {
                suppressedAfterCast = true;
                fadeTicks = 0;
            }
            maxCastCompletionSeen = 0.0F;
        }

        if (hasActiveBlackHole) {
            suppressedAfterCast = true;
            fadeTicks = 0;
        }

        int currentHotbarSlot = player.getInventory().getSelectedSlot();
        int currentSpellIndex = getCurrentSpellSelectionIndex(player);
        boolean isSelectedNow = isGargantuaSelectedAndReady(player);

        if (currentHotbarSlot != lastHotbarSlot || currentSpellIndex != lastSpellSelectionIndex || (!wasSelectedLastTick && isSelectedNow)) {
            if (!hasActiveBlackHole) {
                suppressedAfterCast = false;
            }
        }
        lastHotbarSlot = currentHotbarSlot;
        lastSpellSelectionIndex = currentSpellIndex;
        wasSelectedLastTick = isSelectedNow;

        boolean shouldDisplay = (isSelectedNow || isCastingGargantua)
                && !suppressedAfterCast
                && !hasActiveBlackHole
                && !isGargantuaOnCooldown(player);

        if (shouldDisplay) {
            if (fadeTicks < MAX_FADE_TICKS) {
                fadeTicks++;
            }
            updateSmoothedTarget(mc, 1.0F);
        } else {
            if (fadeTicks > 0) {
                fadeTicks = Math.max(0, fadeTicks - 2);
            }
            if (fadeTicks == 0) {
                smoothedTargetPos = null;
                smoothedGroundTarget = null;
                smoothedSpinAxis = null;
                lastSmoothNanos = 0L;
            }
        }
    }

    /** Clears all Gargantua preview state on client level unload / disconnect. */
    public static void resetState() {
        fadeTicks = 0;
        wasCastingGargantua = false;
        maxCastCompletionSeen = 0.0F;
        suppressedAfterCast = false;
        lastHotbarSlot = -1;
        lastSpellSelectionIndex = -999;
        wasSelectedLastTick = false;
        smoothedTargetPos = null;
        smoothedGroundTarget = null;
        smoothedSpinAxis = null;
        lastSmoothNanos = 0L;
    }

    /**
     * {@link ZoltraakRenderPass.WeatherStageCallback} entry point.
     * Submits the vertical laser beam, ground reticle, {@code gargantua_disk_preview}, and
     * {@code gargantua_sphere_preview} draws into {@link ZoltraakRenderPass}.
     */
    public static void onWeatherStage(ZoltraakLevelRenderState state, RenderPass pass, Matrix4fc modelView) {
        if (state == null || state.isShadowPass() || !state.gargantuas().isEmpty()) {
            return;
        }
        if (fadeTicks <= 0 || suppressedAfterCast) {
            return;
        }
        float bloomScale = ZoltraakCinematicClientConfig.getGargantuaGlow();
        if (bloomScale <= 0.004F) {
            return;
        }

        Minecraft mc = Minecraft.getInstance();
        if (mc == null || mc.level == null || mc.player == null || hasActiveGargantuaEntity(mc)) {
            return;
        }

        float partialTick = state.partialTick();
        updateSmoothedTarget(mc, partialTick);

        Vec3 targetPos = smoothedTargetPos != null
                ? smoothedTargetPos
                : GargantuaSpell.computeTargetPosition(mc.level, mc.player, partialTick);

        boolean isCasting = isCurrentlyCastingGargantua(mc.player);
        float castProgress = isCasting ? computeCastCompletion(mc.player, partialTick) : 0.0F;
        float fade = Math.clamp((fadeTicks + (isCasting ? partialTick : 0.0F)) / (float) MAX_FADE_TICKS, 0.0F, 1.0F);
        float smoothFade = fade * fade * (3.0F - 2.0F * fade);
        if (smoothFade <= 0.005F) {
            return;
        }

        float gameTime = mc.player.tickCount + partialTick;
        float pulse = 0.88F + 0.12F * Mth.sin(gameTime * (isCasting ? 0.45F : 0.18F));

        Vec3 camPos = state.cameraPos();
        Vec3 relCenter = targetPos.subtract(camPos);
        Matrix4fc viewRot = state.viewRotationMatrix();
        Vector4f colorMod = ZoltraakPhotonBeamRenderer.bloomColorMod(bloomScale);

        PoseStack poseStack = new PoseStack();
        poseStack.translate(relCenter.x, relCenter.y, relCenter.z);
        Matrix4f m = new Matrix4f(poseStack.last().pose());

        Vec3 groundTarget = smoothedGroundTarget != null ? smoothedGroundTarget : computeGroundTarget(mc, targetPos);
        double groundDrop = Math.max(0.0D, targetPos.y - groundTarget.y);
        double centerRingR = 1.0D + 0.1D * Math.sin(gameTime * 0.25D);
        Vec3 groundLocal = new Vec3(0.0D, -groundDrop + 0.06D, 0.0D);
        double reticleR = 2.6D + 0.25D * Math.sin(gameTime * 0.20D);

        // 1-3. Vertical landing laser + cascading energy beads + floating epicenter reticle + ground landing reticle
        ZoltraakPhotonBeamRenderer.submitGeometry(
                ZoltraakRenderPipelines.POSITION_COLOR_ADDITIVE,
                viewRot, colorMod, null, null, 12288,
                lines -> {
                    Vec3 topPoint = new Vec3(0.0D, 0.8D, 0.0D);
                    Vec3 bottomPoint = new Vec3(0.0D, -groundDrop, 0.0D);

                    float outerWidth = (float) (0.08D + 0.04D * castProgress);
                    billboardLine(lines, m, relCenter, topPoint, bottomPoint, outerWidth,
                            0.55F * smoothFade * pulse, 1.0F, 0.76F, 0.22F);

                    float coreWidth = (float) (0.025D + 0.015D * castProgress);
                    billboardLine(lines, m, relCenter, topPoint, bottomPoint, coreWidth,
                            0.95F * smoothFade, 1.0F, 0.98F, 0.92F);

                    int beadCount = Math.max(3, (int) (groundDrop / 3.0D));
                    for (int i = 0; i < beadCount; i++) {
                        float phase = (float) ((gameTime * 0.08D + (double) i / beadCount) % 1.0D);
                        double yBead = topPoint.y - phase * (topPoint.y - bottomPoint.y);
                        Vec3 beadStart = new Vec3(0.0D, yBead + 0.45D, 0.0D);
                        Vec3 beadEnd = new Vec3(0.0D, yBead - 0.45D, 0.0D);
                        billboardLine(lines, m, relCenter, beadStart, beadEnd, 0.05D,
                                0.80F * smoothFade, 1.0F, 0.92F, 0.60F);
                    }

                    // Floating focal ring + diamond pointers
                    drawHorizontalCircle(lines, m, relCenter, Vec3.ZERO, centerRingR, 32,
                            0.035D, 0.85F * smoothFade * pulse, 1.0F, 0.85F, 0.35F);
                    double dSize = 0.55D;
                    billboardLine(lines, m, relCenter, new Vec3(-dSize, 0.0, 0.0), new Vec3(dSize, 0.0, 0.0), 0.025D, 0.70F * smoothFade, 1.0F, 0.95F, 0.80F);
                    billboardLine(lines, m, relCenter, new Vec3(0.0, 0.0, -dSize), new Vec3(0.0, 0.0, dSize), 0.025D, 0.70F * smoothFade, 1.0F, 0.95F, 0.80F);

                    // Ground landing target reticle + bullseye + 4 cardinal ticks
                    drawHorizontalCircle(lines, m, relCenter, groundLocal, reticleR, 40,
                            0.045D, 0.80F * smoothFade * pulse, 1.0F, 0.78F, 0.25F);
                    drawHorizontalCircle(lines, m, relCenter, groundLocal, 0.9D, 24,
                            0.030D, 0.90F * smoothFade, 1.0F, 0.95F, 0.85F);

                    double tickInner = reticleR - 0.45D;
                    double tickOuter = reticleR + 0.45D;
                    billboardLine(lines, m, relCenter, groundLocal.add(-tickOuter, 0.0, 0.0), groundLocal.add(-tickInner, 0.0, 0.0), 0.035D, 0.85F * smoothFade, 1.0F, 0.88F, 0.45F);
                    billboardLine(lines, m, relCenter, groundLocal.add(tickInner, 0.0, 0.0), groundLocal.add(tickOuter, 0.0, 0.0), 0.035D, 0.85F * smoothFade, 1.0F, 0.88F, 0.45F);
                    billboardLine(lines, m, relCenter, groundLocal.add(0.0, 0.0, -tickOuter), groundLocal.add(0.0, 0.0, -tickInner), 0.035D, 0.85F * smoothFade, 1.0F, 0.88F, 0.45F);
                    billboardLine(lines, m, relCenter, groundLocal.add(0.0, 0.0, tickInner), groundLocal.add(0.0, 0.0, tickOuter), 0.035D, 0.85F * smoothFade, 1.0F, 0.88F, 0.45F);
                }
        );

        // 4. Holographic Keplerian Accretion Disk Reticle on Ground (gargantua_disk_preview)
        float diskHalf = (float) (reticleR / 0.72D);
        float gy = (float) groundLocal.y;
        float diskFade = smoothFade * 0.72F;
        ZoltraakPhotonBeamRenderer.submitGeometry(
                ZoltraakRenderPipelines.GARGANTUA_DISK_PREVIEW,
                viewRot, colorMod, null, null, 512,
                diskVc -> {
                    diskVc.addVertex(m, -diskHalf, gy, -diskHalf).setUv(0.0F, 0.0F).setColor(castProgress, pulse, 0.0F, diskFade);
                    diskVc.addVertex(m,  diskHalf, gy, -diskHalf).setUv(1.0F, 0.0F).setColor(castProgress, pulse, 0.0F, diskFade);
                    diskVc.addVertex(m,  diskHalf, gy,  diskHalf).setUv(1.0F, 1.0F).setColor(castProgress, pulse, 0.0F, diskFade);
                    diskVc.addVertex(m, -diskHalf, gy,  diskHalf).setUv(0.0F, 1.0F).setColor(castProgress, pulse, 0.0F, diskFade);
                }
        );

        // 5. Kerr Spacetime Frame-Dragging Metric Sphere at Epicenter (gargantua_sphere_preview)
        float sphereRadius = (float) (centerRingR * 0.92D);
        float sphereFade = smoothFade * 0.65F;
        ZoltraakPhotonBeamRenderer.submitGeometry(
                ZoltraakRenderPipelines.GARGANTUA_SPHERE_PREVIEW,
                viewRot, colorMod, null, null, 32768,
                sphereVc -> drawLocalSphere(sphereVc, m, sphereRadius, 16, 24, castProgress, pulse, sphereFade)
        );
    }

    private static boolean hasActiveGargantuaEntity(Minecraft mc) {
        if (mc == null || mc.level == null) {
            return false;
        }
        for (Entity e : mc.level.entitiesForRendering()) {
            if (e instanceof GargantuaEntity && !e.isRemoved()) {
                return true;
            }
        }
        return false;
    }

    private static boolean isCurrentlyCastingGargantua(@Nullable Player player) {
        if (player == null) {
            return false;
        }
        ArcanePlayerData data = ArcaneServices.get().getPlayerData(player);
        if (data == null || !data.isCasting()) {
            return false;
        }
        String spellId = data.getCastingSpellId();
        return spellId != null && (spellId.equals(GargantuaSpell.ID.toString()) || spellId.endsWith(":gargantua"));
    }

    private static float computeCastCompletion(@Nullable Player player, float partialTick) {
        if (player == null) {
            return 0.0F;
        }
        ArcanePlayerData data = ArcaneServices.get().getPlayerData(player);
        if (data == null || !data.isCasting()) {
            return 0.0F;
        }
        int dur = data.getCastDuration();
        if (dur <= 0) {
            return 0.0F;
        }
        float rem = Math.max(0.0F, data.getCastDurationRemaining() - partialTick);
        return Math.clamp(1.0F - rem / (float) dur, 0.0F, 1.0F);
    }

    private static boolean isGargantuaOnCooldown(@Nullable Player player) {
        if (player == null) {
            return false;
        }
        return ArcaneServices.get().isOnCooldown(player, GargantuaSpell.ID);
    }

    private static int getCurrentSpellSelectionIndex(Player player) {
        ItemStack main = player.getMainHandItem();
        SpellContainerData container = main.get(ModCinematicDataComponents.SPELL_CONTAINER.get());
        if (container != null) {
            return container.selectedIndex();
        }
        ItemStack off = player.getOffhandItem();
        SpellContainerData offContainer = off.get(ModCinematicDataComponents.SPELL_CONTAINER.get());
        if (offContainer != null) {
            return offContainer.selectedIndex();
        }
        ArcanePlayerData data = ArcaneServices.get().getPlayerData(player);
        return data != null ? data.getSelectedSlot() : -1;
    }

    private static boolean isGargantuaSelectedAndReady(Player player) {
        if (player == null || player.isSpectator()) {
            return false;
        }
        ItemStack mainHand = player.getMainHandItem();
        ItemStack offHand = player.getOffhandItem();

        // 1. Direct Gargantua scroll in mainhand or offhand
        if (isStackGargantuaScroll(mainHand) || isStackGargantuaScroll(offHand)) {
            return true;
        }

        // If holding a different spell's scroll in mainhand, right-click casts that scroll instead
        if (isAnyScroll(mainHand) && !isStackGargantuaScroll(mainHand)) {
            return false;
        }

        boolean holdingMagicFocus = isMagicFocus(mainHand) || isMagicFocus(offHand);
        if (!holdingMagicFocus) {
            return false;
        }

        // 2. Active selected spell via Standalone Arcane backend / SpellContainerData
        Optional<SpellSlotEntry> mainSel = ArcaneServices.get().getSelectedSpell(player, mainHand);
        if (mainSel.isPresent() && GargantuaSpell.ID.equals(mainSel.get().spellId())) {
            return true;
        }
        Optional<SpellSlotEntry> offSel = ArcaneServices.get().getSelectedSpell(player, offHand);
        if (offSel.isPresent() && GargantuaSpell.ID.equals(offSel.get().spellId())) {
            return true;
        }

        // 3. Held Grimoire/Staff with Gargantua selected directly in its SpellContainerData
        return isSelectedInContainer(mainHand) || isSelectedInContainer(offHand);
    }

    private static boolean isMagicFocus(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return false;
        }
        return stack.has(ModCinematicDataComponents.CASTING_IMPLEMENT.get())
                || stack.has(ModCinematicDataComponents.SPELL_CONTAINER.get())
                || isAnyScroll(stack);
    }

    private static boolean isAnyScroll(ItemStack stack) {
        return stack != null && !stack.isEmpty()
                && (stack.getItem() instanceof SpellScrollItem
                || stack.has(ModCinematicDataComponents.SPELL_SCROLL.get()));
    }

    private static boolean isStackGargantuaScroll(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return false;
        }
        if (stack.getItem() instanceof GargantuaScrollItem) {
            return true;
        }
        SpellScrollData scrollData = SpellScrollItem.getScrollData(stack);
        return scrollData != null && GargantuaSpell.ID.equals(scrollData.spellId());
    }

    private static boolean isSelectedInContainer(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return false;
        }
        SpellContainerData container = stack.get(ModCinematicDataComponents.SPELL_CONTAINER.get());
        if (container == null || container.isEmpty()) {
            return false;
        }
        Optional<SpellSlotEntry> selected = container.getSelectedSpell();
        return selected.isPresent() && GargantuaSpell.ID.equals(selected.get().spellId());
    }

    private static void updateSmoothedTarget(Minecraft mc, float partialTick) {
        if (mc.level == null || mc.player == null) {
            return;
        }
        Vec3 rawTargetPos = GargantuaSpell.computeTargetPosition(mc.level, mc.player, partialTick);
        Vec3 rawSpinAxis = GargantuaSpell.computeSpinAxis(mc.player, rawTargetPos, partialTick);

        long now = System.nanoTime();
        double dtSec = lastSmoothNanos == 0L ? (1.0D / 60.0D) : Math.clamp((now - lastSmoothNanos) * 1.0E-9D, 0.0D, 0.25D);
        lastSmoothNanos = now;

        if (smoothedTargetPos == null || smoothedTargetPos.distanceToSqr(rawTargetPos) > 64.0D) {
            smoothedTargetPos = rawTargetPos;
            smoothedSpinAxis = rawSpinAxis;
        } else {
            double alpha = 1.0D - Math.exp(-30.65D * dtSec);
            smoothedTargetPos = smoothedTargetPos.lerp(rawTargetPos, alpha);
            Vec3 lerpedAxis = smoothedSpinAxis.lerp(rawSpinAxis, alpha);
            smoothedSpinAxis = lerpedAxis.lengthSqr() > 1.0E-6D ? lerpedAxis.normalize() : rawSpinAxis;
        }
        smoothedGroundTarget = computeGroundTarget(mc, smoothedTargetPos);
    }

    private static Vec3 computeGroundTarget(Minecraft mc, Vec3 targetPos) {
        if (mc == null || mc.level == null || mc.player == null || targetPos == null) {
            return targetPos != null ? targetPos.subtract(0.0D, 16.0D, 0.0D) : Vec3.ZERO;
        }
        Vec3 downEnd = targetPos.subtract(0.0D, 128.0D, 0.0D);
        HitResult groundHit = mc.level.clip(new ClipContext(
                targetPos, downEnd, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, mc.player));
        if (groundHit.getType() != HitResult.Type.MISS) {
            return groundHit.getLocation();
        }
        return targetPos.subtract(0.0D, 16.0D, 0.0D);
    }

    private static void drawLocalSphere(
            VertexConsumer vc, Matrix4f m, float radius, int rings, int sectors,
            float castProgress, float pulse, float fade
    ) {
        Vector3f normVec = new Vector3f();
        for (int r = 0; r < rings; r++) {
            double phi1 = Math.PI * ((double) r / rings - 0.5D);
            double phi2 = Math.PI * ((double) (r + 1) / rings - 0.5D);
            float ny1 = (float) Math.sin(phi1);
            float ny2 = (float) Math.sin(phi2);
            double c1 = Math.cos(phi1);
            double c2 = Math.cos(phi2);
            float v1 = (float) r / rings;
            float v2 = (float) (r + 1) / rings;

            for (int s = 0; s < sectors; s++) {
                double th1 = (2.0D * Math.PI * s) / sectors;
                double th2 = (2.0D * Math.PI * (s + 1)) / sectors;
                float u1 = (float) s / sectors;
                float u2 = (float) (s + 1) / sectors;
                float uMid = 0.5F * (u1 + u2);

                float nx11 = (float) (c1 * Math.cos(th1));
                float nz11 = (float) (c1 * Math.sin(th1));
                float nx12 = (float) (c1 * Math.cos(th2));
                float nz12 = (float) (c1 * Math.sin(th2));
                float nx21 = (float) (c2 * Math.cos(th1));
                float nz21 = (float) (c2 * Math.sin(th1));
                float nx22 = (float) (c2 * Math.cos(th2));
                float nz22 = (float) (c2 * Math.sin(th2));

                if (r < rings - 1) {
                    emitSphereVertex(vc, m, normVec, nx11, ny1, nz11, radius, r == 0 ? uMid : u1, v1, castProgress, pulse, fade);
                    emitSphereVertex(vc, m, normVec, nx21, ny2, nz21, radius, u1, v2, castProgress, pulse, fade);
                    emitSphereVertex(vc, m, normVec, nx22, ny2, nz22, radius, u2, v2, castProgress, pulse, fade);
                }
                if (r > 0) {
                    emitSphereVertex(vc, m, normVec, nx11, ny1, nz11, radius, u1, v1, castProgress, pulse, fade);
                    emitSphereVertex(vc, m, normVec, nx22, ny2, nz22, radius, r == rings - 1 ? uMid : u2, v2, castProgress, pulse, fade);
                    emitSphereVertex(vc, m, normVec, nx12, ny1, nz12, radius, u2, v1, castProgress, pulse, fade);
                }
            }
        }
    }

    private static void emitSphereVertex(
            VertexConsumer vc, Matrix4f m, Vector3f normVec,
            float nx, float ny, float nz, float radius,
            float u, float v, float castProgress, float pulse, float fade
    ) {
        m.transformDirection(nx, ny, nz, normVec);
        if (normVec.lengthSquared() > 1.0E-8F) {
            normVec.normalize();
        } else {
            normVec.set(nx, ny, nz);
        }
        vc.addVertex(m, nx * radius, ny * radius, nz * radius)
                .setUv(u, v)
                .setColor(castProgress, pulse, 0.0F, fade)
                .setNormal(normVec.x, normVec.y, normVec.z);
    }

    private static void drawHorizontalCircle(
            VertexConsumer b, Matrix4f m, Vec3 relCenter,
            Vec3 center, double radius, int segments,
            double width, float alpha, float r, float g, float blue
    ) {
        Vec3 worldX = new Vec3(1.0D, 0.0D, 0.0D);
        Vec3 worldZ = new Vec3(0.0D, 0.0D, 1.0D);
        for (int i = 0; i < segments; i++) {
            double a1 = (i * Math.PI * 2.0D) / segments;
            double a2 = ((i + 1) * Math.PI * 2.0D) / segments;
            Vec3 p1 = center.add(worldX.scale(Math.cos(a1) * radius)).add(worldZ.scale(Math.sin(a1) * radius));
            Vec3 p2 = center.add(worldX.scale(Math.cos(a2) * radius)).add(worldZ.scale(Math.sin(a2) * radius));
            billboardLine(b, m, relCenter, p1, p2, width, alpha, r, g, blue);
        }
    }

    private static void billboardLine(
            VertexConsumer b, Matrix4f m, Vec3 relCenter,
            Vec3 a, Vec3 c, double width,
            float alpha, float r, float g, float blue
    ) {
        Vec3 viewVec = a.add(relCenter);
        Vec3 cross = c.subtract(a).cross(viewVec);
        if (cross.lengthSqr() < 1.0E-7D) {
            cross = new Vec3(0.0D, 1.0D, 0.0D);
        } else {
            cross = cross.normalize();
        }
        Vec3 side = cross.scale(width);
        tri(b, m, a.subtract(side), a.add(side), c.add(side), r, g, blue, alpha);
        tri(b, m, a.subtract(side), c.add(side), c.subtract(side), r, g, blue, alpha);
    }

    private static void tri(
            VertexConsumer b, Matrix4f m, Vec3 a, Vec3 c, Vec3 d,
            float r, float g, float blue, float alpha
    ) {
        float rc = Math.clamp(r, 0.0F, 1.0F);
        float gc = Math.clamp(g, 0.0F, 1.0F);
        float bc = Math.clamp(blue, 0.0F, 1.0F);
        float ac = Math.clamp(alpha, 0.0F, 1.0F);
        b.addVertex(m, (float) a.x, (float) a.y, (float) a.z).setColor(rc, gc, bc, ac);
        b.addVertex(m, (float) c.x, (float) c.y, (float) c.z).setColor(rc, gc, bc, ac);
        b.addVertex(m, (float) d.x, (float) d.y, (float) d.z).setColor(rc, gc, bc, ac);
    }
}
