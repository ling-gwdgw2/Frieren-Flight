// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.item;

import com.frierenflight.zoltraakcinematic.arcane.ArcaneDamageResolver;
import com.frierenflight.zoltraakcinematic.config.ZoltraakCinematicConfig;
import com.frierenflight.zoltraakcinematic.entity.boss.QualBossEntity;
import com.frierenflight.zoltraakcinematic.registry.ModCinematicAttributes;
import com.frierenflight.zoltraakcinematic.registry.ModCinematicTags;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;

import java.util.List;
import java.util.function.Consumer;

/**
 * Chronos Dilatation Watch:
 * Charm Relic: +10% Cooldown Reduction, +15% Black Hole Spell Power.
 * Right-click triggers a Time Dilation field slowing nearby hostile entities (reduced on bosses).
 */
public class ChronosDilatationWatchItem extends ZoltraakCurioItem {

    private static final List<RelicAttributeEntry> RELIC_ATTRIBUTES = List.of(
            attr(() -> ModCinematicAttributes.COOLDOWN_REDUCTION, "chronos_watch_cdr", 0.10d, AttributeModifier.Operation.ADD_MULTIPLIED_BASE),
            attr(() -> ModCinematicAttributes.BLACK_HOLE_SPELL_POWER, "chronos_watch_bh_power", 0.15d, AttributeModifier.Operation.ADD_MULTIPLIED_BASE)
    );

    public ChronosDilatationWatchItem(Item.Properties properties) {
        super(properties.stacksTo(1).rarity(Rarity.EPIC).fireResistant(), CHARM_SLOT);
    }

    @Override
    public List<RelicAttributeEntry> getRelicAttributes() {
        return RELIC_ATTRIBUTES;
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (player.isShiftKeyDown()) {
            return super.use(level, player, hand);
        }
        ItemStack stack = player.getItemInHand(hand);
        if (!level.isClientSide()) {
            triggerTimeDilationField(level, player);
            int cooldownTicks = ZoltraakCinematicConfig.getChronosWatchCooldownSec() * 20;
            player.getCooldowns().addCooldown(stack, Math.max(20, cooldownTicks));
        }
        return InteractionResult.SUCCESS;
    }

    public static void triggerTimeDilationField(Level level, LivingEntity caster) {
        double radius = ZoltraakCinematicConfig.getChronosWatchRadius();
        int duration = ZoltraakCinematicConfig.getChronosWatchDurationTicks();

        level.playSound(null, caster.getX(), caster.getY(), caster.getZ(),
                SoundEvents.BELL_RESONATE, SoundSource.PLAYERS, 2.0f, 0.6f);
        level.playSound(null, caster.getX(), caster.getY(), caster.getZ(),
                SoundEvents.BEACON_DEACTIVATE, SoundSource.PLAYERS, 1.2f, 1.6f);

        if (level instanceof ServerLevel serverLevel) {
            serverLevel.sendParticles(ParticleTypes.PORTAL,
                    caster.getX(), caster.getY() + 1.0, caster.getZ(), 60, radius * 0.4, 0.8, radius * 0.4, 0.2);

            AABB box = caster.getBoundingBox().inflate(radius);
            double radiusSq = radius * radius;
            boolean respectFF = ZoltraakCinematicConfig.isProtectAllies();
            List<LivingEntity> targets = level.getEntitiesOfClass(
                    LivingEntity.class, box,
                    e -> e != caster && e.isAlive()
                            && !(e instanceof ArmorStand)
                            && !e.getType().builtInRegistryHolder().is(ModCinematicTags.EntityTypes.SPELL_TARGET_BLACKLIST)
                            && !e.getType().builtInRegistryHolder().is(ModCinematicTags.EntityTypes.TIME_DILATION_IMMUNE)
                            && !(e instanceof Player p
                                    && (p.isCreative() || p.isSpectator()
                                            || (caster instanceof Player cp && !cp.canHarmPlayer(p))))
                            && e.distanceToSqr(caster) <= radiusSq
                            && (!respectFF || !ArcaneDamageResolver.isFriendlyFireBetween(caster, e))
            );

            for (LivingEntity target : targets) {
                boolean isBoss = target.getType().builtInRegistryHolder().is(ModCinematicTags.EntityTypes.TIME_DILATION_BOSS)
                        || target instanceof QualBossEntity
                        || target.getMaxHealth() >= 150.0f;
                int effDuration = isBoss ? Math.max(40, duration / 2) : duration;
                int effAmplifier = isBoss ? 1 : 3;
                target.addEffect(new MobEffectInstance(
                        MobEffects.SLOWNESS, effDuration, effAmplifier, false, true, true));
                target.addEffect(new MobEffectInstance(
                        MobEffects.MINING_FATIGUE, effDuration, effAmplifier, false, true, true));
            }
        }
    }

    @Override
    @SuppressWarnings("deprecation")
    public void appendHoverText(
            ItemStack stack,
            TooltipContext context,
            TooltipDisplay tooltipDisplay,
            Consumer<Component> tooltipAdder,
            TooltipFlag flag
    ) {
        super.appendHoverText(stack, context, tooltipDisplay, tooltipAdder, flag);
        tooltipAdder.accept(Component.translatable("item.zoltraak_cinematic.chronos_dilatation_watch.desc")
                .withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
        tooltipAdder.accept(Component.translatable("item.zoltraak_cinematic.chronos_dilatation_watch.usage")
                .withStyle(ChatFormatting.GOLD));
    }
}
