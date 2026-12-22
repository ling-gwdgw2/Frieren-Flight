// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.event;

import com.frierenflight.zoltraakcinematic.config.ZoltraakCinematicConfig;
import com.frierenflight.zoltraakcinematic.platform.Services;
import com.frierenflight.zoltraakcinematic.registry.ModCinematicMobEffects;
import io.redspace.ironsspellbooks.api.magic.MagicData;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * FlightController
 * Shared loader-neutral flight mechanics, exponential speed/altitude mana consumption,
 * ability synchronization, fall-damage immunity, landing protection, and action bar HUD.
 */
public final class FlightController {
    private static final String LANDING_PROT_TAG = "zoltraak_flight_landing_prot";
    private static final Set<UUID> activeFlyers = ConcurrentHashMap.newKeySet();
    private static final Set<UUID> landingProtection = ConcurrentHashMap.newKeySet();

    private FlightController() {
    }

    public static void clearAll() {
        activeFlyers.clear();
        landingProtection.clear();
    }

    public static boolean isAirborneForAutoFlight(boolean onGround, boolean inWater, boolean inLava,
                                                  boolean passenger, boolean fallFlying, boolean onClimbable) {
        return !onGround && !inWater && !inLava && !passenger && !fallFlying && !onClimbable;
    }

    public static float computeBaseManaPerSec(int spellLevel, double baseManaPerSec, double manaSavePerLevel) {
        return (float) Math.max(1.0, baseManaPerSec - (spellLevel - 1) * manaSavePerLevel);
    }

    public static float computeSpeedMultiplier(double speed, boolean sprinting, boolean scalingEnabled,
                                               double speedCostPower, double maxSpeedScale) {
        float speedMult = 1.0f;
        if (scalingEnabled && speed > 0.10) {
            double excess = speed - 0.10;
            speedMult += (float) Math.pow(excess / 0.18, speedCostPower);
        }
        if (sprinting) {
            speedMult += 0.5f;
        }
        return (float) Math.min(speedMult, maxSpeedScale);
    }

    public static float computeHeightMultiplier(double heightAboveGround, double verticalClimb, boolean scalingEnabled,
                                                double heightCostPower, double maxHeightScale) {
        float heightMult = 1.0f;
        if (scalingEnabled && heightAboveGround > 3.0) {
            double hExcess = heightAboveGround - 3.0;
            heightMult += (float) Math.pow(hExcess / 10.0, heightCostPower);
        }
        if (scalingEnabled && verticalClimb > 0.05) {
            heightMult += (float) (verticalClimb * 3.0);
        }
        return (float) Math.min(heightMult, maxHeightScale);
    }

    public static float computeFlightDrainPerTick(int spellLevel, double speed, double verticalClimb, boolean sprinting,
                                                  double heightAboveGround, boolean scalingEnabled,
                                                  double baseManaPerSec, double manaSavePerLevel,
                                                  double speedCostPower, double maxSpeedScale,
                                                  double heightCostPower, double maxHeightScale) {
        float basePerTick = computeBaseManaPerSec(spellLevel, baseManaPerSec, manaSavePerLevel) / 20.0f;
        float speedMult = computeSpeedMultiplier(speed, sprinting, scalingEnabled, speedCostPower, maxSpeedScale);
        float heightMult = computeHeightMultiplier(heightAboveGround, verticalClimb, scalingEnabled, heightCostPower, maxHeightScale);
        float totalMult = 1.0f + (speedMult - 1.0f) + (heightMult - 1.0f);
        return basePerTick * totalMult;
    }

    public static void enableFlight(ServerPlayer player) {
        player.getAbilities().mayfly = true;
        player.getAbilities().flying = true;
        player.onUpdateAbilities();
        player.fallDistance = 0.0f;
        UUID id = player.getUUID();
        activeFlyers.add(id);
        landingProtection.remove(id);
        player.getPersistentData().remove(LANDING_PROT_TAG);

        if (player.onGround()) {
            player.setDeltaMovement(player.getDeltaMovement().add(0, 0.45, 0));
            player.hurtMarked = true;
        }
    }

    public static void disableFlight(ServerPlayer player) {
        UUID id = player.getUUID();
        activeFlyers.remove(id);
        if (!player.onGround()) {
            landingProtection.add(id);
            player.getPersistentData().putBoolean(LANDING_PROT_TAG, true);
        } else {
            landingProtection.remove(id);
            player.getPersistentData().remove(LANDING_PROT_TAG);
        }

        if (!player.isCreative() && !player.isSpectator()) {
            player.getAbilities().flying = false;
            player.getAbilities().mayfly = false;
            player.onUpdateAbilities();
        }
        player.fallDistance = 0.0f;
    }

    public static void onPlayerLoggedOut(Player player) {
        if (player != null) {
            UUID id = player.getUUID();
            activeFlyers.remove(id);
            // Landing protection for players who legitimately disabled flight mid-air is persisted via NBT
            // (LANDING_PROT_TAG), so clear in-memory sets cleanly on logout to prevent unbounded leaks.
            landingProtection.remove(id);
        }
    }

    public static void onPlayerLoggedIn(ServerPlayer player) {
        if (player.hasEffect(ModCinematicMobEffects.FLIGHT)) {
            enableFlight(player);
        } else if (player.getPersistentData().getBoolean(LANDING_PROT_TAG)) {
            if (!player.onGround()) {
                landingProtection.add(player.getUUID());
            } else {
                player.getPersistentData().remove(LANDING_PROT_TAG);
            }
        }
    }

    public static boolean shouldCancelFallDamage(ServerPlayer player) {
        UUID id = player.getUUID();
        boolean hasFlightOrProt = player.hasEffect(ModCinematicMobEffects.FLIGHT)
                || activeFlyers.contains(id)
                || landingProtection.remove(id)
                || player.getPersistentData().getBoolean(LANDING_PROT_TAG);
        if (hasFlightOrProt) {
            player.getPersistentData().remove(LANDING_PROT_TAG);
            player.fallDistance = 0.0f;
            return true;
        }
        return false;
    }

    public static void onServerPlayerTick(ServerPlayer player) {
        // Clear landing protection once player is grounded
        if (player.onGround()) {
            if (landingProtection.remove(player.getUUID()) || player.getPersistentData().contains(LANDING_PROT_TAG)) {
                player.getPersistentData().remove(LANDING_PROT_TAG);
            }
        }

        if (player.hasEffect(ModCinematicMobEffects.FLIGHT)) {
            if (!player.getAbilities().mayfly) {
                player.getAbilities().mayfly = true;
                player.onUpdateAbilities();
            }
            activeFlyers.add(player.getUUID());

            boolean isFlying = player.getAbilities().flying;
            boolean isAirborne = isAirborneForAutoFlight(
                    player.onGround(),
                    player.isInWater(),
                    player.isInLava(),
                    player.isPassenger(),
                    player.isFallFlying(),
                    player.onClimbable()
            );

            // Seamless auto-float engagement when in mid-air
            if (ZoltraakCinematicConfig.isAutoFlyInAir() && isAirborne && !isFlying) {
                player.getAbilities().flying = true;
                player.onUpdateAbilities();
                isFlying = true;
            }

            if (isFlying || isAirborne) {
                player.fallDistance = 0.0f;

                int spellLevel = player.getEffect(ModCinematicMobEffects.FLIGHT).getAmplifier() + 1;

                // Accurate movement velocity (calculates actual tick displacement on server)
                double dx = player.getX() - player.xOld;
                double dy = player.getY() - player.yOld;
                double dz = player.getZ() - player.zOld;
                double displacementSpeed = Math.sqrt(dx * dx + dy * dy + dz * dz);

                Vec3 vel = player.getDeltaMovement();
                double speed = Math.max(vel.length(), displacementSpeed);
                double verticalClimb = Math.max(vel.y, dy);

                boolean scalingEnabled = ZoltraakCinematicConfig.isMotionCostScalingEnabled();
                float speedMult = computeSpeedMultiplier(
                        speed, player.isSprinting(), scalingEnabled,
                        ZoltraakCinematicConfig.getSpeedCostPower(), ZoltraakCinematicConfig.getMaxSpeedScale());

                // Exponential Altitude Multiplier (Height above ground)
                Vec3 start = player.position();
                Vec3 end = new Vec3(start.x, Math.max(player.level().getMinBuildHeight(), start.y - 128.0), start.z);
                BlockHitResult hit = player.level().clip(new ClipContext(start, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.ANY, player));
                double heightAboveGround = (hit.getType() == HitResult.Type.BLOCK) ? Math.max(0.0, start.y - hit.getLocation().y) : 128.0;

                float drainThisTick = computeFlightDrainPerTick(
                        spellLevel, speed, verticalClimb, player.isSprinting(), heightAboveGround, scalingEnabled,
                        ZoltraakCinematicConfig.getBaseManaPerSec(), ZoltraakCinematicConfig.getManaSavePerLevel(),
                        ZoltraakCinematicConfig.getSpeedCostPower(), ZoltraakCinematicConfig.getMaxSpeedScale(),
                        ZoltraakCinematicConfig.getHeightCostPower(), ZoltraakCinematicConfig.getMaxHeightScale());

                if (!player.isCreative()) {
                    MagicData magicData = MagicData.getPlayerMagicData(player);
                    float currentMana = magicData.getMana();

                    if (currentMana < drainThisTick) {
                        // MANA DEPLETED! Collapse flight spell
                        player.removeEffect(ModCinematicMobEffects.FLIGHT);
                        disableFlight(player);
                        magicData.setMana(0.0f);
                        Services.PLATFORM.syncPlayerMana(player, magicData);

                        // Safe slow-falling buffer on empty mana
                        int emergencyTicks = ZoltraakCinematicConfig.getEmptyManaSafeTicks();
                        if (emergencyTicks > 0) {
                            player.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, emergencyTicks, 0, false, false, false));
                        }

                        ServerLevel sl = player.serverLevel();
                        sl.playSound(null, player.blockPosition(), SoundEvents.BEACON_DEACTIVATE, SoundSource.PLAYERS, 1.2f, 1.6f);
                        sl.playSound(null, player.blockPosition(), SoundEvents.FIRE_EXTINGUISH, SoundSource.PLAYERS, 0.8f, 1.4f);

                        player.displayClientMessage(
                                Component.translatable("ui.zoltraak_cinematic.flight_mana_depleted").withStyle(ChatFormatting.RED, ChatFormatting.BOLD),
                                true
                        );
                        return;
                    } else {
                        magicData.setMana(currentMana - drainThisTick);
                        if (player.tickCount % 4 == 0) {
                            Services.PLATFORM.syncPlayerMana(player, magicData);
                        }
                    }
                }

                // Action Bar Flight HUD
                if (ZoltraakCinematicConfig.isFlightHudEnabled() && player.tickCount % 8 == 0) {
                    float drainPerSec = drainThisTick * 20.0f;
                    Component hud = Component.translatable(
                            "ui.zoltraak_cinematic.flight_hud",
                            String.format(Locale.ROOT, "%.0f", drainPerSec),
                            String.format(Locale.ROOT, "%.0f", heightAboveGround),
                            String.format(Locale.ROOT, "%.1f", speedMult));
                    player.displayClientMessage(hud, true);
                }
            } else {
                player.fallDistance = 0.0f;
            }
        } else {
            if (activeFlyers.contains(player.getUUID())) {
                disableFlight(player);
            }
        }
    }
}
