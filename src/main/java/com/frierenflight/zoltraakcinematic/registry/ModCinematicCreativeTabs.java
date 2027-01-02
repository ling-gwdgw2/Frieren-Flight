// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.registry;

import com.frierenflight.zoltraakcinematic.ZoltraakCinematicMod;
import com.frierenflight.zoltraakcinematic.arcane.ArcaneRegistries;
import com.frierenflight.zoltraakcinematic.arcane.ArcaneSpell;
import com.frierenflight.zoltraakcinematic.item.SpellScrollItem;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Dedicated standalone Creative Mode Tab showcasing all Zoltraak items, blocks, relics,
 * spawn eggs, and all 12 Standalone Arcane Core spell scrolls (zero Iron's Spells dependency).
 */
public final class ModCinematicCreativeTabs {

    public static final DeferredRegister<CreativeModeTab> CREATIVE_TABS =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, ZoltraakCinematicMod.MODID);

    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> ZOLTRAAK_TAB =
            CREATIVE_TABS.register("main", () -> CreativeModeTab.builder()
                    .title(Component.translatable("itemGroup.zoltraak_cinematic.main"))
                    .icon(() -> new ItemStack(ModCinematicItems.FRIEREN_STAFF.get()))
                    .displayItems((params, output) -> {
                        output.accept(ModCinematicItems.FRIEREN_STAFF.get());
                        output.accept(ModCinematicItems.ORDINARY_GRIMOIRE.get());
                        output.accept(ModCinematicItems.ELDER_SAGE_GRIMOIRE.get());
                        output.accept(ModCinematicItems.MIRROR_LOTUS_RING.get());
                        output.accept(ModCinematicItems.MANA_CONCEALMENT_PENDANT.get());
                        output.accept(ModCinematicItems.CORRUPTION_CORE.get());
                        output.accept(ModCinematicItems.CHRONOS_DILATATION_WATCH.get());
                        output.accept(ModCinematicItems.FIRST_CLASS_PRIVILEGE.get());
                        output.accept(ModCinematicItems.ARCANE_MANA_CRYSTAL.get());
                        output.accept(ModCinematicItems.HORN_OF_CORRUPTION.get());
                        output.accept(ModCinematicItems.SINGULARITY_SHARD.get());
                        output.accept(ModCinematicItems.SPIEGEL_SHARD.get());
                        output.accept(ModCinematicItems.KINGS_TOMB_LOCATOR.get());
                        output.accept(ModCinematicItems.QUAL_SEALING_STONE.get());
                        output.accept(ModCinematicItems.SPIEGEL_PEDESTAL.get());
                        output.accept(ModCinematicItems.TOMB_WARDED_STONE.get());
                        output.accept(ModCinematicItems.KINGS_VAULT_DOOR.get());
                        output.accept(ModCinematicItems.QUAL_SPAWN_EGG.get());
                        output.accept(ModCinematicItems.SPIEGEL_SPAWN_EGG.get());

                        // All 12 Standalone Spell Scrolls
                        for (ArcaneSpell spell : ArcaneRegistries.getAllSpells()) {
                            output.accept(SpellScrollItem.createScrollStack(spell, 1, 1));
                        }
                    })
                    .build());

    private ModCinematicCreativeTabs() {}

    public static void register(IEventBus modEventBus) {
        CREATIVE_TABS.register(modEventBus);
    }
}
