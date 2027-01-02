// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.registry;

import com.frierenflight.zoltraakcinematic.ZoltraakCinematicMod;
import com.frierenflight.zoltraakcinematic.arcane.logic.ArcaneCoreMath;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.RangedAttribute;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.EntityAttributeModificationEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Registers all 10 Standalone Arcane Core attributes (6 core + 4 school power/resist)
 * and attaches them to {@link EntityType#PLAYER}.
 */
public final class ModCinematicAttributes {

    public static final DeferredRegister<Attribute> ATTRIBUTES =
            DeferredRegister.create(Registries.ATTRIBUTE, ZoltraakCinematicMod.MODID);

    // --- 6 Core Standalone Arcane Attributes ---
    public static final DeferredHolder<Attribute, Attribute> MAX_MANA = ATTRIBUTES.register(
            "max_mana",
            () -> new RangedAttribute("attribute.zoltraak_cinematic.max_mana", ArcaneCoreMath.DEFAULT_MAX_MANA, 0.0D, 1_000_000.0D).setSyncable(true)
    );

    public static final DeferredHolder<Attribute, Attribute> MANA_REGEN = ATTRIBUTES.register(
            "mana_regen",
            () -> new RangedAttribute("attribute.zoltraak_cinematic.mana_regen", 1.0D, 0.0D, 100.0D).setSyncable(true)
    );

    public static final DeferredHolder<Attribute, Attribute> SPELL_POWER = ATTRIBUTES.register(
            "spell_power",
            () -> new RangedAttribute("attribute.zoltraak_cinematic.spell_power", 1.0D, -100.0D, 100.0D).setSyncable(true)
    );

    public static final DeferredHolder<Attribute, Attribute> CAST_TIME_REDUCTION = ATTRIBUTES.register(
            "cast_time_reduction",
            () -> new RangedAttribute("attribute.zoltraak_cinematic.cast_time_reduction", 1.0D, 0.1D, 10.0D).setSyncable(true)
    );

    public static final DeferredHolder<Attribute, Attribute> COOLDOWN_REDUCTION = ATTRIBUTES.register(
            "cooldown_reduction",
            () -> new RangedAttribute("attribute.zoltraak_cinematic.cooldown_reduction", 1.0D, 0.1D, 10.0D).setSyncable(true)
    );

    public static final DeferredHolder<Attribute, Attribute> SPELL_RESIST = ATTRIBUTES.register(
            "spell_resist",
            () -> new RangedAttribute("attribute.zoltraak_cinematic.spell_resist", 1.0D, -100.0D, 100.0D).setSyncable(true)
    );

    // --- 4 Mod School Attributes ---
    public static final DeferredHolder<Attribute, Attribute> ZOLTRAAK_SPELL_POWER = ATTRIBUTES.register(
            "zoltraak_spell_power",
            () -> new RangedAttribute("attribute.zoltraak_cinematic.zoltraak_spell_power", 1.0D, -100.0D, 100.0D).setSyncable(true)
    );

    public static final DeferredHolder<Attribute, Attribute> ZOLTRAAK_MAGIC_RESIST = ATTRIBUTES.register(
            "zoltraak_magic_resist",
            () -> new RangedAttribute("attribute.zoltraak_cinematic.zoltraak_magic_resist", 1.0D, -100.0D, 100.0D).setSyncable(true)
    );

    public static final DeferredHolder<Attribute, Attribute> BLACK_HOLE_SPELL_POWER = ATTRIBUTES.register(
            "black_hole_spell_power",
            () -> new RangedAttribute("attribute.zoltraak_cinematic.black_hole_spell_power", 1.0D, -100.0D, 100.0D).setSyncable(true)
    );

    public static final DeferredHolder<Attribute, Attribute> BLACK_HOLE_MAGIC_RESIST = ATTRIBUTES.register(
            "black_hole_magic_resist",
            () -> new RangedAttribute("attribute.zoltraak_cinematic.black_hole_magic_resist", 1.0D, -100.0D, 100.0D).setSyncable(true)
    );

    private ModCinematicAttributes() {}

    public static void register(IEventBus modEventBus) {
        ATTRIBUTES.register(modEventBus);
        modEventBus.addListener(ModCinematicAttributes::modifyEntityAttributes);
    }

    public static void modifyEntityAttributes(EntityAttributeModificationEvent event) {
        event.add(EntityTypes.PLAYER, MAX_MANA);
        event.add(EntityTypes.PLAYER, MANA_REGEN);
        event.add(EntityTypes.PLAYER, SPELL_POWER);
        event.add(EntityTypes.PLAYER, CAST_TIME_REDUCTION);
        event.add(EntityTypes.PLAYER, COOLDOWN_REDUCTION);
        event.add(EntityTypes.PLAYER, SPELL_RESIST);
        event.add(EntityTypes.PLAYER, ZOLTRAAK_SPELL_POWER);
        event.add(EntityTypes.PLAYER, ZOLTRAAK_MAGIC_RESIST);
        event.add(EntityTypes.PLAYER, BLACK_HOLE_SPELL_POWER);
        event.add(EntityTypes.PLAYER, BLACK_HOLE_MAGIC_RESIST);
    }
}
