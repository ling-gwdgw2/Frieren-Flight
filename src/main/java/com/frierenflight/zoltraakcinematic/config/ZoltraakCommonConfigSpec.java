// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.config;

import com.frierenflight.zoltraakcinematic.logic.SpellMath;
import net.minecraft.resources.Identifier;
import net.neoforged.neoforge.common.ModConfigSpec;

import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * NeoForge 26.4 {@link ModConfigSpec} defining all 104 common gameplay configuration keys
 * and binding them into the pure-Java {@link ZoltraakCinematicConfig} facade via
 * {@link ZoltraakCinematicConfig#bindLocalSnapshotSupplier} without polluting the pure-Java class.
 */
public final class ZoltraakCommonConfigSpec {

    public static final ModConfigSpec SPEC;

    // 1. Gargantua Black Hole (8)
    public static final ModConfigSpec.DoubleValue PULL_RADIUS;
    public static final ModConfigSpec.DoubleValue PULL_STRENGTH;
    public static final ModConfigSpec.DoubleValue TIDAL_DAMAGE;
    public static final ModConfigSpec.DoubleValue BLAST_DAMAGE;
    public static final ModConfigSpec.DoubleValue BLAST_RADIUS;
    public static final ModConfigSpec.DoubleValue GARGANTUA_CAST_RANGE;
    public static final ModConfigSpec.IntValue GARGANTUA_LIFETIME_TICKS;
    public static final ModConfigSpec.DoubleValue GARGANTUA_MAX_TIDAL_DAMAGE_CAP;

    // 2. Flight Magic (10)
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

    // 3. Beams (19)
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

    // 4. Barrage (7)
    public static final ModConfigSpec.DoubleValue BARRAGE_HOMING;
    public static final ModConfigSpec.DoubleValue BARRAGE_SPEED;
    public static final ModConfigSpec.IntValue BARRAGE_LIFE_TICKS;
    public static final ModConfigSpec.IntValue BARRAGE_FIRE_INTERVAL;
    public static final ModConfigSpec.DoubleValue BARRAGE_DAMAGE_SCALE;
    public static final ModConfigSpec.DoubleValue BARRAGE_SPLASH_RADIUS;
    public static final ModConfigSpec.DoubleValue BARRAGE_MAX_RANGE;

    // 5. Defense Barrier (4)
    public static final ModConfigSpec.DoubleValue BARRIER_HP_SCALE;
    public static final ModConfigSpec.IntValue BARRIER_DURATION_TICKS;
    public static final ModConfigSpec.BooleanValue BARRIER_BLOCK_ARROWS;
    public static final ModConfigSpec.BooleanValue BARRIER_BLOCK_MAGIC;

    // 6. Qual Boss (9)
    public static final ModConfigSpec.DoubleValue QUAL_BASE_HEALTH;
    public static final ModConfigSpec.DoubleValue QUAL_HEALTH_PER_PLAYER;
    public static final ModConfigSpec.DoubleValue QUAL_ARMOR;
    public static final ModConfigSpec.DoubleValue QUAL_ARMOR_TOUGHNESS;
    public static final ModConfigSpec.DoubleValue QUAL_DAMAGE_SCALE;
    public static final ModConfigSpec.IntValue QUAL_REST_MIN_TICKS;
    public static final ModConfigSpec.IntValue QUAL_REST_MAX_TICKS;
    public static final ModConfigSpec.DoubleValue QUAL_RESET_DISTANCE;
    public static final ModConfigSpec.IntValue QUAL_CATACLYSMIC_COOLDOWN_TICKS;

    // 7. Items & Relics (5)
    public static final ModConfigSpec.DoubleValue STAFF_CAST_SPEED_BONUS;
    public static final ModConfigSpec.DoubleValue STAFF_MANA_REGEN_BONUS;
    public static final ModConfigSpec.DoubleValue CHRONOS_WATCH_RADIUS;
    public static final ModConfigSpec.IntValue CHRONOS_WATCH_DURATION_TICKS;
    public static final ModConfigSpec.IntValue CHRONOS_WATCH_COOLDOWN_SEC;

    // 8. Explosion Magic (12)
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

    // 9. SMP Server Rules (9)
    public static final ModConfigSpec.DoubleValue PVP_DAMAGE_MULTIPLIER;
    public static final ModConfigSpec.IntValue MAX_ACTIVE_GARGANTUAS_PER_LEVEL;
    public static final ModConfigSpec.IntValue MAX_ACTIVE_EXPLOSIONS_PER_LEVEL;
    public static final ModConfigSpec.ConfigValue<List<? extends String>> DISABLED_SPELL_DIMENSIONS;
    public static final ModConfigSpec.ConfigValue<List<? extends String>> DISABLED_ULTIMATE_DIMENSIONS;
    public static final ModConfigSpec.ConfigValue<List<? extends String>> DISABLED_FLIGHT_DIMENSIONS;
    public static final ModConfigSpec.BooleanValue ALLOW_INVENTORY_SPELLBOOK_HOTKEYS;
    public static final ModConfigSpec.BooleanValue QUAL_RAID_BONUS_DROPS;
    public static final ModConfigSpec.IntValue GARGANTUA_MAX_ENTITIES_PER_TICK;

    // 10. Spiegel (Water-Mirror Demon) Boss & Clones (17)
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
    public static final ModConfigSpec.DoubleValue MIRROR_REFRACTION_REFLECT_MULTIPLIER;
    public static final ModConfigSpec.IntValue MAX_ACTIVE_PLAYER_MIRROR_CLONES_PER_LEVEL;
    public static final ModConfigSpec.DoubleValue MIRROR_CLONE_SUMMON_DAMAGE_SCALE;
    public static final ModConfigSpec.IntValue FIRST_CLASS_PRIVILEGE_COOLDOWN_REFUND_TICKS;

    // 11. Ruins of the King's Tomb (4) -> Total: 8+10+19+7+4+9+5+12+9+17+4 = 104 keys
    public static final ModConfigSpec.BooleanValue KINGS_TOMB_ALLOW_BREAK_VAULT_WALLS;
    public static final ModConfigSpec.BooleanValue KINGS_TOMB_RELOCK_VAULT_ON_RESET;
    public static final ModConfigSpec.IntValue KINGS_TOMB_MIN_SPAWN_DISTANCE;
    public static final ModConfigSpec.IntValue KINGS_TOMB_MAX_SPAWN_DISTANCE;

    private record DimensionCache(int epoch, Set<String> spell, Set<String> ultimate, Set<String> flight, Set<String> cloneBlacklist) {}

    private static final AtomicInteger CONFIG_EPOCH = new AtomicInteger(0);
    private static volatile DimensionCache cachedDimensions;

    static {
        ModConfigSpec.Builder builder = new ModConfigSpec.Builder();

        // 1. Gargantua Black Hole
        builder.comment("Gargantua Black Hole Settings").push("gargantua");
        PULL_RADIUS = builder.comment("Gravity pull radius in blocks.").defineInRange("pullRadius", 100.0d, 10.0d, 300.0d);
        PULL_STRENGTH = builder.comment("Gravity pull acceleration applied to nearby targets.").defineInRange("pullStrength", 0.12d, 0.01d, 2.0d);
        TIDAL_DAMAGE = builder.comment("Damage per 0.4s near the center (fraction of target Max HP).").defineInRange("tidalDamage", 0.08d, 0.01d, 1.0d);
        BLAST_DAMAGE = builder.comment("Final explosion base damage at the end of the spell.").defineInRange("blastDamage", 800.0d, 10.0d, 10000.0d);
        BLAST_RADIUS = builder.comment("Final explosion radius in blocks.").defineInRange("blastRadius", 32.0d, 5.0d, 200.0d);
        GARGANTUA_CAST_RANGE = builder.comment("Maximum crosshair aiming range in blocks when casting Gargantua.").defineInRange("castRange", 56.0d, 16.0d, 128.0d);
        GARGANTUA_LIFETIME_TICKS = builder.comment("Total lifetime of a summoned Gargantua in ticks (1200 ticks = 60.0s).").defineInRange("lifetimeTicks", 1200, 200, 2400);
        GARGANTUA_MAX_TIDAL_DAMAGE_CAP = builder.comment("Maximum tidal damage per 0.4s tick near the accretion disk.").defineInRange("maxTidalDamageCap", 200.0d, 10.0d, 10000.0d);
        builder.pop();

        // 2. Flight Magic
        builder.comment("Flight Magic Settings").push("flight");
        BASE_MANA_PER_SEC = builder.comment("Base mana cost per second at Flight level 1.").defineInRange("baseManaPerSec", 30.0d, 5.0d, 200.0d);
        MANA_SAVE_PER_LEVEL = builder.comment("Mana saved per second for each extra spell level.").defineInRange("manaSavePerLevel", 3.0d, 0.0d, 10.0d);
        SCALE_COST_WITH_MOTION = builder.comment("Increase mana drain when flying fast or high above ground.").define("scaleCostWithMotion", true);
        SPEED_COST_POWER = builder.comment("Curve exponent for extra mana drain at high flying speed.").defineInRange("speedCostPower", 1.8d, 1.0d, 3.0d);
        MAX_SPEED_SCALE = builder.comment("Maximum speed multiplier for mana drain.").defineInRange("maxSpeedScale", 3.0d, 1.0d, 20.0d);
        HEIGHT_COST_POWER = builder.comment("Curve exponent for extra mana drain when flying high above ground.").defineInRange("heightCostPower", 1.7d, 1.0d, 3.0d);
        MAX_HEIGHT_SCALE = builder.comment("Maximum altitude multiplier for mana drain.").defineInRange("maxHeightScale", 4.0d, 1.0d, 30.0d);
        EMPTY_MANA_SAFE_TICKS = builder.comment("Slow Falling ticks given if mana runs out midair (70 ticks = 3.5s).").defineInRange("emptyManaSafeTicks", 70, 0, 200);
        AUTO_FLY_IN_AIR = builder.comment("Automatically start flying in midair while the Flight effect is active.").define("autoFlyInAir", true);
        SHOW_FLIGHT_HUD = builder.comment("Show the live Flight Magic Status HUD.").define("showFlightHud", true);
        builder.pop();

        // 3. Beams
        builder.comment("Zoltraak Beam Settings").push("beams");
        BEAM_RANGE = builder.comment("Max range in blocks for standard and Corrupted Zoltraak.").defineInRange("beamRange", 128.0d, 16.0d, 256.0d);
        GREAT_BEAM_RANGE = builder.comment("Max range in blocks for charged Great Zoltraak.").defineInRange("greatBeamRange", 192.0d, 32.0d, 512.0d);
        BEAM_CHARGE_TICKS = builder.comment("Charge time in ticks before Standard/Black Zoltraak fires.").defineInRange("beamChargeTicks", 18, 8, 30);
        BEAM_DAMAGE_SCALE = builder.comment("Global damage multiplier for Zoltraak beams.").defineInRange("beamDamageScale", 1.0d, 0.1d, 10.0d);
        BEAM_SPLASH_RADIUS = builder.comment("Splash damage radius in blocks when standard/Corrupted Zoltraak strikes an obstacle.").defineInRange("beamSplashRadius", 12.0d, 0.0d, 32.0d);
        GREAT_BEAM_SPLASH_RADIUS = builder.comment("Splash damage radius in blocks when Great Zoltraak strikes an obstacle.").defineInRange("greatBeamSplashRadius", 21.0d, 0.0d, 48.0d);
        CORRUPTED_BARRIER_MULTIPLIER = builder.comment("Barrier absorption multiplier for Corrupted Zoltraak beams and Corrupted Barrage bolts.").defineInRange("corruptedBarrierMultiplier", 1.5d, 1.0d, 5.0d);
        BREAK_SHIELD_ON_HIT = builder.comment("Disable target shields when hit by a Zoltraak beam.").define("breakShieldOnHit", true);
        BLACK_WITHER_TICKS = builder.comment("Wither duration in ticks applied by Corrupted Zoltraak.").defineInRange("blackWitherTicks", 120, 0, 600);
        PROTECT_ALLIES = builder.comment("Prevent beams from hitting team members, allies, or tamed pets.").define("protectAllies", true);
        BEAM_BREAK_BLOCKS = builder.comment("Allow beams to penetrate and carve blocks when mobGriefing is enabled.").define("beamBreakBlocks", false);
        BEAM_BREAK_RADIUS = builder.comment("Tunnel radius in blocks for standard beams.").defineInRange("beamBreakRadius", 1.25d, 0.5d, 4.0d);
        BEAM_BREAK_DEPTH = builder.comment("Max solid blocks a standard Zoltraak beam can penetrate when beamBreakBlocks is enabled.").defineInRange("beamBreakDepth", 2, 1, 8);
        CONVERGENT_MAX_CHARGE_TICKS = builder.comment("Maximum Hold-RMB charge duration in ticks for Convergent Zoltraak.").defineInRange("convergentMaxChargeTicks", 100, 20, 200);
        CONVERGENT_MIN_FIRE_INTERVAL_TICKS = builder.comment("Per-player rapid-fire shot cooldown in ticks between Left-Click shots.").defineInRange("convergentMinFireIntervalTicks", 10, 2, 40);
        CONVERGENT_BASE_MANA_MULTIPLIER = builder.comment("Base mana cost multiplier for Convergent Zoltraak at 0% charge.").defineInRange("convergentBaseManaMultiplier", 1.2d, 1.0d, 3.0d);
        CONVERGENT_FULL_CHARGE_MANA_MULTIPLIER = builder.comment("Full-charge (5.0s) mana cost multiplier for Convergent Zoltraak.").defineInRange("convergentFullChargeManaMultiplier", 2.4d, 1.0d, 6.0d);
        CONVERGENT_MAX_DAMAGE_MULTIPLIER = builder.comment("Maximum damage multiplier at full 5.0s charge for Convergent Zoltraak.").defineInRange("convergentMaxDamageMultiplier", 2.85d, 1.0d, 6.0d);
        CONVERGENT_MAX_SPLASH_MULTIPLIER = builder.comment("Maximum splash radius multiplier at full 5.0s charge relative to beamSplashRadius.").defineInRange("convergentMaxSplashMultiplier", 1.35d, 0.55d, 4.0d);
        builder.pop();

        // 4. Barrage
        builder.comment("Rapid Barrage Settings").push("barrage");
        BARRAGE_HOMING = builder.comment("Steering strength toward targets.").defineInRange("homingStrength", 0.34d, 0.0d, 1.0d);
        BARRAGE_SPEED = builder.comment("Flight speed of barrage bolts in blocks per tick.").defineInRange("projectileSpeed", 3.12d, 0.5d, 6.0d);
        BARRAGE_LIFE_TICKS = builder.comment("Max bolt lifetime in ticks before disappearing.").defineInRange("lifeTicks", 60, 20, 200);
        BARRAGE_FIRE_INTERVAL = builder.comment("Ticks per full 24-circle sequential rapid-fire sweep.").defineInRange("fireIntervalTicks", 14, 4, 30);
        BARRAGE_DAMAGE_SCALE = builder.comment("Damage multiplier for barrage bolts.").defineInRange("damageScale", 1.0d, 0.1d, 5.0d);
        BARRAGE_SPLASH_RADIUS = builder.comment("Splash damage radius in blocks around bolt impact.").defineInRange("splashRadius", 1.2d, 0.0d, 4.0d);
        BARRAGE_MAX_RANGE = builder.comment("Maximum travel range in blocks for barrage bolts.").defineInRange("maxRange", 64.0d, 16.0d, 128.0d);
        builder.pop();

        // 5. Defense Barrier
        builder.comment("Defense Barrier Settings").push("barrier");
        BARRIER_HP_SCALE = builder.comment("Health multiplier for directional shields and 360 domes.").defineInRange("hpScale", 1.0d, 0.1d, 10.0d);
        BARRIER_DURATION_TICKS = builder.comment("Base barrier duration in ticks.").defineInRange("durationTicks", 240, 60, 1200);
        BARRIER_BLOCK_ARROWS = builder.comment("Deflect arrows, tridents, and standard projectiles.").define("blockArrows", true);
        BARRIER_BLOCK_MAGIC = builder.comment("Block incoming hostile magic projectiles.").define("blockMagic", true);
        builder.pop();

        // 6. Qual Boss
        builder.comment("Qual Boss Settings").push("qual_boss");
        QUAL_BASE_HEALTH = builder.comment("Qual's base max health for solo fights.").defineInRange("baseHealth", 750.0d, 200.0d, 10000.0d);
        QUAL_HEALTH_PER_PLAYER = builder.comment("Extra health added for each nearby player.").defineInRange("healthPerPlayer", 350.0d, 0.0d, 2000.0d);
        QUAL_ARMOR = builder.comment("Qual's base armor.").defineInRange("armor", 18.0d, 0.0d, 100.0d);
        QUAL_ARMOR_TOUGHNESS = builder.comment("Qual's armor toughness.").defineInRange("armorToughness", 6.0d, 0.0d, 50.0d);
        QUAL_DAMAGE_SCALE = builder.comment("Global damage multiplier for Qual boss attacks.").defineInRange("damageScale", 1.0d, 0.1d, 5.0d);
        QUAL_REST_MIN_TICKS = builder.comment("Minimum pause ticks after Qual finishes barrage.").defineInRange("restMinTicks", 200, 60, 400);
        QUAL_REST_MAX_TICKS = builder.comment("Maximum pause ticks after Qual finishes barrage.").defineInRange("restMaxTicks", 240, 80, 600);
        QUAL_RESET_DISTANCE = builder.comment("Distance in blocks before Qual despawns back into the sealing stone.").defineInRange("resetDistance", 96.0d, 32.0d, 256.0d);
        QUAL_CATACLYSMIC_COOLDOWN_TICKS = builder.comment("Cooldown in ticks between Qual's Phase 4 Cataclysmic Barrage casts.").defineInRange("cataclysmicCooldownTicks", 400, 100, 2400);
        builder.pop();

        // 7. Items & Relics
        builder.comment("Staff & Relic Settings").push("items");
        STAFF_CAST_SPEED_BONUS = builder.comment("Cast speed bonus from Frieren's Staff.").defineInRange("staffCastSpeedBonus", 0.10d, 0.0d, 1.0d);
        STAFF_MANA_REGEN_BONUS = builder.comment("Mana regen multiplier bonus from Frieren's Staff.").defineInRange("staffManaRegenBonus", 0.15d, 0.0d, 2.0d);
        CHRONOS_WATCH_RADIUS = builder.comment("Bubble radius in blocks for the Chronos Time Watch.").defineInRange("watchRadius", 16.0d, 4.0d, 64.0d);
        CHRONOS_WATCH_DURATION_TICKS = builder.comment("Slow-time duration in ticks for the Chronos Time Watch.").defineInRange("watchDurationTicks", 200, 20, 400);
        CHRONOS_WATCH_COOLDOWN_SEC = builder.comment("Cooldown in seconds for the Chronos Time Watch.").defineInRange("watchCooldownSec", 60, 10, 600);
        builder.pop();

        // 8. Explosion Magic
        builder.comment("Explosion Magic Settings").push("explosion_magic");
        EXPLOSION_DAMAGE_SCALE = builder.comment("Damage multiplier for Explosion Magic detonation.").defineInRange("explosionDamageScale", 1.0d, 0.1d, 5.0d);
        EXPLOSION_RADIUS = builder.comment("Maximum blast and crater radius (in blocks) for Explosion Magic.").defineInRange("explosionRadius", 22.0d, 8.0d, 48.0d);
        EXPLOSION_BREAK_BLOCKS = builder.comment("Whether Explosion Magic carves a custom parabolic volcanic crater.").define("explosionBreakBlocks", false);
        EXPLOSION_CRATER_DEPTH = builder.comment("Maximum crater depth (in blocks) at the center of Explosion Magic.").defineInRange("explosionCraterDepth", 6.0d, 1.0d, 16.0d);
        EXPLOSION_VOLCANIC_CRATER = builder.comment("Scorches the carved Explosion crater with volcanic blocks.").define("explosionVolcanicCrater", true);
        EXPLOSION_CRATER_FIRE = builder.comment("Ignites scattered surface flames across the scorched volcanic crater.").define("explosionCraterFire", true);
        EXPLOSION_DRAIN_MANA = builder.comment("If true (and not in Creative), casting Explosion Magic drains all remaining mana to 0.").define("explosionDrainMana", true);
        EXPLOSION_EXHAUSTION_ENABLED = builder.comment("If true (and not in Creative), casting Explosion Magic applies brief post-cast exhaustion debuffs.").define("explosionExhaustionEnabled", true);
        EXPLOSION_EXHAUSTION_TICKS = builder.comment("Duration in ticks of the post-cast exhaustion effects.").defineInRange("explosionExhaustionTicks", 100, 20, 400);
        EXPLOSION_CAST_TIME_TICKS = builder.comment("Chanting/cast time in ticks for Explosion Magic.").defineInRange("explosionCastTimeTicks", 110, 40, 240);
        EXPLOSION_ANIMATION_SCALE = builder.comment("Duration multiplier for Explosion launch, sky strike, and aftermath VFX.").defineInRange("explosionAnimationScale", 1.0d, 0.5d, 2.5d);
        EXPLOSION_CAST_RANGE = builder.comment("Maximum aiming range in blocks for Explosion Magic target selection.").defineInRange("explosionCastRange", 72.0d, 16.0d, 160.0d);
        builder.pop();

        // 9. SMP Server Rules
        builder.comment("Multiplayer Server Balance, Caps, and Dimension Rules").push("server_rules");
        PVP_DAMAGE_MULTIPLIER = builder.comment("Global damage multiplier applied when any Zoltraak spell damages another player (PvP).").defineInRange("pvpDamageMultiplier", 1.0d, 0.0d, 5.0d);
        MAX_ACTIVE_GARGANTUAS_PER_LEVEL = builder.comment("Maximum simultaneous Gargantua singularities allowed per dimension.").defineInRange("maxActiveGargantuasPerLevel", 2, 0, 16);
        MAX_ACTIVE_EXPLOSIONS_PER_LEVEL = builder.comment("Maximum simultaneous Explosion Magic entities allowed per dimension.").defineInRange("maxActiveExplosionsPerLevel", 3, 0, 16);
        DISABLED_SPELL_DIMENSIONS = builder.comment("Dimension IDs where players cannot cast Zoltraak spells.").defineListAllowEmpty("disabledSpellDimensions", Collections.<String>emptyList(), () -> "", o -> o instanceof String s && !s.isBlank());
        DISABLED_ULTIMATE_DIMENSIONS = builder.comment("Dimension IDs where players cannot cast Gargantua or Explosion Magic.").defineListAllowEmpty("disabledUltimateDimensions", Collections.<String>emptyList(), () -> "", o -> o instanceof String s && !s.isBlank());
        DISABLED_FLIGHT_DIMENSIONS = builder.comment("Dimension IDs where players cannot enable or sustain Flight Magic.").defineListAllowEmpty("disabledFlightDimensions", Collections.<String>emptyList(), () -> "", o -> o instanceof String s && !s.isBlank());
        ALLOW_INVENTORY_SPELLBOOK_HOTKEYS = builder.comment("Allow Defense (X) and Flight (V) hotkeys to scan Grimoires stored in main inventory.").define("allowInventorySpellbookHotkeys", true);
        QUAL_RAID_BONUS_DROPS = builder.comment("Grant extra Horn of Corruption / Corruption Core drops on multi-player Qual defeats.").define("qualRaidBonusDrops", true);
        GARGANTUA_MAX_ENTITIES_PER_TICK = builder.comment("Maximum entities pulled per tick by a single Gargantua vortex.").defineInRange("gargantuaMaxEntitiesPerTick", 128, 16, 1024);
        builder.pop();

        // 10. Spiegel (Water-Mirror Demon) Boss & Clones
        builder.comment("Spiegel (Water-Mirror Demon), Frieren Echo, Mirror Clone, and Pedestal Settings").push("spiegel");
        SPIEGEL_ENABLED = builder.comment("Enable the Spiegel Mirror Pedestal awakening ritual and Water-Mirror Demon encounter.").define("spiegelEnabled", true);
        SPIEGEL_CORE_HEALTH = builder.comment("Base max HP of the fragile Spiegel crystal core.").defineInRange("spiegelCoreHealth", 30.0d, 10.0d, 500.0d);
        SPIEGEL_EXPOSED_SECONDS = builder.comment("Seconds the Spiegel crystal shield remains shattered after defeating Frieren Echo.").defineInRange("spiegelExposedSeconds", 30, 5, 120);
        SPIEGEL_BLINDSPOT_STRIKE_ENABLED = builder.comment("Allow stealth players to strike Spiegel Core during Frieren Echo's Mana Detection Blindspot.").define("spiegelBlindspotStrikeEnabled", true);
        SPIEGEL_BLINDSPOT_MAX_DAMAGE = builder.comment("Maximum damage Spiegel Core can take during a single Blindspot window.").defineInRange("spiegelBlindspotMaxDamage", 10.0d, 2.0d, 100.0d);
        FRIEREN_ECHO_BASE_HEALTH = builder.comment("Base solo max HP of Frieren Echo.").defineInRange("frierenEchoBaseHealth", 260.0d, 80.0d, 2000.0d);
        FRIEREN_ECHO_HEALTH_PER_PLAYER = builder.comment("Additional Frieren Echo max HP per extra nearby challenger.").defineInRange("frierenEchoHealthPerPlayer", 90.0d, 0.0d, 500.0d);
        FRIEREN_ECHO_DAMAGE_SCALE = builder.comment("Spell power and telekinetic crush damage multiplier for Frieren Echo.").defineInRange("frierenEchoDamageScale", 1.0d, 0.25d, 3.0d);
        MIRROR_CLONE_MAX_HEALTH_CAP = builder.comment("SMP safety ceiling on copied Mirror Clone max HP.").defineInRange("mirrorCloneMaxHealthCap", 180.0d, 50.0d, 1000.0d);
        MIRROR_CLONE_MAX_PER_CORE = builder.comment("Maximum simultaneous player Mirror Clones maintained by a single Spiegel Core.").defineInRange("mirrorCloneMaxPerCore", 3, 0, 8);
        MAX_ACTIVE_SPIEGEL_CORES_PER_LEVEL = builder.comment("Maximum simultaneous Spiegel Core encounters allowed per dimension.").defineInRange("maxActiveSpiegelCoresPerLevel", 2, 0, 16);
        SPIEGEL_PEDESTAL_RESET_SECONDS = builder.comment("SMP cooldown in seconds before a Dormant Spiegel Pedestal can be recharged.").defineInRange("spiegelPedestalResetSeconds", 300, 0, 7200);
        MIRROR_CLONE_BLACKLISTED_SPELLS = builder.comment("Additional spell IDs forbidden from being copied by Mirror Clones.").defineListAllowEmpty("mirrorCloneBlacklistedSpells", Collections.<String>emptyList(), () -> "", o -> o instanceof String s && !s.isBlank());
        MIRROR_REFRACTION_REFLECT_MULTIPLIER = builder.comment("Base damage multiplier applied when Mirror Refraction reflects an incoming projectile or beam.").defineInRange("mirrorRefractionReflectMultiplier", 1.25d, 0.5d, 2.5d);
        MAX_ACTIVE_PLAYER_MIRROR_CLONES_PER_LEVEL = builder.comment("Maximum simultaneous player-summoned Mirror Clones allowed per dimension.").defineInRange("maxActivePlayerMirrorClonesPerLevel", 6, 0, 32);
        MIRROR_CLONE_SUMMON_DAMAGE_SCALE = builder.comment("Spell power multiplier for player-summoned Mirror Clones.").defineInRange("mirrorCloneSummonDamageScale", 0.45d, 0.10d, 1.50d);
        FIRST_CLASS_PRIVILEGE_COOLDOWN_REFUND_TICKS = builder.comment("Ticks refunded from active Defense Magic & Mirror Refraction cooldowns.").defineInRange("firstClassPrivilegeCooldownRefundTicks", 30, 0, 200);
        builder.pop();

        // 11. Ruins of the King's Tomb
        builder.comment("Ruins of the King's Tomb (Unique 1-Per-World Underground Cathedral & Vault Door) Settings").push("kings_tomb");
        KINGS_TOMB_ALLOW_BREAK_VAULT_WALLS = builder.comment("Allow Survival players to mine Tomb Warded Stone enclosing the Royal Treasury.").define("allowBreakVaultWalls", false);
        KINGS_TOMB_RELOCK_VAULT_ON_RESET = builder.comment("If true, recharging a dungeon-bound Spiegel Pedestal closes and relocks its linked 7x9 Vault Gate.").define("relockVaultOnPedestalReset", false);
        KINGS_TOMB_MIN_SPAWN_DISTANCE = builder.comment("Informational default minimum distance in blocks from (0, 0) for King's Tomb placement.").defineInRange("minSpawnDistanceBlocks", 1500, 256, 8000);
        KINGS_TOMB_MAX_SPAWN_DISTANCE = builder.comment("Informational default maximum distance in blocks from (0, 0) for King's Tomb placement.").defineInRange("maxSpawnDistanceBlocks", 1700, 512, 12000);
        builder.pop();

        SPEC = builder.build();
    }

    private ZoltraakCommonConfigSpec() {}

    /**
     * Binds all 104 live TOML values into the pure-Java {@link ZoltraakCinematicConfig} facade.
     */
    public static void bindToPureFacade() {
        ZoltraakCinematicConfig.bindLocalSnapshotSupplier(ZoltraakCommonConfigSpec::captureLocalSnapshot);
        ZoltraakCinematicConfig.bindFullConfigReader(new ZoltraakCinematicConfig.FullConfigReader() {
            @Override public double getPullStrength() { return SPEC.isLoaded() ? PULL_STRENGTH.get() : 0.12d; }
            @Override public double getTidalDamage() { return SPEC.isLoaded() ? TIDAL_DAMAGE.get() : 0.08d; }
            @Override public double getBlastRadius() { return SPEC.isLoaded() ? BLAST_RADIUS.get() : 32.0d; }
            @Override public int getGargantuaLifetimeTicks() { return SPEC.isLoaded() ? GARGANTUA_LIFETIME_TICKS.get() : 1200; }
            @Override public double getGargantuaMaxTidalDamageCap() { return SPEC.isLoaded() ? GARGANTUA_MAX_TIDAL_DAMAGE_CAP.get() : 200.0d; }

            @Override public boolean isScaleCostWithMotion() { return !SPEC.isLoaded() || SCALE_COST_WITH_MOTION.get(); }
            @Override public double getSpeedCostPower() { return SPEC.isLoaded() ? SPEED_COST_POWER.get() : 1.8d; }
            @Override public double getMaxSpeedScale() { return SPEC.isLoaded() ? MAX_SPEED_SCALE.get() : 3.0d; }
            @Override public double getHeightCostPower() { return SPEC.isLoaded() ? HEIGHT_COST_POWER.get() : 1.7d; }
            @Override public double getMaxHeightScale() { return SPEC.isLoaded() ? MAX_HEIGHT_SCALE.get() : 4.0d; }
            @Override public int getEmptyManaSafeTicks() { return SPEC.isLoaded() ? EMPTY_MANA_SAFE_TICKS.get() : 70; }
            @Override public boolean isShowFlightHud() { return !SPEC.isLoaded() || SHOW_FLIGHT_HUD.get(); }

            @Override public int getBeamChargeTicks() { return SPEC.isLoaded() ? Math.clamp(BEAM_CHARGE_TICKS.get(), 8, 30) : 18; }
            @Override public double getCorruptedBarrierMultiplier() { return SPEC.isLoaded() ? CORRUPTED_BARRIER_MULTIPLIER.get() : 1.5d; }
            @Override public boolean isBreakShieldOnHit() { return !SPEC.isLoaded() || BREAK_SHIELD_ON_HIT.get(); }
            @Override public int getBlackWitherTicks() { return SPEC.isLoaded() ? BLACK_WITHER_TICKS.get() : 120; }
            @Override public boolean isProtectAllies() { return !SPEC.isLoaded() || PROTECT_ALLIES.get(); }
            @Override public boolean isBeamBreakBlocks() { return SPEC.isLoaded() && BEAM_BREAK_BLOCKS.get(); }
            @Override public double getBeamBreakRadius() { return SPEC.isLoaded() ? BEAM_BREAK_RADIUS.get() : 1.25d; }
            @Override public int getBeamBreakDepth() { return SPEC.isLoaded() ? BEAM_BREAK_DEPTH.get() : 2; }

            @Override public double getBarrageSpeed() { return SPEC.isLoaded() ? BARRAGE_SPEED.get() : 3.12d; }
            @Override public double getBarrageSplashRadius() { return SPEC.isLoaded() ? BARRAGE_SPLASH_RADIUS.get() : 1.2d; }

            @Override public boolean isBarrierBlockArrows() { return !SPEC.isLoaded() || BARRIER_BLOCK_ARROWS.get(); }
            @Override public boolean isBarrierBlockMagic() { return !SPEC.isLoaded() || BARRIER_BLOCK_MAGIC.get(); }

            @Override public double getQualBaseHealth() { return SPEC.isLoaded() ? QUAL_BASE_HEALTH.get() : 750.0d; }
            @Override public double getQualHealthPerPlayer() { return SPEC.isLoaded() ? QUAL_HEALTH_PER_PLAYER.get() : 350.0d; }
            @Override public double getQualArmor() { return SPEC.isLoaded() ? QUAL_ARMOR.get() : 18.0d; }
            @Override public double getQualArmorToughness() { return SPEC.isLoaded() ? QUAL_ARMOR_TOUGHNESS.get() : 6.0d; }
            @Override public double getQualDamageScale() { return SPEC.isLoaded() ? QUAL_DAMAGE_SCALE.get() : 1.0d; }
            @Override public int getQualRestMinTicks() { return SPEC.isLoaded() ? QUAL_REST_MIN_TICKS.get() : 200; }
            @Override public int getQualRestMaxTicks() { return SPEC.isLoaded() ? QUAL_REST_MAX_TICKS.get() : 240; }
            @Override public double getQualResetDistance() { return SPEC.isLoaded() ? QUAL_RESET_DISTANCE.get() : 96.0d; }
            @Override public int getQualCataclysmicCooldownTicks() { return SPEC.isLoaded() ? QUAL_CATACLYSMIC_COOLDOWN_TICKS.get() : 400; }

            @Override public double getChronosWatchRadius() { return SPEC.isLoaded() ? CHRONOS_WATCH_RADIUS.get() : 16.0d; }
            @Override public int getChronosWatchDurationTicks() { return SPEC.isLoaded() ? CHRONOS_WATCH_DURATION_TICKS.get() : 200; }
            @Override public int getChronosWatchCooldownSec() { return SPEC.isLoaded() ? CHRONOS_WATCH_COOLDOWN_SEC.get() : 60; }

            @Override public boolean isExplosionBreakBlocks() { return SPEC.isLoaded() && EXPLOSION_BREAK_BLOCKS.get(); }
            @Override public double getExplosionCraterDepth() { return SPEC.isLoaded() ? EXPLOSION_CRATER_DEPTH.get() : 6.0d; }
            @Override public boolean isExplosionVolcanicCrater() { return !SPEC.isLoaded() || EXPLOSION_VOLCANIC_CRATER.get(); }
            @Override public boolean isExplosionCraterFire() { return !SPEC.isLoaded() || EXPLOSION_CRATER_FIRE.get(); }
            @Override public boolean isExplosionDrainMana() { return !SPEC.isLoaded() || EXPLOSION_DRAIN_MANA.get(); }
            @Override public boolean isExplosionExhaustionEnabled() { return !SPEC.isLoaded() || EXPLOSION_EXHAUSTION_ENABLED.get(); }
            @Override public int getExplosionExhaustionTicks() { return SPEC.isLoaded() ? EXPLOSION_EXHAUSTION_TICKS.get() : 100; }
            @Override public float getExplosionAnimationScale() { return SPEC.isLoaded() ? Math.clamp(EXPLOSION_ANIMATION_SCALE.get().floatValue(), 0.5f, 2.5f) : 1.0f; }

            @Override public double getPvpDamageMultiplier() { return SPEC.isLoaded() ? PVP_DAMAGE_MULTIPLIER.get() : 1.0d; }
            @Override public int getMaxActiveGargantuasPerLevel() { return SPEC.isLoaded() ? MAX_ACTIVE_GARGANTUAS_PER_LEVEL.get() : 2; }
            @Override public int getMaxActiveExplosionsPerLevel() { return SPEC.isLoaded() ? MAX_ACTIVE_EXPLOSIONS_PER_LEVEL.get() : 3; }
            @Override public Set<String> getDisabledSpellDimensions() { return getDimensionCache().spell(); }
            @Override public Set<String> getDisabledUltimateDimensions() { return getDimensionCache().ultimate(); }
            @Override public Set<String> getDisabledFlightDimensions() { return getDimensionCache().flight(); }
            @Override public boolean isAllowInventorySpellbookHotkeys() { return !SPEC.isLoaded() || ALLOW_INVENTORY_SPELLBOOK_HOTKEYS.get(); }
            @Override public boolean isQualRaidBonusDropsEnabled() { return !SPEC.isLoaded() || QUAL_RAID_BONUS_DROPS.get(); }
            @Override public int getGargantuaMaxEntitiesPerTick() { return SPEC.isLoaded() ? GARGANTUA_MAX_ENTITIES_PER_TICK.get() : 128; }

            @Override public boolean isSpiegelEnabled() { return !SPEC.isLoaded() || SPIEGEL_ENABLED.get(); }
            @Override public double getSpiegelCoreHealth() { return SPEC.isLoaded() ? SPIEGEL_CORE_HEALTH.get() : 30.0d; }
            @Override public int getSpiegelExposedSeconds() { return SPEC.isLoaded() ? SPIEGEL_EXPOSED_SECONDS.get() : 30; }
            @Override public boolean isSpiegelBlindspotStrikeEnabled() { return !SPEC.isLoaded() || SPIEGEL_BLINDSPOT_STRIKE_ENABLED.get(); }
            @Override public double getSpiegelBlindspotMaxDamage() { return SPEC.isLoaded() ? SPIEGEL_BLINDSPOT_MAX_DAMAGE.get() : 10.0d; }
            @Override public double getFrierenEchoBaseHealth() { return SPEC.isLoaded() ? FRIEREN_ECHO_BASE_HEALTH.get() : 260.0d; }
            @Override public double getFrierenEchoHealthPerPlayer() { return SPEC.isLoaded() ? FRIEREN_ECHO_HEALTH_PER_PLAYER.get() : 90.0d; }
            @Override public double getFrierenEchoDamageScale() { return SPEC.isLoaded() ? FRIEREN_ECHO_DAMAGE_SCALE.get() : 1.0d; }
            @Override public double getMirrorCloneMaxHealthCap() { return SPEC.isLoaded() ? MIRROR_CLONE_MAX_HEALTH_CAP.get() : 180.0d; }
            @Override public int getMirrorCloneMaxPerCore() { return SPEC.isLoaded() ? MIRROR_CLONE_MAX_PER_CORE.get() : 3; }
            @Override public int getMaxActiveSpiegelCoresPerLevel() { return SPEC.isLoaded() ? MAX_ACTIVE_SPIEGEL_CORES_PER_LEVEL.get() : 2; }
            @Override public int getSpiegelPedestalResetSeconds() { return SPEC.isLoaded() ? SPIEGEL_PEDESTAL_RESET_SECONDS.get() : 300; }
            @Override public Set<String> getMirrorCloneBlacklistSet() { return getDimensionCache().cloneBlacklist(); }
            @Override public int getMaxActivePlayerMirrorClonesPerLevel() { return SPEC.isLoaded() ? MAX_ACTIVE_PLAYER_MIRROR_CLONES_PER_LEVEL.get() : 6; }
            @Override public double getMirrorCloneSummonDamageScale() { return SPEC.isLoaded() ? MIRROR_CLONE_SUMMON_DAMAGE_SCALE.get() : 0.45d; }
            @Override public int getFirstClassPrivilegeCooldownRefundTicks() { return SPEC.isLoaded() ? FIRST_CLASS_PRIVILEGE_COOLDOWN_REFUND_TICKS.get() : 30; }

            @Override public boolean isKingsTombAllowBreakVaultWalls() { return SPEC.isLoaded() && KINGS_TOMB_ALLOW_BREAK_VAULT_WALLS.get(); }
            @Override public boolean isKingsTombRelockVaultOnReset() { return SPEC.isLoaded() && KINGS_TOMB_RELOCK_VAULT_ON_RESET.get(); }
            @Override public int getKingsTombMinSpawnDistance() { return SPEC.isLoaded() ? KINGS_TOMB_MIN_SPAWN_DISTANCE.get() : 1500; }
            @Override public int getKingsTombMaxSpawnDistance() { return SPEC.isLoaded() ? KINGS_TOMB_MAX_SPAWN_DISTANCE.get() : 1700; }
        });
    }

    public static void invalidateCaches() {
        CONFIG_EPOCH.incrementAndGet();
        cachedDimensions = null;
    }

    public static ServerBalanceSnapshot captureLocalSnapshot() {
        if (!SPEC.isLoaded()) {
            return ServerBalanceSnapshot.defaults();
        }
        return ServerBalanceSnapshot.sanitized(
                BEAM_RANGE.get(),
                GREAT_BEAM_RANGE.get(),
                BEAM_DAMAGE_SCALE.get(),
                BEAM_SPLASH_RADIUS.get(),
                GREAT_BEAM_SPLASH_RADIUS.get(),
                BARRAGE_DAMAGE_SCALE.get(),
                BARRAGE_FIRE_INTERVAL.get(),
                BARRAGE_LIFE_TICKS.get(),
                BARRAGE_MAX_RANGE.get(),
                BARRAGE_HOMING.get(),
                BARRIER_HP_SCALE.get(),
                BARRIER_DURATION_TICKS.get(),
                BASE_MANA_PER_SEC.get(),
                MANA_SAVE_PER_LEVEL.get(),
                AUTO_FLY_IN_AIR.get(),
                PULL_RADIUS.get(),
                BLAST_DAMAGE.get(),
                GARGANTUA_CAST_RANGE.get(),
                EXPLOSION_DAMAGE_SCALE.get(),
                EXPLOSION_RADIUS.get(),
                EXPLOSION_CAST_TIME_TICKS.get(),
                EXPLOSION_CAST_RANGE.get(),
                STAFF_CAST_SPEED_BONUS.get(),
                STAFF_MANA_REGEN_BONUS.get(),
                MIRROR_REFRACTION_REFLECT_MULTIPLIER.get(),
                CONVERGENT_MAX_CHARGE_TICKS.get(),
                CONVERGENT_MIN_FIRE_INTERVAL_TICKS.get(),
                CONVERGENT_BASE_MANA_MULTIPLIER.get(),
                CONVERGENT_FULL_CHARGE_MANA_MULTIPLIER.get(),
                CONVERGENT_MAX_DAMAGE_MULTIPLIER.get(),
                CONVERGENT_MAX_SPLASH_MULTIPLIER.get()
        );
    }

    public static boolean isSpellDimensionDisabled(Identifier dimensionId) {
        return dimensionId != null && SpellMath.isDimensionBlocked(dimensionId.toString(), getDimensionCache().spell());
    }

    public static boolean isUltimateDimensionDisabled(Identifier dimensionId) {
        return dimensionId != null && SpellMath.isDimensionBlocked(dimensionId.toString(), getDimensionCache().ultimate());
    }

    public static boolean isFlightDimensionDisabled(Identifier dimensionId) {
        return dimensionId != null && SpellMath.isDimensionBlocked(dimensionId.toString(), getDimensionCache().flight());
    }

    public static Set<String> getMirrorCloneBlacklistSet() {
        return getDimensionCache().cloneBlacklist();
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
                normalizeList(DISABLED_SPELL_DIMENSIONS.get()),
                normalizeList(DISABLED_ULTIMATE_DIMENSIONS.get()),
                normalizeList(DISABLED_FLIGHT_DIMENSIONS.get()),
                normalizeList(MIRROR_CLONE_BLACKLISTED_SPELLS.get())
        );
        if (CONFIG_EPOCH.get() == epoch) {
            cachedDimensions = built;
        }
        return built;
    }

    private static Set<String> normalizeList(List<? extends String> raw) {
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
}
