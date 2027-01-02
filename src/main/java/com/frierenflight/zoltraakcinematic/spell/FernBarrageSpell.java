// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.spell;

import com.frierenflight.zoltraakcinematic.ZoltraakCinematicMod;
import com.frierenflight.zoltraakcinematic.arcane.ArcaneCastSource;
import com.frierenflight.zoltraakcinematic.arcane.ArcaneCastType;
import com.frierenflight.zoltraakcinematic.arcane.ArcaneDamageResolver;
import com.frierenflight.zoltraakcinematic.arcane.ArcaneRarity;
import com.frierenflight.zoltraakcinematic.arcane.ArcaneSchool;
import com.frierenflight.zoltraakcinematic.arcane.ArcaneSpell;
import com.frierenflight.zoltraakcinematic.arcane.data.ArcanePlayerData;
import com.frierenflight.zoltraakcinematic.arcane.logic.ArcaneCoreMath;
import com.frierenflight.zoltraakcinematic.config.ZoltraakCinematicConfig;
import com.frierenflight.zoltraakcinematic.entity.ZoltraakBarrageProjectileEntity;
import com.frierenflight.zoltraakcinematic.entity.boss.QualBossEntity;
import com.frierenflight.zoltraakcinematic.entity.boss.ai.QualCataclysmicGoal;
import com.frierenflight.zoltraakcinematic.logic.SpellMath;
import com.frierenflight.zoltraakcinematic.logic.Vec3d;
import com.frierenflight.zoltraakcinematic.registry.ModCinematicSchools;
import com.frierenflight.zoltraakcinematic.registry.ModCinematicSounds;
import com.frierenflight.zoltraakcinematic.registry.ModCinematicTags;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Fern's Grand Phalanx Barrage (Ordinary Defensive Magic - Demon Slaying).
 * Manifests an imposing 24-circle celestial matrix, continuously unleashing converging
 * guided Zoltraak light lances at the target point.
 */
public class FernBarrageSpell extends ArcaneSpell {

    public static final Identifier ID = Identifier.fromNamespaceAndPath(ZoltraakCinematicMod.MODID, "zoltraak_barrage");

    public static final int BARRAGE_CIRCLE_COUNT = SpellMath.BARRAGE_CIRCLE_COUNT;
    public static final int BARRAGE_FIRE_INTERVAL = 14; // Full 24-circle sequential sweep cycle (14 ticks = 0.7s)
    public static final int BARRAGE_INITIAL_DELAY = SpellMath.BARRAGE_INITIAL_DELAY; // 5 ticks (~0.25s) until inner halo opens
    public static final long AUTO_TARGET_CACHE_TTL_TICKS = SpellMath.BARRAGE_AUTO_TARGET_CACHE_TTL_TICKS;
    public static final double AUTO_TARGET_CONE_DOT = SpellMath.BARRAGE_AUTO_TARGET_CONE_DOT;

    // 24-Circle Wide Celestial Wing Array (14.1m wide, 3 concentric sweeping arcs, zero overlap)
    public static final Vec3d[] BARRAGE_CIRCLE_OFFSETS = SpellMath.BARRAGE_CIRCLE_OFFSETS;
    public static final float[] BARRAGE_CIRCLE_SCALES = SpellMath.BARRAGE_CIRCLE_SCALES;

    private record CachedAutoTarget(ResourceKey<Level> dimension, int targetEntityId, long sampleTick) {}
    private static final Map<UUID, CachedAutoTarget> AUTO_TARGET_CACHE = new ConcurrentHashMap<>();

    public FernBarrageSpell() {
        // 14 mana per 10-tick deduct interval (~196 mana over full 7s channel);
        // baseSpellPower is scaled by 0.01f per bolt (35 -> 0.35 dmg/bolt, ~81 dmg over 231 bolts).
        this.baseManaCost = 14;
        this.manaCostPerLevel = 0;
        this.baseSpellPower = 35;
        this.spellPowerPerLevel = 0;
        this.baseCooldownTicks = 280; // 14.0s
        this.baseCastTimeTicks = 140; // Continuous channel up to 7.0 seconds (~231 bolts at 14-tick cycle)
        this.maxLevel = 1;
        this.allowCrafting = true;
        this.allowLooting = true;
    }

    public static void clearAutoTarget(UUID casterId) {
        if (casterId != null) {
            AUTO_TARGET_CACHE.remove(casterId);
        }
    }

    public static void clearAutoTargetCache() {
        AUTO_TARGET_CACHE.clear();
    }

    public static boolean isAutoTargetCacheValid(
            boolean sameDimension,
            long nowTick,
            long cachedTick,
            boolean targetAlive,
            double distSq,
            double maxRangeSq,
            double lookDot
    ) {
        return SpellMath.isBarrageAutoTargetCacheValid(
                sameDimension, nowTick, cachedTick, targetAlive, distSq, maxRangeSq, lookDot);
    }

    @Override
    public Identifier getSpellId() {
        return ID;
    }

    @Override
    public ArcaneSchool getSchool() {
        return ModCinematicSchools.ORDINARY_MAGIC.get();
    }

    @Override
    public ArcaneRarity getMinRarity() {
        return ArcaneRarity.EPIC;
    }

    @Override
    public ArcaneCastType getCastType() {
        return ArcaneCastType.CONTINUOUS;
    }

    protected int getColorTheme() {
        return 0; // 0 = Demon Slaying / Holy White-Cyan
    }

    /** Pulls a wide-array circle position inward in front of solid blocks so cave/dungeon shots never spawn inside walls. */
    public static Vec3 resolveClearCirclePos(Level level, LivingEntity caster, Vec3 eyePos, Vec3 desiredPos) {
        if (level == null || caster == null) {
            return desiredPos;
        }
        HitResult hit = level.clip(new ClipContext(
                eyePos, desiredPos,
                ClipContext.Block.COLLIDER,
                ClipContext.Fluid.NONE,
                caster
        ));
        if (hit != null && hit.getType() == HitResult.Type.BLOCK) {
            return eyePos.lerp(hit.getLocation(), 0.85);
        }
        return desiredPos;
    }

    /** Returns the caster-specific formation scale (1.15x for colossal Qual Boss, 1.0x for players). */
    public static float getFormationScale(LivingEntity caster) {
        return (caster instanceof QualBossEntity) ? 1.15f : 1.0f;
    }

    @Override
    public boolean checkPreCastConditions(Level level, int spellLevel, LivingEntity entity, @Nullable ArcanePlayerData data) {
        return SpellRuleChecks.canCastGeneralSpell(level, entity)
                && super.checkPreCastConditions(level, spellLevel, entity, data);
    }

    @Override
    public void onServerCastTick(Level level, int spellLevel, LivingEntity entity, @Nullable ArcanePlayerData data) {
        super.onServerCastTick(level, spellLevel, entity, data);
        if (data == null) {
            return;
        }

        if (entity instanceof Player player && player.isCreative()) {
            float minCreativeMana = getManaCost(spellLevel) * 4.0f;
            if (data.getMana() < minCreativeMana) {
                data.setMana(minCreativeMana);
            }
        }

        int total = data.getCastDuration();
        int remaining = data.getCastDurationRemaining();
        int elapsed = total - remaining;

        // Anime-style wide-fan cascading rapid-fire:
        // Once the inner halo opens (tick 5), circles fire sequentially 1-2 bolts per tick
        // chasing the outward bloom across all 24 wide circles and looping continuously while channeled.
        if (elapsed >= BARRAGE_INITIAL_DELAY) {
            int step = elapsed - BARRAGE_INITIAL_DELAY;
            int cycleTicks = Math.max(2, ZoltraakCinematicConfig.getBarrageFireInterval());
            int prevTotal = SpellMath.barrageScheduledShotsBefore(step, cycleTicks);
            int currTotal = SpellMath.barrageScheduledShotsBefore(step + 1, cycleTicks);
            if (currTotal > prevTotal) {
                spawnSequentialShots(level, spellLevel, entity, getColorTheme(), prevTotal, currTotal, step);
            }
        }
    }

    @Override
    public void onCastComplete(Level level, int spellLevel, LivingEntity entity, @Nullable ArcanePlayerData data, boolean cancelled) {
        if (entity != null) {
            AUTO_TARGET_CACHE.remove(entity.getUUID());
        }
        super.onCastComplete(level, spellLevel, entity, data, cancelled);
    }

    public static LivingEntity findAutoTarget(Level level, LivingEntity caster, double maxRange) {
        if (caster == null || level == null) {
            return null;
        }

        Vec3 eyePos = caster.getEyePosition();
        Vec3 look = caster.getLookAngle().normalize();

        boolean respectFF = ZoltraakCinematicConfig.isProtectAllies();
        AABB searchBox = caster.getBoundingBox().inflate(maxRange);
        List<LivingEntity> candidates = level.getEntitiesOfClass(LivingEntity.class, searchBox, target -> {
            if (target == caster || !target.isAlive() || target.isSpectator()) return false;
            if (target instanceof ArmorStand) return false;
            if (target.getType().builtInRegistryHolder().is(ModCinematicTags.EntityTypes.SPELL_TARGET_BLACKLIST)) return false;
            if (respectFF && ArcaneDamageResolver.isFriendlyFireBetween(caster, target)) return false;
            if (target instanceof Player player) {
                if (player.isCreative() || player.isSpectator()) return false;
                if (caster instanceof Player cp && !cp.canHarmPlayer(player)) return false;
            }
            return true;
        });

        LivingEntity bestTarget = null;
        double bestScore = -1.0;

        for (LivingEntity candidate : candidates) {
            Vec3 toTarget = candidate.getBoundingBox().getCenter().subtract(eyePos);
            double dist = toTarget.length();
            if (dist > maxRange || dist < 0.5) {
                continue;
            }

            Vec3 dirToTarget = toTarget.normalize();
            double dot = look.dot(dirToTarget);

            // Wide forward acquisition cone (~78 degrees from look direction)
            if (dot < AUTO_TARGET_CONE_DOT) {
                continue;
            }

            double score = (dot * 2.5) + (1.0 - (dist / maxRange));

            // Line of sight check to prioritize unoccluded targets
            HitResult hit = level.clip(new ClipContext(
                    eyePos, candidate.getEyePosition(),
                    ClipContext.Block.COLLIDER,
                    ClipContext.Fluid.NONE,
                    caster
            ));
            if (hit != null && hit.getType() == HitResult.Type.BLOCK) {
                score *= 0.4;
            }

            if (score > bestScore) {
                bestScore = score;
                bestTarget = candidate;
            }
        }

        return bestTarget;
    }

    protected void spawnSequentialShots(
            Level level,
            int spellLevel,
            LivingEntity entity,
            int colorTheme,
            int firstShotNumber,
            int endShotNumberExclusive,
            int fireStep
    ) {
        if (!(level instanceof ServerLevel serverLevel)) {
            return;
        }

        Vec3 eyePos = entity.getEyePosition();
        Vec3 look = entity.getLookAngle().normalize();
        double maxRange = ZoltraakCinematicConfig.getBarrageMaxRange();
        double aimRange = maxRange * 0.875d;
        LivingEntity lockedTarget = null;
        // Honor a Mob/Boss's explicit combat target instead of letting stray passive mobs steal its barrage
        if (entity instanceof Mob mob) {
            LivingEntity mobTarget = mob.getTarget();
            if (mobTarget != null && mobTarget.isAlive() && !mobTarget.isSpectator()
                    && mobTarget.distanceToSqr(entity) <= maxRange * maxRange) {
                lockedTarget = mobTarget;
            }
        }
        if (lockedTarget == null) {
            lockedTarget = resolveCachedAutoTarget(serverLevel, entity, eyePos, look, aimRange);
        }

        Vec3 targetPos;
        if (lockedTarget != null) {
            targetPos = lockedTarget.getBoundingBox().getCenter();
        } else {
            targetPos = eyePos.add(look.scale(aimRange));
            HitResult blockHit = level.clip(new ClipContext(
                    eyePos, targetPos,
                    ClipContext.Block.COLLIDER,
                    ClipContext.Fluid.NONE,
                    entity
            ));
            if (blockHit != null && blockHit.getType() != HitResult.Type.MISS) {
                targetPos = blockHit.getLocation();
            }
        }

        float yRot = entity.getYRot();
        float xRot = entity.getXRot();
        boolean airborne = !entity.onGround();
        float formationScale = getFormationScale(entity);
        Vec3 right = Vec3.directionFromRotation(0, yRot + 90.0f);
        Vec3 worldUp = new Vec3(0, 1, 0);
        Vec3d eyeVec = new Vec3d(eyePos.x, eyePos.y, eyePos.z);

        float bulletDamage = getBulletDamage(spellLevel, entity);
        double configSpeed = ZoltraakCinematicConfig.getBarrageSpeed();
        double homingStrength = ZoltraakCinematicConfig.getBarrageHoming();

        Vec3 lastSoundPos = null;
        for (int shotNum = firstShotNumber; shotNum < endShotNumberExclusive; shotNum++) {
            int circleIdx = SpellMath.barrageCircleIndexForShot(shotNum);
            Vec3d localOffset = BARRAGE_CIRCLE_OFFSETS[circleIdx];
            Vec3d desired = SpellMath.computeBarrageCircleWorldPos(eyeVec, yRot, xRot, airborne, circleIdx, 1.0f, formationScale);
            Vec3 desiredSpawn = new Vec3(desired.x(), desired.y(), desired.z());
            Vec3 spawnPos = resolveClearCirclePos(level, entity, eyePos, desiredSpawn);
            lastSoundPos = spawnPos;

            // Micro polar spread around the convergence focal point
            float spreadRadius = 0.012f;
            float theta = entity.getRandom().nextFloat() * ((float) Math.PI * 2.0f);
            float r = (float) Math.sqrt(entity.getRandom().nextFloat()) * spreadRadius;

            Vec3 deviatedTarget = targetPos
                    .add(right.scale(r * 48.0 * Math.cos(theta)))
                    .add(worldUp.scale(r * 48.0 * Math.sin(theta)));

            Vec3 directDir = deviatedTarget.subtract(spawnPos);
            double distToTarget = directDir.length();
            Vec3 finalDir = distToTarget > 1.0E-4 ? directDir.scale(1.0 / distToTarget) : look;

            // Anime curved lance bloom: when homing onto a distant target, launch slightly forward/outward
            // from the wide wing circle so guidance curves the light ribbon gracefully into the target.
            if (lockedTarget != null && homingStrength >= 0.15 && distToTarget > 6.5) {
                Vec3 wingFlare = right.scale(localOffset.x()).add(worldUp.scale(Math.max(0.0, localOffset.y() - 0.5)));
                if (wingFlare.lengthSqr() > 1.0E-4) {
                    Vec3 launchArc = look.add(wingFlare.normalize().scale(0.24)).normalize();
                    finalDir = finalDir.lerp(launchArc, 0.34).normalize();
                }
            }

            ZoltraakBarrageProjectileEntity bullet = new ZoltraakBarrageProjectileEntity(serverLevel, entity, bulletDamage, colorTheme);
            bullet.setPos(spawnPos.x, spawnPos.y, spawnPos.z);
            bullet.setSpawnOrigin(spawnPos);
            bullet.setCircleIndex(circleIdx);
            bullet.setTargetEntity(lockedTarget);
            double speed = configSpeed + (entity.getRandom().nextDouble() * 0.16);
            bullet.setDeltaMovement(finalDir.scale(speed));

            serverLevel.addFreshEntity(bullet);
        }

        // Rhythmic stereo rapid-fire discharge sound emitted from the firing wing position (every 2 ticks)
        if (lastSoundPos != null && (fireStep % 2 == 0)) {
            boolean isPurple = colorTheme == 1;
            float basePitch = isPurple ? 0.78f : 1.04f;
            float pitchStep = 0.94f + (float) (firstShotNumber % 5) * 0.045f;
            level.playSound(null, lastSoundPos.x, lastSoundPos.y, lastSoundPos.z,
                    ModCinematicSounds.ZOLTRAAK_FIRE.get(), SoundSource.PLAYERS, 0.80f, basePitch * pitchStep);
        }
    }

    private static LivingEntity resolveCachedAutoTarget(
            ServerLevel level,
            LivingEntity caster,
            Vec3 eyePos,
            Vec3 look,
            double maxRange
    ) {
        long nowTick = level.getGameTime();
        ResourceKey<Level> dim = level.dimension();
        UUID casterId = caster.getUUID();
        double maxRangeSq = maxRange * maxRange;

        CachedAutoTarget cached = AUTO_TARGET_CACHE.get(casterId);
        if (cached != null) {
            if (cached.targetEntityId() < 0) {
                if (dim.equals(cached.dimension()) && nowTick >= cached.sampleTick()
                        && (nowTick - cached.sampleTick()) < AUTO_TARGET_CACHE_TTL_TICKS) {
                    return null;
                }
            } else {
                Entity e = level.getEntity(cached.targetEntityId());
                if (e instanceof LivingEntity living && !living.isSpectator()
                        && !living.getType().builtInRegistryHolder().is(ModCinematicTags.EntityTypes.SPELL_TARGET_BLACKLIST)) {
                    Vec3 toTarget = living.getBoundingBox().getCenter().subtract(eyePos);
                    double distSq = toTarget.lengthSqr();
                    double dot = distSq > 1.0E-6 ? look.dot(toTarget.scale(1.0 / Math.sqrt(distSq))) : -1.0;
                    if (isAutoTargetCacheValid(dim.equals(cached.dimension()), nowTick, cached.sampleTick(),
                            living.isAlive(), distSq, maxRangeSq, dot)) {
                        return living;
                    }
                }
            }
        }

        if (AUTO_TARGET_CACHE.size() > 64) {
            AUTO_TARGET_CACHE.entrySet().removeIf(entry -> {
                long age = nowTick - entry.getValue().sampleTick();
                return age < 0L || age >= AUTO_TARGET_CACHE_TTL_TICKS * 4L;
            });
        }

        LivingEntity found = findAutoTarget(level, caster, maxRange);
        AUTO_TARGET_CACHE.put(casterId, new CachedAutoTarget(dim, found != null ? found.getId() : -1, nowTick));
        return found;
    }

    public float getBulletDamage(int spellLevel, @Nullable LivingEntity entity) {
        float base = Math.max(0.05f, getSpellPower(spellLevel, entity) * 0.01f);
        if (entity instanceof QualBossEntity qual) {
            base *= (float) ZoltraakCinematicConfig.getQualDamageScale();
            if (qual.isCataclysmicBarrageEmpowered()) {
                base *= QualCataclysmicGoal.BARRAGE_DAMAGE_MULT;
            }
        }
        return base;
    }

    protected int getEstimatedChannelBolts(int spellLevel) {
        int activeTicks = Math.max(0, getCastTime(spellLevel) - BARRAGE_INITIAL_DELAY);
        int cycleTicks = Math.max(2, ZoltraakCinematicConfig.getBarrageFireInterval());
        return SpellMath.barrageScheduledShotsBefore(activeTicks, cycleTicks);
    }

    @Override
    public List<MutableComponent> getUniqueInfo(int spellLevel, @Nullable LivingEntity caster) {
        float bulletDmg = getBulletDamage(spellLevel, caster) * (float) ZoltraakCinematicConfig.getBarrageDamageScale();
        float salvoDmg = bulletDmg * 24.0f;
        int estBolts = getEstimatedChannelBolts(spellLevel);
        float totalDmg = bulletDmg * estBolts;
        return List.of(
                Component.translatable("ui.zoltraak_cinematic.damage",
                        ArcaneCoreMath.formatDecimal(salvoDmg, 1) + " (" + ArcaneCoreMath.formatDecimal(bulletDmg, 2) + "x24)"),
                Component.translatable("ui.zoltraak_cinematic.barrage_total",
                        ArcaneCoreMath.formatDecimal(totalDmg, 1), estBolts),
                Component.translatable("spell.zoltraak_cinematic.barrage_rate", "24x Sequential Light Lances"),
                Component.translatable("spell.zoltraak_cinematic.fern_barrage.perk")
        );
    }
}
