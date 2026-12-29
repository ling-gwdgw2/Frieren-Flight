// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.item;

import com.frierenflight.zoltraakcinematic.config.ZoltraakCinematicConfig;
import com.frierenflight.zoltraakcinematic.logic.MirrorSpellMath;
import com.frierenflight.zoltraakcinematic.platform.Services;
import com.frierenflight.zoltraakcinematic.registry.ModCinematicItems;
import com.frierenflight.zoltraakcinematic.registry.ModCinematicSpells;
import io.redspace.ironsspellbooks.api.magic.MagicData;
import io.redspace.ironsspellbooks.api.registry.AttributeRegistry;
import io.redspace.ironsspellbooks.capabilities.magic.CooldownInstance;
import io.redspace.ironsspellbooks.capabilities.magic.PlayerCooldowns;
import io.redspace.ironsspellbooks.item.weapons.AttributeContainer;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * First-Class Mage Privilege ({@code first_class_privilege}):
 * Tier 2.5 Curios Charm relic crafted from Spiegel Crystal Shards.
 * Grants +10% Cast Speed, +10% Cooldown Reduction, +100 Max Mana, plus an active combat passive:
 * successful Defense Barrier absorptions or Mirror Refraction reflections/parries refund 1.5s
 * (configurable, throttled to 1/sec) from active Defense Magic &amp; Mirror Refraction cooldowns.
 */
public class FirstClassPrivilegeItem extends ZoltraakCurioItem {

    private static final Map<UUID, Long> LAST_REFUND_TICK = new ConcurrentHashMap<>();

    public FirstClassPrivilegeItem() {
        super(new Item.Properties()
                .stacksTo(1)
                .rarity(Rarity.EPIC)
                .fireResistant());
        withAttributes(CHARM_SLOT,
                new AttributeContainer(AttributeRegistry.CAST_TIME_REDUCTION, 0.10, AttributeModifier.Operation.ADD_MULTIPLIED_BASE),
                new AttributeContainer(AttributeRegistry.COOLDOWN_REDUCTION, 0.10, AttributeModifier.Operation.ADD_MULTIPLIED_BASE),
                new AttributeContainer(AttributeRegistry.MAX_MANA, 100.0, AttributeModifier.Operation.ADD_VALUE)
        );
    }

    /**
     * Triggers the defensive cooldown refund passive when {@code owner} blocks damage with
     * {@code DefenseBarrierEntity} or reflects/parries with {@code MirrorRefractionEntity}.
     *
     * @return {@code true} if at least one defensive cooldown was reduced.
     */
    public static boolean onDefensiveSuccess(@Nullable LivingEntity owner) {
        if (!(owner instanceof ServerPlayer player) || !player.isAlive()) {
            return false;
        }
        int refundTicks = ZoltraakCinematicConfig.getFirstClassPrivilegeCooldownRefundTicks();
        if (refundTicks <= 0) {
            return false;
        }
        if (!Services.PLATFORM.hasEquippedCurio(player, ModCinematicItems.FIRST_CLASS_PRIVILEGE.get())) {
            return false;
        }

        long now = player.level().getGameTime();
        UUID pid = player.getUUID();
        Long prev = LAST_REFUND_TICK.get(pid);
        if (prev != null && now >= prev && (now - prev) < MirrorSpellMath.PRIVILEGE_THROTTLE_TICKS) {
            return false;
        }

        MagicData magicData = MagicData.getPlayerMagicData(player);
        if (magicData == null) {
            return false;
        }
        PlayerCooldowns cooldowns = magicData.getPlayerCooldowns();
        if (cooldowns == null || !cooldowns.hasCooldownsActive()) {
            return false;
        }

        Map<String, CooldownInstance> map = cooldowns.getSpellCooldowns();
        String defenseId = ModCinematicSpells.DEFENSE_MAGIC.get().getSpellId();
        String refractionId = ModCinematicSpells.MIRROR_REFRACTION.get().getSpellId();

        boolean changed = refundSpellCooldown(cooldowns, map, defenseId, refundTicks);
        changed |= refundSpellCooldown(cooldowns, map, refractionId, refundTicks);

        if (changed) {
            LAST_REFUND_TICK.put(pid, now);
            cooldowns.syncToPlayer(player);
        }
        return changed;
    }

    private static boolean refundSpellCooldown(
            PlayerCooldowns cooldowns,
            Map<String, CooldownInstance> map,
            String spellId,
            int refundTicks
    ) {
        CooldownInstance inst = map.get(spellId);
        if (inst == null || inst.getCooldownRemaining() <= 0) {
            return false;
        }
        int remaining = MirrorSpellMath.computeRefundedCooldownRemaining(inst.getCooldownRemaining(), refundTicks);
        if (remaining <= 0) {
            cooldowns.removeCooldown(spellId);
        } else {
            cooldowns.decrementCooldown(inst, refundTicks);
        }
        return true;
    }

    public static void clearThrottle(@Nullable UUID playerId) {
        if (playerId != null) {
            LAST_REFUND_TICK.remove(playerId);
        }
    }

    public static void clearAllThrottles() {
        LAST_REFUND_TICK.clear();
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltipComponents, TooltipFlag tooltipFlag) {
        super.appendHoverText(stack, context, tooltipComponents, tooltipFlag);
        tooltipComponents.add(Component.translatable("item.zoltraak_cinematic.first_class_privilege.desc")
                .withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
        tooltipComponents.add(Component.translatable("item.zoltraak_cinematic.first_class_privilege.usage")
                .withStyle(ChatFormatting.LIGHT_PURPLE));
    }
}
