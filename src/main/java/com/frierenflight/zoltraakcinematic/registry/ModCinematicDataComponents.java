// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.registry;

import com.frierenflight.zoltraakcinematic.ZoltraakCinematicMod;
import com.frierenflight.zoltraakcinematic.arcane.data.SpellContainerData;
import com.frierenflight.zoltraakcinematic.arcane.data.SpellScrollData;
import com.mojang.serialization.Codec;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Registers MC 26.4 Item {@link DataComponentType}s powering Standalone Spell Containers,
 * unified Spell Scrolls, and Casting Implements.
 */
public final class ModCinematicDataComponents {

    public static final DeferredRegister.DataComponents DATA_COMPONENTS =
            DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, ZoltraakCinematicMod.MODID);

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<SpellContainerData>> SPELL_CONTAINER =
            DATA_COMPONENTS.registerComponentType(
                    "spell_container",
                    builder -> builder
                            .persistent(SpellContainerData.CODEC)
                            .networkSynchronized(SpellContainerData.STREAM_CODEC)
                            .cacheEncoding()
            );

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<SpellScrollData>> SPELL_SCROLL =
            DATA_COMPONENTS.registerComponentType(
                    "spell_scroll",
                    builder -> builder
                            .persistent(SpellScrollData.CODEC)
                            .networkSynchronized(SpellScrollData.STREAM_CODEC)
                            .cacheEncoding()
            );

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Boolean>> CASTING_IMPLEMENT =
            DATA_COMPONENTS.registerComponentType(
                    "casting_implement",
                    builder -> builder
                            .persistent(Codec.BOOL)
                            .networkSynchronized(ByteBufCodecs.BOOL)
            );

    private ModCinematicDataComponents() {}

    public static void register(IEventBus modEventBus) {
        DATA_COMPONENTS.register(modEventBus);
    }
}
