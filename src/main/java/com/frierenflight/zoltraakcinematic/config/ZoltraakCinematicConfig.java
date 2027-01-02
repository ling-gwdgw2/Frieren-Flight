// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.config;

import com.frierenflight.zoltraakcinematic.logic.ConfigMigrationRules;
import com.frierenflight.zoltraakcinematic.logic.SpellMath;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.common.ModConfigSpec;

import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Common gameplay settings for spells, flight, barriers, bosses, items, and SMP server rules.
 * Supports Shared-JVM-safe remote server snapshot overlay for multiplayer clients.
 */
public class ZoltraakCinematicConfig {
    public static final ModConfigSpec SPEC;

    // --- Internal Schema Migration Version (do not edit manually) ---
    public static final ModConfigSpec.IntValue CONFIG_VERSION;

    // --- Gargantua Black Hole ---
    public static final ModConfigSpec.DoubleValue PULL_RADIUS;
    public static final ModConfigSpec.DoubleValue PULL_STRENGTH;
    public static final ModConfigSpec.DoubleValue TIDAL_DAMAGE;
    public static final ModConfigSpec.DoubleValue BLAST_DAMAGE;
    public static final ModConfigSpec.DoubleValue BLAST_RADIUS;
    public static final ModConfigSpec.DoubleValue GARGANTUA_CAST_RANGE;
    public static final ModConfigSpec.IntValue GARGANTUA_LIFETIME_TICKS;
    public static final ModConfigSpec.DoubleValue GARGANTUA_MAX_TIDAL_DAMAGE_CAP;

    // --- Flight Magic ---
    public static final ModConfigSpec.DoubleValue BASE_MANA_PER_SEC;
    public static final ModConfigSpec.DoubleValue MANA_SAVE_PER_LEVEL;
    public static final ModConfigSpec.BooleanValue SCALE_COST_WITH_MOTION;
    public static final ModConfigSpec.DoubleValue SPEED_COST_POWER;
    public static final ModConfigSpec.DoubleValue MAX_SPEED_SCALE;
    public static final ModConfigSpec.DoubleValue HEIGHT_COST_POWER;
    public static final ModConfigSpec.DoubleValue MAX_HEIGHT_SCALE;
    public static final ModConfigSpec.IntValue EMPTY_MANA_SAFE_TICKS;
    public static final ModConfigSpec.BooleanValue AUTO_FLY_IN_AIR;
    public static final ModConfigSpec.BooleanValue SHOW_FLIGHT_HUD;

    // --- Beams ---
    public static final ModConfigSpec.DoubleValue BEAM_RANGE;
    public static final ModConfigSpec.DoubleValue GREAT_BEAM_RANGE;
    public static final ModConfigSpec.IntValue BEAM_CHARGE_TICKS;
    public static final ModConfigSpec.DoubleValue BEAM_DAMAGE_SCALE;
    public static final ModConfigSpec.DoubleValue BEAM_SPLASH_RADIUS;
    public static final ModConfigSpec.DoubleValue GREAT_BEAM_SPLASH_RADIUS;
    public static final ModConfigSpec.DoubleValue CORRUPTED_BARRIER_MULTIPLIER;
    public static final ModConfigSpec.BooleanValue BREAK_SHIELD_ON_HIT;
    public static final ModConfigSpec.IntValue BLACK_WITHER_TICKS;
    public static final ModConfigSpec.BooleanValue PROTECT_ALLIES;
    public static final ModConfigSpec.BooleanValue BEAM_BREAK_BLOCKS;
    public static final ModConfigSpec.DoubleValue BEAM_BREAK_RADIUS;
    public static final ModConfigSpec.IntValue BEAM_BREAK_DEPTH;
    public static final ModConfigSpec.IntValue CONVERGENT_MAX_CHARGE_TICKS;
    public static final ModConfigSpec.IntValue CONVERGENT_MIN_FIRE_INTERVAL_TICKS;
    public static final ModConfigSpec.DoubleValue CONVERGENT_BASE_MANA_MULTIPLIER;
    public static final ModConfigSpec.DoubleValue CONVERGENT_FULL_CHARGE_MANA_MULTIPLIER;
    public static final ModConfigSpec.DoubleValue CONVERGENT_MAX_DAMAGE_MULTIPLIER;
    public static final ModConfigSpec.DoubleValue CONVERGENT_MAX_SPLASH_MULTIPLIER;

    // --- Barrage ---
    public static final ModConfigSpec.DoubleValue BARRAGE_HOMING;
    public static final ModConfigSpec.DoubleValue BARRAGE_SPEED;
    public static final ModConfigSpec.IntValue BARRAGE_LIFE_TICKS;
    public static final ModConfigSpec.IntValue BARRAGE_FIRE_INTERVAL;
    public static final ModConfigSpec.DoubleValue BARRAGE_DAMAGE_SCALE;
    public static final ModConfigSpec.DoubleValue BARRAGE_SPLASH_RADIUS;
    public static final ModConfigSpec.DoubleValue BARRAGE_MAX_RANGE;

    // --- Defense Barrier ---
    public static final ModConfigSpec.DoubleValue BARRIER_HP_SCALE;
    public static final ModConfigSpec.IntValue BARRIER_DURATION_TICKS;
    public static final ModConfigSpec.BooleanValue BARRIER_BLOCK_ARROWS;
    public static final ModConfigSpec.BooleanValue BARRIER_BLOCK_MAGIC;

    // --- Qual Boss ---
    public static final ModConfigSpec.DoubleValue QUAL_BASE_HEALTH;
    public static final ModConfigSpec.DoubleValue QUAL_HEALTH_PER_PLAYER;
    public static final ModConfigSpec.DoubleValue QUAL_ARMOR;
    public static final ModConfigSpec.DoubleValue QUAL_ARMOR_TOUGHNESS;
    public static final ModConfigSpec.DoubleValue QUAL_DAMAGE_SCALE;
    public static final ModConfigSpec.IntValue QUAL_REST_MIN_TICKS;
    public static final ModConfigSpec.IntValue QUAL_REST_MAX_TICKS;
    public static final ModConfigSpec.DoubleValue QUAL_RESET_DISTANCE;
    public static final ModConfigSpec.IntValue QUAL_CATACLYSMIC_COOLDOWN_TICKS;

    // --- Items & Relics ---
    public static final ModConfigSpec.DoubleValue STAFF_CAST_SPEED_BONUS;
    public static final ModConfigSpec.DoubleValue STAFF_MANA_REGEN_BONUS;
    public static final ModConfigSpec.DoubleValue CHRONOS_WATCH_RADIUS;
    public static final ModConfigSpec.IntValue CHRONOS_WATCH_DURATION_TICKS;
    public static final ModConfigSpec.IntValue CHRONOS_WATCH_COOLDOWN_SEC;

    // --- Explosion Magic ---
    public static final ModConfigSpec.DoubleValue EXPLOSION_DAMAGE_SCALE;
    public static final ModConfigSpec.DoubleValue EXPLOSION_RADIUS;
    public static final ModConfigSpec.BooleanValue EXPLOSION_BREAK_BLOCKS;
    public static final ModConfigSpec.DoubleValue EXPLOSION_CRATER_DEPTH;
    public static final ModConfigSpec.BooleanValue EXPLOSION_VOLCANIC_CRATER;
    public static final ModConfigSpec.BooleanValue EXPLOSION_CRATER_FIRE;
    public static final ModConfigSpec.BooleanValue EXPLOSION_DRAIN_MANA;
    public static final ModConfigSpec.BooleanValue EXPLOSION_EXHAUSTION_ENABLED;
    public static final ModConfigSpec.IntValue EXPLOSION_EXHAUSTION_TICKS;
    public static final ModConfigSpec.IntValue EXPLOSION_CAST_TIME_TICKS;
    public static final ModConfigSpec.DoubleValue EXPLOSION_ANIMATION_SCALE;
    public static final ModConfigSpec.DoubleValue EXPLOSION_CAST_RANGE;

    // --- Server Rules (SMP) ---
    public static final ModConfigSpec.DoubleValue PVP_DAMAGE_MULTIPLIER;
    public static final ModConfigSpec.IntValue MAX_ACTIVE_GARGANTUAS_PER_LEVEL;
    public static final ModConfigSpec.IntValue MAX_ACTIVE_EXPLOSIONS_PER_LEVEL;
    public static final ModConfigSpec.ConfigValue<List<? extends String>> DISABLED_SPELL_DIMENSIONS;
    public static final ModConfigSpec.ConfigValue<List<? extends String>> DISABLED_ULTIMATE_DIMENSIONS;
    public static final ModConfigSpec.ConfigValue<List<? extends String>> DISABLED_FLIGHT_DIMENSIONS;
    public static final ModConfigSpec.BooleanValue ALLOW_INVENTORY_SPELLBOOK_HOTKEYS;
    public static final ModConfigSpec.BooleanValue QUAL_RAID_BONUS_DROPS;
    public static final ModConfigSpec.IntValue GARGANTUA_MAX_ENTITIES_PER_TICK;

    // 10. Spiegel (Water-Mirror Demon) Boss & Clones
    public static final ModConfigSpec.BooleanValue SPIEGEL_ENABLED;
    public static final ModConfigSpec.DoubleValue SPIEGEL_CORE_HEALTH;
    public static final ModConfigSpec.IntValue SPIEGEL_EXPOSED_SECONDS;
    public static final ModConfigSpec.BooleanValue SPIEGEL_BLINDSPOT_STRIKE_ENABLED;
    public static final ModConfigSpec.DoubleValue SPIEGEL_BLINDSPOT_MAX_DAMAGE;
    public static final ModConfigSpec.DoubleValue FRIEREN_ECHO_BASE_HEALTH;
    public static final ModConfigSpec.DoubleValue FRIEREN_ECHO_HEALTH_PER_PLAYER;
    public static final ModConfigSpec.DoubleValue FRIEREN_ECHO_DAMAGE_SCALE;
    public static final ModConfigSpec.DoubleValue MIRROR_CLONE_MAX_HEALTH_CAP;
    public static final ModConfigSpec.IntValue MIRROR_CLONE_MAX_PER_CORE;
    public static final ModConfigSpec.IntValue MAX_ACTIVE_SPIEGEL_CORES_PER_LEVEL;
    public static final ModConfigSpec.IntValue SPIEGEL_PEDESTAL_RESET_SECONDS;
    public static final ModConfigSpec.ConfigValue<List<? extends String>> MIRROR_CLONE_BLACKLISTED_SPELLS;
    public static final ModConfigSpec.IntValue MAX_ACTIVE_PLAYER_MIRROR_CLONES_PER_LEVEL;
    public static final ModConfigSpec.DoubleValue MIRROR_CLONE_SUMMON_DAMAGE_SCALE;
    public static final ModConfigSpec.IntValue FIRST_CLASS_PRIVILEGE_COOLDOWN_REFUND_TICKS;

    // 11. Ruins of the King's Tomb (Colossal 1-Per-World Dungeon & Vault Gate)
    public static final ModConfigSpec.BooleanValue KINGS_TOMB_ALLOW_BREAK_VAULT_WALLS;
    public static final ModConfigSpec.BooleanValue KINGS_TOMB_RELOCK_VAULT_ON_RESET;
    public static final ModConfigSpec.IntValue KINGS_TOMB_MIN_SPAWN_DISTANCE;
    public static final ModConfigSpec.IntValue KINGS_TOMB_MAX_SPAWN_DISTANCE;

    // Thread-safe epoch-stamped caches & remote multiplayer sync overlay (always null on Dedicated Server / Singleplayer Host)
    private record DimensionCache(int epoch, Set<String> spell, Set<String> ultimate, Set<String> flight, Set<String> cloneBlacklist) {}

    private static volatile ServerBalanceSnapshot remoteServerSnapshot;
    private static final AtomicBoolean MIGRATING = new AtomicBoolean(false);
    private static final AtomicInteger CONFIG_EPOCH = new AtomicInteger(0);
    private static volatile DimensionCache cachedDimensions;

    static {
        ModConfigSpec.Builder builder = new ModConfigSpec.Builder();

        // 0. Internal Schema Migration Version (sentinel 0 detects pre-migration files after SPEC.correct())
        CONFIG_VERSION = builder
                .comment("Internal config migration version. Do NOT edit manually; used to upgrade untouched old defaults while keeping custom server/modpack values.")
                .defineInRange("configVersion", 0, 0, 1000);

        // 1. Gargantua Black Hole
        builder.comment("Gargantua Black Hole Settings").push("gargantua");
        PULL_RADIUS = builder
                .comment("Gravity pull radius in blocks.")
                .defineInRange("pullRadius", 100.0d, 10.0d, 300.0d);
        PULL_STRENGTH = builder
                .comment("Gravity pull acceleration applied to nearby targets.")
                .defineInRange("pullStrength", 0.12d, 0.01d, 2.0d);
        TIDAL_DAMAGE = builder
                .comment("Damage per 0.4s near the center (fraction of target Max HP).")
                .defineInRange("tidalDamage", 0.08d, 0.01d, 1.0d);
        BLAST_DAMAGE = builder
                .comment("Final explosion base damage at the end of the spell.")
                .defineInRange("blastDamage", 800.0d, 10.0d, 10000.0d);
        BLAST_RADIUS = builder
                .comment("Final explosion radius in blocks.")
                .defineInRange("blastRadius", 32.0d, 5.0d, 200.0d);
        GARGANTUA_CAST_RANGE = builder
                .comment("Maximum crosshair aiming range in blocks when casting Gargantua (open-sky distance scales proportionally).")
                .defineInRange("castRange", 56.0d, 16.0d, 128.0d);
        GARGANTUA_LIFETIME_TICKS = builder
                .comment("Total lifetime of a summoned Gargantua in ticks (1200 ticks = 60.0s).")
                .defineInRange("lifetimeTicks", 1200, 200, 2400);
        GARGANTUA_MAX_TIDAL_DAMAGE_CAP = builder
                .comment("Maximum tidal damage per 0.4s tick near the accretion disk (before spell power multiplier).")
                .defineInRange("maxTidalDamageCap", 200.0d, 10.0d, 10000.0d);
        builder.pop();

        // 2. Flight Magic
        builder.comment("Flight Magic Settings").push("flight");
        BASE_MANA_PER_SEC = builder
                .comment("Base mana cost per second at Flight level 1.")
                .defineInRange("baseManaPerSec", 30.0d, 5.0d, 200.0d);
        MANA_SAVE_PER_LEVEL = builder
                .comment("Mana saved per second for each extra spell level.")
                .defineInRange("manaSavePerLevel", 3.0d, 0.0d, 10.0d);
        SCALE_COST_WITH_MOTION = builder
                .comment("Increase mana drain when flying fast or high above ground.")
                .define("scaleCostWithMotion", true);
        SPEED_COST_POWER = builder
                .comment("Curve exponent for extra mana drain at high flying speed.")
                .defineInRange("speedCostPower", 1.8d, 1.0d, 3.0d);
        MAX_SPEED_SCALE = builder
                .comment("Maximum speed multiplier for mana drain.")
                .defineInRange("maxSpeedScale", 3.0d, 1.0d, 20.0d);
        HEIGHT_COST_POWER = builder
                .comment("Curve exponent for extra mana drain when flying high above ground.")
                .defineInRange("heightCostPower", 1.7d, 1.0d, 3.0d);
        MAX_HEIGHT_SCALE = builder
                .comment("Maximum altitude multiplier for mana drain.")
                .defineInRange("maxHeightScale", 4.0d, 1.0d, 30.0d);
        EMPTY_MANA_SAFE_TICKS = builder
                .comment("Slow Falling ticks given if mana runs out midair (70 ticks = 3.5s).")
                .defineInRange("emptyManaSafeTicks", 70, 0, 200);
        AUTO_FLY_IN_AIR = builder
                .comment("Automatically start flying in midair while the Flight effect is active.")
                .define("autoFlyInAir", true);
        SHOW_FLIGHT_HUD = builder
                .comment("Show the live 16-bit Winged Frieren Flight Magic Status HUD (mana gauge, drain/s, altitude, and speed).")
                .define("showFlightHud", true);
        builder.pop();

        // 3. Beams
        builder.comment("Zoltraak Beam Settings").push("beams");
        BEAM_RANGE = builder
                .comment("Max range in blocks for standard and Corrupted Zoltraak.")
                .defineInRange("beamRange", 128.0d, 16.0d, 256.0d);
        GREAT_BEAM_RANGE = builder
                .comment("Max range in blocks for charged Great Zoltraak.")
                .defineInRange("greatBeamRange", 192.0d, 32.0d, 512.0d);
        BEAM_CHARGE_TICKS = builder
                .comment("Charge time in ticks before Standard/Black Zoltraak fires (20 ticks = 1.0s; default 18 = 0.90s for fair Defense Barrier reactions; range 8-30).")
                .defineInRange("beamChargeTicks", 18, 8, 30);
        BEAM_DAMAGE_SCALE = builder
                .comment("Global damage multiplier for Zoltraak beams.")
                .defineInRange("beamDamageScale", 1.0d, 0.1d, 10.0d);
        BEAM_SPLASH_RADIUS = builder
                .comment("Splash damage radius in blocks when standard/Corrupted Zoltraak strikes an obstacle (0.0 disables splash).")
                .defineInRange("beamSplashRadius", 12.0d, 0.0d, 32.0d);
        GREAT_BEAM_SPLASH_RADIUS = builder
                .comment("Splash damage radius in blocks when Great Zoltraak strikes an obstacle (0.0 disables splash).")
                .defineInRange("greatBeamSplashRadius", 21.0d, 0.0d, 48.0d);
        CORRUPTED_BARRIER_MULTIPLIER = builder
                .comment("Barrier absorption multiplier for Corrupted Zoltraak beams and Corrupted Barrage bolts (higher breaks barriers faster).")
                .defineInRange("corruptedBarrierMultiplier", 1.5d, 1.0d, 5.0d);
        BREAK_SHIELD_ON_HIT = builder
                .comment("Disable target shields when hit by a Zoltraak beam.")
                .define("breakShieldOnHit", true);
        BLACK_WITHER_TICKS = builder
                .comment("Wither duration in ticks applied by Corrupted Zoltraak (120 ticks = 6.0s).")
                .defineInRange("blackWitherTicks", 120, 0, 600);
        PROTECT_ALLIES = builder
                .comment("Prevent beams from hitting team members, allies, or tamed pets.")
                .define("protectAllies", true);
        BEAM_BREAK_BLOCKS = builder
                .comment("Allow beams to penetrate and carve blocks when mobGriefing is enabled (disabled by default to protect builds).")
                .define("beamBreakBlocks", false);
        BEAM_BREAK_RADIUS = builder
                .comment("Tunnel radius in blocks for standard beams (Great Zoltraak uses 1.85x).")
                .defineInRange("beamBreakRadius", 1.25d, 0.5d, 4.0d);
        BEAM_BREAK_DEPTH = builder
                .comment("Max solid blocks a standard Zoltraak beam can penetrate when beamBreakBlocks is enabled (Great Zoltraak uses 2x, i.e., 2-4 blocks by default).")
                .defineInRange("beamBreakDepth", 2, 1, 8);
        CONVERGENT_MAX_CHARGE_TICKS = builder
                .comment("Maximum Hold-RMB charge duration in ticks for Convergent Zoltraak / Corrupted Convergent Zoltraak (100 ticks = 5.0s).")
                .defineInRange("convergentMaxChargeTicks", 100, 20, 200);
        CONVERGENT_MIN_FIRE_INTERVAL_TICKS = builder
                .comment("Per-player rapid-fire shot cooldown in ticks between Left-Click shots (10 ticks = 0.50s; enforced across RMB release/re-open; zero spellbook cooldown).")
                .defineInRange("convergentMinFireIntervalTicks", 10, 2, 40);
        CONVERGENT_BASE_MANA_MULTIPLIER = builder
                .comment("Base mana cost multiplier for Convergent Zoltraak relative to standard Zoltraak / Corrupted Zoltraak (default 1.2 = +20% mana cost at 0% charge).")
                .defineInRange("convergentBaseManaMultiplier", 1.2d, 1.0d, 3.0d);
        CONVERGENT_FULL_CHARGE_MANA_MULTIPLIER = builder
                .comment("Full-charge (5.0s) mana cost multiplier relative to standard Zoltraak / Corrupted Zoltraak (default 2.4 = 2x of the 1.2x base cost).")
                .defineInRange("convergentFullChargeManaMultiplier", 2.4d, 1.0d, 6.0d);
        CONVERGENT_MAX_DAMAGE_MULTIPLIER = builder
                .comment("Maximum damage multiplier at full 5.0s charge for Convergent Zoltraak / Corrupted Convergent Zoltraak (scales smoothly from 1.0x at 0s; default 8.0x = 128/160 base damage).")
                .defineInRange("convergentMaxDamageMultiplier", 8.0d, 1.0d, 12.0d);
        CONVERGENT_MAX_SPLASH_MULTIPLIER = builder
                .comment("Maximum splash radius multiplier at full 5.0s charge relative to beamSplashRadius (scales smoothly from 0.55x at 0s; default 1.35x = 16.2m).")
                .defineInRange("convergentMaxSplashMultiplier", 1.35d, 0.55d, 4.0d);
        builder.pop();

        // 4. Barrage
        builder.comment("Rapid Barrage Settings").push("barrage");
        BARRAGE_HOMING = builder
                .comment("Steering strength toward targets (0.0 = straight, 1.0 = instant turn).")
                .defineInRange("homingStrength", 0.34d, 0.0d, 1.0d);
        BARRAGE_SPEED = builder
                .comment("Flight speed of barrage bolts in blocks per tick.")
                .defineInRange("projectileSpeed", 3.12d, 0.5d, 6.0d);
        BARRAGE_LIFE_TICKS = builder
                .comment("Max bolt lifetime in ticks before disappearing (60 ticks = 3.0s).")
                .defineInRange("lifeTicks", 60, 20, 200);
        BARRAGE_FIRE_INTERVAL = builder
                .comment("Ticks per full 24-circle sequential rapid-fire sweep (14 ticks = 0.7s; lower = faster).")
                .defineInRange("fireIntervalTicks", 14, 4, 30);
        BARRAGE_DAMAGE_SCALE = builder
                .comment("Damage multiplier for barrage bolts.")
                .defineInRange("damageScale", 1.0d, 0.1d, 5.0d);
        BARRAGE_SPLASH_RADIUS = builder
                .comment("Splash damage radius in blocks around bolt impact.")
                .defineInRange("splashRadius", 1.2d, 0.0d, 4.0d);
        BARRAGE_MAX_RANGE = builder
                .comment("Maximum travel range in blocks for barrage bolts (auto-target acquisition range scales to 0.875x).")
                .defineInRange("maxRange", 64.0d, 16.0d, 128.0d);
        builder.pop();

        // 5. Defense Barrier
        builder.comment("Defense Barrier Settings").push("barrier");
        BARRIER_HP_SCALE = builder
                .comment("Health multiplier for directional shields and 360 domes.")
                .defineInRange("hpScale", 1.0d, 0.1d, 10.0d);
        BARRIER_DURATION_TICKS = builder
                .comment("Base barrier duration in ticks (240 ticks = 12.0s).")
                .defineInRange("durationTicks", 240, 60, 1200);
        BARRIER_BLOCK_ARROWS = builder
                .comment("Deflect arrows, tridents, and standard projectiles.")
                .define("blockArrows", true);
        BARRIER_BLOCK_MAGIC = builder
                .comment("Block incoming hostile magic projectiles.")
                .define("blockMagic", true);
        builder.pop();

        // 6. Qual Boss
        builder.comment("Qual Boss Settings").push("qual_boss");
        QUAL_BASE_HEALTH = builder
                .comment("Qual's base max health for solo fights (Iron's Spells / Vanilla balanced default: 750).")
                .defineInRange("baseHealth", 750.0d, 200.0d, 10000.0d);
        QUAL_HEALTH_PER_PLAYER = builder
                .comment("Extra health added for each nearby player.")
                .defineInRange("healthPerPlayer", 350.0d, 0.0d, 2000.0d);
        QUAL_ARMOR = builder
                .comment("Qual's base armor.")
                .defineInRange("armor", 18.0d, 0.0d, 100.0d);
        QUAL_ARMOR_TOUGHNESS = builder
                .comment("Qual's armor toughness.")
                .defineInRange("armorToughness", 6.0d, 0.0d, 50.0d);
        QUAL_DAMAGE_SCALE = builder
                .comment("Global damage multiplier for Qual boss's beams, barrage bolts, and Phase 4 Cataclysmic Barrage.")
                .defineInRange("damageScale", 1.0d, 0.1d, 5.0d);
        QUAL_REST_MIN_TICKS = builder
                .comment("Minimum pause ticks after Qual finishes barrage (200 ticks = 10.0s).")
                .defineInRange("restMinTicks", 200, 60, 400);
        QUAL_REST_MAX_TICKS = builder
                .comment("Maximum pause ticks after Qual finishes barrage (240 ticks = 12.0s).")
                .defineInRange("restMaxTicks", 240, 80, 600);
        QUAL_RESET_DISTANCE = builder
                .comment("Distance in blocks before Qual despawns back into the sealing stone.")
                .defineInRange("resetDistance", 96.0d, 32.0d, 256.0d);
        QUAL_CATACLYSMIC_COOLDOWN_TICKS = builder
                .comment("Cooldown in ticks between Qual's Phase 4 Cataclysmic Barrage casts (400 ticks = 20.0s).")
                .defineInRange("cataclysmicCooldownTicks", 400, 100, 2400);
        builder.pop();

        // 7. Items & Relics
        builder.comment("Staff & Relic Settings").push("items");
        STAFF_CAST_SPEED_BONUS = builder
                .comment("Cast speed bonus from Frieren's Staff (0.10 = +10% cast time reduction).")
                .defineInRange("staffCastSpeedBonus", 0.10d, 0.0d, 1.0d);
        STAFF_MANA_REGEN_BONUS = builder
                .comment("Mana regen multiplier bonus from Frieren's Staff (0.15 = +15% mana regen).")
                .defineInRange("staffManaRegenBonus", 0.15d, 0.0d, 2.0d);
        CHRONOS_WATCH_RADIUS = builder
                .comment("Bubble radius in blocks for the Chronos Time Watch.")
                .defineInRange("watchRadius", 16.0d, 4.0d, 64.0d);
        CHRONOS_WATCH_DURATION_TICKS = builder
                .comment("Slow-time duration in ticks for the Chronos Time Watch (200 ticks = 10.0s).")
                .defineInRange("watchDurationTicks", 200, 20, 400);
        CHRONOS_WATCH_COOLDOWN_SEC = builder
                .comment("Cooldown in seconds for the Chronos Time Watch.")
                .defineInRange("watchCooldownSec", 60, 10, 600);
        builder.pop();

        builder.push("explosion_magic");
        EXPLOSION_DAMAGE_SCALE = builder
                .comment("Damage multiplier for Explosion Magic detonation.")
                .defineInRange("explosionDamageScale", 1.0d, 0.1d, 5.0d);
        EXPLOSION_RADIUS = builder
                .comment("Maximum blast and crater radius (in blocks) for Explosion Magic.")
                .defineInRange("explosionRadius", 22.0d, 8.0d, 48.0d);
        EXPLOSION_BREAK_BLOCKS = builder
                .comment("Whether Explosion Magic carves a custom parabolic volcanic crater (disabled by default to protect builds; also respects mobGriefing).")
                .define("explosionBreakBlocks", false);
        EXPLOSION_CRATER_DEPTH = builder
                .comment("Maximum crater depth (in blocks) at the center of Explosion Magic.")
                .defineInRange("explosionCraterDepth", 6.0d, 1.0d, 16.0d);
        EXPLOSION_VOLCANIC_CRATER = builder
                .comment("Scorches the carved Explosion crater with a molten magma core, branching magma fissures, and volcanic blackstone/basalt/deepslate.")
                .define("explosionVolcanicCrater", true);
        EXPLOSION_CRATER_FIRE = builder
                .comment("Ignites scattered surface flames across the scorched volcanic crater (requires explosionVolcanicCrater).")
                .define("explosionCraterFire", true);
        EXPLOSION_DRAIN_MANA = builder
                .comment("If true (and not in Creative), casting Explosion Magic drains all remaining mana to 0.")
                .define("explosionDrainMana", true);
        EXPLOSION_EXHAUSTION_ENABLED = builder
                .comment("If true (and not in Creative), casting Explosion Magic applies brief post-cast exhaustion debuffs.")
                .define("explosionExhaustionEnabled", true);
        EXPLOSION_EXHAUSTION_TICKS = builder
                .comment("Duration in ticks of the post-cast exhaustion effects (100 ticks = 5 seconds).")
                .defineInRange("explosionExhaustionTicks", 100, 20, 400);
        EXPLOSION_CAST_TIME_TICKS = builder
                .comment("Chanting/cast time in ticks for Explosion Magic (110 ticks = 5.5 seconds).")
                .defineInRange("explosionCastTimeTicks", 110, 40, 240);
        EXPLOSION_ANIMATION_SCALE = builder
                .comment("Duration multiplier for Explosion launch, sky strike, and aftermath VFX (1.0 = 11.0s post-cast sequence, 2.0 = ultra-cinematic slow burn).")
                .defineInRange("explosionAnimationScale", 1.0d, 0.5d, 2.5d);
        EXPLOSION_CAST_RANGE = builder
                .comment("Maximum aiming range in blocks for Explosion Magic target selection and client preview ring.")
                .defineInRange("explosionCastRange", 72.0d, 16.0d, 160.0d);
        builder.pop();

        // 9. SMP Server Rules
        builder.comment("Multiplayer Server Balance, Caps, and Dimension Rules").push("server_rules");
        PVP_DAMAGE_MULTIPLIER = builder
                .comment("Global damage multiplier applied when any Zoltraak: Cinematic Edition spell damages another player (PvP). 1.0 = unchanged, 0.5 = half PvP damage, 0.0 = disable PvP spell damage.")
                .defineInRange("pvpDamageMultiplier", 1.0d, 0.0d, 5.0d);
        MAX_ACTIVE_GARGANTUAS_PER_LEVEL = builder
                .comment("Maximum simultaneous Gargantua singularities allowed per dimension (0 = unlimited; enforced for Survival and Creative casters).")
                .defineInRange("maxActiveGargantuasPerLevel", 2, 0, 16);
        MAX_ACTIVE_EXPLOSIONS_PER_LEVEL = builder
                .comment("Maximum simultaneous Explosion Magic entities allowed per dimension (0 = unlimited; enforced for Survival and Creative casters).")
                .defineInRange("maxActiveExplosionsPerLevel", 3, 0, 16);
        DISABLED_SPELL_DIMENSIONS = builder
                .comment("Dimension IDs (e.g. \"minecraft:the_end\") where players cannot cast any Zoltraak: Cinematic Edition spells (Creative bypasses; Qual Boss unaffected).")
                .defineListAllowEmpty("disabledSpellDimensions", Collections.<String>emptyList(), o -> o instanceof String s && !s.isBlank());
        DISABLED_ULTIMATE_DIMENSIONS = builder
                .comment("Dimension IDs where players cannot cast Gargantua or Explosion Magic (Creative bypasses).")
                .defineListAllowEmpty("disabledUltimateDimensions", Collections.<String>emptyList(), o -> o instanceof String s && !s.isBlank());
        DISABLED_FLIGHT_DIMENSIONS = builder
                .comment("Dimension IDs where players cannot enable or sustain Flight Magic (Creative bypasses; turning Flight off is always allowed).")
                .defineListAllowEmpty("disabledFlightDimensions", Collections.<String>emptyList(), o -> o instanceof String s && !s.isBlank());
        ALLOW_INVENTORY_SPELLBOOK_HOTKEYS = builder
                .comment("Allow the Defense Dome (X), Defense Shield (Z), and Flight (V) hotkeys to scan spellbooks stored in the main inventory (when false, only Curios slot or held hands are checked).")
                .define("allowInventorySpellbookHotkeys", true);
        QUAL_RAID_BONUS_DROPS = builder
                .comment("Grant extra Horn of Corruption / Corruption Core drops when multiple players participate in defeating Qual (base solo drops come from loot_table/entities/qual_boss.json).")
                .define("qualRaidBonusDrops", true);
        GARGANTUA_MAX_ENTITIES_PER_TICK = builder
                .comment("Maximum entities pulled per tick by a single Gargantua vortex (prioritizes Players > Living/Bosses > Projectiles > Items).")
                .defineInRange("gargantuaMaxEntitiesPerTick", 128, 16, 1024);
        builder.pop();

        // 10. Spiegel (Water-Mirror Demon) Boss & Mirror Clones
        builder.comment("Spiegel (Water-Mirror Demon), Frieren Echo, Mirror Clone, and Pedestal Settings").push("spiegel");
        SPIEGEL_ENABLED = builder
                .comment("Enable the Spiegel Mirror Pedestal awakening ritual and Water-Mirror Demon encounter.")
                .define("spiegelEnabled", true);
        SPIEGEL_CORE_HEALTH = builder
                .comment("Base max HP of the fragile Spiegel crystal core.")
                .defineInRange("spiegelCoreHealth", 30.0d, 10.0d, 500.0d);
        SPIEGEL_EXPOSED_SECONDS = builder
                .comment("Seconds the Spiegel crystal shield remains shattered after defeating Frieren Echo.")
                .defineInRange("spiegelExposedSeconds", 30, 5, 120);
        SPIEGEL_BLINDSPOT_STRIKE_ENABLED = builder
                .comment("Allow stealth players (Mana Concealment Pendant or Mirror Clone swap) to strike Spiegel Core during Frieren Echo's Mana Detection Blindspot.")
                .define("spiegelBlindspotStrikeEnabled", true);
        SPIEGEL_BLINDSPOT_MAX_DAMAGE = builder
                .comment("Maximum damage Spiegel Core can take during a single Frieren Echo Blindspot window (prevents rapid-barrage 1-shotting).")
                .defineInRange("spiegelBlindspotMaxDamage", 10.0d, 2.0d, 100.0d);
        FRIEREN_ECHO_BASE_HEALTH = builder
                .comment("Base solo max HP of Frieren Echo.")
                .defineInRange("frierenEchoBaseHealth", 260.0d, 80.0d, 2000.0d);
        FRIEREN_ECHO_HEALTH_PER_PLAYER = builder
                .comment("Additional Frieren Echo max HP per extra nearby challenger (raid scaling is capped at max(baseHealth, 620.0)).")
                .defineInRange("frierenEchoHealthPerPlayer", 90.0d, 0.0d, 500.0d);
        FRIEREN_ECHO_DAMAGE_SCALE = builder
                .comment("Spell power and telekinetic crush damage multiplier for Frieren Echo.")
                .defineInRange("frierenEchoDamageScale", 1.0d, 0.25d, 3.0d);
        MIRROR_CLONE_MAX_HEALTH_CAP = builder
                .comment("SMP safety ceiling on copied Mirror Clone max HP regardless of heavily modded player max HP.")
                .defineInRange("mirrorCloneMaxHealthCap", 180.0d, 50.0d, 1000.0d);
        MIRROR_CLONE_MAX_PER_CORE = builder
                .comment("Maximum simultaneous player Mirror Clones maintained by a single Spiegel Core.")
                .defineInRange("mirrorCloneMaxPerCore", 3, 0, 8);
        MAX_ACTIVE_SPIEGEL_CORES_PER_LEVEL = builder
                .comment("Maximum simultaneous Spiegel Core encounters allowed per dimension (0 = unlimited).")
                .defineInRange("maxActiveSpiegelCoresPerLevel", 2, 0, 16);
        SPIEGEL_PEDESTAL_RESET_SECONDS = builder
                .comment("SMP cooldown in seconds before a Dormant Spiegel Pedestal can be recharged with an Arcane Mana Crystal.")
                .defineInRange("spiegelPedestalResetSeconds", 300, 0, 7200);
        MIRROR_CLONE_BLACKLISTED_SPELLS = builder
                .comment("Additional spell IDs (e.g. \"modid:spell_name\") forbidden from being copied by Mirror Clones.")
                .defineListAllowEmpty("mirrorCloneBlacklistedSpells", Collections.<String>emptyList(), o -> o instanceof String s && !s.isBlank());
        MAX_ACTIVE_PLAYER_MIRROR_CLONES_PER_LEVEL = builder
                .comment("Maximum simultaneous player-summoned Mirror Clones (Mirror Clone spell) allowed per dimension (0 = unlimited).")
                .defineInRange("maxActivePlayerMirrorClonesPerLevel", 6, 0, 32);
        MIRROR_CLONE_SUMMON_DAMAGE_SCALE = builder
                .comment("Spell power multiplier for player-summoned Mirror Clones relative to the caster's Spell Power.")
                .defineInRange("mirrorCloneSummonDamageScale", 0.45d, 0.10d, 1.50d);
        FIRST_CLASS_PRIVILEGE_COOLDOWN_REFUND_TICKS = builder
                .comment("Ticks refunded from active Defense Magic cooldown when First-Class Mage Privilege triggers (30 ticks = 1.5s; 0 disables passive).")
                .defineInRange("firstClassPrivilegeCooldownRefundTicks", 30, 0, 200);
        builder.pop();

        // 11. Ruins of the King's Tomb (Colossal 1-Per-World Dungeon & 7x9 Vault Gate)
        builder.comment("Ruins of the King's Tomb (Unique 1-Per-World Underground Cathedral & Vault Door) Settings").push("kings_tomb");
        KINGS_TOMB_ALLOW_BREAK_VAULT_WALLS = builder
                .comment("Allow Survival players to mine Tomb Warded Stone enclosing the Royal Treasury (default false for anti-cheese protection).")
                .define("allowBreakVaultWalls", false);
        KINGS_TOMB_RELOCK_VAULT_ON_RESET = builder
                .comment("If true, recharging a dungeon-bound Spiegel Pedestal on SMP will close and relock its linked 7x9 Vault Gate.")
                .define("relockVaultOnPedestalReset", false);
        KINGS_TOMB_MIN_SPAWN_DISTANCE = builder
                .comment("Informational default minimum distance in blocks from (0, 0) for datapack structure placement (applied at world creation via structure_set JSON; ensure min <= max).")
                .defineInRange("minSpawnDistanceBlocks", 1500, 256, 8000);
        KINGS_TOMB_MAX_SPAWN_DISTANCE = builder
                .comment("Informational default maximum distance in blocks from (0, 0) for datapack structure placement (applied at world creation via structure_set JSON; ensure max >= min).")
                .defineInRange("maxSpawnDistanceBlocks", 1700, 512, 12000);
        builder.pop();

        SPEC = builder.build();
    }

    // --- Remote S2C Config Sync Overlay & Cache Management ---
    public static void applySyncedSnapshot(ServerBalanceSnapshot snapshot) {
        remoteServerSnapshot = snapshot;
    }

    public static void clearSyncedSnapshot() {
        remoteServerSnapshot = null;
    }

    public static boolean hasSyncedSnapshot() {
        return remoteServerSnapshot != null;
    }

    public static void invalidateCaches() {
        CONFIG_EPOCH.incrementAndGet();
        cachedDimensions = null;
    }

    /**
     * Runs idempotent, value-checked non-destructive config schema migrations on
     * {@code ModConfigEvent.Loading} / {@code ModConfigEvent.Reloading}.
     * Guarded against re-entrancy when {@code SPEC.save()} triggers a nested reload event,
     * and wrapped safely for read-only container {@code /config} mounts.
     *
     * @return {@code true} if migration updated {@code configVersion} (and attempted {@code SPEC.save()}).
     */
    public static boolean migrateIfNeeded() {
        if (!SPEC.isLoaded() || !MIGRATING.compareAndSet(false, true)) {
            return false;
        }
        try {
            ConfigMigrationRules.CommonMigrationPlan plan = ConfigMigrationRules.planCommonMigration(
                    new ConfigMigrationRules.CommonMigrationInput(
                            CONFIG_VERSION.get(),
                            CONVERGENT_MAX_DAMAGE_MULTIPLIER.get()
                    )
            );
            if (!plan.needsSave()) {
                return false;
            }
            if (plan.updateConvergentMaxDamage()) {
                CONVERGENT_MAX_DAMAGE_MULTIPLIER.set(plan.newConvergentMaxDamage());
            }
            CONFIG_VERSION.set(plan.targetVersion());
            invalidateCaches();
            try {
                SPEC.save();
            } catch (Throwable t) {
                System.err.println("[ZoltraakCinematic] Warning: could not persist migrated zoltraak_cinematic-common.toml (read-only config mount?): " + t.getMessage());
            }
            if (!plan.summary().isEmpty()) {
                System.out.println("[ZoltraakCinematic] " + plan.summary());
            }
            return true;
        } finally {
            MIGRATING.set(false);
        }
    }

    public static int getConfigVersion() {
        return SPEC.isLoaded() ? CONFIG_VERSION.get() : ConfigMigrationRules.CURRENT_COMMON_CONFIG_VERSION;
    }

    /**
     * Captures the authoritative local TOML values (ignoring any remote client overlay) for S2C sync.
     */
    public static ServerBalanceSnapshot captureSnapshot() {
        return ServerBalanceSnapshot.sanitized(
                SPEC.isLoaded() ? BEAM_RANGE.get() : 128.0d,
                SPEC.isLoaded() ? GREAT_BEAM_RANGE.get() : 192.0d,
                SPEC.isLoaded() ? BEAM_DAMAGE_SCALE.get() : 1.0d,
                SPEC.isLoaded() ? BEAM_SPLASH_RADIUS.get() : 12.0d,
                SPEC.isLoaded() ? GREAT_BEAM_SPLASH_RADIUS.get() : 21.0d,
                SPEC.isLoaded() ? BARRAGE_DAMAGE_SCALE.get() : 1.0d,
                SPEC.isLoaded() ? BARRAGE_FIRE_INTERVAL.get() : 14,
                SPEC.isLoaded() ? BARRAGE_LIFE_TICKS.get() : 60,
                SPEC.isLoaded() ? BARRAGE_MAX_RANGE.get() : 64.0d,
                SPEC.isLoaded() ? BARRAGE_HOMING.get() : 0.34d,
                SPEC.isLoaded() ? BARRIER_HP_SCALE.get() : 1.0d,
                SPEC.isLoaded() ? BARRIER_DURATION_TICKS.get() : 240,
                SPEC.isLoaded() ? BASE_MANA_PER_SEC.get() : 30.0d,
                SPEC.isLoaded() ? MANA_SAVE_PER_LEVEL.get() : 3.0d,
                !SPEC.isLoaded() || AUTO_FLY_IN_AIR.get(),
                SPEC.isLoaded() ? PULL_RADIUS.get() : 100.0d,
                SPEC.isLoaded() ? BLAST_DAMAGE.get() : 800.0d,
                SPEC.isLoaded() ? GARGANTUA_CAST_RANGE.get() : 56.0d,
                SPEC.isLoaded() ? EXPLOSION_DAMAGE_SCALE.get() : 1.0d,
                SPEC.isLoaded() ? EXPLOSION_RADIUS.get() : 22.0d,
                SPEC.isLoaded() ? EXPLOSION_CAST_TIME_TICKS.get() : 110,
                SPEC.isLoaded() ? EXPLOSION_CAST_RANGE.get() : 72.0d,
                SPEC.isLoaded() ? STAFF_CAST_SPEED_BONUS.get() : 0.15d,
                SPEC.isLoaded() ? STAFF_MANA_REGEN_BONUS.get() : 0.25d,
                SPEC.isLoaded() ? CONVERGENT_MAX_CHARGE_TICKS.get() : 100,
                SPEC.isLoaded() ? CONVERGENT_MIN_FIRE_INTERVAL_TICKS.get() : 10,
                SPEC.isLoaded() ? CONVERGENT_BASE_MANA_MULTIPLIER.get() : 1.2d,
                SPEC.isLoaded() ? CONVERGENT_FULL_CHARGE_MANA_MULTIPLIER.get() : 2.4d,
                SPEC.isLoaded() ? CONVERGENT_MAX_DAMAGE_MULTIPLIER.get() : 8.0d,
                SPEC.isLoaded() ? CONVERGENT_MAX_SPLASH_MULTIPLIER.get() : 1.35d
        );
    }

    private static Set<String> normalizeDimensionList(List<? extends String> raw) {
        if (raw == null || raw.isEmpty()) {
            return Collections.emptySet();
        }
        Set<String> set = new HashSet<>();
        for (String entry : raw) {
            if (entry != null) {
                String trimmed = entry.trim().toLowerCase(Locale.ROOT);
                if (!trimmed.isEmpty()) {
                    set.add(trimmed);
                }
            }
        }
        return set.isEmpty() ? Collections.emptySet() : Set.copyOf(set);
    }

    private static DimensionCache getDimensionCache() {
        int epoch = CONFIG_EPOCH.get();
        DimensionCache cached = cachedDimensions;
        if (cached != null && cached.epoch() == epoch) {
            return cached;
        }
        if (!SPEC.isLoaded()) {
            return new DimensionCache(epoch, Collections.emptySet(), Collections.emptySet(), Collections.emptySet(), Collections.emptySet());
        }
        DimensionCache built = new DimensionCache(
                epoch,
                normalizeDimensionList(DISABLED_SPELL_DIMENSIONS.get()),
                normalizeDimensionList(DISABLED_ULTIMATE_DIMENSIONS.get()),
                normalizeDimensionList(DISABLED_FLIGHT_DIMENSIONS.get()),
                normalizeDimensionList(MIRROR_CLONE_BLACKLISTED_SPELLS.get())
        );
        // Only publish if no concurrent reload bumped the epoch while building
        if (CONFIG_EPOCH.get() == epoch) {
            cachedDimensions = built;
        }
        return built;
    }

    private static Set<String> getDisabledSpellDimSet() {
        return getDimensionCache().spell();
    }

    private static Set<String> getDisabledUltimateDimSet() {
        return getDimensionCache().ultimate();
    }

    private static Set<String> getDisabledFlightDimSet() {
        return getDimensionCache().flight();
    }

    // --- Gargantua ---
    public static double getPullRadius() {
        ServerBalanceSnapshot snap = remoteServerSnapshot;
        if (snap != null) return snap.pullRadius();
        return SPEC.isLoaded() ? PULL_RADIUS.get() : 100.0d;
    }

    public static double getPullStrength() {
        return SPEC.isLoaded() ? PULL_STRENGTH.get() : 0.12d;
    }

    public static double getTidalDamage() {
        return SPEC.isLoaded() ? TIDAL_DAMAGE.get() : 0.08d;
    }

    public static double getBlastDamage() {
        ServerBalanceSnapshot snap = remoteServerSnapshot;
        if (snap != null) return snap.blastDamage();
        return SPEC.isLoaded() ? BLAST_DAMAGE.get() : 800.0d;
    }

    public static double getBlastRadius() {
        return SPEC.isLoaded() ? BLAST_RADIUS.get() : 32.0d;
    }

    public static double getGargantuaCastRange() {
        ServerBalanceSnapshot snap = remoteServerSnapshot;
        if (snap != null) return snap.gargantuaCastRange();
        return SPEC.isLoaded() ? GARGANTUA_CAST_RANGE.get() : 56.0d;
    }

    public static int getGargantuaLifetimeTicks() {
        return SPEC.isLoaded() ? GARGANTUA_LIFETIME_TICKS.get() : 1200;
    }

    public static double getGargantuaMaxTidalDamageCap() {
        return SPEC.isLoaded() ? GARGANTUA_MAX_TIDAL_DAMAGE_CAP.get() : 200.0d;
    }

    // --- Flight ---
    public static double getBaseManaPerSec() {
        ServerBalanceSnapshot snap = remoteServerSnapshot;
        if (snap != null) return snap.baseManaPerSec();
        return SPEC.isLoaded() ? BASE_MANA_PER_SEC.get() : 30.0d;
    }

    public static double getManaSavePerLevel() {
        ServerBalanceSnapshot snap = remoteServerSnapshot;
        if (snap != null) return snap.manaSavePerLevel();
        return SPEC.isLoaded() ? MANA_SAVE_PER_LEVEL.get() : 3.0d;
    }

    public static boolean isMotionCostScalingEnabled() {
        return !SPEC.isLoaded() || SCALE_COST_WITH_MOTION.get();
    }

    public static double getSpeedCostPower() {
        return SPEC.isLoaded() ? SPEED_COST_POWER.get() : 1.8d;
    }

    public static double getMaxSpeedScale() {
        return SPEC.isLoaded() ? MAX_SPEED_SCALE.get() : 3.0d;
    }

    public static double getHeightCostPower() {
        return SPEC.isLoaded() ? HEIGHT_COST_POWER.get() : 1.7d;
    }

    public static double getMaxHeightScale() {
        return SPEC.isLoaded() ? MAX_HEIGHT_SCALE.get() : 4.0d;
    }

    public static int getEmptyManaSafeTicks() {
        return SPEC.isLoaded() ? EMPTY_MANA_SAFE_TICKS.get() : 70;
    }

    public static boolean isAutoFlyInAir() {
        ServerBalanceSnapshot snap = remoteServerSnapshot;
        if (snap != null) return snap.autoFlyInAir();
        return !SPEC.isLoaded() || AUTO_FLY_IN_AIR.get();
    }

    public static boolean isFlightHudEnabled() {
        return !SPEC.isLoaded() || SHOW_FLIGHT_HUD.get();
    }

    // --- Beams ---
    public static double getBeamRange() {
        ServerBalanceSnapshot snap = remoteServerSnapshot;
        if (snap != null) return snap.beamRange();
        return SPEC.isLoaded() ? BEAM_RANGE.get() : 128.0d;
    }

    public static double getGreatBeamRange() {
        ServerBalanceSnapshot snap = remoteServerSnapshot;
        if (snap != null) return snap.greatBeamRange();
        return SPEC.isLoaded() ? GREAT_BEAM_RANGE.get() : 192.0d;
    }

    public static double getBeamDamageScale() {
        ServerBalanceSnapshot snap = remoteServerSnapshot;
        if (snap != null) return snap.beamDamageScale();
        return SPEC.isLoaded() ? BEAM_DAMAGE_SCALE.get() : 1.0d;
    }

    public static double getBeamSplashRadius() {
        ServerBalanceSnapshot snap = remoteServerSnapshot;
        if (snap != null) return snap.beamSplashRadius();
        return SPEC.isLoaded() ? BEAM_SPLASH_RADIUS.get() : 12.0d;
    }

    public static double getGreatBeamSplashRadius() {
        ServerBalanceSnapshot snap = remoteServerSnapshot;
        if (snap != null) return snap.greatBeamSplashRadius();
        return SPEC.isLoaded() ? GREAT_BEAM_SPLASH_RADIUS.get() : 21.0d;
    }

    public static double getCorruptedBarrierMultiplier() {
        return SPEC.isLoaded() ? CORRUPTED_BARRIER_MULTIPLIER.get() : 1.5d;
    }

    public static boolean isBreakShieldOnHit() {
        return !SPEC.isLoaded() || BREAK_SHIELD_ON_HIT.get();
    }

    public static int getBlackWitherTicks() {
        return SPEC.isLoaded() ? BLACK_WITHER_TICKS.get() : 120;
    }

    public static boolean isProtectAllies() {
        return !SPEC.isLoaded() || PROTECT_ALLIES.get();
    }

    public static boolean isBeamBreakBlocks() {
        return SPEC.isLoaded() && BEAM_BREAK_BLOCKS.get();
    }

    public static double getBeamBreakRadius() {
        return SPEC.isLoaded() ? BEAM_BREAK_RADIUS.get() : 1.25d;
    }

    public static int getBeamBreakDepth() {
        return SPEC.isLoaded() ? BEAM_BREAK_DEPTH.get() : 2;
    }

    public static int getBeamChargeTicks() {
        return SPEC.isLoaded() ? Math.max(8, Math.min(30, BEAM_CHARGE_TICKS.get())) : 18;
    }

    public static int getConvergentMaxChargeTicks() {
        ServerBalanceSnapshot snap = remoteServerSnapshot;
        if (snap != null) return snap.convergentMaxChargeTicks();
        return SPEC.isLoaded() ? Math.max(20, Math.min(200, CONVERGENT_MAX_CHARGE_TICKS.get())) : 100;
    }

    public static int getConvergentMinFireIntervalTicks() {
        ServerBalanceSnapshot snap = remoteServerSnapshot;
        if (snap != null) return snap.convergentMinFireIntervalTicks();
        return SPEC.isLoaded() ? Math.max(2, Math.min(40, CONVERGENT_MIN_FIRE_INTERVAL_TICKS.get())) : 10;
    }

    public static double getConvergentBaseManaMultiplier() {
        ServerBalanceSnapshot snap = remoteServerSnapshot;
        if (snap != null) return snap.convergentBaseManaMultiplier();
        return SPEC.isLoaded() ? CONVERGENT_BASE_MANA_MULTIPLIER.get() : 1.2d;
    }

    public static double getConvergentFullChargeManaMultiplier() {
        ServerBalanceSnapshot snap = remoteServerSnapshot;
        if (snap != null) return snap.convergentFullChargeManaMultiplier();
        return SPEC.isLoaded() ? CONVERGENT_FULL_CHARGE_MANA_MULTIPLIER.get() : 2.4d;
    }

    public static double getConvergentMaxDamageMultiplier() {
        ServerBalanceSnapshot snap = remoteServerSnapshot;
        if (snap != null) return snap.convergentMaxDamageMultiplier();
        return SPEC.isLoaded() ? CONVERGENT_MAX_DAMAGE_MULTIPLIER.get() : 8.0d;
    }

    public static double getConvergentMaxSplashMultiplier() {
        ServerBalanceSnapshot snap = remoteServerSnapshot;
        if (snap != null) return snap.convergentMaxSplashMultiplier();
        return SPEC.isLoaded() ? CONVERGENT_MAX_SPLASH_MULTIPLIER.get() : 1.35d;
    }

    // --- Barrage ---
    public static double getBarrageHoming() {
        ServerBalanceSnapshot snap = remoteServerSnapshot;
        if (snap != null) return snap.barrageHoming();
        return SPEC.isLoaded() ? BARRAGE_HOMING.get() : 0.34d;
    }

    public static double getBarrageSpeed() {
        return SPEC.isLoaded() ? BARRAGE_SPEED.get() : 3.12d;
    }

    public static int getBarrageLifeTicks() {
        ServerBalanceSnapshot snap = remoteServerSnapshot;
        if (snap != null) return snap.barrageLifeTicks();
        return SPEC.isLoaded() ? BARRAGE_LIFE_TICKS.get() : 60;
    }

    public static int getBarrageFireInterval() {
        ServerBalanceSnapshot snap = remoteServerSnapshot;
        if (snap != null) return snap.barrageFireInterval();
        return SPEC.isLoaded() ? BARRAGE_FIRE_INTERVAL.get() : 14;
    }

    public static double getBarrageDamageScale() {
        ServerBalanceSnapshot snap = remoteServerSnapshot;
        if (snap != null) return snap.barrageDamageScale();
        return SPEC.isLoaded() ? BARRAGE_DAMAGE_SCALE.get() : 1.0d;
    }

    public static double getBarrageSplashRadius() {
        return SPEC.isLoaded() ? BARRAGE_SPLASH_RADIUS.get() : 1.2d;
    }

    public static double getBarrageMaxRange() {
        ServerBalanceSnapshot snap = remoteServerSnapshot;
        if (snap != null) return snap.barrageMaxRange();
        return SPEC.isLoaded() ? BARRAGE_MAX_RANGE.get() : 64.0d;
    }

    // --- Defense Barrier ---
    public static double getBarrierHpScale() {
        ServerBalanceSnapshot snap = remoteServerSnapshot;
        if (snap != null) return snap.barrierHpScale();
        return SPEC.isLoaded() ? BARRIER_HP_SCALE.get() : 1.0d;
    }

    public static int getBarrierDurationTicks() {
        ServerBalanceSnapshot snap = remoteServerSnapshot;
        if (snap != null) return snap.barrierDurationTicks();
        return SPEC.isLoaded() ? BARRIER_DURATION_TICKS.get() : 240;
    }

    public static boolean isBarrierBlockArrows() {
        return !SPEC.isLoaded() || BARRIER_BLOCK_ARROWS.get();
    }

    public static boolean isBarrierBlockMagic() {
        return !SPEC.isLoaded() || BARRIER_BLOCK_MAGIC.get();
    }

    // --- Qual Boss ---
    public static double getQualBaseHealth() {
        return SPEC.isLoaded() ? QUAL_BASE_HEALTH.get() : 750.0d;
    }

    public static double getQualHealthPerPlayer() {
        return SPEC.isLoaded() ? QUAL_HEALTH_PER_PLAYER.get() : 350.0d;
    }

    public static double getQualArmor() {
        return SPEC.isLoaded() ? QUAL_ARMOR.get() : 18.0d;
    }

    public static double getQualArmorToughness() {
        return SPEC.isLoaded() ? QUAL_ARMOR_TOUGHNESS.get() : 6.0d;
    }

    public static double getQualDamageScale() {
        return SPEC.isLoaded() ? QUAL_DAMAGE_SCALE.get() : 1.0d;
    }

    public static int getQualRestMinTicks() {
        return SPEC.isLoaded() ? QUAL_REST_MIN_TICKS.get() : 200;
    }

    public static int getQualRestMaxTicks() {
        return SPEC.isLoaded() ? QUAL_REST_MAX_TICKS.get() : 240;
    }

    public static double getQualResetDistance() {
        return SPEC.isLoaded() ? QUAL_RESET_DISTANCE.get() : 96.0d;
    }

    public static int getQualCataclysmicCooldownTicks() {
        return SPEC.isLoaded() ? QUAL_CATACLYSMIC_COOLDOWN_TICKS.get() : 400;
    }

    // --- Items & Relics ---
    public static double getStaffCastSpeedBonus() {
        ServerBalanceSnapshot snap = remoteServerSnapshot;
        if (snap != null) return snap.staffCastSpeedBonus();
        return SPEC.isLoaded() ? STAFF_CAST_SPEED_BONUS.get() : 0.10d;
    }

    public static double getStaffManaRegenBonus() {
        ServerBalanceSnapshot snap = remoteServerSnapshot;
        if (snap != null) return snap.staffManaRegenBonus();
        return SPEC.isLoaded() ? STAFF_MANA_REGEN_BONUS.get() : 0.15d;
    }

    public static double getChronosWatchRadius() {
        return SPEC.isLoaded() ? CHRONOS_WATCH_RADIUS.get() : 16.0d;
    }

    public static int getChronosWatchDurationTicks() {
        return SPEC.isLoaded() ? CHRONOS_WATCH_DURATION_TICKS.get() : 200;
    }

    public static int getChronosWatchCooldownSec() {
        return SPEC.isLoaded() ? CHRONOS_WATCH_COOLDOWN_SEC.get() : 60;
    }

    // --- Explosion Magic ---
    public static double getExplosionDamageScale() {
        ServerBalanceSnapshot snap = remoteServerSnapshot;
        if (snap != null) return snap.explosionDamageScale();
        return SPEC.isLoaded() ? EXPLOSION_DAMAGE_SCALE.get() : 1.0d;
    }

    public static double getExplosionRadius() {
        ServerBalanceSnapshot snap = remoteServerSnapshot;
        if (snap != null) return snap.explosionRadius();
        return SPEC.isLoaded() ? EXPLOSION_RADIUS.get() : 22.0d;
    }

    public static boolean isExplosionBreakBlocks() {
        return SPEC.isLoaded() && EXPLOSION_BREAK_BLOCKS.get();
    }

    public static double getExplosionCraterDepth() {
        return SPEC.isLoaded() ? EXPLOSION_CRATER_DEPTH.get() : 6.0d;
    }

    public static boolean isExplosionVolcanicCrater() {
        return !SPEC.isLoaded() || EXPLOSION_VOLCANIC_CRATER.get();
    }

    public static boolean isExplosionCraterFire() {
        return !SPEC.isLoaded() || EXPLOSION_CRATER_FIRE.get();
    }

    public static boolean isExplosionDrainMana() {
        return !SPEC.isLoaded() || EXPLOSION_DRAIN_MANA.get();
    }

    public static boolean isExplosionExhaustionEnabled() {
        return !SPEC.isLoaded() || EXPLOSION_EXHAUSTION_ENABLED.get();
    }

    public static int getExplosionExhaustionTicks() {
        return SPEC.isLoaded() ? EXPLOSION_EXHAUSTION_TICKS.get() : 100;
    }

    public static int getExplosionCastTimeTicks() {
        ServerBalanceSnapshot snap = remoteServerSnapshot;
        if (snap != null) return snap.explosionCastTimeTicks();
        return SPEC.isLoaded() ? EXPLOSION_CAST_TIME_TICKS.get() : 110;
    }

    public static float getExplosionAnimationScale() {
        return SPEC.isLoaded() ? Math.max(0.5f, Math.min(2.5f, EXPLOSION_ANIMATION_SCALE.get().floatValue())) : 1.0f;
    }

    public static double getExplosionCastRange() {
        ServerBalanceSnapshot snap = remoteServerSnapshot;
        if (snap != null) return snap.explosionCastRange();
        return SPEC.isLoaded() ? EXPLOSION_CAST_RANGE.get() : 72.0d;
    }

    // --- SMP Server Rules ---
    public static double getPvpDamageMultiplier() {
        return SPEC.isLoaded() ? PVP_DAMAGE_MULTIPLIER.get() : 1.0d;
    }

    public static int getMaxActiveGargantuasPerLevel() {
        return SPEC.isLoaded() ? MAX_ACTIVE_GARGANTUAS_PER_LEVEL.get() : 2;
    }

    public static int getMaxActiveExplosionsPerLevel() {
        return SPEC.isLoaded() ? MAX_ACTIVE_EXPLOSIONS_PER_LEVEL.get() : 3;
    }

    public static boolean isSpellDimensionDisabled(ResourceLocation dimensionId) {
        return dimensionId != null && SpellMath.isDimensionBlocked(dimensionId.toString(), getDisabledSpellDimSet());
    }

    public static boolean isUltimateDimensionDisabled(ResourceLocation dimensionId) {
        return dimensionId != null && SpellMath.isDimensionBlocked(dimensionId.toString(), getDisabledUltimateDimSet());
    }

    public static boolean isFlightDimensionDisabled(ResourceLocation dimensionId) {
        return dimensionId != null && SpellMath.isDimensionBlocked(dimensionId.toString(), getDisabledFlightDimSet());
    }

    public static boolean isAllowInventorySpellbookHotkeys() {
        return !SPEC.isLoaded() || ALLOW_INVENTORY_SPELLBOOK_HOTKEYS.get();
    }

    public static boolean isQualRaidBonusDropsEnabled() {
        return !SPEC.isLoaded() || QUAL_RAID_BONUS_DROPS.get();
    }

    public static int getGargantuaMaxEntitiesPerTick() {
        return SPEC.isLoaded() ? GARGANTUA_MAX_ENTITIES_PER_TICK.get() : 128;
    }

    // --- Spiegel (Water-Mirror Demon) ---
    public static boolean isSpiegelEnabled() {
        return !SPEC.isLoaded() || SPIEGEL_ENABLED.get();
    }

    public static double getSpiegelCoreHealth() {
        return SPEC.isLoaded() ? SPIEGEL_CORE_HEALTH.get() : 30.0d;
    }

    public static int getSpiegelExposedSeconds() {
        return SPEC.isLoaded() ? SPIEGEL_EXPOSED_SECONDS.get() : 30;
    }

    public static boolean isSpiegelBlindspotStrikeEnabled() {
        return !SPEC.isLoaded() || SPIEGEL_BLINDSPOT_STRIKE_ENABLED.get();
    }

    public static double getSpiegelBlindspotMaxDamage() {
        return SPEC.isLoaded() ? SPIEGEL_BLINDSPOT_MAX_DAMAGE.get() : 10.0d;
    }

    public static double getFrierenEchoBaseHealth() {
        return SPEC.isLoaded() ? FRIEREN_ECHO_BASE_HEALTH.get() : 260.0d;
    }

    public static double getFrierenEchoHealthPerPlayer() {
        return SPEC.isLoaded() ? FRIEREN_ECHO_HEALTH_PER_PLAYER.get() : 90.0d;
    }

    public static double getFrierenEchoDamageScale() {
        return SPEC.isLoaded() ? FRIEREN_ECHO_DAMAGE_SCALE.get() : 1.0d;
    }

    public static double getMirrorCloneMaxHealthCap() {
        return SPEC.isLoaded() ? MIRROR_CLONE_MAX_HEALTH_CAP.get() : 180.0d;
    }

    public static int getMirrorCloneMaxPerCore() {
        return SPEC.isLoaded() ? MIRROR_CLONE_MAX_PER_CORE.get() : 3;
    }

    public static int getMaxActiveSpiegelCoresPerLevel() {
        return SPEC.isLoaded() ? MAX_ACTIVE_SPIEGEL_CORES_PER_LEVEL.get() : 2;
    }

    public static int getSpiegelPedestalResetSeconds() {
        return SPEC.isLoaded() ? SPIEGEL_PEDESTAL_RESET_SECONDS.get() : 300;
    }

    public static Set<String> getMirrorCloneBlacklistSet() {
        return getDimensionCache().cloneBlacklist();
    }

    public static int getMaxActivePlayerMirrorClonesPerLevel() {
        return SPEC.isLoaded() ? MAX_ACTIVE_PLAYER_MIRROR_CLONES_PER_LEVEL.get() : 6;
    }

    public static double getMirrorCloneSummonDamageScale() {
        return SPEC.isLoaded() ? MIRROR_CLONE_SUMMON_DAMAGE_SCALE.get() : 0.45d;
    }

    public static int getFirstClassPrivilegeCooldownRefundTicks() {
        return SPEC.isLoaded() ? FIRST_CLASS_PRIVILEGE_COOLDOWN_REFUND_TICKS.get() : 30;
    }

    // --- Ruins of the King's Tomb ---
    public static boolean isKingsTombAllowBreakVaultWalls() {
        return SPEC.isLoaded() && KINGS_TOMB_ALLOW_BREAK_VAULT_WALLS.get();
    }

    public static boolean isKingsTombRelockVaultOnReset() {
        return SPEC.isLoaded() && KINGS_TOMB_RELOCK_VAULT_ON_RESET.get();
    }

    public static int getKingsTombMinSpawnDistance() {
        return SPEC.isLoaded() ? KINGS_TOMB_MIN_SPAWN_DISTANCE.get() : 1500;
    }

    public static int getKingsTombMaxSpawnDistance() {
        return SPEC.isLoaded() ? KINGS_TOMB_MAX_SPAWN_DISTANCE.get() : 1700;
    }
}
