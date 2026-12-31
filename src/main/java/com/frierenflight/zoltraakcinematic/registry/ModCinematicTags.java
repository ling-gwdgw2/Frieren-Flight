// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.registry;

import com.frierenflight.zoltraakcinematic.ZoltraakCinematicMod;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.block.Block;

/**
 * Datapack-driven block and entity type tags for modpack customization (Datapack / KubeJS).
 */
public final class ModCinematicTags {

    private ModCinematicTags() {
    }

    public static final class Blocks {
        public static final TagKey<Block> BEAM_UNBREAKABLE = create("beam_unbreakable");
        public static final TagKey<Block> EXPLOSION_UNBREAKABLE = create("explosion_unbreakable");

        private static TagKey<Block> create(String name) {
            return TagKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath(ZoltraakCinematicMod.MODID, name));
        }

        private Blocks() {
        }
    }

    public static final class EntityTypes {
        public static final TagKey<EntityType<?>> GARGANTUA_IMMUNE = create("gargantua_immune");
        public static final TagKey<EntityType<?>> SPELL_TARGET_BLACKLIST = create("spell_target_blacklist");
        public static final TagKey<EntityType<?>> TIME_DILATION_IMMUNE = create("time_dilation_immune");
        public static final TagKey<EntityType<?>> TIME_DILATION_BOSS = create("time_dilation_boss");

        private static TagKey<EntityType<?>> create(String name) {
            return TagKey.create(Registries.ENTITY_TYPE, ResourceLocation.fromNamespaceAndPath(ZoltraakCinematicMod.MODID, name));
        }

        private EntityTypes() {
        }
    }

    public static final class Structures {
        public static final TagKey<net.minecraft.world.level.levelgen.structure.Structure> KINGS_TOMB =
                TagKey.create(Registries.STRUCTURE, ResourceLocation.fromNamespaceAndPath(ZoltraakCinematicMod.MODID, "kings_tomb"));

        private Structures() {
        }
    }
}
