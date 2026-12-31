// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.entity.spiegel;

import com.frierenflight.zoltraakcinematic.api.event.SpiegelCloneSpawnEvent;
import com.frierenflight.zoltraakcinematic.compat.IronsSpellSnapshotProvider;
import com.frierenflight.zoltraakcinematic.config.ZoltraakCinematicConfig;
import com.frierenflight.zoltraakcinematic.event.SpiegelEvents;
import com.frierenflight.zoltraakcinematic.logic.MirrorCloneProfile;
import com.frierenflight.zoltraakcinematic.logic.SpiegelEncounterMath;
import com.frierenflight.zoltraakcinematic.registry.ModCinematicAttributes;
import com.frierenflight.zoltraakcinematic.registry.ModCinematicItems;
import com.frierenflight.zoltraakcinematic.registry.ModCinematicSpells;
import com.frierenflight.zoltraakcinematic.platform.Services;
import io.redspace.ironsspellbooks.api.registry.AttributeRegistry;
import io.redspace.ironsspellbooks.api.spells.AbstractSpell;
import io.redspace.ironsspellbooks.entity.mobs.abstract_spell_casting_mob.AbstractSpellCastingMob;
import io.redspace.ironsspellbooks.entity.mobs.goals.WizardAttackGoal;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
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
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.common.NeoForge;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Water-Mirror Clone ({@code mirror_clone}): silently copies a player's appearance, armor/held gear
 * (visual-only, zero drops), clamped SMP-safe stats, and sanitized Iron's Spells spellbook/imbue spells.
 * Also pre-wired with {@code ownerPlayerUuid} &amp; {@code lifetimeTicks} for Phase B's {@code MirrorCloneSpell}.
 */
public class MirrorCloneEntity extends AbstractMirrorHumanoidEntity {

    private final List<String> copiedSpellIds = new ArrayList<>();
    @Nullable
    private WizardAttackGoal wizardAttackGoal;
    private int lifetimeTicks = -1; // -1 = managed by SpiegelCoreEntity
    private int orphanTicks = 0;
    private boolean summonTargetGoalAdded = false;

    public MirrorCloneEntity(EntityType<? extends AbstractSpellCastingMob> entityType, Level level) {
        super(entityType, level);
    }

    public static AttributeSupplier.Builder prepareAttributes() {
        return Mob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 80.0)
                .add(Attributes.ARMOR, 8.0)
                .add(Attributes.ARMOR_TOUGHNESS, 2.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.25)
                .add(Attributes.FOLLOW_RANGE, 28.0)
                .add(Attributes.MOVEMENT_SPEED, 0.30)
                .add(Attributes.ATTACK_DAMAGE, 5.0)
                .add(AttributeRegistry.MAX_MANA, 2000.0)
                .add(AttributeRegistry.MANA_REGEN, 15.0)
                .add(AttributeRegistry.SPELL_POWER, 1.0)
                .add(AttributeRegistry.SPELL_RESIST, 1.0)
                .add(AttributeRegistry.CAST_TIME_REDUCTION, 0.10)
                .add(AttributeRegistry.COOLDOWN_REDUCTION, 0.10)
                .add(ModCinematicAttributes.ZOLTRAAK_SPELL_POWER, 1.0)
                .add(ModCinematicAttributes.ZOLTRAAK_MAGIC_RESIST, 1.0);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.wizardAttackGoal = new WizardAttackGoal(this, 1.15d, 35, 65)
                .setSpells(
                        List.of(ModCinematicSpells.ZOLTRAAK.get()),
                        List.of(ModCinematicSpells.DEFENSE_MAGIC.get()),
                        Collections.emptyList(),
                        Collections.emptyList()
                )
                .setSpellQuality(0.45f, 0.75f)
                .setAllowFleeing(true);
        this.goalSelector.addGoal(2, this.wizardAttackGoal);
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
                this::canTargetPlayer
        ));
    }

    private boolean canTargetPlayer(LivingEntity candidate) {
        if (!(candidate instanceof Player player) || player.isCreative() || player.isSpectator() || !player.isAlive()) {
            return false;
        }
        if (isPlayerSummoned()) {
            return false; // Player-owned clones engage hostile mobs unless provoked
        }
        boolean concealed = Services.PLATFORM.hasEquippedCurio(player, ModCinematicItems.MANA_CONCEALMENT_PENDANT.get());
        double maxDist = SpiegelEncounterMath.computeCloneDetectionRange(concealed);
        return this.distanceToSqr(player) <= maxDist * maxDist;
    }

    /**
     * Populates this clone's appearance, clamped SMP stats, visual gear, and sanitized Iron's Spells
     * from {@code player}, firing {@link SpiegelCloneSpawnEvent}.
     *
     * @return {@code true} if initialization succeeded; {@code false} if canceled by an event listener.
     */
    public boolean copyFromPlayer(ServerPlayer player, @Nullable SpiegelCoreEntity core) {
        if (player == null || !(this.level() instanceof ServerLevel serverLevel)) {
            return false;
        }
        boolean wearingPendant = Services.PLATFORM.hasEquippedCurio(player, ModCinematicItems.MANA_CONCEALMENT_PENDANT.get());
        List<MirrorCloneProfile.MirrorSpellEntry> entries = IronsSpellSnapshotProvider.INSTANCE.capturePlayerSpells(
                player,
                ZoltraakCinematicConfig.getMirrorCloneBlacklistSet(),
                wearingPendant,
                MirrorCloneProfile.DEFAULT_MAX_COPIED_SPELLS,
                MirrorCloneProfile.DEFAULT_MAX_COPIED_LEVEL
        );

        double playerMaxHp = player.getMaxHealth();
        double playerArmor = player.getArmorValue();
        double playerSpellPower = player.getAttributeValue(AttributeRegistry.SPELL_POWER);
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

        SpiegelCloneSpawnEvent spawnEvent = new SpiegelCloneSpawnEvent(
                serverLevel,
                core,
                player,
                false,
                clamped.maxHealth(),
                spellIds
        );
        NeoForge.EVENT_BUS.post(spawnEvent);
        if (spawnEvent.isCanceled()) {
            return false;
        }

        if (core != null) {
            setLinkedCoreUuid(core.getUUID());
        }
        setCopiedPlayerIdentity(player.getUUID(), player.getGameProfile().getName(), detectSlimSkin(player));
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
            var props = player.getGameProfile().getProperties().get("textures");
            if (props == null) {
                return false;
            }
            for (Object prop : props) {
                String val = readAuthlibPropertyValue(prop);
                if (val != null && !val.isEmpty()) {
                    String decoded = new String(java.util.Base64.getDecoder().decode(val), java.nio.charset.StandardCharsets.UTF_8);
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

    @Nullable
    private static String readAuthlibPropertyValue(@Nullable Object property) {
        if (property == null) {
            return null;
        }
        // Authlib 6.x (MC 1.21.1) exposes value(); Authlib 4.x (MC 1.20.1) exposes getValue().
        for (String methodName : new String[]{"value", "getValue"}) {
            try {
                Object out = property.getClass().getMethod(methodName).invoke(property);
                if (out instanceof String s) {
                    return s;
                }
            } catch (ReflectiveOperationException ignored) {
            }
        }
        return null;
    }

    /**
     * Configures this entity as a timed, player-allied phantom targeting nearby hostile mobs
     * with scaled SMP-safe spell power (used by {@code MirrorCloneSpell}).
     */
    public void configureAsPlayerSummon(ServerPlayer owner, int lifetimeTicks, double scaledSpellPower) {
        setOwnerPlayerUuid(owner.getUUID());
        setLinkedCoreUuid(null);
        this.lifetimeTicks = Math.max(20, lifetimeTicks);
        AttributeInstance powerAttr = this.getAttribute(AttributeRegistry.SPELL_POWER);
        if (powerAttr != null) {
            powerAttr.setBaseValue(scaledSpellPower);
        }
        AttributeInstance zPowerAttr = this.getAttribute(ModCinematicAttributes.ZOLTRAAK_SPELL_POWER);
        if (zPowerAttr != null) {
            zPowerAttr.setBaseValue(scaledSpellPower);
        }
        attachPlayerSummonTargetGoal(owner.getUUID());
    }

    private void attachPlayerSummonTargetGoal(java.util.UUID ownerUuid) {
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
                mob -> mob instanceof Enemy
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
        AttributeInstance powerAttr = this.getAttribute(AttributeRegistry.SPELL_POWER);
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
        List<AbstractSpell> attack = new ArrayList<>();
        List<AbstractSpell> defense = new ArrayList<>();
        List<AbstractSpell> movement = new ArrayList<>();
        List<AbstractSpell> support = new ArrayList<>();

        for (MirrorCloneProfile.MirrorSpellEntry entry : entries) {
            AbstractSpell resolved = IronsSpellSnapshotProvider.resolveEnabledSpell(entry.spellId());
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

        // Fallback so pure-melee/archer players still produce a genuine Spiegel arcane construct
        if (attack.isEmpty()) {
            attack.add(ModCinematicSpells.ZOLTRAAK.get());
        }
        if (defense.isEmpty()) {
            defense.add(ModCinematicSpells.DEFENSE_MAGIC.get());
        }

        if (this.wizardAttackGoal != null) {
            this.wizardAttackGoal.setSpells(attack, defense, movement, support);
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

        // Enforce Mana Concealment Pendant range shrinkage on active target every 10 ticks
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
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("LifetimeTicks", this.lifetimeTicks);
        ListTag spells = new ListTag();
        for (String id : this.copiedSpellIds) {
            spells.add(StringTag.valueOf(id));
        }
        tag.put("CopiedSpells", spells);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        this.lifetimeTicks = tag.contains("LifetimeTicks") ? tag.getInt("LifetimeTicks") : -1;
        List<MirrorCloneProfile.MirrorSpellEntry> restored = new ArrayList<>();
        if (tag.contains("CopiedSpells", Tag.TAG_LIST)) {
            ListTag spells = tag.getList("CopiedSpells", Tag.TAG_STRING);
            for (int i = 0; i < spells.size(); i++) {
                String id = spells.getString(i);
                if (!MirrorCloneProfile.isBlacklisted(id, ZoltraakCinematicConfig.getMirrorCloneBlacklistSet())) {
                    restored.add(new MirrorCloneProfile.MirrorSpellEntry(id, 2, MirrorCloneProfile.classifySpellPath(id)));
                }
            }
        }
        applyCopiedSpells(restored);
        if (isPlayerSummoned() && this.ownerPlayerUuid != null) {
            attachPlayerSummonTargetGoal(this.ownerPlayerUuid);
            SpiegelEvents.trackPlayerMirrorClone(this.ownerPlayerUuid, this.getUUID());
        }
    }
}
