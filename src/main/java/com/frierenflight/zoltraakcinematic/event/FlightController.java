// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.event;

import com.frierenflight.zoltraakcinematic.api.event.FlightManaDrainEvent;
import com.frierenflight.zoltraakcinematic.config.ZoltraakCinematicConfig;
import com.frierenflight.zoltraakcinematic.logic.SpellMath;
import com.frierenflight.zoltraakcinematic.platform.Services;
import com.frierenflight.zoltraakcinematic.registry.ModCinematicMobEffects;
import com.frierenflight.zoltraakcinematic.spell.FernBarrageSpell;
import com.frierenflight.zoltraakcinematic.spell.SpellRuleChecks;
import io.redspace.ironsspellbooks.api.magic.MagicData;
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
import net.neoforged.neoforge.common.NeoForge;

import java.util.Map;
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
    private static final String EXTERNAL_MAYFLY_TAG = "zoltraak_flight_ext_mayfly";
    private static final Set<UUID> activeFlyers = ConcurrentHashMap.newKeySet();
    private static final Set<UUID> landingProtection = ConcurrentHashMap.newKeySet();

    private record CachedGroundHeight(ResourceKey<Level> dimension, double sampleX, double sampleY, double sampleZ,
                                      long sampleTick, double heightAboveGround) {}
    private static final Map<UUID, CachedGroundHeight> GROUND_HEIGHT_CACHE = new ConcurrentHashMap<>();

    private record CachedFlightDrainMult(ResourceKey<Level> dimension, long sampleTick, float drainMultiplier) {}
    private static final Map<UUID, CachedFlightDrainMult> FLIGHT_DRAIN_EVENT_CACHE = new ConcurrentHashMap<>();

    private FlightController() {
    }

    public static void clearAll() {
        activeFlyers.clear();
        landingProtection.clear();
        GROUND_HEIGHT_CACHE.clear();
        FLIGHT_DRAIN_EVENT_CACHE.clear();
    }

    /**
     * Determines whether a cached ground-height raycast sample must be refreshed based on
     * dimension changes, tick rollback/TTL (4 ticks), vertical shift (>= 1.5b), or horizontal shift (>= 2.0b).
     */
    public static boolean shouldRefreshGroundHeight(boolean sameDimension, long nowTick, long lastSampleTick,
                                                    double curX, double curY, double curZ,
                                                    double lastX, double lastY, double lastZ) {
        if (!sameDimension || nowTick < lastSampleTick || (nowTick - lastSampleTick) >= 4L) {
            return true;
        }
        double dx = curX - lastX;
        double dy = curY - lastY;
        double dz = curZ - lastZ;
        return Math.abs(dy) >= 1.5 || (dx * dx + dz * dz) >= 4.0;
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

    /**
     * Pure rule check determining whether {@link #disableFlight(ServerPlayer)} may safely revoke
     * {@code abilities.mayfly} without stripping flight granted by Creative/Spectator mode or
     * third-party flight mods (Angel Ring, Mekanism MekaSuit, Jetpacks, Ars Nouveau, Origins,
     * {@code NeoForgeMod.CREATIVE_FLIGHT}).
     */
    public static boolean shouldRevokeMayflyOnDisable(boolean creativeOrSpectator,
                                                      boolean hadPreExistingMayfly,
                                                      boolean hasExternalCreativeFlight) {
        return !creativeOrSpectator && !hadPreExistingMayfly && !hasExternalCreativeFlight;
    }

    public static void enableFlight(ServerPlayer player) {
        UUID id = player.getUUID();
        boolean nonCreative = !player.isCreative() && !player.isSpectator();
        if (nonCreative && !activeFlyers.contains(id)) {
            if (player.getAbilities().mayfly) {
                player.getPersistentData().putBoolean(EXTERNAL_MAYFLY_TAG, true);
            } else {
                player.getPersistentData().remove(EXTERNAL_MAYFLY_TAG);
            }
        }
        player.getAbilities().mayfly = true;
        player.getAbilities().flying = true;
        player.onUpdateAbilities();
        player.fallDistance = 0.0f;
        activeFlyers.add(id);
        GROUND_HEIGHT_CACHE.remove(id);
        FLIGHT_DRAIN_EVENT_CACHE.remove(id);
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
        GROUND_HEIGHT_CACHE.remove(id);
        FLIGHT_DRAIN_EVENT_CACHE.remove(id);
        boolean hadPreExistingMayfly = player.getPersistentData().getBoolean(EXTERNAL_MAYFLY_TAG);
        player.getPersistentData().remove(EXTERNAL_MAYFLY_TAG);
        boolean hasExternalAttr = Services.PLATFORM.hasExternalCreativeFlight(player);
        boolean revokeMayfly = shouldRevokeMayflyOnDisable(
                player.isCreative() || player.isSpectator(),
                hadPreExistingMayfly,
                hasExternalAttr
        );
        if (revokeMayfly && !player.onGround()) {
            landingProtection.add(id);
            player.getPersistentData().putBoolean(LANDING_PROT_TAG, true);
        } else {
            landingProtection.remove(id);
            player.getPersistentData().remove(LANDING_PROT_TAG);
        }

        if (revokeMayfly) {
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
            GROUND_HEIGHT_CACHE.remove(id);
            FLIGHT_DRAIN_EVENT_CACHE.remove(id);
            FernBarrageSpell.clearAutoTarget(id);
            // Landing protection for players who legitimately disabled flight mid-air is persisted via NBT
            // (LANDING_PROT_TAG), so clear in-memory sets cleanly on logout to prevent unbounded leaks.
            landingProtection.remove(id);
        }
    }

    public static void onPlayerLoggedIn(ServerPlayer player) {
        // Sync authoritative gameplay balance values to remote clients on login (single shared spot for both loaders)
        Services.PLATFORM.syncServerConfig(player);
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
            // Auto-disable Flight with safe Slow Falling if a non-Creative player enters a flight-disabled dimension
            if (SpellRuleChecks.isFlightDimensionRestricted(player)) {
                player.removeEffect(ModCinematicMobEffects.FLIGHT);
                disableFlight(player);
                int safeTicks = ZoltraakCinematicConfig.getEmptyManaSafeTicks();
                if (safeTicks > 0) {
                    player.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, safeTicks, 0, false, false, false));
                }
                ServerLevel sl = player.serverLevel();
                sl.playSound(null, player.blockPosition(), SoundEvents.BEACON_DEACTIVATE, SoundSource.PLAYERS, 1.0f, 1.4f);
                player.displayClientMessage(
                        Component.translatable("ui.zoltraak_cinematic.dimension_flight_disabled").withStyle(ChatFormatting.RED),
                        true
                );
                return;
            }

            if (!player.getAbilities().mayfly) {
                // If an external flight mod revoked mayfly while Flight Magic was already active
                // (e.g. player unequipped an Angel Ring mid-flight), drop the external-flight flag
                // so disabling Flight Magic later cleanly revokes mayfly with zero exploit.
                if (activeFlyers.contains(player.getUUID())) {
                    player.getPersistentData().remove(EXTERNAL_MAYFLY_TAG);
                }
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

                // Exponential Altitude Multiplier (Height above ground, cached up to 4 ticks per player)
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
                }

                // Flight telemetry is rendered live at 60 FPS by client-side ZoltraakHudRenderer
                // (replaces the old 8-tick plain-text action-bar spam while still respecting showFlightHud).
            } else {
                player.fallDistance = 0.0f;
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
        FlightManaDrainEvent event = new FlightManaDrainEvent(
                player.serverLevel(), player, spellLevel, heightAboveGround, baseDrainPerTick);
        NeoForge.EVENT_BUS.post(event);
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
        Vec3 end = new Vec3(start.x, Math.max(player.level().getMinBuildHeight(), start.y - 128.0), start.z);
        BlockHitResult hit = player.level().clip(new ClipContext(start, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.ANY, player));
        double heightAboveGround = (hit.getType() == HitResult.Type.BLOCK) ? Math.max(0.0, start.y - hit.getLocation().y) : 128.0;
        GROUND_HEIGHT_CACHE.put(id, new CachedGroundHeight(dim, start.x, start.y, start.z, nowTick, heightAboveGround));
        return heightAboveGround;
    }
}
