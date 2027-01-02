// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.item;

import com.frierenflight.zoltraakcinematic.ZoltraakCinematicMod;
import com.frierenflight.zoltraakcinematic.arcane.ArcaneServices;
import com.frierenflight.zoltraakcinematic.arcane.relic.IRelicSlotProvider;
import com.frierenflight.zoltraakcinematic.arcane.relic.StandaloneRelicSlotProvider;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;
import org.jspecify.annotations.Nullable;

import java.util.Collections;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * Curios-optional base class for all 5 Zoltraak Arcane Relics (Zero Curios / Zero ISS imports).
 * Backed by {@link IRelicSlotProvider}:
 * <ul>
 *   <li>Works with Curios API when present (via soft reflection in {@link StandaloneRelicSlotProvider}).</li>
 *   <li>Works completely standalone on Pure NeoForge 26.4 via {@link com.frierenflight.zoltraakcinematic.arcane.data.ArcanePlayerData}'s
 *       4 built-in relic slots ({@code ring}, {@code necklace}, {@code charm}, {@code extra}), offhand, or hotbar.</li>
 * </ul>
 */
public abstract class ZoltraakCurioItem extends Item {

    public static final String CHARM_SLOT = "charm";
    public static final String NECKLACE_SLOT = "necklace";
    public static final String RING_SLOT = "ring";
    public static final String EXTRA_SLOT = "extra";

    public record RelicAttributeEntry(
            Supplier<Holder<Attribute>> attribute,
            Identifier modifierId,
            double amount,
            AttributeModifier.Operation operation
    ) {}

    private final String preferredSlot;

    protected ZoltraakCurioItem(Item.Properties properties, String preferredSlot) {
        super(properties);
        this.preferredSlot = (preferredSlot == null || preferredSlot.isBlank()) ? EXTRA_SLOT : preferredSlot;
    }

    public String getPreferredRelicSlot() {
        return this.preferredSlot;
    }

    public IRelicSlotProvider getRelicSlotProvider() {
        return StandaloneRelicSlotProvider.INSTANCE;
    }

    /**
     * Attribute bonuses granted while this relic is equipped (Curios, built-in relic slot, offhand, or hotbar).
     */
    public List<RelicAttributeEntry> getRelicAttributes() {
        return Collections.emptyList();
    }

    protected static RelicAttributeEntry attr(
            Supplier<Holder<Attribute>> attribute,
            String key,
            double amount,
            AttributeModifier.Operation operation
    ) {
        return new RelicAttributeEntry(
                attribute,
                Identifier.fromNamespaceAndPath(ZoltraakCinematicMod.MODID, "relic_" + key),
                amount,
                operation
        );
    }

    /**
     * Synchronizes transient attribute modifiers for this relic on {@code entity}:
     * adds them when equipped via {@link IRelicSlotProvider}, removes them otherwise.
     */
    public void syncRelicModifiers(@Nullable LivingEntity entity) {
        if (entity == null || entity.level().isClientSide()) {
            return;
        }
        List<RelicAttributeEntry> entries = getRelicAttributes();
        if (entries.isEmpty()) {
            return;
        }
        boolean equipped = getRelicSlotProvider().hasEquippedRelic(entity, this);
        for (RelicAttributeEntry entry : entries) {
            Holder<Attribute> holder = entry.attribute().get();
            if (holder == null) {
                continue;
            }
            AttributeInstance inst = entity.getAttribute(holder);
            if (inst == null) {
                continue;
            }
            if (equipped) {
                AttributeModifier existing = inst.getModifier(entry.modifierId());
                if (existing == null || Double.compare(existing.amount(), entry.amount()) != 0
                        || existing.operation() != entry.operation()) {
                    inst.addOrUpdateTransientModifier(new AttributeModifier(
                            entry.modifierId(), entry.amount(), entry.operation()));
                }
            } else if (inst.hasModifier(entry.modifierId())) {
                inst.removeModifier(entry.modifierId());
            }
        }
    }

    /**
     * Utility hook callable from server player tick to refresh all 5 Zoltraak relic attribute bonuses
     * (including relics stored purely in {@link com.frierenflight.zoltraakcinematic.arcane.data.ArcanePlayerData}
     * built-in relic slots where {@code inventoryTick} is not called).
     */
    public static void syncAllRelicsForEntity(@Nullable LivingEntity entity, List<ZoltraakCurioItem> relics) {
        if (entity == null || entity.level().isClientSide() || relics == null) {
            return;
        }
        for (ZoltraakCurioItem relic : relics) {
            relic.syncRelicModifiers(entity);
        }
    }

    @Override
    public void inventoryTick(ItemStack stack, ServerLevel level, Entity entity, @Nullable EquipmentSlot slot) {
        super.inventoryTick(stack, level, entity, slot);
        if (entity instanceof LivingEntity living && (living.tickCount % 10 == 0)) {
            syncRelicModifiers(living);
        }
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (player.isShiftKeyDown()) {
            if (!level.isClientSide()) {
                ItemStack single = stack.copyWithCount(1);
                boolean consumeHeld = !player.isCreative();
                if (consumeHeld) {
                    // Free the hand slot BEFORE tryEquipRelic so any swapped-out relic can return
                    // cleanly into the now-empty hand slot even when the player's inventory is full.
                    stack.shrink(1);
                    if (stack.isEmpty()) {
                        player.setItemInHand(hand, ItemStack.EMPTY);
                    }
                }
                if (getRelicSlotProvider().tryEquipRelic(player, this.preferredSlot, single)) {
                    syncRelicModifiers(player);
                    if (player instanceof net.minecraft.server.level.ServerPlayer sp) {
                        ArcaneServices.get().syncToClient(sp);
                    }
                    player.sendOverlayMessage(
                            Component.translatable("ui.zoltraak_cinematic.relic_slot." + this.preferredSlot)
                                    .withStyle(ChatFormatting.AQUA)
                    );
                    return InteractionResult.SUCCESS;
                }
                if (consumeHeld) {
                    if (player.getItemInHand(hand).isEmpty()) {
                        player.setItemInHand(hand, single);
                    } else {
                        stack.grow(1);
                    }
                }
            }
            return InteractionResult.SUCCESS;
        }
        return super.use(level, player, hand);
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
    }
}
