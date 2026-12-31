// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.spell;

import com.frierenflight.zoltraakcinematic.ZoltraakCinematicMod;
import com.frierenflight.zoltraakcinematic.config.ZoltraakCinematicConfig;
import com.frierenflight.zoltraakcinematic.entity.ZoltraakCinematicBeamEntity;
import com.frierenflight.zoltraakcinematic.event.ZoltraakChargeEvents;
import com.frierenflight.zoltraakcinematic.logic.ZoltraakChargeMath;
import com.frierenflight.zoltraakcinematic.registry.ModCinematicSchools;
import com.frierenflight.zoltraakcinematic.registry.ModCinematicSpells;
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
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.Optional;

/**
 * Upgraded Zoltraak (Hold-RMB / Click-LMB Convergent Blast):
 * <ul>
 *   <li>Hold Right-Click while wielding a Staff or Spellbook to manifest a growing magic circle (up to 5.0s).</li>
 *   <li>Click Left-Click at any time while holding to unleash a beam scaled continuously to charge duration.</li>
 *   <li>Zero spell cooldown — keep firing Left-Click shots continuously until mana runs out or Right-Click is released.</li>
 *   <li>Costs {@code 1.2x} standard Zoltraak mana at 0% charge, scaling smoothly to {@code 2.4x} at full 5.0s charge;
 *       releasing Right-Click without firing costs zero mana.</li>
 * </ul>
 */
public class ConvergentZoltraakSpell extends AbstractSpell {

    private final ResourceLocation spellId;
    private final DefaultConfig defaultConfig;

    public ConvergentZoltraakSpell() {
        this("convergent_zoltraak", 16, 0);
    }

    protected ConvergentZoltraakSpell(String path, int basePower, int powerPerLevel) {
        this.spellId = ResourceLocation.fromNamespaceAndPath(ZoltraakCinematicMod.MODID, path);
        this.defaultConfig = new DefaultConfig()
                .setMinRarity(SpellRarity.LEGENDARY)
                .setSchoolResource(ModCinematicSchools.ORDINARY_MAGIC_RESOURCE)
                .setMaxLevel(1)
                .setCooldownSeconds(0.0)
                .setAllowCrafting(false)
                .build();
        this.baseManaCost = ZoltraakChargeMath.computeBaseShotManaCost(
                ZoltraakChargeMath.computeReferenceStandardManaCost(1, isCorrupted()),
                ZoltraakChargeMath.DEFAULT_BASE_MANA_MULTIPLIER
        );
        this.manaCostPerLevel = 0;
        this.baseSpellPower = basePower;
        this.spellPowerPerLevel = powerPerLevel;
        this.castTime = 0;
    }

    public boolean isCorrupted() {
        return false;
    }

    public static ConvergentZoltraakSpell getForTheme(boolean corrupted) {
        return (ConvergentZoltraakSpell) (corrupted
                ? ModCinematicSpells.CORRUPTED_CONVERGENT_ZOLTRAAK.get()
                : ModCinematicSpells.CONVERGENT_ZOLTRAAK.get());
    }

    @Override
    public ResourceLocation getSpellResource() {
        return this.spellId;
    }

    @Override
    public DefaultConfig getDefaultConfig() {
        return this.defaultConfig;
    }

    @Override
    public boolean allowLooting() {
        return false;
    }

    @Override
    public CastType getCastType() {
        return CastType.INSTANT;
    }

    @Override
    public int getManaCost(int level) {
        int stdMana = ZoltraakChargeMath.computeReferenceStandardManaCost(1, isCorrupted());
        return ZoltraakChargeMath.computeBaseShotManaCost(
                stdMana, ZoltraakCinematicConfig.getConvergentBaseManaMultiplier());
    }

    @Override
    public Optional<net.minecraft.sounds.SoundEvent> getCastStartSound() {
        return Optional.empty();
    }

    @Override
    public Optional<net.minecraft.sounds.SoundEvent> getCastFinishSound() {
        return Optional.empty();
    }

    @Override
    public AnimationHolder getCastStartAnimation() {
        return SpellAnimations.ONE_HANDED_RAY_SHOOT;
    }

    @Override
    public CastResult canBeCastedBy(int spellLevel, CastSource castSource, MagicData magicData, Player player) {
        if (player != null && player.isCreative()) {
            return new CastResult(CastResult.Type.SUCCESS);
        }
        return super.canBeCastedBy(spellLevel, castSource, magicData, player);
    }

    @Override
    public boolean checkPreCastConditions(Level level, int spellLevel, LivingEntity entity, MagicData playerMagicData) {
        return SpellRuleChecks.canCastGeneralSpell(level, entity)
                && super.checkPreCastConditions(level, spellLevel, entity, playerMagicData);
    }

    /**
     * Strictly enforces Hold-RMB casting with a Staff / Casting Implement or Spellbook:
     * <ul>
     *   <li>Rejects Iron's Spells' {@code R} Cast Key / QuickCast (which pass {@code ItemStack.EMPTY}).</li>
     *   <li>Rejects single-use {@link CastSource#SCROLL} clicks so scrolls are never wasted without inscribing.</li>
     *   <li>Opens {@link com.frierenflight.zoltraakcinematic.entity.ZoltraakChargeCircleEntity} directly without
     *       entering ISS's auto-drain continuous loop or deducting upfront mana.</li>
     * </ul>
     */
    @Override
    public boolean attemptInitiateCast(
            ItemStack stack,
            int spellLevel,
            Level level,
            Player player,
            CastSource castSource,
            boolean triggerCooldown,
            String castingEquipmentSlot
    ) {
        if (level.isClientSide || !(player instanceof ServerPlayer serverPlayer)) {
            return false;
        }
        if (castSource == CastSource.SCROLL) {
            serverPlayer.displayClientMessage(
                    Component.translatable("ui.zoltraak_cinematic.convergent_inscribe_first").withStyle(ChatFormatting.GOLD),
                    true
            );
            return false;
        }
        if (stack == null || stack.isEmpty() || !ZoltraakChargeEvents.isValidCastingHoldItem(stack)) {
            serverPlayer.displayClientMessage(
                    Component.translatable("ui.zoltraak_cinematic.convergent_rmb_only").withStyle(ChatFormatting.GOLD),
                    true
            );
            return false;
        }
        return ZoltraakChargeEvents.beginStance(serverPlayer, this, spellLevel, castSource);
    }

    @Override
    public void onCast(Level level, int spellLevel, LivingEntity entity, CastSource castSource, MagicData playerMagicData) {
        // Fallback path ONLY for commands (/cast) or non-player entities; player RMB casting enters via attemptInitiateCast.
        if (!level.isClientSide && level instanceof ServerLevel serverLevel) {
            float damage = getSpellPower(spellLevel, entity);
            float range = (float) ZoltraakCinematicConfig.getBeamRange();
            Vec3 origin = ZoltraakCinematicBeamEntity.getStaffAnchorPos(entity, 1.0f);
            Vec3 dir = ZoltraakCinematicBeamEntity.getAccurateLookVector(entity, 1.0f);
            ZoltraakCinematicBeamEntity beam = new ZoltraakCinematicBeamEntity(
                    serverLevel, entity, damage, range, isCorrupted() ? 1 : 0);
            beam.configureChargedShot(origin, dir, 0.0f);
            serverLevel.addFreshEntity(beam);
        }
        super.onCast(level, spellLevel, entity, castSource, playerMagicData);
    }

    @Override
    public List<MutableComponent> getUniqueInfo(int spellLevel, LivingEntity caster) {
        float baseDamage = getSpellPower(spellLevel, caster) * (float) ZoltraakCinematicConfig.getBeamDamageScale();
        float maxDamage = baseDamage * ZoltraakChargeMath.computeDamageMultiplier(
                1.0f, ZoltraakCinematicConfig.getConvergentMaxDamageMultiplier());
        float maxChargeSec = (float) ZoltraakCinematicConfig.getConvergentMaxChargeTicks() / 20.0f;
        int stdMana = ZoltraakChargeMath.computeReferenceStandardManaCost(1, isCorrupted());
        int minMana = ZoltraakChargeMath.computeBaseShotManaCost(stdMana, ZoltraakCinematicConfig.getConvergentBaseManaMultiplier());
        int maxMana = ZoltraakChargeMath.computeFullChargeShotManaCost(
                stdMana,
                ZoltraakCinematicConfig.getConvergentBaseManaMultiplier(),
                ZoltraakCinematicConfig.getConvergentFullChargeManaMultiplier()
        );
        return List.of(
                Component.translatable("ui.zoltraak_cinematic.convergent_damage_range",
                        Utils.stringTruncation(baseDamage, 1), Utils.stringTruncation(maxDamage, 1)),
                Component.translatable("ui.zoltraak_cinematic.convergent_mana_range", minMana, maxMana),
                Component.translatable("ui.zoltraak_cinematic.convergent_max_charge", Utils.stringTruncation(maxChargeSec, 1)),
                Component.translatable("ui.zoltraak_cinematic.convergent_controls")
        );
    }
}
