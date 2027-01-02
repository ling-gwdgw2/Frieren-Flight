// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.registry;

import com.frierenflight.zoltraakcinematic.ZoltraakCinematicMod;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.levelgen.structure.Structure;

/**
 * Datapack-driven block, entity type, item, damage type, and structure tags using MC 26.4 {@link Identifier}.
 */
public final class ModCinematicTags {

    /** Convenience alias for {@link Structures#KINGS_TOMB}. */
    public static final TagKey<Structure> KINGS_TOMB_STRUCTURE = Structures.KINGS_TOMB;

    private ModCinematicTags() {}

    public static final class Blocks {
        public static final TagKey<Block> BEAM_UNBREAKABLE = create("beam_unbreakable");
        public static final TagKey<Block> EXPLOSION_UNBREAKABLE = create("explosion_unbreakable");

        private static TagKey<Block> create(String name) {
            return TagKey.create(Registries.BLOCK, Identifier.fromNamespaceAndPath(ZoltraakCinematicMod.MODID, name));
        }

        private Blocks() {}
    }

    public static final class EntityTypes {
        public static final TagKey<EntityType<?>> GARGANTUA_IMMUNE = create("gargantua_immune");
        public static final TagKey<EntityType<?>> SPELL_TARGET_BLACKLIST = create("spell_target_blacklist");
        public static final TagKey<EntityType<?>> TIME_DILATION_IMMUNE = create("time_dilation_immune");
        public static final TagKey<EntityType<?>> TIME_DILATION_BOSS = create("time_dilation_boss");

        private static TagKey<EntityType<?>> create(String name) {
            return TagKey.create(Registries.ENTITY_TYPE, Identifier.fromNamespaceAndPath(ZoltraakCinematicMod.MODID, name));
        }

        private EntityTypes() {}
    }

    public static final class Items {
        public static final TagKey<Item> ORDINARY_MAGIC_FOCUS = create("ordinary_magic_focus");
        public static final TagKey<Item> BLACK_HOLE_FOCUS = create("black_hole_focus");
        public static final TagKey<Item> CRIMSON_FIRE_FOCUS = create("crimson_fire_focus");
        public static final TagKey<Item> RELICS = create("relics");

        private static TagKey<Item> create(String name) {
            return TagKey.create(Registries.ITEM, Identifier.fromNamespaceAndPath(ZoltraakCinematicMod.MODID, name));
        }

        private Items() {}
    }

    public static final class DamageTypes {
        public static final TagKey<DamageType> ZOLTRAAK_MAGIC =
                TagKey.create(Registries.DAMAGE_TYPE, Identifier.fromNamespaceAndPath(ZoltraakCinematicMod.MODID, "zoltraak_magic"));

        private DamageTypes() {}
    }

    public static final class Structures {
        public static final TagKey<Structure> KINGS_TOMB =
                TagKey.create(Registries.STRUCTURE, Identifier.fromNamespaceAndPath(ZoltraakCinematicMod.MODID, "kings_tomb"));

        private Structures() {}
    }
}
