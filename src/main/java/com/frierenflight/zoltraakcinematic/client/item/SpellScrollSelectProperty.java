// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.client.item;

import com.frierenflight.zoltraakcinematic.ZoltraakCinematicMod;
import com.frierenflight.zoltraakcinematic.arcane.data.SpellScrollData;
import com.frierenflight.zoltraakcinematic.registry.ModCinematicDataComponents;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import net.minecraft.client.core.registries.ClientRegistries;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.item.properties.select.SelectItemModelProperty;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.registries.RegisterEvent;
import org.jspecify.annotations.Nullable;

/**
 * Data-driven MC 26.4 {@link SelectItemModelProperty} for {@code zoltraak_cinematic:spell_scroll}.
 *
 * <p>Replaces legacy 1.21.1 {@code BakedModelWrapper} / {@code ItemOverrides} scroll dispatching by
 * reading {@link ModCinematicDataComponents#SPELL_SCROLL} ({@link SpellScrollData#spellId()}) so
 * {@code assets/zoltraak_cinematic/items/spell_scroll.json} selects the matching animated spell
 * scroll model for all 12 registered spells, falling back to {@code scroll_ordinary_magic} when
 * absent or unrecognized.</p>
 */
public record SpellScrollSelectProperty() implements SelectItemModelProperty<Identifier> {

    public static final Identifier ID = ZoltraakCinematicMod.id("spell_scroll");

    public static final MapCodec<SpellScrollSelectProperty> MAP_CODEC =
            MapCodec.unit(new SpellScrollSelectProperty());

    public static final SelectItemModelProperty.Type<SpellScrollSelectProperty, Identifier> TYPE =
            SelectItemModelProperty.Type.create(MAP_CODEC, Identifier.CODEC);

    @Override
    @Nullable
    public Identifier get(
            ItemStack stack,
            @Nullable ClientLevel level,
            @Nullable LivingEntity entity,
            int seed,
            ItemDisplayContext displayContext
    ) {
        if (stack == null || stack.isEmpty()) {
            return null;
        }
        SpellScrollData data = stack.get(ModCinematicDataComponents.SPELL_SCROLL.get());
        return data != null ? data.spellId() : null;
    }

    @Override
    public Codec<Identifier> valueCodec() {
        return Identifier.CODEC;
    }

    @Override
    public SelectItemModelProperty.Type<SpellScrollSelectProperty, Identifier> type() {
        return TYPE;
    }

    /**
     * Registers {@link #TYPE} under {@link #ID} ({@code zoltraak_cinematic:spell_scroll}) in
     * {@link ClientRegistries#SELECT_ITEM_MODEL_PROPERTY_TYPE}. Attach to the client mod event bus via
     * {@code modEventBus.addListener(SpellScrollSelectProperty::register)}.
     */
    public static void register(RegisterEvent event) {
        event.register(ClientRegistries.SELECT_ITEM_MODEL_PROPERTY_TYPE, ID, () -> TYPE);
    }
}
