// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.spell;

import com.frierenflight.zoltraakcinematic.ZoltraakCinematicMod;
import com.frierenflight.zoltraakcinematic.ZoltraakDamage;
import com.frierenflight.zoltraakcinematic.arcane.ArcaneCastSource;
import com.frierenflight.zoltraakcinematic.arcane.ArcaneCastType;
import com.frierenflight.zoltraakcinematic.arcane.ArcaneDamageResolver;
import com.frierenflight.zoltraakcinematic.arcane.ArcaneRarity;
import com.frierenflight.zoltraakcinematic.arcane.ArcaneSchool;
import com.frierenflight.zoltraakcinematic.arcane.ArcaneSpell;
import com.frierenflight.zoltraakcinematic.arcane.data.ArcanePlayerData;
import com.frierenflight.zoltraakcinematic.arcane.logic.ArcaneCoreMath;
import com.frierenflight.zoltraakcinematic.arcane.logic.ArcaneRecastTracker;
import com.frierenflight.zoltraakcinematic.config.ZoltraakCinematicConfig;
import com.frierenflight.zoltraakcinematic.entity.spiegel.MirrorCloneEntity;
import com.frierenflight.zoltraakcinematic.event.KingsTombProtectionEvents;
import com.frierenflight.zoltraakcinematic.event.SpiegelEvents;
import com.frierenflight.zoltraakcinematic.logic.MirrorSpellMath;
import com.frierenflight.zoltraakcinematic.platform.Services;
import com.frierenflight.zoltraakcinematic.registry.ModCinematicAttributes;
import com.frierenflight.zoltraakcinematic.registry.ModCinematicEntities;
import com.frierenflight.zoltraakcinematic.registry.ModCinematicSchools;
import com.frierenflight.zoltraakcinematic.registry.ModCinematicSounds;
import com.frierenflight.zoltraakcinematic.registry.ModCinematicTags;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import java.util.Collections;
import java.util.List;

/**
 * Mirror Clone ({@code zoltraak_cinematic:mirror_clone}):
 * Legendary 2-stage Water-Mirror Summon + Recast Swap spell crafted from Spiegel Crystal Shards.
 * <ul>
 *   <li><b>Cast 1 (Summon)</b>: Conjures an allied water-mirror clone of the caster that draws mob aggro
 *       and fights with sanitized copies of the caster's spells at scaled SMP-safe power, registering a
 *       recast window in {@link ArcaneRecastTracker}.</li>
 *   <li><b>Cast 2 (Recast Swap)</b>: Instantly swaps the caster to the clone's position, shatters the vacated
 *       point in a 5-block Water-Mirror AoE blast, and grants 4.0s of Blindspot Stealth.</li>
 * </ul>
 */
public class MirrorCloneSpell extends ArcaneSpell {

    public static final Identifier ID = Identifier.fromNamespaceAndPath(ZoltraakCinematicMod.MODID, "mirror_clone");

    public MirrorCloneSpell() {
        this.baseManaCost = 140;
        this.manaCostPerLevel = 20;
        this.baseSpellPower = 12;
        this.spellPowerPerLevel = 3;
        this.baseCooldownTicks = 520; // 26.0s
        this.baseCastTimeTicks = 22;
        this.maxLevel = 5;
        this.allowCrafting = false;
        this.allowLooting = false;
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
        return ArcaneRarity.LEGENDARY;
    }

    @Override
    public ArcaneCastType getCastType() {
        return ArcaneCastType.RECAST;
    }

    @Override
    public int getRecastCount(int spellLevel, @Nullable LivingEntity entity) {
        return 2;
    }

    @Override
    public boolean checkPreCastConditions(Level level, int spellLevel, LivingEntity entity, @Nullable ArcanePlayerData data) {
        if (!SpellRuleChecks.canCastGeneralSpell(level, entity)) {
            return false;
        }
        if (level instanceof ServerLevel sl && entity instanceof ServerPlayer sp) {
            boolean isRecastSwap = data != null && data.hasRecast(getSpellId());
            if (isRecastSwap) {
                MirrorCloneEntity active = SpiegelEvents.getPlayerMirrorClone(sl, sp.getUUID());
                if (active == null
                        || active.distanceToSqr(sp) > MirrorSpellMath.CLONE_SWAP_MAX_DISTANCE * MirrorSpellMath.CLONE_SWAP_MAX_DISTANCE) {
                    sp.sendOverlayMessage(Component.translatable("message.zoltraak_cinematic.mirror_clone_missing"));
                    data.getRecasts().cancelRecast(getSpellIdString());
                    data.markDirty();
                    return false;
                }
            } else {
                int cap = ZoltraakCinematicConfig.getMaxActivePlayerMirrorClonesPerLevel();
                if (cap > 0 && SpiegelEvents.countPlayerSummonedClonesInLevel(sl) >= cap) {
                    sp.sendOverlayMessage(Component.translatable("message.zoltraak_cinematic.mirror_clone_cap_reached", cap));
                    return false;
                }
            }
        }
        return super.checkPreCastConditions(level, spellLevel, entity, data);
    }

    @Override
    public void onCast(Level level, int spellLevel, LivingEntity entity, ArcaneCastSource castSource, @Nullable ArcanePlayerData data) {
        if (!level.isClientSide() && level instanceof ServerLevel serverLevel && entity instanceof ServerPlayer serverPlayer) {
            boolean isRecastSwap = data != null && data.hasRecast(getSpellId());
            if (isRecastSwap) {
                data.getRecasts().consumeRecast(getSpellIdString());
                data.markDirty();
                performRecastSwap(serverLevel, serverPlayer, spellLevel);
            } else {
                performInitialSummon(serverLevel, serverPlayer, spellLevel, data);
            }
        }
        super.onCast(level, spellLevel, entity, castSource, data);
    }

    @Override
    public void onRecast(
            ServerLevel level,
            int spellLevel,
            ServerPlayer player,
            ArcaneRecastTracker.RecastEntry entry,
            ArcanePlayerData data
    ) {
        performRecastSwap(level, player, spellLevel);
    }

    private void performInitialSummon(
            ServerLevel serverLevel,
            ServerPlayer player,
            int spellLevel,
            @Nullable ArcanePlayerData data
    ) {
        // Enforce 1 active summoned clone per player
        SpiegelEvents.clearPlayerMirrorClone(serverLevel, player.getUUID(), true);

        MirrorCloneEntity clone = ModCinematicEntities.MIRROR_CLONE.get().create(serverLevel, EntitySpawnReason.MOB_SUMMONED);
        if (clone == null) {
            return;
        }

        Vec3 look = player.getLookAngle();
        Vec3 flat = new Vec3(look.x, 0.0d, look.z);
        Vec3 forward = flat.lengthSqr() > 0.01d ? flat.normalize() : new Vec3(0.0d, 0.0d, 1.0d);
        double maxOffset = 2.5d;
        double safeOffset = maxOffset;
        Vec3 feetStart = player.position().add(0.0d, 0.25d, 0.0d);
        Vec3 eyeStart = player.getEyePosition();

        BlockHitResult feetHit = serverLevel.clip(new ClipContext(
                feetStart, feetStart.add(forward.scale(maxOffset)),
                ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player
        ));
        if (feetHit.getType() == HitResult.Type.BLOCK) {
            safeOffset = Math.min(safeOffset, Math.max(0.0d, feetHit.getLocation().distanceTo(feetStart) - 0.45d));
        }
        BlockHitResult eyeHit = serverLevel.clip(new ClipContext(
                eyeStart, eyeStart.add(forward.scale(maxOffset)),
                ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player
        ));
        if (eyeHit.getType() == HitResult.Type.BLOCK) {
            safeOffset = Math.min(safeOffset, Math.max(0.0d, eyeHit.getLocation().distanceTo(eyeStart) - 0.45d));
        }

        Vec3 desired = safeOffset >= 0.65d ? player.position().add(forward.scale(safeOffset)) : player.position();
        if (!serverLevel.noCollision(clone, clone.getBoundingBox().move(desired.subtract(clone.position())))
                || KingsTombProtectionEvents.isInsideLockedTreasury(serverLevel, BlockPos.containing(desired))) {
            desired = player.position();
        }
        clone.snapTo(desired.x, desired.y, desired.z, player.getYRot(), player.getXRot());

        if (!clone.copyFromPlayer(player, null)) {
            return;
        }

        int lifetimeTicks = MirrorSpellMath.computeCloneSummonLifetimeTicks(spellLevel);
        double casterPower = player.getAttributes().hasAttribute(ModCinematicAttributes.SPELL_POWER)
                ? player.getAttributeValue(ModCinematicAttributes.SPELL_POWER)
                : 1.0d;
        double scaledPower = MirrorSpellMath.computePlayerCloneSpellPower(
                casterPower, ZoltraakCinematicConfig.getMirrorCloneSummonDamageScale());
        clone.configureAsPlayerSummon(player, lifetimeTicks, scaledPower);

        serverLevel.addFreshEntity(clone);
        SpiegelEvents.trackPlayerMirrorClone(player.getUUID(), clone.getUUID());
        serverLevel.playSound(null, clone.blockPosition(),
                ModCinematicSounds.MIRROR_CLONE_SWAP.get(), SoundSource.PLAYERS, 1.35f, 1.18f);

        if (data != null) {
            data.getRecasts().addRecast(getSpellIdString(), spellLevel, 2, lifetimeTicks);
            data.markDirty();
        }
    }

    private void performRecastSwap(ServerLevel serverLevel, ServerPlayer player, int spellLevel) {
        MirrorCloneEntity clone = SpiegelEvents.getPlayerMirrorClone(serverLevel, player.getUUID());
        if (clone == null || clone.level() != serverLevel || !clone.isAlive()
                || clone.distanceToSqr(player) > MirrorSpellMath.CLONE_SWAP_MAX_DISTANCE * MirrorSpellMath.CLONE_SWAP_MAX_DISTANCE) {
            player.sendOverlayMessage(Component.translatable("message.zoltraak_cinematic.mirror_clone_missing"));
            return;
        }

        Vec3 oldPlayerPos = player.position();
        Vec3 clonePos = clone.position();
        float cloneYRot = clone.getYRot();
        float cloneXRot = clone.getXRot();

        if (KingsTombProtectionEvents.isInsideLockedTreasury(serverLevel, BlockPos.containing(clonePos))) {
            SpiegelEvents.clearPlayerMirrorClone(serverLevel, player.getUUID(), false);
            clone.discard();
            player.sendOverlayMessage(Component.translatable("message.zoltraak_cinematic.kings_vault_locked"));
            return;
        }
        if (!serverLevel.noCollision(player, player.getBoundingBox().move(clonePos.subtract(oldPlayerPos)))) {
            player.sendOverlayMessage(Component.translatable("message.zoltraak_cinematic.mirror_clone_missing"));
            return;
        }

        // Remove clone cleanly before teleporting player into its spot
        SpiegelEvents.clearPlayerMirrorClone(serverLevel, player.getUUID(), false);
        clone.discard();

        if (player.connection != null && !Services.PLATFORM.isFakePlayer(player)) {
            player.teleportTo(serverLevel, clonePos.x, clonePos.y, clonePos.z, Collections.emptySet(), cloneYRot, cloneXRot, true);
        } else {
            player.snapTo(clonePos.x, clonePos.y, clonePos.z, cloneYRot, cloneXRot);
        }
        player.fallDistance = 0.0f;

        // Grant 4.0s Blindspot Stealth for Spiegel Core stealth strikes
        long stealthUntil = serverLevel.getGameTime() + MirrorSpellMath.CLONE_SWAP_STEALTH_TICKS;
        SpiegelEvents.grantBlindspotStealth(player.getUUID(), stealthUntil);
        player.sendOverlayMessage(Component.translatable("message.zoltraak_cinematic.mirror_clone_swapped"));

        // Water-Mirror Shatter AoE burst at the player's vacated position
        serverLevel.playSound(null, oldPlayerPos.x, oldPlayerPos.y, oldPlayerPos.z,
                ModCinematicSounds.MIRROR_CLONE_SWAP.get(), SoundSource.PLAYERS, 1.75f, 0.96f);
        serverLevel.playSound(null, clonePos.x, clonePos.y, clonePos.z,
                ModCinematicSounds.SPIEGEL_BLINDSPOT_CHIME.get(), SoundSource.PLAYERS, 1.15f, 1.25f);

        float shatterDmg = MirrorSpellMath.computeCloneShatterDamage(getSpellPower(spellLevel, player), spellLevel);
        double rad = MirrorSpellMath.CLONE_SHATTER_RADIUS;
        AABB blastBox = new AABB(
                oldPlayerPos.x - rad, oldPlayerPos.y - 1.5d, oldPlayerPos.z - rad,
                oldPlayerPos.x + rad, oldPlayerPos.y + 3.0d, oldPlayerPos.z + rad
        );
        boolean protectAllies = ZoltraakCinematicConfig.isProtectAllies();
        DamageSource dmgSource = getDamageSource(player);
        List<LivingEntity> victims = serverLevel.getEntitiesOfClass(
                LivingEntity.class,
                blastBox,
                e -> e != player && e.isAlive()
                        && !(e instanceof ArmorStand)
                        && !e.getType().builtInRegistryHolder().is(ModCinematicTags.EntityTypes.SPELL_TARGET_BLACKLIST)
                        && (!protectAllies || !ArcaneDamageResolver.isFriendlyFireBetween(player, e))
        );
        for (LivingEntity victim : victims) {
            if (victim instanceof Player other && (other.isCreative() || other.isSpectator() || !player.canHarmPlayer(other))) {
                continue;
            }
            if (victim.position().distanceToSqr(oldPlayerPos) <= rad * rad) {
                ZoltraakDamage.apply(victim, shatterDmg, dmgSource, ModCinematicSchools.ORDINARY_MAGIC.get(), false, true);
            }
        }
    }

    @Override
    public void onRecastFinished(
            ServerPlayer serverPlayer,
            ArcaneRecastTracker.RecastEntry entry,
            ArcaneRecastTracker.ExpiryReason reason
    ) {
        super.onRecastFinished(serverPlayer, entry, reason);
        if (reason != ArcaneRecastTracker.ExpiryReason.USED_ALL_RECASTS && serverPlayer != null) {
            SpiegelEvents.clearPlayerMirrorClone(serverPlayer.level(), serverPlayer.getUUID(), true);
        }
    }

    @Override
    public List<MutableComponent> getUniqueInfo(int spellLevel, @Nullable LivingEntity caster) {
        float lifeSec = MirrorSpellMath.computeCloneSummonLifetimeTicks(spellLevel) / 20.0f;
        float shatterDmg = MirrorSpellMath.computeCloneShatterDamage(getSpellPower(spellLevel, caster), spellLevel);
        return List.of(
                Component.translatable("ui.zoltraak_cinematic.mirror_clone_duration", ArcaneCoreMath.formatDecimal(lifeSec, 1)),
                Component.translatable("ui.zoltraak_cinematic.mirror_clone_shatter_damage", ArcaneCoreMath.formatDecimal(shatterDmg, 1))
        );
    }
}
