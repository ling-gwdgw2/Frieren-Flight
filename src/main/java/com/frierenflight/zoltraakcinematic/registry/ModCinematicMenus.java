// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.registry;

import com.frierenflight.zoltraakcinematic.ZoltraakCinematicMod;
import com.frierenflight.zoltraakcinematic.arcane.menu.ArcaneGrimoireMenu;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.inventory.MenuType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Registers server-side menus for the Standalone Arcane Core.
 */
public final class ModCinematicMenus {

    public static final DeferredRegister<MenuType<?>> MENUS =
            DeferredRegister.create(Registries.MENU, ZoltraakCinematicMod.MODID);

    public static final DeferredHolder<MenuType<?>, MenuType<ArcaneGrimoireMenu>> ARCANE_GRIMOIRE_MENU =
            MENUS.register("arcane_grimoire", () -> new MenuType<>(ArcaneGrimoireMenu::new, FeatureFlags.VANILLA_SET));

    private ModCinematicMenus() {}

    public static void register(IEventBus modEventBus) {
        MENUS.register(modEventBus);
    }
}
