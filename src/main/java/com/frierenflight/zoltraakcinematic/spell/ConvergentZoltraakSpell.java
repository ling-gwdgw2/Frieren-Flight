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
import com.frierenflight.zoltraakcinematic.entity.ZoltraakCinematicBeamEntity;
import com.frierenflight.zoltraakcinematic.event.ZoltraakChargeEvents;
import com.frierenflight.zoltraakcinematic.logic.ZoltraakChargeMath;
import com.frierenflight.zoltraakcinematic.registry.ModCinematicSchools;
import com.frierenflight.zoltraakcinematic.registry.ModCinematicSpells;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import java.util.List;

/**
 * Upgraded Zoltraak (Hold-RMB / Click-LMB Convergent Blast):
 * <ul>
 *   <li>Hold Right-Click while wielding a Staff or Grimoire to manifest a growing magic circle (up to 5.0s).</li>
 *   <li>Click Left-Click at any time while holding to unleash a beam scaled continuously to charge duration.</li>
 *   <li>Zero spell cooldown — keep firing Left-Click shots continuously until mana runs out or Right-Click is released.</li>
 *   <li>Costs {@code 1.2x} standard Zoltraak mana at 0% charge, scaling smoothly to {@code 2.4x} at full 5.0s charge;
 *       releasing Right-Click without firing costs zero mana.</li>
 * </ul>
 */
public class ConvergentZoltraakSpell extends ArcaneSpell {

    public static final Identifier ID = Identifier.fromNamespaceAndPath(ZoltraakCinematicMod.MODID, "convergent_zoltraak");

    private final Identifier spellId;

    public ConvergentZoltraakSpell() {
        this("convergent_zoltraak", 16, 0);
    }

    protected ConvergentZoltraakSpell(String path, int basePower, int powerPerLevel) {
        this.spellId = Identifier.fromNamespaceAndPath(ZoltraakCinematicMod.MODID, path);
        this.baseManaCost = ZoltraakChargeMath.computeBaseShotManaCost(
                ZoltraakChargeMath.computeReferenceStandardManaCost(1, isCorrupted()),
                ZoltraakChargeMath.DEFAULT_BASE_MANA_MULTIPLIER
        );
        this.manaCostPerLevel = 0;
        this.baseSpellPower = basePower;
        this.spellPowerPerLevel = powerPerLevel;
        this.baseCooldownTicks = 0;
        this.baseCastTimeTicks = 0;
        this.maxLevel = 1;
        this.allowCrafting = false;
        this.allowLooting = false;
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
    public Identifier getSpellId() {
        return this.spellId;
    }

    @Override
    public ArcaneSchool getSchool() {
        return ModCinematicSchools.ORDINARY_MAGIC.get();
    }

    @Override
    public ArcaneRarity getMinRarity() {
        return ArcaneRarity.LEGENDARY;
    }

    @Override
    public ArcaneCastType getCastType() {
        return ArcaneCastType.HOLD_RMB_CONVERGENT;
    }

    @Override
    public int getManaCost(int level) {
        int stdMana = ZoltraakChargeMath.computeReferenceStandardManaCost(1, isCorrupted());
        return ZoltraakChargeMath.computeBaseShotManaCost(
                stdMana, ZoltraakCinematicConfig.getConvergentBaseManaMultiplier());
    }

    @Override
    public boolean checkPreCastConditions(Level level, int spellLevel, LivingEntity entity, @Nullable ArcanePlayerData data) {
        return SpellRuleChecks.canCastGeneralSpell(level, entity)
                && super.checkPreCastConditions(level, spellLevel, entity, data);
    }

    /**
     * Strictly enforces Hold-RMB casting with a Staff / Casting Implement or Grimoire:
     * <ul>
     *   <li>Rejects single-use {@link ArcaneCastSource#SCROLL} clicks so scrolls are never wasted without inscribing.</li>
     *   <li>Rejects hotkey/empty-hand casts without a valid casting focus.</li>
     *   <li>Opens {@link com.frierenflight.zoltraakcinematic.entity.ZoltraakChargeCircleEntity} directly via
     *       {@link ZoltraakChargeEvents#beginStance} without deducting upfront mana.</li>
     * </ul>
     */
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
        if (castSource == ArcaneCastSource.SCROLL) {
            serverPlayer.sendOverlayMessage(
                    Component.translatable("ui.zoltraak_cinematic.convergent_inscribe_first").withStyle(ChatFormatting.GOLD)
            );
            return false;
        }
        if (stack == null || stack.isEmpty() || !ZoltraakChargeEvents.isValidCastingHoldItem(stack)) {
            serverPlayer.sendOverlayMessage(
                    Component.translatable("ui.zoltraak_cinematic.convergent_rmb_only").withStyle(ChatFormatting.GOLD)
            );
            return false;
        }
        return ZoltraakChargeEvents.beginStance(serverPlayer, this, spellLevel, castSource);
    }

    @Override
    public void onCast(Level level, int spellLevel, LivingEntity entity, ArcaneCastSource castSource, @Nullable ArcanePlayerData data) {
        // Fallback path for commands or non-player entities; player RMB casting enters via attemptInitiateCast.
        if (!level.isClientSide() && level instanceof ServerLevel serverLevel) {
            float damage = getSpellPower(spellLevel, entity);
            float range = (float) ZoltraakCinematicConfig.getBeamRange();
            Vec3 origin = ZoltraakCinematicBeamEntity.getStaffAnchorPos(entity, 1.0f);
            Vec3 dir = ZoltraakCinematicBeamEntity.getAccurateLookVector(entity, 1.0f);
            ZoltraakCinematicBeamEntity beam = new ZoltraakCinematicBeamEntity(
                    serverLevel, entity, damage, range, isCorrupted() ? 1 : 0);
            beam.configureChargedShot(origin, dir, 0.0f);
            serverLevel.addFreshEntity(beam);
        }
        super.onCast(level, spellLevel, entity, castSource, data);
    }

    @Override
    public List<MutableComponent> getUniqueInfo(int spellLevel, @Nullable LivingEntity caster) {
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
                        ArcaneCoreMath.formatDecimal(baseDamage, 1), ArcaneCoreMath.formatDecimal(maxDamage, 1)),
                Component.translatable("ui.zoltraak_cinematic.convergent_mana_range", minMana, maxMana),
                Component.translatable("ui.zoltraak_cinematic.convergent_max_charge", ArcaneCoreMath.formatDecimal(maxChargeSec, 1)),
                Component.translatable("ui.zoltraak_cinematic.convergent_controls")
        );
    }
}
