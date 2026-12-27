// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.spell;

import com.frierenflight.zoltraakcinematic.ZoltraakCinematicMod;
import com.frierenflight.zoltraakcinematic.entity.ZoltraakBarrageProjectileEntity;
import com.frierenflight.zoltraakcinematic.entity.boss.QualBossEntity;
import com.frierenflight.zoltraakcinematic.logic.SpellMath;
import com.frierenflight.zoltraakcinematic.registry.ModCinematicSounds;
import com.frierenflight.zoltraakcinematic.registry.ModCinematicTags;
import io.redspace.ironsspellbooks.api.config.DefaultConfig;
import io.redspace.ironsspellbooks.api.magic.MagicData;
import io.redspace.ironsspellbooks.api.spells.AbstractSpell;
import io.redspace.ironsspellbooks.api.spells.CastResult;
import io.redspace.ironsspellbooks.api.spells.CastSource;
import io.redspace.ironsspellbooks.api.spells.CastType;
import io.redspace.ironsspellbooks.api.spells.SpellAnimations;
import io.redspace.ironsspellbooks.api.spells.SpellRarity;
import io.redspace.ironsspellbooks.api.util.AnimationHolder;
import io.redspace.ironsspellbooks.api.util.Utils;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Fern's Grand Phalanx Barrage (Ordinary Defensive Magic - Demon Slaying).
 * Manifests an imposing 24-circle celestial matrix, continuously unleashing converging
 * guided Zoltraak light lances at the target point.
 */
public class FernBarrageSpell extends AbstractSpell {
    private final ResourceLocation spellId = ResourceLocation.fromNamespaceAndPath(ZoltraakCinematicMod.MODID, "zoltraak_barrage");
    private final DefaultConfig defaultConfig = new DefaultConfig()
            .setMinRarity(SpellRarity.EPIC)
            .setSchoolResource(com.frierenflight.zoltraakcinematic.registry.ModCinematicSchools.ORDINARY_MAGIC_RESOURCE)
            .setMaxLevel(1)
            .setCooldownSeconds(14.0)
            .build();

    public static final int BARRAGE_CIRCLE_COUNT = SpellMath.BARRAGE_CIRCLE_COUNT;
    public static final int BARRAGE_FIRE_INTERVAL = 14; // Full 24-circle sequential sweep cycle (14 ticks = 0.7s)
    public static final int BARRAGE_INITIAL_DELAY = SpellMath.BARRAGE_INITIAL_DELAY; // 5 ticks (~0.25s) until inner halo opens and starts firing
    public static final long AUTO_TARGET_CACHE_TTL_TICKS = SpellMath.BARRAGE_AUTO_TARGET_CACHE_TTL_TICKS;
    public static final double AUTO_TARGET_CONE_DOT = SpellMath.BARRAGE_AUTO_TARGET_CONE_DOT;

    private record CachedAutoTarget(ResourceKey<Level> dimension, int targetEntityId, long sampleTick) {}
    private static final Map<UUID, CachedAutoTarget> AUTO_TARGET_CACHE = new ConcurrentHashMap<>();

    public static void clearAutoTarget(UUID casterId) {
        if (casterId != null) {
            AUTO_TARGET_CACHE.remove(casterId);
        }
    }

    public static void clearAutoTargetCache() {
        AUTO_TARGET_CACHE.clear();
    }

    public static boolean isAutoTargetCacheValid(boolean sameDimension, long nowTick, long cachedTick,
                                                 boolean targetAlive, double distSq, double maxRangeSq,
                                                 double lookDot) {
        return SpellMath.isBarrageAutoTargetCacheValid(sameDimension, nowTick, cachedTick, targetAlive, distSq, maxRangeSq, lookDot);
    }

    // 24-Circle Wide Celestial Wing Array (14.1m wide, 3 concentric sweeping arcs, zero overlap)
    public static final Vec3[] BARRAGE_CIRCLE_OFFSETS = SpellMath.BARRAGE_CIRCLE_OFFSETS;
    public static final float[] BARRAGE_CIRCLE_SCALES = SpellMath.BARRAGE_CIRCLE_SCALES;

    public FernBarrageSpell() {
        // 14 mana per 10-tick ISS deduct interval (~196 mana over full 7s channel); 28 mana needed on Tick 0.
        // baseSpellPower is scaled by 0.01f per bolt (35 -> 0.35 dmg/bolt, ~81 dmg over 231 bolts) to match Iron's Spells baseline.
        this.baseManaCost = 14;
        this.manaCostPerLevel = 0;
        this.baseSpellPower = 35;
        this.spellPowerPerLevel = 0;
        this.castTime = 140; // Continuous channel up to 7.0 seconds (~231 bolts at 14-tick cycle)
    }

    @Override
    public CastResult canBeCastedBy(int spellLevel, CastSource castSource, MagicData magicData, net.minecraft.world.entity.player.Player player) {
        if (player != null && player.isCreative()) {
            return new CastResult(CastResult.Type.SUCCESS);
        }
        return super.canBeCastedBy(spellLevel, castSource, magicData, player);
    }

    @Override
    public ResourceLocation getSpellResource() {
        return spellId;
    }

    @Override
    public DefaultConfig getDefaultConfig() {
        return defaultConfig;
    }

    @Override
    public CastType getCastType() {
        return CastType.CONTINUOUS;
    }

    @Override
    public Optional<net.minecraft.sounds.SoundEvent> getCastStartSound() {
        return Optional.empty();
    }

    @Override
    public Optional<net.minecraft.sounds.SoundEvent> getCastFinishSound() {
        // Suppress default school vanilla beacon sound; Barrage uses pure custom Zoltraak audio
        return Optional.empty();
    }

    @Override
    public AnimationHolder getCastStartAnimation() {
        return SpellAnimations.ONE_HANDED_RAY_SHOOT;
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
    public boolean checkPreCastConditions(Level level, int spellLevel, LivingEntity entity, MagicData playerMagicData) {
        if (!SpellRuleChecks.canCastGeneralSpell(level, entity)) {
            return false;
        }
        return super.checkPreCastConditions(level, spellLevel, entity, playerMagicData);
    }

    @Override
    public void onServerCastTick(Level level, int spellLevel, LivingEntity entity, MagicData playerMagicData) {
        super.onServerCastTick(level, spellLevel, entity, playerMagicData);

        if (entity instanceof net.minecraft.world.entity.player.Player player && player.isCreative() && playerMagicData != null) {
            float minCreativeMana = this.getManaCost(spellLevel) * 4.0f;
            if (playerMagicData.getMana() < minCreativeMana) {
                playerMagicData.setMana(minCreativeMana);
            }
        }

        int total = playerMagicData.getCastDuration();
        int remaining = playerMagicData.getCastDurationRemaining();
        int elapsed = total - remaining;

        // Anime-style wide-fan cascading rapid-fire:
        // Once the inner halo opens (tick 5), circles fire sequentially 1-2 bolts per tick
        // chasing the outward bloom across all 24 wide circles and looping continuously while channeled.
        if (elapsed >= BARRAGE_INITIAL_DELAY) {
            int step = elapsed - BARRAGE_INITIAL_DELAY;
            int cycleTicks = Math.max(2, com.frierenflight.zoltraakcinematic.config.ZoltraakCinematicConfig.getBarrageFireInterval());
            int prevTotal = SpellMath.barrageScheduledShotsBefore(step, cycleTicks);
            int currTotal = SpellMath.barrageScheduledShotsBefore(step + 1, cycleTicks);
            if (currTotal > prevTotal) {
                spawnSequentialShots(level, spellLevel, entity, getColorTheme(), prevTotal, currTotal, step);
            }
        }
    }

    @Override
    public void onServerCastComplete(Level level, int spellLevel, LivingEntity entity, MagicData playerMagicData, boolean cancelled) {
        if (entity != null) {
            AUTO_TARGET_CACHE.remove(entity.getUUID());
        }
        super.onServerCastComplete(level, spellLevel, entity, playerMagicData, cancelled);
    }

    public static LivingEntity findAutoTarget(Level level, LivingEntity caster, double maxRange) {
        if (caster == null || level == null) return null;

        Vec3 eyePos = caster.getEyePosition();
        Vec3 look = caster.getLookAngle().normalize();

        boolean respectFF = com.frierenflight.zoltraakcinematic.config.ZoltraakCinematicConfig.isProtectAllies();
        net.minecraft.world.phys.AABB searchBox = caster.getBoundingBox().inflate(maxRange);
        List<LivingEntity> candidates = level.getEntitiesOfClass(LivingEntity.class, searchBox, target -> {
            if (target == caster || !target.isAlive() || target.isSpectator()) return false;
            if (target instanceof net.minecraft.world.entity.decoration.ArmorStand) return false;
            if (target.getType().is(ModCinematicTags.EntityTypes.SPELL_TARGET_BLACKLIST)) return false;
            if (respectFF && io.redspace.ironsspellbooks.damage.DamageSources.isFriendlyFireBetween(caster, target)) return false;
            if (target instanceof net.minecraft.world.entity.player.Player player) {
                if (player.isCreative() || player.isSpectator()) return false;
                if (caster instanceof net.minecraft.world.entity.player.Player cp && !cp.canHarmPlayer(player)) return false;
            }
            return true;
        });

        LivingEntity bestTarget = null;
        double bestScore = -1.0;

        for (LivingEntity candidate : candidates) {
            Vec3 toTarget = candidate.getBoundingBox().getCenter().subtract(eyePos);
            double dist = toTarget.length();
            if (dist > maxRange || dist < 0.5) continue;

            Vec3 dirToTarget = toTarget.normalize();
            double dot = look.dot(dirToTarget);

            // Wide forward acquisition cone (~78 degrees from look direction)
            if (dot < 0.20) continue;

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

    protected void spawnSequentialShots(Level level, int spellLevel, LivingEntity entity, int colorTheme,
                                        int firstShotNumber, int endShotNumberExclusive, int fireStep) {
        if (!(level instanceof ServerLevel serverLevel)) return;

        Vec3 eyePos = entity.getEyePosition();
        Vec3 look = entity.getLookAngle().normalize();
        double maxRange = com.frierenflight.zoltraakcinematic.config.ZoltraakCinematicConfig.getBarrageMaxRange();
        double aimRange = maxRange * 0.875d;
        LivingEntity lockedTarget = null;
        // Honor a Mob/Boss's explicit combat target instead of letting stray passive mobs steal its barrage
        if (entity instanceof net.minecraft.world.entity.Mob mob) {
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

        float bulletDamage = getBulletDamage(spellLevel, entity);
        double configSpeed = com.frierenflight.zoltraakcinematic.config.ZoltraakCinematicConfig.getBarrageSpeed();
        double homingStrength = com.frierenflight.zoltraakcinematic.config.ZoltraakCinematicConfig.getBarrageHoming();

        Vec3 lastSoundPos = null;
        for (int shotNum = firstShotNumber; shotNum < endShotNumberExclusive; shotNum++) {
            int circleIdx = SpellMath.barrageCircleIndexForShot(shotNum);
            Vec3 localOffset = BARRAGE_CIRCLE_OFFSETS[circleIdx];
            Vec3 desiredSpawn = SpellMath.computeBarrageCircleWorldPos(eyePos, yRot, xRot, airborne, circleIdx, 1.0f, formationScale);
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
                Vec3 wingFlare = right.scale(localOffset.x).add(worldUp.scale(Math.max(0.0, localOffset.y - 0.5)));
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

    private static LivingEntity resolveCachedAutoTarget(ServerLevel level, LivingEntity caster,
                                                        Vec3 eyePos, Vec3 look, double maxRange) {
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
                        && !living.getType().is(ModCinematicTags.EntityTypes.SPELL_TARGET_BLACKLIST)) {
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

    public float getBulletDamage(int spellLevel, LivingEntity entity) {
        float base = Math.max(0.05f, getSpellPower(spellLevel, entity) * 0.01f);
        if (entity instanceof QualBossEntity qual) {
            base *= (float) com.frierenflight.zoltraakcinematic.config.ZoltraakCinematicConfig.getQualDamageScale();
            if (qual.isCataclysmicBarrageEmpowered()) {
                base *= com.frierenflight.zoltraakcinematic.entity.boss.ai.QualCataclysmicGoal.BARRAGE_DAMAGE_MULT;
            }
        }
        return base;
    }

    protected int getEstimatedChannelBolts(int spellLevel) {
        int activeTicks = Math.max(0, this.getCastTime(spellLevel) - BARRAGE_INITIAL_DELAY);
        int cycleTicks = Math.max(2, com.frierenflight.zoltraakcinematic.config.ZoltraakCinematicConfig.getBarrageFireInterval());
        return SpellMath.barrageScheduledShotsBefore(activeTicks, cycleTicks);
    }

    @Override
    public List<MutableComponent> getUniqueInfo(int spellLevel, LivingEntity caster) {
        // Scale strictly for tooltip display; ZoltraakBarrageProjectileEntity multiplies barrageDamageScale on hit.
        float bulletDmg = getBulletDamage(spellLevel, caster)
                * (float) com.frierenflight.zoltraakcinematic.config.ZoltraakCinematicConfig.getBarrageDamageScale();
        float salvoDmg = bulletDmg * 24.0f;
        int estBolts = getEstimatedChannelBolts(spellLevel);
        float totalDmg = bulletDmg * estBolts;
        return List.of(
                Component.translatable("ui.irons_spellbooks.damage", Utils.stringTruncation(salvoDmg, 1) + " (" + Utils.stringTruncation(bulletDmg, 2) + "x24)"),
                Component.translatable("ui.zoltraak_cinematic.barrage_total", Utils.stringTruncation(totalDmg, 1), estBolts),
                Component.translatable("spell.zoltraak_cinematic.barrage_rate", "24x Sequential Light Lances"),
                Component.translatable("spell.zoltraak_cinematic.fern_barrage.perk")
        );
    }
}
