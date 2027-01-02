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
import com.frierenflight.zoltraakcinematic.config.ZoltraakCinematicConfig;
import com.frierenflight.zoltraakcinematic.event.FlightEvents;
import com.frierenflight.zoltraakcinematic.logic.FlightMath;
import com.frierenflight.zoltraakcinematic.registry.ModCinematicMobEffects;
import com.frierenflight.zoltraakcinematic.registry.ModCinematicSchools;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.Locale;

/**
 * Flight Magic (Ordinary Magic).
 * Instant toggle spell allowing the player to freely soar, glide, and hover through 3D space.
 * Continuously consumes mana with exponential scaling at high altitudes and speeds.
 */
public class FlightMagicSpell extends ArcaneSpell {

    public static final Identifier ID = Identifier.fromNamespaceAndPath(ZoltraakCinematicMod.MODID, "flight");

    public FlightMagicSpell() {
        this.baseManaCost = 25; // Initial mana ignition
        this.manaCostPerLevel = 0;
        this.baseSpellPower = 1;
        this.spellPowerPerLevel = 1;
        this.baseCooldownTicks = 20; // 1.0s
        this.baseCastTimeTicks = 0; // Instant toggle
        this.maxLevel = 5;
        this.allowCrafting = true;
        this.allowLooting = true;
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
        return ArcaneRarity.RARE;
    }

    @Override
    public ArcaneCastType getCastType() {
        return ArcaneCastType.INSTANT;
    }

    public float getBaseManaDrain(int spellLevel) {
        return FlightMath.computeBaseManaPerSec(
                spellLevel,
                ZoltraakCinematicConfig.getBaseManaPerSec(),
                ZoltraakCinematicConfig.getManaSavePerLevel()
        );
    }

    @Override
    public boolean canCast(
            Level level,
            int spellLevel,
            LivingEntity caster,
            ArcaneCastSource source,
            @Nullable ArcanePlayerData data
    ) {
        if (caster != null && caster.isAlive() && caster.hasEffect(ModCinematicMobEffects.FLIGHT)) {
            // Active flyers toggling Flight OFF bypass mana & cooldown checks
            return true;
        }
        return super.canCast(level, spellLevel, caster, source, data);
    }

    @Override
    public boolean checkPreCastConditions(Level level, int spellLevel, LivingEntity caster, @Nullable ArcanePlayerData data) {
        if (caster != null && caster.hasEffect(ModCinematicMobEffects.FLIGHT)) {
            // Turning off flight requires NO mana and is always permitted even in flight-disabled dimensions
            return true;
        }
        return SpellRuleChecks.canEnableFlight(level, caster)
                && super.checkPreCastConditions(level, spellLevel, caster, data);
    }

    @Override
    public boolean attemptInitiateCast(
            ItemStack stack,
            int spellLevel,
            Level level,
            Player player,
            ArcaneCastSource castSource,
            boolean triggerCooldown
    ) {
        if (level.isClientSide() || !(player instanceof ServerPlayer serverPlayer)) {
            return false;
        }
        boolean turningOff = serverPlayer.hasEffect(ModCinematicMobEffects.FLIGHT);
        ArcanePlayerData data = ArcaneServices.get().getPlayerData(serverPlayer);
        float manaBefore = data.getMana();

        boolean initiated = super.attemptInitiateCast(stack, spellLevel, level, serverPlayer, castSource, triggerCooldown);

        // Restore ONLY exact mana deducted on deactivation (never grants free mana or exceeds max mana).
        if (initiated && turningOff && castSource != ArcaneCastSource.SCROLL && castSource != ArcaneCastSource.COMMAND
                && data.getMana() < manaBefore) {
            ArcaneServices.get().setMana(serverPlayer, manaBefore);
        }
        return initiated;
    }

    @Override
    public void onCast(Level level, int spellLevel, LivingEntity caster, ArcaneCastSource castSource, @Nullable ArcanePlayerData data) {
        if (!level.isClientSide() && caster instanceof ServerPlayer player) {
            if (player.hasEffect(ModCinematicMobEffects.FLIGHT)) {
                // Toggle OFF
                player.removeEffect(ModCinematicMobEffects.FLIGHT);
                FlightEvents.disableFlight(player);

                level.playSound(null, player.blockPosition(), SoundEvents.ENCHANTMENT_TABLE_USE, SoundSource.PLAYERS, 0.9F, 0.8F);
                player.sendOverlayMessage(
                        Component.translatable("ui.zoltraak_cinematic.flight_deactivated").withStyle(ChatFormatting.AQUA)
                );
            } else {
                // Toggle ON
                player.addEffect(new MobEffectInstance(
                        ModCinematicMobEffects.FLIGHT,
                        MobEffectInstance.INFINITE_DURATION,
                        Math.max(0, spellLevel - 1),
                        false,
                        false,
                        true
                ));
                FlightEvents.enableFlight(player);
                level.playSound(null, player.blockPosition(), SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 1.2F, 1.7F);
                level.playSound(null, player.blockPosition(), SoundEvents.ILLUSIONER_CAST_SPELL, SoundSource.PLAYERS, 0.8F, 1.5F);
                player.sendOverlayMessage(
                        Component.translatable("ui.zoltraak_cinematic.flight_activated").withStyle(ChatFormatting.AQUA)
                );
            }
        }
        super.onCast(level, spellLevel, caster, castSource, data);
    }

    @Override
    public List<MutableComponent> getUniqueInfo(int spellLevel, @Nullable LivingEntity caster) {
        return List.of(
                Component.translatable("ui.zoltraak_cinematic.flight_drain_info",
                        String.format(Locale.ROOT, "%.0f", getBaseManaDrain(spellLevel))),
                Component.translatable("ui.zoltraak_cinematic.flight_exponential_note")
        );
    }
}
