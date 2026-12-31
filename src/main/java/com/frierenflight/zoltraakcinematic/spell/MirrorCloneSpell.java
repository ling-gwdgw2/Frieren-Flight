// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.spell;

import com.frierenflight.zoltraakcinematic.ZoltraakCinematicMod;
import com.frierenflight.zoltraakcinematic.ZoltraakDamage;
import com.frierenflight.zoltraakcinematic.config.ZoltraakCinematicConfig;
import com.frierenflight.zoltraakcinematic.entity.spiegel.MirrorCloneEntity;
import com.frierenflight.zoltraakcinematic.event.SpiegelEvents;
import com.frierenflight.zoltraakcinematic.logic.MirrorSpellMath;
import com.frierenflight.zoltraakcinematic.registry.ModCinematicEntities;
import com.frierenflight.zoltraakcinematic.registry.ModCinematicSchools;
import com.frierenflight.zoltraakcinematic.registry.ModCinematicSounds;
import com.frierenflight.zoltraakcinematic.registry.ModCinematicTags;
import io.redspace.ironsspellbooks.api.config.DefaultConfig;
import io.redspace.ironsspellbooks.api.magic.MagicData;
import io.redspace.ironsspellbooks.api.registry.AttributeRegistry;
import io.redspace.ironsspellbooks.api.spells.AbstractSpell;
import io.redspace.ironsspellbooks.api.spells.CastResult;
import io.redspace.ironsspellbooks.api.spells.CastSource;
import io.redspace.ironsspellbooks.api.spells.CastType;
import io.redspace.ironsspellbooks.api.spells.ICastDataSerializable;
import io.redspace.ironsspellbooks.api.spells.SpellAnimations;
import io.redspace.ironsspellbooks.api.spells.SpellRarity;
import io.redspace.ironsspellbooks.api.util.AnimationHolder;
import io.redspace.ironsspellbooks.api.util.Utils;
import io.redspace.ironsspellbooks.capabilities.magic.PlayerRecasts;
import io.redspace.ironsspellbooks.capabilities.magic.RecastInstance;
import io.redspace.ironsspellbooks.capabilities.magic.RecastResult;
import io.redspace.ironsspellbooks.damage.DamageSources;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/**
 * Mirror Clone ({@code zoltraak_cinematic:mirror_clone}):
 * Legendary 2-stage Water-Mirror Summon + Recast Swap spell crafted from Spiegel Crystal Shards.
 * <ul>
 *   <li><b>Cast 1 (Summon)</b>: Conjures a pale water-mirror clone of the caster that draws mob aggro
 *       and fights with sanitized copies of the caster's spells at scaled SMP-safe power.</li>
 *   <li><b>Cast 2 (Recast Swap via native ISS {@link PlayerRecasts})</b>: Instantly swaps the caster
 *       to the clone's position, shatters the vacated point in a 5-block Water-Mirror AoE blast, and
 *       grants 4.0s of Blindspot Stealth (enabling Spiegel Core Blindspot Strikes!).</li>
 * </ul>
 */
public class MirrorCloneSpell extends AbstractSpell {

    private final ResourceLocation spellId =
            ResourceLocation.fromNamespaceAndPath(ZoltraakCinematicMod.MODID, "mirror_clone");

    private final DefaultConfig defaultConfig = new DefaultConfig()
            .setMinRarity(SpellRarity.LEGENDARY)
            .setSchoolResource(ModCinematicSchools.ORDINARY_MAGIC_RESOURCE)
            .setMaxLevel(5)
            .setCooldownSeconds(26.0)
            .setAllowCrafting(false)
            .build();

    public MirrorCloneSpell() {
        this.baseManaCost = 140;
        this.manaCostPerLevel = 20;
        this.baseSpellPower = 12;
        this.spellPowerPerLevel = 3;
        this.castTime = 22;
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
    public CastType getCastType() {
        return CastType.LONG;
    }

    @Override
    public boolean allowLooting() {
        return false;
    }

    @Override
    public boolean allowCrafting() {
        return false;
    }

    @Override
    public int getRecastCount(int spellLevel, LivingEntity entity) {
        return 2;
    }

    @Override
    public AnimationHolder getCastStartAnimation() {
        return SpellAnimations.SELF_CAST_ANIMATION;
    }

    @Override
    public CastResult canBeCastedBy(int spellLevel, CastSource castSource, MagicData magicData, Player player) {
        if (player != null && player.isCreative() && castSource != CastSource.SCROLL) {
            return new CastResult(CastResult.Type.SUCCESS);
        }
        return super.canBeCastedBy(spellLevel, castSource, magicData, player);
    }

    @Override
    public boolean checkPreCastConditions(Level level, int spellLevel, LivingEntity entity, MagicData playerMagicData) {
        if (!SpellRuleChecks.canCastGeneralSpell(level, entity)) {
            return false;
        }
        if (level instanceof ServerLevel sl && entity instanceof ServerPlayer sp) {
            PlayerRecasts recasts = playerMagicData != null ? playerMagicData.getPlayerRecasts() : null;
            boolean isRecastSwap = recasts != null && recasts.hasRecastForSpell(getSpellId());
            if (isRecastSwap) {
                MirrorCloneEntity active = SpiegelEvents.getPlayerMirrorClone(sl, sp.getUUID());
                if (active == null || active.distanceToSqr(sp) > MirrorSpellMath.CLONE_SWAP_MAX_DISTANCE * MirrorSpellMath.CLONE_SWAP_MAX_DISTANCE) {
                    sp.displayClientMessage(Component.translatable("message.zoltraak_cinematic.mirror_clone_missing"), true);
                    if (recasts != null) {
                        RecastInstance stale = recasts.getRecastInstance(getSpellId());
                        if (stale != null) {
                            recasts.removeRecast(stale, RecastResult.USER_CANCEL);
                        }
                    }
                    return false;
                }
            } else {
                int cap = ZoltraakCinematicConfig.getMaxActivePlayerMirrorClonesPerLevel();
                if (cap > 0 && SpiegelEvents.countPlayerSummonedClonesInLevel(sl) >= cap) {
                    sp.displayClientMessage(Component.translatable("message.zoltraak_cinematic.mirror_clone_cap_reached", cap), true);
                    return false;
                }
            }
        }
        return super.checkPreCastConditions(level, spellLevel, entity, playerMagicData);
    }

    @Override
    public void onCast(Level level, int spellLevel, LivingEntity entity, CastSource castSource, MagicData playerMagicData) {
        if (!level.isClientSide && level instanceof ServerLevel serverLevel && entity instanceof ServerPlayer serverPlayer) {
            PlayerRecasts recasts = playerMagicData != null ? playerMagicData.getPlayerRecasts() : null;
            boolean isRecastSwap = recasts != null && recasts.hasRecastForSpell(getSpellId());

            if (isRecastSwap) {
                performRecastSwap(serverLevel, serverPlayer, spellLevel);
            } else {
                performInitialSummon(serverLevel, serverPlayer, spellLevel, castSource, recasts, playerMagicData);
            }
        }
        super.onCast(level, spellLevel, entity, castSource, playerMagicData);
    }

    private void performInitialSummon(
            ServerLevel serverLevel,
            ServerPlayer player,
            int spellLevel,
            CastSource castSource,
            PlayerRecasts recasts,
            MagicData magicData
    ) {
        // Enforce 1 active summoned clone per player
        SpiegelEvents.clearPlayerMirrorClone(serverLevel, player.getUUID(), true);

        MirrorCloneEntity clone = ModCinematicEntities.MIRROR_CLONE.get().create(serverLevel);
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
        net.minecraft.world.phys.BlockHitResult feetHit = serverLevel.clip(new net.minecraft.world.level.ClipContext(
                feetStart, feetStart.add(forward.scale(maxOffset)),
                net.minecraft.world.level.ClipContext.Block.COLLIDER,
                net.minecraft.world.level.ClipContext.Fluid.NONE,
                player
        ));
        if (feetHit.getType() == net.minecraft.world.phys.HitResult.Type.BLOCK) {
            safeOffset = Math.min(safeOffset, Math.max(0.0d, feetHit.getLocation().distanceTo(feetStart) - 0.45d));
        }
        net.minecraft.world.phys.BlockHitResult eyeHit = serverLevel.clip(new net.minecraft.world.level.ClipContext(
                eyeStart, eyeStart.add(forward.scale(maxOffset)),
                net.minecraft.world.level.ClipContext.Block.COLLIDER,
                net.minecraft.world.level.ClipContext.Fluid.NONE,
                player
        ));
        if (eyeHit.getType() == net.minecraft.world.phys.HitResult.Type.BLOCK) {
            safeOffset = Math.min(safeOffset, Math.max(0.0d, eyeHit.getLocation().distanceTo(eyeStart) - 0.45d));
        }
        Vec3 desired = safeOffset >= 0.65d ? player.position().add(forward.scale(safeOffset)) : player.position();
        if (!serverLevel.noCollision(clone, clone.getBoundingBox().move(desired.subtract(clone.position())))
                || com.frierenflight.zoltraakcinematic.event.KingsTombProtectionEvents.isInsideLockedTreasury(
                        serverLevel, net.minecraft.core.BlockPos.containing(desired))) {
            desired = player.position();
        }
        clone.moveTo(desired.x, desired.y, desired.z, player.getYRot(), player.getXRot());

        if (!clone.copyFromPlayer(player, null)) {
            return;
        }

        int lifetimeTicks = MirrorSpellMath.computeCloneSummonLifetimeTicks(spellLevel);
        double casterPower = player.getAttributeValue(AttributeRegistry.SPELL_POWER);
        double scaledPower = MirrorSpellMath.computePlayerCloneSpellPower(
                casterPower, ZoltraakCinematicConfig.getMirrorCloneSummonDamageScale());
        clone.configureAsPlayerSummon(player, lifetimeTicks, scaledPower);

        serverLevel.addFreshEntity(clone);
        SpiegelEvents.trackPlayerMirrorClone(player.getUUID(), clone.getUUID());
        serverLevel.playSound(null, clone.blockPosition(), ModCinematicSounds.MIRROR_CLONE_SWAP.get(), SoundSource.PLAYERS, 1.35f, 1.18f);

        if (recasts != null && magicData != null) {
            // Pass null castData (verified null-safe across NF 1.21.1 & FG 1.20.1); state lives in SpiegelEvents
            recasts.addRecast(new RecastInstance(getSpellId(), spellLevel, 2, lifetimeTicks, castSource, null), magicData);
        }
    }

    private void performRecastSwap(ServerLevel serverLevel, ServerPlayer player, int spellLevel) {
        MirrorCloneEntity clone = SpiegelEvents.getPlayerMirrorClone(serverLevel, player.getUUID());
        if (clone == null || clone.level() != serverLevel || !clone.isAlive()
                || clone.distanceToSqr(player) > MirrorSpellMath.CLONE_SWAP_MAX_DISTANCE * MirrorSpellMath.CLONE_SWAP_MAX_DISTANCE) {
            player.displayClientMessage(Component.translatable("message.zoltraak_cinematic.mirror_clone_missing"), true);
            return;
        }

        Vec3 oldPlayerPos = player.position();
        Vec3 clonePos = clone.position();
        float cloneYRot = clone.getYRot();
        float cloneXRot = clone.getXRot();

        if (com.frierenflight.zoltraakcinematic.event.KingsTombProtectionEvents.isInsideLockedTreasury(
                serverLevel, net.minecraft.core.BlockPos.containing(clonePos))) {
            SpiegelEvents.clearPlayerMirrorClone(serverLevel, player.getUUID(), false);
            clone.discard();
            player.displayClientMessage(Component.translatable("message.zoltraak_cinematic.kings_vault_locked"), true);
            return;
        }
        if (!serverLevel.noCollision(player, player.getBoundingBox().move(clonePos.subtract(oldPlayerPos)))) {
            player.displayClientMessage(Component.translatable("message.zoltraak_cinematic.mirror_clone_missing"), true);
            return;
        }

        // Remove clone cleanly before teleporting player into its spot
        SpiegelEvents.clearPlayerMirrorClone(serverLevel, player.getUUID(), false);
        clone.discard();

        if (player.connection != null && !com.frierenflight.zoltraakcinematic.platform.Services.PLATFORM.isFakePlayer(player)) {
            player.teleportTo(serverLevel, clonePos.x, clonePos.y, clonePos.z, cloneYRot, cloneXRot);
        } else {
            player.moveTo(clonePos.x, clonePos.y, clonePos.z, cloneYRot, cloneXRot);
        }
        player.fallDistance = 0.0f;

        // Grant 4.0s Blindspot Stealth for Spiegel Core stealth strikes
        long stealthUntil = serverLevel.getGameTime() + MirrorSpellMath.CLONE_SWAP_STEALTH_TICKS;
        SpiegelEvents.grantBlindspotStealth(player.getUUID(), stealthUntil);
        player.displayClientMessage(Component.translatable("message.zoltraak_cinematic.mirror_clone_swapped"), true);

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
                        && !e.getType().is(ModCinematicTags.EntityTypes.SPELL_TARGET_BLACKLIST)
                        && (!protectAllies || !DamageSources.isFriendlyFireBetween(player, e))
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
    public void onRecastFinished(ServerPlayer serverPlayer, RecastInstance recastInstance, RecastResult recastResult, ICastDataSerializable castDataSerializable) {
        super.onRecastFinished(serverPlayer, recastInstance, recastResult, castDataSerializable);
        if (recastResult != RecastResult.USED_ALL_RECASTS && serverPlayer != null && serverPlayer.level() instanceof ServerLevel sl) {
            SpiegelEvents.clearPlayerMirrorClone(sl, serverPlayer.getUUID(), true);
        }
    }

    @Override
    public List<MutableComponent> getUniqueInfo(int spellLevel, LivingEntity caster) {
        float lifeSec = MirrorSpellMath.computeCloneSummonLifetimeTicks(spellLevel) / 20.0f;
        float shatterDmg = MirrorSpellMath.computeCloneShatterDamage(getSpellPower(spellLevel, caster), spellLevel);
        return List.of(
                Component.translatable("ui.zoltraak_cinematic.mirror_clone_duration", Utils.stringTruncation(lifeSec, 1)),
                Component.translatable("ui.zoltraak_cinematic.mirror_clone_shatter_damage", Utils.stringTruncation(shatterDmg, 1))
        );
    }
}
