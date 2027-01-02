// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.registry;

import com.frierenflight.zoltraakcinematic.ZoltraakCinematicMod;
import com.frierenflight.zoltraakcinematic.item.ArcaneManaCrystalItem;
import com.frierenflight.zoltraakcinematic.item.BoundSpellScrollItem;
import com.frierenflight.zoltraakcinematic.item.ChronosDilatationWatchItem;
import com.frierenflight.zoltraakcinematic.item.CorruptionCoreItem;
import com.frierenflight.zoltraakcinematic.item.ElderSageGrimoireItem;
import com.frierenflight.zoltraakcinematic.item.FirstClassPrivilegeItem;
import com.frierenflight.zoltraakcinematic.item.FrierenStaffItem;
import com.frierenflight.zoltraakcinematic.item.GargantuaScrollItem;
import com.frierenflight.zoltraakcinematic.item.HornOfCorruptionItem;
import com.frierenflight.zoltraakcinematic.item.KingsTombLocatorItem;
import com.frierenflight.zoltraakcinematic.item.ManaConcealmentPendantItem;
import com.frierenflight.zoltraakcinematic.item.MirrorLotusRingItem;
import com.frierenflight.zoltraakcinematic.item.OrdinaryGrimoireItem;
import com.frierenflight.zoltraakcinematic.item.QualSealingStoneBlockItem;
import com.frierenflight.zoltraakcinematic.item.SingularityShardItem;
import com.frierenflight.zoltraakcinematic.item.SpellScrollItem;
import com.frierenflight.zoltraakcinematic.item.SpiegelPedestalBlockItem;
import com.frierenflight.zoltraakcinematic.item.SpiegelShardItem;
import com.frierenflight.zoltraakcinematic.item.ZoltraakCurioItem;
import net.minecraft.ChatFormatting;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.SpawnEggItem;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.List;

/**
 * Registers all 24 mod items on MC 26.4 / NeoForge 26.4 using {@code DeferredRegister.Items#registerItem}
 * (auto-calling {@code Item.Properties#setId(ResourceKey)}) and MC 26.4 {@code SpawnEggItem(props.spawns(...))}:
 * the 23 v3.2.0 items plus the unified Standalone {@code zoltraak_cinematic:spell_scroll}.
 */
public final class ModCinematicItems {

    public static final DeferredRegister.Items ITEMS =
            DeferredRegister.createItems(ZoltraakCinematicMod.MODID);

    public static final DeferredItem<Item> FRIEREN_STAFF =
            ITEMS.registerItem("frieren_staff", FrierenStaffItem::new);

    public static final DeferredItem<Item> MIRROR_LOTUS_RING =
            ITEMS.registerItem("mirror_lotus_ring", MirrorLotusRingItem::new);

    public static final DeferredItem<Item> MANA_CONCEALMENT_PENDANT =
            ITEMS.registerItem("mana_concealment_pendant", ManaConcealmentPendantItem::new);

    public static final DeferredItem<Item> ORDINARY_GRIMOIRE =
            ITEMS.registerItem("ordinary_grimoire", OrdinaryGrimoireItem::new);

    public static final DeferredItem<Item> QUAL_SPAWN_EGG =
            ITEMS.registerItem("qual_spawn_egg",
                    props -> new SpawnEggItem(props.spawns(ModCinematicEntities.QUAL_BOSS.get())));

    public static final DeferredItem<Item> QUAL_SEALING_STONE =
            ITEMS.registerItem("qual_sealing_stone",
                    props -> new QualSealingStoneBlockItem(ModCinematicBlocks.QUAL_SEALING_STONE.get(), props));

    public static final DeferredItem<Item> ELDER_SAGE_GRIMOIRE =
            ITEMS.registerItem("elder_sage_grimoire", ElderSageGrimoireItem::new);

    public static final DeferredItem<Item> HORN_OF_CORRUPTION =
            ITEMS.registerItem("horn_of_corruption", HornOfCorruptionItem::new);

    public static final DeferredItem<Item> CORRUPTION_CORE =
            ITEMS.registerItem("corruption_core", CorruptionCoreItem::new);

    public static final DeferredItem<Item> GARGANTUA_SCROLL =
            ITEMS.registerItem("gargantua_scroll", GargantuaScrollItem::new);

    public static final DeferredItem<Item> CHRONOS_DILATATION_WATCH =
            ITEMS.registerItem("chronos_dilatation_watch", ChronosDilatationWatchItem::new);

    public static final DeferredItem<Item> ARCANE_MANA_CRYSTAL =
            ITEMS.registerItem("arcane_mana_crystal", ArcaneManaCrystalItem::new);

    public static final DeferredItem<Item> SINGULARITY_SHARD =
            ITEMS.registerItem("singularity_shard", SingularityShardItem::new);

    public static final DeferredItem<Item> SPELL_SCROLL =
            ITEMS.registerItem("spell_scroll", SpellScrollItem::new);

    public static final DeferredItem<Item> CORRUPTED_ZOLTRAAK_SCROLL =
            ITEMS.registerItem("corrupted_zoltraak_scroll", props -> new BoundSpellScrollItem(
                    props,
                    ModCinematicSpells.CORRUPTED_ZOLTRAAK,
                    1,
                    Rarity.EPIC,
                    "item.zoltraak_cinematic.corrupted_zoltraak_scroll.desc",
                    ChatFormatting.LIGHT_PURPLE
            ));

    public static final DeferredItem<Item> CORRUPTED_BARRAGE_SCROLL =
            ITEMS.registerItem("corrupted_barrage_scroll", props -> new BoundSpellScrollItem(
                    props,
                    ModCinematicSpells.CORRUPTED_BARRAGE,
                    1,
                    Rarity.EPIC,
                    "item.zoltraak_cinematic.corrupted_barrage_scroll.desc",
                    ChatFormatting.LIGHT_PURPLE
            ));

    public static final DeferredItem<Item> EXPLOSION_SCROLL =
            ITEMS.registerItem("explosion_scroll", props -> new BoundSpellScrollItem(
                    props,
                    ModCinematicSpells.EXPLOSION,
                    1,
                    Rarity.EPIC,
                    "item.zoltraak_cinematic.explosion_scroll.desc",
                    ChatFormatting.RED
            ));

    public static final DeferredItem<Item> SPIEGEL_PEDESTAL =
            ITEMS.registerItem("spiegel_pedestal",
                    props -> new SpiegelPedestalBlockItem(ModCinematicBlocks.SPIEGEL_PEDESTAL.get(), props));

    public static final DeferredItem<Item> SPIEGEL_SHARD =
            ITEMS.registerItem("spiegel_shard", SpiegelShardItem::new);

    public static final DeferredItem<Item> SPIEGEL_SPAWN_EGG =
            ITEMS.registerItem("spiegel_spawn_egg",
                    props -> new SpawnEggItem(props.spawns(ModCinematicEntities.SPIEGEL_CORE.get())));

    public static final DeferredItem<Item> FIRST_CLASS_PRIVILEGE =
            ITEMS.registerItem("first_class_privilege", FirstClassPrivilegeItem::new);

    public static final DeferredItem<Item> TOMB_WARDED_STONE =
            ITEMS.registerItem("tomb_warded_stone", props -> new BlockItem(
                    ModCinematicBlocks.TOMB_WARDED_STONE.get(),
                    props.useBlockDescriptionPrefix().rarity(Rarity.RARE).fireResistant()));

    public static final DeferredItem<Item> KINGS_VAULT_DOOR =
            ITEMS.registerItem("kings_vault_door", props -> new BlockItem(
                    ModCinematicBlocks.KINGS_VAULT_DOOR.get(),
                    props.useBlockDescriptionPrefix().rarity(Rarity.EPIC).fireResistant()));

    public static final DeferredItem<Item> KINGS_TOMB_LOCATOR =
            ITEMS.registerItem("kings_tomb_locator", KingsTombLocatorItem::new);

    private ModCinematicItems() {}

    /**
     * Returns all 5 Curios-optional relic item instances for periodic standalone modifier syncing.
     */
    public static List<ZoltraakCurioItem> allRelics() {
        return List.of(
                (ZoltraakCurioItem) MIRROR_LOTUS_RING.get(),
                (ZoltraakCurioItem) MANA_CONCEALMENT_PENDANT.get(),
                (ZoltraakCurioItem) CORRUPTION_CORE.get(),
                (ZoltraakCurioItem) CHRONOS_DILATATION_WATCH.get(),
                (ZoltraakCurioItem) FIRST_CLASS_PRIVILEGE.get()
        );
    }

    public static void register(IEventBus eventBus) {
        ITEMS.register(eventBus);
    }
}
