// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.spell;

import com.frierenflight.zoltraakcinematic.ZoltraakCinematicMod;
import com.frierenflight.zoltraakcinematic.arcane.ArcaneCastSource;
import com.frierenflight.zoltraakcinematic.arcane.ArcaneCastType;
import com.frierenflight.zoltraakcinematic.arcane.ArcaneRarity;
import com.frierenflight.zoltraakcinematic.arcane.ArcaneSchool;
import com.frierenflight.zoltraakcinematic.arcane.ArcaneServices;
import com.frierenflight.zoltraakcinematic.arcane.ArcaneSpell;
import com.frierenflight.zoltraakcinematic.arcane.data.ArcanePlayerData;
import com.frierenflight.zoltraakcinematic.arcane.logic.ArcaneCoreMath;
import com.frierenflight.zoltraakcinematic.config.ZoltraakCinematicConfig;
import com.frierenflight.zoltraakcinematic.entity.ExplosionMagicEntity;
import com.frierenflight.zoltraakcinematic.entity.ZoltraakCinematicBeamEntity;
import com.frierenflight.zoltraakcinematic.logic.SpellMath;
import com.frierenflight.zoltraakcinematic.registry.ModCinematicSchools;
import com.frierenflight.zoltraakcinematic.registry.ModCinematicSounds;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.Optional;

/**
 * Explosion Magic (Crimson Demon Ultimate).
 * Channels stacked crimson vortex rings over the target during a dramatic chant,
 * strikes with a blazing beam, detonates into a stylized radial sunburst fireball &amp; crater,
 * drains remaining mana to 0, and leaves brief exhaustion debuffs in non-Creative modes.
 */
public class ExplosionSpell extends ArcaneSpell {

    public static final double CAST_RANGE = 72.0;
    public static final Identifier ID = Identifier.fromNamespaceAndPath(ZoltraakCinematicMod.MODID, "explosion");

    public ExplosionSpell() {
        this.baseManaCost = 1000;
        this.manaCostPerLevel = 0;
        this.baseSpellPower = 600;
        this.spellPowerPerLevel = 20;
        this.baseCooldownTicks = 2400; // 120.0s
        this.baseCastTimeTicks = 110;  // ~5.5 seconds default dramatic chant
        this.maxLevel = 1;
        this.allowCrafting = false;
        this.allowLooting = false;
    }

    @Override
    public Identifier getSpellId() {
        return ID;
    }

    @Override
    public ArcaneSchool getSchool() {
        return ModCinematicSchools.CRIMSON_FIRE.get();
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
    public int getCastTime(int spellLevel) {
        return Math.max(20, ZoltraakCinematicConfig.getExplosionCastTimeTicks());
    }

    @Override
    public Optional<SoundEvent> getCastStartSound() {
        return Optional.of(ModCinematicSounds.EXPLOSION_CHARGE.get());
    }

    @Override
    public void onServerCastTick(Level level, int spellLevel, LivingEntity entity, @Nullable ArcanePlayerData data) {
        super.onServerCastTick(level, spellLevel, entity, data);
        if (entity instanceof Player player && player.isCreative() && data != null) {
            float minCreativeMana = getManaCost(spellLevel) * 2.0f;
            if (data.getMana() < minCreativeMana) {
                data.setMana(minCreativeMana);
            }
        }
    }

    @Override
    public boolean checkPreCastConditions(Level level, int spellLevel, LivingEntity entity, @Nullable ArcanePlayerData data) {
        if (!SpellRuleChecks.canCastUltimateSpell(level, entity) || !SpellRuleChecks.canSpawnExplosionInLevel(level, entity)) {
            return false;
        }
        return super.checkPreCastConditions(level, spellLevel, entity, data);
    }

    @Override
    public void onCast(Level level, int spellLevel, LivingEntity entity, ArcaneCastSource castSource, @Nullable ArcanePlayerData data) {
        if (!level.isClientSide() && level instanceof ServerLevel serverLevel) {
            if (!SpellRuleChecks.canCastUltimateSpell(serverLevel, entity)
                    || !SpellRuleChecks.canSpawnExplosionInLevel(serverLevel, entity)) {
                return;
            }
            Vec3 startPos = ZoltraakCinematicBeamEntity.getStaffAnchorPos(entity, 1.0f);
            Vec3 targetPos = computeTargetPosition(serverLevel, entity, 1.0f, ZoltraakCinematicConfig.getExplosionCastRange());
            float power = getSpellPower(spellLevel, entity);

            ExplosionMagicEntity blast = new ExplosionMagicEntity(serverLevel, entity, startPos, targetPos, power);
            serverLevel.addFreshEntity(blast);
        }

        super.onCast(level, spellLevel, entity, castSource, data);

        if (!level.isClientSide()) {
            boolean isCreative = entity instanceof Player player && player.isCreative();
            if (!isCreative) {
                if (ZoltraakCinematicConfig.isExplosionDrainMana()) {
                    if (entity instanceof ServerPlayer serverPlayer) {
                        ArcaneServices.get().setMana(serverPlayer, 0.0f);
                    } else if (data != null) {
                        data.setMana(0.0f);
                    }
                }
                if (ZoltraakCinematicConfig.isExplosionExhaustionEnabled()) {
                    int duration = Math.max(20, ZoltraakCinematicConfig.getExplosionExhaustionTicks());
                    entity.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, duration, 4, false, true, true));
                    entity.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, duration, 2, false, true, true));
                    entity.addEffect(new MobEffectInstance(MobEffects.MINING_FATIGUE, duration, 2, false, true, true));
                }
            }
        }
    }

    /**
     * Resolves the blast target coordinates along the caster's aim ray,
     * snapping slightly upward sky-aims down onto nearby ground so the spell remains grounded cleanly.
     */
    public static Vec3 computeTargetPosition(Level level, LivingEntity entity, float partial, double maxRange) {
        Vec3 eye = entity.getEyePosition(partial);
        Vec3 look = ZoltraakCinematicBeamEntity.getAccurateLookVector(entity, partial);
        Vec3 end = eye.add(look.scale(maxRange));

        HitResult hit = level.clip(new ClipContext(eye, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.ANY, entity));
        if (hit.getType() != HitResult.Type.MISS) {
            return hit.getLocation();
        }

        Vec3 downEnd = end.subtract(0.0, 40.0, 0.0);
        HitResult downHit = level.clip(new ClipContext(end, downEnd, ClipContext.Block.COLLIDER, ClipContext.Fluid.ANY, entity));
        if (downHit.getType() != HitResult.Type.MISS) {
            return downHit.getLocation();
        }
        return end;
    }

    /**
     * Shared center blast damage formula (~1200 at baseSpellPower 600).
     */
    public static float computeBlastDamage(float power) {
        return SpellMath.computeExplosionBlastDamage(power, ZoltraakCinematicConfig.getExplosionDamageScale());
    }

    @Override
    public List<MutableComponent> getUniqueInfo(int spellLevel, @Nullable LivingEntity caster) {
        float estDamage = computeBlastDamage(getSpellPower(spellLevel, caster));
        return List.of(
                Component.translatable("ui.zoltraak_cinematic.damage", ArcaneCoreMath.formatDecimal(estDamage, 1)),
                Component.translatable("ui.zoltraak_cinematic.radius", ArcaneCoreMath.formatDecimal(ZoltraakCinematicConfig.getExplosionRadius(), 1)),
                Component.translatable("ui.zoltraak_cinematic.distance", ArcaneCoreMath.formatDecimal(ZoltraakCinematicConfig.getExplosionCastRange(), 1))
        );
    }
}
