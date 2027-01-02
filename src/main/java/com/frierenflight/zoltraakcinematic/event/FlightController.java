// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.event;

import com.frierenflight.zoltraakcinematic.api.event.FlightManaDrainEvent;
import com.frierenflight.zoltraakcinematic.api.event.ZoltraakNeoForgeEvents;
import com.frierenflight.zoltraakcinematic.arcane.ArcaneServices;
import com.frierenflight.zoltraakcinematic.arcane.data.ArcanePlayerData;
import com.frierenflight.zoltraakcinematic.config.ZoltraakCinematicConfig;
import com.frierenflight.zoltraakcinematic.logic.FlightMath;
import com.frierenflight.zoltraakcinematic.logic.SpellMath;
import com.frierenflight.zoltraakcinematic.platform.Services;
import com.frierenflight.zoltraakcinematic.registry.ModCinematicMobEffects;
import com.frierenflight.zoltraakcinematic.spell.FernBarrageSpell;
import com.frierenflight.zoltraakcinematic.spell.SpellRuleChecks;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * FlightController (MC 26.4 / Standalone Arcane Core):
 * Flight mechanics, exponential speed/altitude mana consumption, ability sync, fall-damage immunity,
 * and landing protection.
 */
public final class FlightController {
    private static final String LANDING_PROT_TAG = "zoltraak_flight_landing_prot";
    private static final Set<UUID> activeFlyers = ConcurrentHashMap.newKeySet();
    private static final Set<UUID> landingProtection = ConcurrentHashMap.newKeySet();

    private record CachedGroundHeight(ResourceKey<Level> dimension, double sampleX, double sampleY, double sampleZ,
                                      long sampleTick, double heightAboveGround) {}
    private static final Map<UUID, CachedGroundHeight> GROUND_HEIGHT_CACHE = new ConcurrentHashMap<>();

    private record CachedFlightDrainMult(ResourceKey<Level> dimension, long sampleTick, float drainMultiplier) {}
    private static final Map<UUID, CachedFlightDrainMult> FLIGHT_DRAIN_EVENT_CACHE = new ConcurrentHashMap<>();

    private FlightController() {}

    public static void clearAll() {
        activeFlyers.clear();
        landingProtection.clear();
        GROUND_HEIGHT_CACHE.clear();
        FLIGHT_DRAIN_EVENT_CACHE.clear();
    }

    public static boolean shouldRefreshGroundHeight(boolean sameDimension, long nowTick, long lastSampleTick,
                                                    double curX, double curY, double curZ,
                                                    double lastX, double lastY, double lastZ) {
        return FlightMath.shouldRefreshGroundHeight(sameDimension, nowTick, lastSampleTick,
                curX, curY, curZ, lastX, lastY, lastZ);
    }

    public static boolean isAirborneForAutoFlight(boolean onGround, boolean inWater, boolean inLava,
                                                  boolean passenger, boolean fallFlying, boolean onClimbable) {
        return FlightMath.isAirborneForAutoFlight(onGround, inWater, inLava, passenger, fallFlying, onClimbable);
    }

    public static float computeBaseManaPerSec(int spellLevel, double baseManaPerSec, double manaSavePerLevel) {
        return FlightMath.computeBaseManaPerSec(spellLevel, baseManaPerSec, manaSavePerLevel);
    }

    public static float computeSpeedMultiplier(double speed, boolean sprinting, boolean scalingEnabled,
                                               double speedCostPower, double maxSpeedScale) {
        return FlightMath.computeSpeedMultiplier(speed, sprinting, scalingEnabled, speedCostPower, maxSpeedScale);
    }

    public static float computeHeightMultiplier(double heightAboveGround, double verticalClimb, boolean scalingEnabled,
                                                double heightCostPower, double maxHeightScale) {
        return FlightMath.computeHeightMultiplier(heightAboveGround, verticalClimb, scalingEnabled, heightCostPower, maxHeightScale);
    }

    public static float computeFlightDrainPerTick(int spellLevel, double speed, double verticalClimb, boolean sprinting,
                                                  double heightAboveGround, boolean scalingEnabled,
                                                  double baseManaPerSec, double manaSavePerLevel,
                                                  double speedCostPower, double maxSpeedScale,
                                                  double heightCostPower, double maxHeightScale) {
        return FlightMath.computeFlightDrainPerTick(spellLevel, speed, verticalClimb, sprinting,
                heightAboveGround, scalingEnabled, baseManaPerSec, manaSavePerLevel,
                speedCostPower, maxSpeedScale, heightCostPower, maxHeightScale);
    }

    public static void enableFlight(ServerPlayer player) {
        player.getAbilities().mayfly = true;
        player.getAbilities().flying = true;
        player.onUpdateAbilities();
        player.resetFallDistance();
        UUID id = player.getUUID();
        activeFlyers.add(id);
        GROUND_HEIGHT_CACHE.remove(id);
        FLIGHT_DRAIN_EVENT_CACHE.remove(id);
        landingProtection.remove(id);
        player.getPersistentData().remove(LANDING_PROT_TAG);

        if (player.onGround()) {
            player.setDeltaMovement(player.getDeltaMovement().add(0, 0.45, 0));
            player.needsSync = true;
        }
    }

    public static void disableFlight(ServerPlayer player) {
        UUID id = player.getUUID();
        activeFlyers.remove(id);
        GROUND_HEIGHT_CACHE.remove(id);
        FLIGHT_DRAIN_EVENT_CACHE.remove(id);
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
        player.resetFallDistance();
    }

    public static void onPlayerLoggedOut(Player player) {
        if (player != null) {
            UUID id = player.getUUID();
            activeFlyers.remove(id);
            GROUND_HEIGHT_CACHE.remove(id);
            FLIGHT_DRAIN_EVENT_CACHE.remove(id);
            FernBarrageSpell.clearAutoTarget(id);
            landingProtection.remove(id);
        }
    }

    public static void onPlayerLoggedIn(ServerPlayer player) {
        Services.PLATFORM.syncServerConfig(player);
        if (player.hasEffect(ModCinematicMobEffects.FLIGHT)) {
            enableFlight(player);
        } else if (player.getPersistentData().getBooleanOr(LANDING_PROT_TAG, false)) {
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
                || player.getPersistentData().getBooleanOr(LANDING_PROT_TAG, false);
        if (hasFlightOrProt) {
            player.getPersistentData().remove(LANDING_PROT_TAG);
            player.resetFallDistance();
            return true;
        }
        return false;
    }

    public static void onServerPlayerTick(ServerPlayer player) {
        if (player.onGround()) {
            if (landingProtection.remove(player.getUUID()) || player.getPersistentData().contains(LANDING_PROT_TAG)) {
                player.getPersistentData().remove(LANDING_PROT_TAG);
            }
        }

        if (player.hasEffect(ModCinematicMobEffects.FLIGHT)) {
            if (SpellRuleChecks.isFlightDimensionRestricted(player)) {
                player.removeEffect(ModCinematicMobEffects.FLIGHT);
                disableFlight(player);
                int safeTicks = ZoltraakCinematicConfig.getEmptyManaSafeTicks();
                if (safeTicks > 0) {
                    player.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, safeTicks, 0, false, false, false));
                }
                ServerLevel sl = player.level();
                sl.playSound(null, player.blockPosition(), SoundEvents.BEACON_DEACTIVATE, SoundSource.PLAYERS, 1.0f, 1.4f);
                player.sendOverlayMessage(
                        Component.translatable("ui.zoltraak_cinematic.dimension_flight_disabled").withStyle(ChatFormatting.RED));
                return;
            }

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

            if (ZoltraakCinematicConfig.isAutoFlyInAir() && isAirborne && !isFlying) {
                player.getAbilities().flying = true;
                player.onUpdateAbilities();
                isFlying = true;
            }

            if (isFlying || isAirborne) {
                player.resetFallDistance();

                MobEffectInstance flightEffect = player.getEffect(ModCinematicMobEffects.FLIGHT);
                int spellLevel = (flightEffect != null ? flightEffect.getAmplifier() : 0) + 1;

                double dx = player.getX() - player.xOld;
                double dy = player.getY() - player.yOld;
                double dz = player.getZ() - player.zOld;
                double displacementSpeed = Math.sqrt(dx * dx + dy * dy + dz * dz);

                Vec3 vel = player.getDeltaMovement();
                double speed = Math.max(vel.length(), displacementSpeed);
                double verticalClimb = Math.max(vel.y, dy);

                boolean scalingEnabled = ZoltraakCinematicConfig.isScaleCostWithMotion();
                Vec3 start = player.position();
                double heightAboveGround = sampleGroundHeightCached(player, start);

                float drainThisTick = computeFlightDrainPerTick(
                        spellLevel, speed, verticalClimb, player.isSprinting(), heightAboveGround, scalingEnabled,
                        ZoltraakCinematicConfig.getBaseManaPerSec(), ZoltraakCinematicConfig.getManaSavePerLevel(),
                        ZoltraakCinematicConfig.getSpeedCostPower(), ZoltraakCinematicConfig.getMaxSpeedScale(),
                        ZoltraakCinematicConfig.getHeightCostPower(), ZoltraakCinematicConfig.getMaxHeightScale());

                if (!player.isCreative()) {
                    float eventDrainMult = sampleFlightDrainMultiplierCached(player, spellLevel, heightAboveGround, drainThisTick);
                    drainThisTick *= eventDrainMult;

                    if (drainThisTick > 0.0f) {
                        ArcanePlayerData arcaneData = ArcaneServices.get().getPlayerData(player);
                        float currentMana = arcaneData.getMana();

                        if (currentMana < drainThisTick) {
                            player.removeEffect(ModCinematicMobEffects.FLIGHT);
                            disableFlight(player);
                            arcaneData.setMana(0.0f);
                            Services.PLATFORM.syncPlayerMana(player, arcaneData);

                            int emergencyTicks = ZoltraakCinematicConfig.getEmptyManaSafeTicks();
                            if (emergencyTicks > 0) {
                                player.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, emergencyTicks, 0, false, false, false));
                            }

                            ServerLevel sl = player.level();
                            sl.playSound(null, player.blockPosition(), SoundEvents.BEACON_DEACTIVATE, SoundSource.PLAYERS, 1.2f, 1.6f);
                            sl.playSound(null, player.blockPosition(), SoundEvents.FIRE_EXTINGUISH, SoundSource.PLAYERS, 0.8f, 1.4f);

                            player.sendOverlayMessage(
                                    Component.translatable("ui.zoltraak_cinematic.flight_mana_depleted")
                                            .withStyle(ChatFormatting.RED, ChatFormatting.BOLD));
                            return;
                        } else {
                            arcaneData.setMana(currentMana - drainThisTick);
                            if (player.tickCount % 4 == 0) {
                                Services.PLATFORM.syncPlayerMana(player, arcaneData);
                            }
                        }
                    }
                }
            } else {
                player.resetFallDistance();
            }
        } else {
            if (activeFlyers.contains(player.getUUID())) {
                disableFlight(player);
            }
        }
    }

    private static float sampleFlightDrainMultiplierCached(ServerPlayer player, int spellLevel,
                                                           double heightAboveGround, float baseDrainPerTick) {
        UUID id = player.getUUID();
        ResourceKey<Level> dim = player.level().dimension();
        long nowTick = player.level().getGameTime();
        CachedFlightDrainMult cached = FLIGHT_DRAIN_EVENT_CACHE.get(id);
        if (cached != null && !SpellMath.shouldRefreshFlightDrainEvent(dim.equals(cached.dimension()), nowTick, cached.sampleTick())) {
            return cached.drainMultiplier();
        }
        FlightManaDrainEvent event = ZoltraakNeoForgeEvents.post(new FlightManaDrainEvent(
                player.level(), player, spellLevel, heightAboveGround, baseDrainPerTick));
        float mult = event.isCanceled() ? 0.0f : event.getDrainMultiplier();
        FLIGHT_DRAIN_EVENT_CACHE.put(id, new CachedFlightDrainMult(dim, nowTick, mult));
        return mult;
    }

    private static double sampleGroundHeightCached(ServerPlayer player, Vec3 start) {
        UUID id = player.getUUID();
        ResourceKey<Level> dim = player.level().dimension();
        long nowTick = player.level().getGameTime();
        CachedGroundHeight cached = GROUND_HEIGHT_CACHE.get(id);
        if (cached != null && !shouldRefreshGroundHeight(
                dim.equals(cached.dimension()), nowTick, cached.sampleTick(),
                start.x, start.y, start.z,
                cached.sampleX(), cached.sampleY(), cached.sampleZ())) {
            return cached.heightAboveGround();
        }
        Vec3 end = new Vec3(start.x, Math.max(player.level().getMinY(), start.y - 128.0), start.z);
        BlockHitResult hit = player.level().clip(new ClipContext(start, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.ANY, player));
        double heightAboveGround = (hit.getType() == HitResult.Type.BLOCK) ? Math.max(0.0, start.y - hit.getLocation().y) : 128.0;
        GROUND_HEIGHT_CACHE.put(id, new CachedGroundHeight(dim, start.x, start.y, start.z, nowTick, heightAboveGround));
        return heightAboveGround;
    }
}
