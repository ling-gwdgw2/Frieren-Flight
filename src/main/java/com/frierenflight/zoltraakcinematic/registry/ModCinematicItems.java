// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.registry;

import com.frierenflight.zoltraakcinematic.ZoltraakCinematicMod;
import com.frierenflight.zoltraakcinematic.item.FrierenStaffItem;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.Item;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

public class ModCinematicItems {
    public static final DeferredRegister.Items ITEMS =
            DeferredRegister.createItems(ZoltraakCinematicMod.MODID);

    public static final DeferredItem<Item> FRIEREN_STAFF =
            ITEMS.register("frieren_staff", FrierenStaffItem::new);

    public static final DeferredItem<Item> MIRROR_LOTUS_RING =
            ITEMS.register("mirror_lotus_ring", com.frierenflight.zoltraakcinematic.item.MirrorLotusRingItem::new);

    public static final DeferredItem<Item> MANA_CONCEALMENT_PENDANT =
            ITEMS.register("mana_concealment_pendant", com.frierenflight.zoltraakcinematic.item.ManaConcealmentPendantItem::new);

    public static final DeferredItem<Item> ORDINARY_GRIMOIRE =
            ITEMS.register("ordinary_grimoire", com.frierenflight.zoltraakcinematic.item.OrdinaryGrimoireItem::new);

    public static final DeferredItem<Item> QUAL_SPAWN_EGG =
            ITEMS.register("qual_spawn_egg", () -> new net.neoforged.neoforge.common.DeferredSpawnEggItem(
                    ModCinematicEntities.QUAL_BOSS, 0x1A0926, 0x8A1FB5, new Item.Properties()));

    public static final DeferredItem<Item> QUAL_SEALING_STONE =
            ITEMS.register("qual_sealing_stone", () -> new com.frierenflight.zoltraakcinematic.item.QualSealingStoneBlockItem(
                    ModCinematicBlocks.QUAL_SEALING_STONE.get()));

    public static final DeferredItem<Item> ELDER_SAGE_GRIMOIRE =
            ITEMS.register("elder_sage_grimoire", com.frierenflight.zoltraakcinematic.item.ElderSageGrimoireItem::new);

    public static final DeferredItem<Item> HORN_OF_CORRUPTION =
            ITEMS.register("horn_of_corruption", com.frierenflight.zoltraakcinematic.item.HornOfCorruptionItem::new);

    public static final DeferredItem<Item> CORRUPTION_CORE =
            ITEMS.register("corruption_core", com.frierenflight.zoltraakcinematic.item.CorruptionCoreItem::new);

    public static final DeferredItem<Item> GARGANTUA_SCROLL =
            ITEMS.register("gargantua_scroll", com.frierenflight.zoltraakcinematic.item.GargantuaScrollItem::new);

    public static final DeferredItem<Item> CHRONOS_DILATATION_WATCH =
            ITEMS.register("chronos_dilatation_watch", com.frierenflight.zoltraakcinematic.item.ChronosDilatationWatchItem::new);

    public static final DeferredItem<Item> ARCANE_MANA_CRYSTAL =
            ITEMS.register("arcane_mana_crystal", com.frierenflight.zoltraakcinematic.item.ArcaneManaCrystalItem::new);

    public static final DeferredItem<Item> SINGULARITY_SHARD =
            ITEMS.register("singularity_shard", com.frierenflight.zoltraakcinematic.item.SingularityShardItem::new);

    public static final DeferredItem<Item> CORRUPTED_ZOLTRAAK_SCROLL =
            ITEMS.register("corrupted_zoltraak_scroll", () -> new com.frierenflight.zoltraakcinematic.item.BoundSpellScrollItem(
                    ModCinematicSpells.CORRUPTED_ZOLTRAAK,
                    1,
                    net.minecraft.world.item.Rarity.EPIC,
                    "item.zoltraak_cinematic.corrupted_zoltraak_scroll.desc",
                    net.minecraft.ChatFormatting.LIGHT_PURPLE
            ));

    public static final DeferredItem<Item> CORRUPTED_BARRAGE_SCROLL =
            ITEMS.register("corrupted_barrage_scroll", () -> new com.frierenflight.zoltraakcinematic.item.BoundSpellScrollItem(
                    ModCinematicSpells.CORRUPTED_BARRAGE,
                    1,
                    net.minecraft.world.item.Rarity.EPIC,
                    "item.zoltraak_cinematic.corrupted_barrage_scroll.desc",
                    net.minecraft.ChatFormatting.LIGHT_PURPLE
            ));

    public static final DeferredItem<Item> EXPLOSION_SCROLL =
            ITEMS.register("explosion_scroll", () -> new com.frierenflight.zoltraakcinematic.item.BoundSpellScrollItem(
                    ModCinematicSpells.EXPLOSION,
                    1,
                    net.minecraft.world.item.Rarity.EPIC,
                    "item.zoltraak_cinematic.explosion_scroll.desc",
                    net.minecraft.ChatFormatting.RED
            ));

    public static final DeferredItem<Item> SPIEGEL_PEDESTAL =
            ITEMS.register("spiegel_pedestal", () -> new com.frierenflight.zoltraakcinematic.item.SpiegelPedestalBlockItem(
                    ModCinematicBlocks.SPIEGEL_PEDESTAL.get()));

    public static final DeferredItem<Item> SPIEGEL_SHARD =
            ITEMS.register("spiegel_shard", com.frierenflight.zoltraakcinematic.item.SpiegelShardItem::new);

    public static final DeferredItem<Item> SPIEGEL_SPAWN_EGG =
            ITEMS.register("spiegel_spawn_egg", () -> new net.neoforged.neoforge.common.DeferredSpawnEggItem(
                    ModCinematicEntities.SPIEGEL_CORE, 0x3B1D60, 0xE8BC4A, new Item.Properties()));

    public static final DeferredItem<Item> FIRST_CLASS_PRIVILEGE =
            ITEMS.register("first_class_privilege", com.frierenflight.zoltraakcinematic.item.FirstClassPrivilegeItem::new);

    public static final DeferredItem<Item> TOMB_WARDED_STONE =
            ITEMS.register("tomb_warded_stone", () -> new net.minecraft.world.item.BlockItem(
                    ModCinematicBlocks.TOMB_WARDED_STONE.get(),
                    new Item.Properties().rarity(net.minecraft.world.item.Rarity.RARE).fireResistant()));

    public static final DeferredItem<Item> KINGS_VAULT_DOOR =
            ITEMS.register("kings_vault_door", () -> new net.minecraft.world.item.BlockItem(
                    ModCinematicBlocks.KINGS_VAULT_DOOR.get(),
                    new Item.Properties().rarity(net.minecraft.world.item.Rarity.EPIC).fireResistant()));

    public static final DeferredItem<Item> KINGS_TOMB_LOCATOR =
            ITEMS.register("kings_tomb_locator", com.frierenflight.zoltraakcinematic.item.KingsTombLocatorItem::new);

    public static void register(IEventBus eventBus) {
        ITEMS.register(eventBus);
    }
}
