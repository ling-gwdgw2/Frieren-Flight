// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.entity.spiegel;

import com.frierenflight.zoltraakcinematic.api.event.SpiegelCloneSpawnEvent;
import com.frierenflight.zoltraakcinematic.api.event.ZoltraakNeoForgeEvents;
import com.frierenflight.zoltraakcinematic.arcane.ArcaneSpell;
import com.frierenflight.zoltraakcinematic.arcane.compat.StandaloneSpellSnapshotProvider;
import com.frierenflight.zoltraakcinematic.arcane.entity.ArcaneSpellcasterMob;
import com.frierenflight.zoltraakcinematic.config.ZoltraakCinematicConfig;
import com.frierenflight.zoltraakcinematic.entity.DefenseBarrierEntity;
import com.frierenflight.zoltraakcinematic.event.SpiegelEvents;
import com.frierenflight.zoltraakcinematic.logic.MirrorCloneProfile;
import com.frierenflight.zoltraakcinematic.logic.SpiegelEncounterMath;
import com.frierenflight.zoltraakcinematic.platform.Services;
import com.frierenflight.zoltraakcinematic.registry.ModCinematicAttributes;
import com.frierenflight.zoltraakcinematic.registry.ModCinematicItems;
import com.frierenflight.zoltraakcinematic.registry.ModCinematicSpells;
import com.mojang.authlib.properties.Property;
import com.mojang.serialization.Codec;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.jspecify.annotations.Nullable;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Collections;
import java.util.EnumSet;
import java.util.List;
import java.util.UUID;

/**
 * Water-Mirror Clone ({@code mirror_clone}): silently copies a player's appearance, armor/held gear
 * (visual-only, zero drops), clamped SMP-safe stats, and sanitized Standalone Arcane Core spells
 * via {@link StandaloneSpellSnapshotProvider} + {@link MirrorCloneProfile}.
 */
public class MirrorCloneEntity extends AbstractMirrorHumanoidEntity {

    private final List<String> copiedSpellIds = new ArrayList<>();
    @Nullable
    private MirrorCasterCombatGoal casterGoal;
    private int lifetimeTicks = -1;
    private int orphanTicks = 0;
    private boolean summonTargetGoalAdded = false;

    public MirrorCloneEntity(EntityType<? extends ArcaneSpellcasterMob> entityType, Level level) {
        super(entityType, level);
    }

    public static AttributeSupplier.Builder prepareAttributes() {
        return ArcaneSpellcasterMob.createSpellcasterAttributes()
                .add(Attributes.MAX_HEALTH, 80.0)
                .add(Attributes.ARMOR, 8.0)
                .add(Attributes.ARMOR_TOUGHNESS, 2.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.25)
                .add(Attributes.FOLLOW_RANGE, 28.0)
                .add(Attributes.MOVEMENT_SPEED, 0.30)
                .add(Attributes.ATTACK_DAMAGE, 5.0)
                .add(ModCinematicAttributes.MAX_MANA, 2000.0)
                .add(ModCinematicAttributes.MANA_REGEN, 15.0)
                .add(ModCinematicAttributes.SPELL_POWER, 1.0)
                .add(ModCinematicAttributes.SPELL_RESIST, 1.0)
                .add(ModCinematicAttributes.CAST_TIME_REDUCTION, 0.10)
                .add(ModCinematicAttributes.COOLDOWN_REDUCTION, 0.10)
                .add(ModCinematicAttributes.ZOLTRAAK_SPELL_POWER, 1.0)
                .add(ModCinematicAttributes.ZOLTRAAK_MAGIC_RESIST, 1.0);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.casterGoal = new MirrorCasterCombatGoal(this);
        this.casterGoal.setSpells(
                List.of(ModCinematicSpells.ZOLTRAAK.get()),
                List.of(ModCinematicSpells.DEFENSE_MAGIC.get()),
                Collections.emptyList(),
                Collections.emptyList()
        );
        this.goalSelector.addGoal(2, this.casterGoal);
        this.goalSelector.addGoal(3, new MeleeAttackGoal(this, 1.1d, false));
        this.goalSelector.addGoal(6, new WaterAvoidingRandomStrollGoal(this, 0.85d));
        this.goalSelector.addGoal(7, new LookAtPlayerGoal(this, Player.class, 16.0f));

        this.targetSelector.addGoal(1, new HurtByTargetGoal(this));
        this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(
                this,
                Player.class,
                10,
                true,
                false,
                (candidate, serverLevel) -> canTargetPlayer(candidate)
        ));
    }

    private boolean canTargetPlayer(LivingEntity candidate) {
        if (!(candidate instanceof Player player) || player.isCreative() || player.isSpectator() || !player.isAlive()) {
            return false;
        }
        if (isPlayerSummoned()) {
            return false;
        }
        boolean concealed = Services.PLATFORM.hasEquippedCurio(player, ModCinematicItems.MANA_CONCEALMENT_PENDANT.get());
        double maxDist = SpiegelEncounterMath.computeCloneDetectionRange(concealed);
        return this.distanceToSqr(player) <= maxDist * maxDist;
    }

    public boolean copyFromPlayer(ServerPlayer player, @Nullable SpiegelCoreEntity core) {
        if (player == null || !(this.level() instanceof ServerLevel serverLevel)) {
            return false;
        }
        boolean wearingPendant = Services.PLATFORM.hasEquippedCurio(player, ModCinematicItems.MANA_CONCEALMENT_PENDANT.get());
        List<MirrorCloneProfile.MirrorSpellEntry> entries = StandaloneSpellSnapshotProvider.INSTANCE.capturePlayerSpells(
                player,
                ZoltraakCinematicConfig.getMirrorCloneBlacklistSet(),
                wearingPendant,
                MirrorCloneProfile.DEFAULT_MAX_COPIED_SPELLS,
                MirrorCloneProfile.DEFAULT_MAX_COPIED_LEVEL
        );

        double playerMaxHp = player.getMaxHealth();
        double playerArmor = player.getArmorValue();
        double playerSpellPower = player.getAttributeValue(ModCinematicAttributes.SPELL_POWER);
        SpiegelEncounterMath.ClampedCloneStats clamped = SpiegelEncounterMath.clampCloneStats(
                playerMaxHp,
                playerArmor,
                playerSpellPower,
                ZoltraakCinematicConfig.getMirrorCloneMaxHealthCap()
        );

        List<String> spellIds = new ArrayList<>(entries.size());
        for (MirrorCloneProfile.MirrorSpellEntry entry : entries) {
            spellIds.add(entry.spellId());
        }

        SpiegelCloneSpawnEvent spawnEvent = ZoltraakNeoForgeEvents.post(new SpiegelCloneSpawnEvent(
                serverLevel,
                core,
                player,
                false,
                clamped.maxHealth(),
                spellIds
        ));
        if (spawnEvent.isCanceled()) {
            return false;
        }

        if (core != null) {
            setLinkedCoreUuid(core.getUUID());
        }
        setCopiedPlayerIdentity(player.getUUID(), player.getGameProfile().name(), detectSlimSkin(player));
        applyClampedStats(spawnEvent.getMaxHealth(), clamped.armor(), clamped.spellPower());
        copyVisualEquipment(player);
        applyCopiedSpells(entries);
        return true;
    }

    private static boolean detectSlimSkin(ServerPlayer player) {
        if (player == null || player.getGameProfile() == null) {
            return false;
        }
        try {
            var props = player.getGameProfile().properties().get("textures");
            if (props == null) {
                return false;
            }
            for (Property prop : props) {
                String val = prop.value();
                if (val != null && !val.isEmpty()) {
                    String decoded = new String(Base64.getDecoder().decode(val), StandardCharsets.UTF_8);
                    if (decoded.contains("\"model\"") && decoded.contains("\"slim\"")) {
                        return true;
                    }
                }
            }
        } catch (Throwable ignored) {
            // Malformed/offline texture metadata defaults safely to wide model
        }
        return false;
    }

    public void configureAsPlayerSummon(ServerPlayer owner, int lifetimeTicks, double scaledSpellPower) {
        setOwnerPlayerUuid(owner.getUUID());
        setLinkedCoreUuid(null);
        this.lifetimeTicks = Math.max(20, lifetimeTicks);
        AttributeInstance powerAttr = this.getAttribute(ModCinematicAttributes.SPELL_POWER);
        if (powerAttr != null) {
            powerAttr.setBaseValue(scaledSpellPower);
        }
        AttributeInstance zPowerAttr = this.getAttribute(ModCinematicAttributes.ZOLTRAAK_SPELL_POWER);
        if (zPowerAttr != null) {
            zPowerAttr.setBaseValue(scaledSpellPower);
        }
        attachPlayerSummonTargetGoal(owner.getUUID());
    }

    private void attachPlayerSummonTargetGoal(UUID ownerUuid) {
        if (this.summonTargetGoalAdded || ownerUuid == null) {
            return;
        }
        this.summonTargetGoalAdded = true;
        this.targetSelector.addGoal(3, new NearestAttackableTargetGoal<>(
                this,
                Mob.class,
                10,
                true,
                false,
                (mob, sl) -> mob instanceof Enemy
                        && mob != this
                        && !(mob instanceof AbstractMirrorHumanoidEntity m && m.isPlayerSummoned()
                            && ownerUuid.equals(m.getOwnerPlayerUuid()))
        ));
    }

    private void applyClampedStats(double maxHealth, double armor, double spellPower) {
        AttributeInstance hpAttr = this.getAttribute(Attributes.MAX_HEALTH);
        if (hpAttr != null) {
            hpAttr.setBaseValue(maxHealth);
            this.setHealth((float) maxHealth);
        }
        AttributeInstance armorAttr = this.getAttribute(Attributes.ARMOR);
        if (armorAttr != null) {
            armorAttr.setBaseValue(armor);
        }
        AttributeInstance powerAttr = this.getAttribute(ModCinematicAttributes.SPELL_POWER);
        if (powerAttr != null) {
            powerAttr.setBaseValue(spellPower);
        }
        AttributeInstance zoltraakPower = this.getAttribute(ModCinematicAttributes.ZOLTRAAK_SPELL_POWER);
        if (zoltraakPower != null) {
            zoltraakPower.setBaseValue(spellPower);
        }
    }

    private void copyVisualEquipment(Player player) {
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            ItemStack equipped = player.getItemBySlot(slot);
            this.setItemSlot(slot, equipped.isEmpty() ? ItemStack.EMPTY : equipped.copyWithCount(1));
            this.setDropChance(slot, 0.0f);
        }
    }

    private void applyCopiedSpells(List<MirrorCloneProfile.MirrorSpellEntry> entries) {
        this.copiedSpellIds.clear();
        List<ArcaneSpell> attack = new ArrayList<>();
        List<ArcaneSpell> defense = new ArrayList<>();
        List<ArcaneSpell> movement = new ArrayList<>();
        List<ArcaneSpell> support = new ArrayList<>();

        for (MirrorCloneProfile.MirrorSpellEntry entry : entries) {
            ArcaneSpell resolved = StandaloneSpellSnapshotProvider.resolveEnabledSpell(entry.spellId());
            if (resolved == null) {
                continue;
            }
            this.copiedSpellIds.add(entry.spellId());
            switch (entry.category()) {
                case DEFENSE -> defense.add(resolved);
                case MOVEMENT -> movement.add(resolved);
                case SUPPORT -> support.add(resolved);
                default -> attack.add(resolved);
            }
        }

        if (attack.isEmpty()) {
            attack.add(ModCinematicSpells.ZOLTRAAK.get());
        }
        if (defense.isEmpty()) {
            defense.add(ModCinematicSpells.DEFENSE_MAGIC.get());
        }

        if (this.casterGoal != null) {
            this.casterGoal.setSpells(attack, defense, movement, support);
        }
    }

    public List<String> getCopiedSpellIds() {
        return Collections.unmodifiableList(this.copiedSpellIds);
    }

    @Override
    public void tick() {
        super.tick();
        if (!(this.level() instanceof ServerLevel serverLevel)) {
            return;
        }
        SpiegelEvents.registerClone(serverLevel, this.getId());

        if (this.lifetimeTicks > 0) {
            this.lifetimeTicks--;
            if (this.lifetimeTicks == 0) {
                this.discard();
                return;
            }
        } else if (!isPlayerSummoned() && this.linkedCoreUuid != null) {
            if (this.tickCount % 20 == 0) {
                SpiegelCoreEntity core = resolveLinkedCore(serverLevel);
                if (core == null) {
                    this.orphanTicks += 20;
                    if (this.orphanTicks >= 60) {
                        this.discard();
                        return;
                    }
                } else {
                    this.orphanTicks = 0;
                }
            }
        }

        if (this.tickCount % 10 == 0 && !isPlayerSummoned()) {
            LivingEntity currentTarget = this.getTarget();
            if (currentTarget instanceof Player p) {
                boolean concealed = Services.PLATFORM.hasEquippedCurio(p, ModCinematicItems.MANA_CONCEALMENT_PENDANT.get());
                double maxDist = SpiegelEncounterMath.computeCloneDetectionRange(concealed);
                if (this.distanceToSqr(p) > (maxDist + 4.0d) * (maxDist + 4.0d)) {
                    this.setTarget(null);
                }
            }
        }
    }

    @Override
    public void remove(RemovalReason reason) {
        SpiegelEvents.unregisterClone(this.level(), this.getId());
        if (isPlayerSummoned() && this.ownerPlayerUuid != null && this.level() instanceof ServerLevel sl) {
            MirrorCloneEntity tracked = SpiegelEvents.getPlayerMirrorClone(sl, this.ownerPlayerUuid);
            if (tracked == this) {
                SpiegelEvents.trackPlayerMirrorClone(this.ownerPlayerUuid, null);
            }
        }
        super.remove(reason);
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.putInt("LifetimeTicks", this.lifetimeTicks);
        output.store("CopiedSpells", Codec.STRING.listOf(), new ArrayList<>(this.copiedSpellIds));
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        this.lifetimeTicks = input.getIntOr("LifetimeTicks", -1);
        List<MirrorCloneProfile.MirrorSpellEntry> restored = new ArrayList<>();
        input.read("CopiedSpells", Codec.STRING.listOf()).ifPresent(list -> {
            for (String id : list) {
                if (!MirrorCloneProfile.isBlacklisted(id, ZoltraakCinematicConfig.getMirrorCloneBlacklistSet())) {
                    restored.add(new MirrorCloneProfile.MirrorSpellEntry(id, 2, MirrorCloneProfile.classifySpellPath(id)));
                }
            }
        });
        applyCopiedSpells(restored);
        if (isPlayerSummoned() && this.ownerPlayerUuid != null) {
            attachPlayerSummonTargetGoal(this.ownerPlayerUuid);
            SpiegelEvents.trackPlayerMirrorClone(this.ownerPlayerUuid, this.getUUID());
        }
    }

    /**
     * Standalone ranged spellcasting AI goal replacing ISS {@code WizardAttackGoal} for Mirror Clones.
     */
    private static final class MirrorCasterCombatGoal extends Goal {
        private final MirrorCloneEntity clone;
        private List<ArcaneSpell> attackSpells = List.of();
        private List<ArcaneSpell> defenseSpells = List.of();
        private List<ArcaneSpell> movementSpells = List.of();
        private List<ArcaneSpell> supportSpells = List.of();
        private int castCooldown = 30;
        private int defenseCooldown = 60;
        private int strafeTicks = 0;
        private boolean strafeLeft = true;

        MirrorCasterCombatGoal(MirrorCloneEntity clone) {
            this.clone = clone;
            this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        void setSpells(List<ArcaneSpell> attack, List<ArcaneSpell> defense,
                       List<ArcaneSpell> movement, List<ArcaneSpell> support) {
            this.attackSpells = List.copyOf(attack);
            this.defenseSpells = List.copyOf(defense);
            this.movementSpells = List.copyOf(movement);
            this.supportSpells = List.copyOf(support);
        }

        @Override
        public boolean canUse() {
            LivingEntity target = this.clone.getTarget();
            return target != null && target.isAlive() && !this.attackSpells.isEmpty();
        }

        @Override
        public boolean canContinueToUse() {
            return canUse();
        }

        @Override
        public void tick() {
            LivingEntity target = this.clone.getTarget();
            if (target == null || !target.isAlive()) {
                return;
            }
            this.clone.getLookControl().setLookAt(target, 30.0f, 30.0f);
            double distSq = this.clone.distanceToSqr(target);

            if (distSq > 14.0d * 14.0d) {
                this.clone.getNavigation().moveTo(target, 1.15d);
            } else if (distSq < 5.5d * 5.5d) {
                this.clone.getNavigation().stop();
                this.clone.getMoveControl().strafe(-0.6f, this.strafeLeft ? 0.5f : -0.5f);
            } else {
                this.clone.getNavigation().stop();
                if (--this.strafeTicks <= 0) {
                    this.strafeLeft = !this.strafeLeft;
                    this.strafeTicks = 30 + this.clone.getRandom().nextInt(30);
                }
                this.clone.getMoveControl().strafe(0.0f, this.strafeLeft ? 0.55f : -0.55f);
            }

            if (this.defenseCooldown > 0) this.defenseCooldown--;
            if (this.castCooldown > 0) this.castCooldown--;

            if (this.clone.isCasting()) {
                this.clone.faceTargetDirectly(target);
                return;
            }

            if (this.defenseCooldown <= 0 && !this.defenseSpells.isEmpty()
                    && distSq < 18.0d * 18.0d
                    && DefenseBarrierEntity.find(this.clone) == null
                    && this.clone.getRandom().nextFloat() < 0.35f) {
                ArcaneSpell def = this.defenseSpells.get(this.clone.getRandom().nextInt(this.defenseSpells.size()));
                this.clone.faceTargetDirectly(target);
                this.clone.safeInitiateCastSpell(def, 2);
                this.defenseCooldown = 160;
                this.castCooldown = 35;
                return;
            }

            if (this.castCooldown <= 0 && this.clone.getSensing().hasLineOfSight(target)) {
                ArcaneSpell atk = this.attackSpells.get(this.clone.getRandom().nextInt(this.attackSpells.size()));
                int level = Math.min(Math.max(1, atk.getMaxLevel()), 2 + this.clone.getRandom().nextInt(3));
                this.clone.faceTargetDirectly(target);
                this.clone.safeInitiateCastSpell(atk, level);
                this.castCooldown = 40 + this.clone.getRandom().nextInt(30);
            }
        }
    }
}
