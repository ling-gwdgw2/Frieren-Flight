// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.spell;

import com.frierenflight.zoltraakcinematic.ZoltraakCinematicMod;
import com.frierenflight.zoltraakcinematic.arcane.ArcaneCastSource;
import com.frierenflight.zoltraakcinematic.arcane.ArcaneCastType;
import com.frierenflight.zoltraakcinematic.arcane.ArcaneRarity;
import com.frierenflight.zoltraakcinematic.arcane.ArcaneSchool;
import com.frierenflight.zoltraakcinematic.arcane.ArcaneSpell;
import com.frierenflight.zoltraakcinematic.arcane.data.ArcanePlayerData;
import com.frierenflight.zoltraakcinematic.arcane.logic.ArcaneCoreMath;
import com.frierenflight.zoltraakcinematic.config.ZoltraakCinematicConfig;
import com.frierenflight.zoltraakcinematic.entity.GargantuaEntity;
import com.frierenflight.zoltraakcinematic.logic.SpellMath;
import com.frierenflight.zoltraakcinematic.logic.Vec3d;
import com.frierenflight.zoltraakcinematic.registry.ModCinematicSchools;
import com.frierenflight.zoltraakcinematic.registry.ModCinematicSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.Optional;

/**
 * Gargantua — Supreme Endgame Black Hole Magic.
 * Manifests a supermassive Kerr black hole with general relativistic gravitational lensing,
 * volumetric accretion disk, photon rings, and cataclysmic event horizon collapse.
 */
public class GargantuaSpell extends ArcaneSpell {

    public static final Identifier ID = Identifier.fromNamespaceAndPath(ZoltraakCinematicMod.MODID, "gargantua");

    public GargantuaSpell() {
        this.baseManaCost = 1000;
        this.manaCostPerLevel = 0;
        this.baseSpellPower = 500;
        this.spellPowerPerLevel = 0;
        this.baseCooldownTicks = 12000; // 600.0s (10 minutes)
        this.baseCastTimeTicks = 80;    // 4.0 seconds (80 ticks)
        this.maxLevel = 1;
        this.allowCrafting = true;
        this.allowLooting = false;
    }

    @Override
    public Identifier getSpellId() {
        return ID;
    }

    @Override
    public ArcaneSchool getSchool() {
        return ModCinematicSchools.BLACK_HOLE.get();
    }

    @Override
    public ArcaneRarity getMinRarity() {
        return ArcaneRarity.LEGENDARY;
    }

    @Override
    public ArcaneCastType getCastType() {
        return ArcaneCastType.LONG;
    }

    @Override
    public Optional<SoundEvent> getCastStartSound() {
        return Optional.of(ModCinematicSounds.SINGULARITY_CHARGE.get());
    }

    /**
     * Computes the exact 3D world-space spawn center for Gargantua using a direct crosshair raycast
     * with ceiling clearance probing, vertical wall step-back, and line-of-sight verification.
     * Shared 1:1 between server spell execution and client pre-cast boundary shader preview.
     */
    public static Vec3 computeTargetPosition(Level level, LivingEntity entity, float partialTicks) {
        Vec3 eyePos = entity.getEyePosition(partialTicks);
        Vec3 lookVec = entity.getViewVector(partialTicks);
        double range = ZoltraakCinematicConfig.getGargantuaCastRange();
        Vec3 traceEnd = eyePos.add(lookVec.scale(range));

        HitResult hit = level.clip(new ClipContext(eyePos, traceEnd, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, entity));
        Vec3 targetPos;

        if (hit.getType() != HitResult.Type.MISS) {
            Vec3 hitPos = hit.getLocation();
            double hitDist = eyePos.distanceTo(hitPos);
            Direction hitFace = (hit instanceof BlockHitResult bhr) ? bhr.getDirection() : Direction.UP;

            if (hitFace == Direction.UP) {
                HitResult ceilingProbe = level.clip(new ClipContext(
                        hitPos.add(0, 0.1d, 0), hitPos.add(0, 36.0d, 0),
                        ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, entity));

                if (ceilingProbe.getType() != HitResult.Type.MISS) {
                    double roomHeight = ceilingProbe.getLocation().y - hitPos.y;
                    double hover = Math.clamp(roomHeight * 0.5d, 1.5d, Math.max(1.5d, roomHeight - 2.5d));
                    targetPos = new Vec3(hitPos.x, hitPos.y + hover, hitPos.z);
                } else {
                    double hover = Math.clamp(hitDist * 0.22d, 2.5d, 8.5d);
                    targetPos = new Vec3(hitPos.x, hitPos.y + hover, hitPos.z);
                }
            } else if (hitFace == Direction.DOWN) {
                double drop = Math.clamp(hitDist * 0.20d, 2.0d, 4.0d);
                targetPos = hitPos.subtract(0, drop, 0);
            } else {
                double stepBack = Math.clamp(hitDist * 0.25d, 2.0d, 4.5d);
                Vec3 normal = hitFace.getUnitVec3();
                targetPos = hitPos.subtract(lookVec.scale(stepBack)).add(normal.scale(0.8d));
            }
        } else {
            targetPos = eyePos.add(lookVec.scale(range * (44.0d / 56.0d)));
        }

        // Line-of-sight verification so targetPos is never obstructed by terrain/overhangs
        HitResult losCheck = level.clip(new ClipContext(
                eyePos, targetPos,
                ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, entity));
        if (losCheck.getType() != HitResult.Type.MISS) {
            double safeDist = Math.max(2.0d, eyePos.distanceTo(losCheck.getLocation()) - 1.5d);
            targetPos = eyePos.add(lookVec.scale(safeDist));
        }

        // Ensure target position is not embedded inside any solid block
        BlockPos targetBp = BlockPos.containing(targetPos);
        if (!level.getBlockState(targetBp).isAir()) {
            Vec3 toEye = eyePos.subtract(targetPos);
            if (toEye.lengthSqr() > 1.0E-4) {
                Vec3 toEyeNorm = toEye.normalize();
                for (int step = 1; step <= 8; step++) {
                    Vec3 testPos = targetPos.add(toEyeNorm.scale(step * 0.5d));
                    if (level.getBlockState(BlockPos.containing(testPos)).isAir()) {
                        targetPos = testPos;
                        break;
                    }
                }
            }
        }

        return targetPos;
    }

    /**
     * Computes the horizon-level 3D world-space Kerr spin axis with a consistent fixed 8.0-degree tilt
     * aligned to the caster's horizontal azimuth (independent of look pitch).
     */
    public static Vec3 computeSpinAxis(LivingEntity entity, Vec3 targetPos, float partialTicks) {
        return computeSpinAxis(entity.getEyePosition(partialTicks), entity.getViewVector(partialTicks), targetPos);
    }

    /**
     * Pure vector form shared with commands and client preview renderers.
     */
    public static Vec3 computeSpinAxis(Vec3 eyePos, Vec3 lookVec, Vec3 targetPos) {
        Vec3d axis = SpellMath.computeGargantuaSpinAxis(
                new Vec3d(eyePos.x, eyePos.y, eyePos.z),
                new Vec3d(lookVec.x, lookVec.y, lookVec.z),
                new Vec3d(targetPos.x, targetPos.y, targetPos.z)
        );
        return new Vec3(axis.x(), axis.y(), axis.z());
    }

    @Override
    public boolean checkPreCastConditions(Level level, int spellLevel, LivingEntity entity, @Nullable ArcanePlayerData data) {
        if (!SpellRuleChecks.canCastUltimateSpell(level, entity) || !SpellRuleChecks.canSpawnGargantuaInLevel(level, entity)) {
            return false;
        }
        return super.checkPreCastConditions(level, spellLevel, entity, data);
    }

    @Override
    public void onCast(Level level, int spellLevel, LivingEntity entity, ArcaneCastSource castSource, @Nullable ArcanePlayerData data) {
        if (!level.isClientSide() && level instanceof ServerLevel serverLevel) {
            if (!SpellRuleChecks.canCastUltimateSpell(serverLevel, entity)
                    || !SpellRuleChecks.canSpawnGargantuaInLevel(serverLevel, entity)) {
                return;
            }
            Vec3 targetPos = computeTargetPosition(serverLevel, entity, 1.0f);
            Vec3 spinAxis = computeSpinAxis(entity, targetPos, 1.0f);

            float spellPower = getSpellPower(spellLevel, entity);
            int lifetimeTicks = ZoltraakCinematicConfig.getGargantuaLifetimeTicks();
            GargantuaEntity blackHole = new GargantuaEntity(serverLevel, entity, targetPos, spinAxis, spellPower, lifetimeTicks);
            serverLevel.addFreshEntity(blackHole);
        }
        super.onCast(level, spellLevel, entity, castSource, data);
    }

    @Override
    public List<MutableComponent> getUniqueInfo(int spellLevel, @Nullable LivingEntity caster) {
        float power = getSpellPower(spellLevel, caster);
        float powerMult = power / Math.max(1.0f, (float) this.baseSpellPower);
        float blastDamage = (float) ZoltraakCinematicConfig.getBlastDamage() * powerMult;
        return List.of(
                Component.translatable("spell.zoltraak_cinematic.gargantua.desc"),
                Component.translatable("ui.zoltraak_cinematic.radius", (int) ZoltraakCinematicConfig.getPullRadius()),
                Component.translatable("ui.zoltraak_cinematic.damage", ArcaneCoreMath.formatDecimal(blastDamage, 1))
        );
    }
}
