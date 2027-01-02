// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.registry;

import com.frierenflight.zoltraakcinematic.ZoltraakCinematicMod;
import com.frierenflight.zoltraakcinematic.arcane.ArcaneDamageResolver;
import com.frierenflight.zoltraakcinematic.arcane.ArcaneRegistries;
import com.frierenflight.zoltraakcinematic.arcane.ArcaneSchool;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.TextColor;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.neoforged.bus.api.IEventBus;

import java.util.function.Supplier;

/**
 * Registers the 3 Standalone Arcane Schools ({@code ordinary_magic}, {@code black_hole}, {@code crimson_fire}).
 */
public final class ModCinematicSchools {

    public static final Identifier ORDINARY_MAGIC_RESOURCE =
            Identifier.fromNamespaceAndPath(ZoltraakCinematicMod.MODID, "ordinary_magic");
    public static final Identifier BLACK_HOLE_RESOURCE =
            Identifier.fromNamespaceAndPath(ZoltraakCinematicMod.MODID, "black_hole");
    public static final Identifier CRIMSON_FIRE_RESOURCE =
            Identifier.fromNamespaceAndPath(ZoltraakCinematicMod.MODID, "crimson_fire");

    public static final TagKey<Item> ORDINARY_MAGIC_FOCUS = ModCinematicTags.Items.ORDINARY_MAGIC_FOCUS;
    public static final TagKey<Item> BLACK_HOLE_FOCUS = ModCinematicTags.Items.BLACK_HOLE_FOCUS;
    public static final TagKey<Item> CRIMSON_FIRE_FOCUS = ModCinematicTags.Items.CRIMSON_FIRE_FOCUS;

    private static final ArcaneSchool ORDINARY_MAGIC_INSTANCE = new ArcaneSchool(
            ORDINARY_MAGIC_RESOURCE,
            ORDINARY_MAGIC_FOCUS,
            Component.translatable("school.zoltraak_cinematic.ordinary_magic")
                    .withStyle(Style.EMPTY.withColor(TextColor.fromRgb(0x00E5FF))),
            0x00E5FF,
            () -> ModCinematicAttributes.ZOLTRAAK_SPELL_POWER,
            () -> ModCinematicAttributes.ZOLTRAAK_MAGIC_RESIST,
            () -> SoundEvents.BEACON_ACTIVATE,
            ArcaneDamageResolver.ZOLTRAAK
    );

    private static final ArcaneSchool BLACK_HOLE_INSTANCE = new ArcaneSchool(
            BLACK_HOLE_RESOURCE,
            BLACK_HOLE_FOCUS,
            Component.translatable("school.zoltraak_cinematic.black_hole")
                    .withStyle(Style.EMPTY.withColor(TextColor.fromRgb(0x8A2BE2))),
            0x8A2BE2,
            () -> ModCinematicAttributes.BLACK_HOLE_SPELL_POWER,
            () -> ModCinematicAttributes.BLACK_HOLE_MAGIC_RESIST,
            ModCinematicSounds.SINGULARITY_ACTIVE,
            ArcaneDamageResolver.GARGANTUA
    );

    private static final ArcaneSchool CRIMSON_FIRE_INSTANCE = new ArcaneSchool(
            CRIMSON_FIRE_RESOURCE,
            CRIMSON_FIRE_FOCUS,
            Component.translatable("school.zoltraak_cinematic.crimson_fire")
                    .withStyle(Style.EMPTY.withColor(TextColor.fromRgb(0xFF4500))),
            0xFF4500,
            () -> ModCinematicAttributes.SPELL_POWER,
            () -> ModCinematicAttributes.SPELL_RESIST,
            ModCinematicSounds.EXPLOSION_CHARGE,
            ArcaneDamageResolver.EXPLOSION
    );

    public static final Supplier<ArcaneSchool> ORDINARY_MAGIC = () -> ORDINARY_MAGIC_INSTANCE;
    public static final Supplier<ArcaneSchool> BLACK_HOLE = () -> BLACK_HOLE_INSTANCE;
    public static final Supplier<ArcaneSchool> CRIMSON_FIRE = () -> CRIMSON_FIRE_INSTANCE;

    static {
        ArcaneRegistries.registerSchool(ORDINARY_MAGIC_INSTANCE);
        ArcaneRegistries.registerSchool(BLACK_HOLE_INSTANCE);
        ArcaneRegistries.registerSchool(CRIMSON_FIRE_INSTANCE);
    }

    private ModCinematicSchools() {}

    public static void register(IEventBus modEventBus) {
        ArcaneRegistries.registerSchool(ORDINARY_MAGIC_INSTANCE);
        ArcaneRegistries.registerSchool(BLACK_HOLE_INSTANCE);
        ArcaneRegistries.registerSchool(CRIMSON_FIRE_INSTANCE);
    }
}
