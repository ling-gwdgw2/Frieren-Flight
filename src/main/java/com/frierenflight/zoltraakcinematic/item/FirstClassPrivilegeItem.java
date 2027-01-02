// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.item;

import com.frierenflight.zoltraakcinematic.arcane.ArcaneServices;
import com.frierenflight.zoltraakcinematic.config.ZoltraakCinematicConfig;
import com.frierenflight.zoltraakcinematic.logic.MirrorSpellMath;
import com.frierenflight.zoltraakcinematic.platform.Services;
import com.frierenflight.zoltraakcinematic.registry.ModCinematicAttributes;
import com.frierenflight.zoltraakcinematic.registry.ModCinematicItems;
import com.frierenflight.zoltraakcinematic.registry.ModCinematicSpells;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;

/**
 * First-Class Mage Privilege ({@code first_class_privilege}):
 * Tier 2.5 Charm relic crafted from Spiegel Crystal Shards.
 * Grants +10% Cast Speed, +10% Cooldown Reduction, +100 Max Mana, plus an active combat passive:
 * successful Defense Barrier absorptions or Mirror Refraction reflections/parries refund 1.5s
 * (configurable, throttled to 1/sec) from active Defense Magic &amp; Mirror Refraction cooldowns.
 */
public class FirstClassPrivilegeItem extends ZoltraakCurioItem {

    private static final Map<UUID, Long> LAST_REFUND_TICK = new ConcurrentHashMap<>();

    private static final List<RelicAttributeEntry> RELIC_ATTRIBUTES = List.of(
            attr(() -> ModCinematicAttributes.CAST_TIME_REDUCTION, "first_class_privilege_ctr", 0.10d, AttributeModifier.Operation.ADD_MULTIPLIED_BASE),
            attr(() -> ModCinematicAttributes.COOLDOWN_REDUCTION, "first_class_privilege_cdr", 0.10d, AttributeModifier.Operation.ADD_MULTIPLIED_BASE),
            attr(() -> ModCinematicAttributes.MAX_MANA, "first_class_privilege_max_mana", 100.0d, AttributeModifier.Operation.ADD_VALUE)
    );

    public FirstClassPrivilegeItem(Item.Properties properties) {
        super(properties.stacksTo(1).rarity(Rarity.EPIC).fireResistant(), CHARM_SLOT);
    }

    @Override
    public List<RelicAttributeEntry> getRelicAttributes() {
        return RELIC_ATTRIBUTES;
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

        Identifier defenseId = ModCinematicSpells.DEFENSE_MAGIC.get().getSpellId();
        Identifier refractionId = ModCinematicSpells.MIRROR_REFRACTION.get().getSpellId();

        boolean changed = ArcaneServices.get().refundCooldown(player, defenseId, refundTicks);
        changed |= ArcaneServices.get().refundCooldown(player, refractionId, refundTicks);

        if (changed) {
            LAST_REFUND_TICK.put(pid, now);
        }
        return changed;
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
    @SuppressWarnings("deprecation")
    public void appendHoverText(
            ItemStack stack,
            TooltipContext context,
            TooltipDisplay tooltipDisplay,
            Consumer<Component> tooltipAdder,
            TooltipFlag flag
    ) {
        super.appendHoverText(stack, context, tooltipDisplay, tooltipAdder, flag);
        tooltipAdder.accept(Component.translatable("item.zoltraak_cinematic.first_class_privilege.desc")
                .withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
        tooltipAdder.accept(Component.translatable("item.zoltraak_cinematic.first_class_privilege.usage")
                .withStyle(ChatFormatting.LIGHT_PURPLE));
    }
}
