// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.registry;

import com.frierenflight.zoltraakcinematic.arcane.ArcaneRegistries;
import com.frierenflight.zoltraakcinematic.arcane.ArcaneSpell;
import com.frierenflight.zoltraakcinematic.spell.ConvergentZoltraakSpell;
import com.frierenflight.zoltraakcinematic.spell.CorruptedBarrageSpell;
import com.frierenflight.zoltraakcinematic.spell.CorruptedConvergentZoltraakSpell;
import com.frierenflight.zoltraakcinematic.spell.CorruptedZoltraakSpell;
import com.frierenflight.zoltraakcinematic.spell.DefensiveMagicSpell;
import com.frierenflight.zoltraakcinematic.spell.ExplosionSpell;
import com.frierenflight.zoltraakcinematic.spell.FernBarrageSpell;
import com.frierenflight.zoltraakcinematic.spell.FlightMagicSpell;
import com.frierenflight.zoltraakcinematic.spell.GargantuaSpell;
import com.frierenflight.zoltraakcinematic.spell.MirrorCloneSpell;
import com.frierenflight.zoltraakcinematic.spell.MirrorRefractionSpell;
import com.frierenflight.zoltraakcinematic.spell.ZoltraakCinematicSpell;
import net.neoforged.bus.api.IEventBus;

import java.util.List;
import java.util.function.Supplier;

/**
 * Registers all 12 Standalone Arcane Core spells into {@link ArcaneRegistries} (Zero Iron's Spells):
 * <ul>
 *   <li>INSTANT (5): {@code zoltraak}, {@code corrupted_zoltraak}, {@code defense}, {@code flight}, {@code mirror_refraction}</li>
 *   <li>CONTINUOUS (2): {@code zoltraak_barrage}, {@code corrupted_barrage}</li>
 *   <li>LONG (2): {@code gargantua}, {@code explosion}</li>
 *   <li>RECAST (1): {@code mirror_clone}</li>
 *   <li>HOLD_RMB_CONVERGENT (2): {@code convergent_zoltraak}, {@code corrupted_convergent_zoltraak}</li>
 * </ul>
 */
public final class ModCinematicSpells {

    public static final Supplier<ArcaneSpell> ZOLTRAAK = holder(new ZoltraakCinematicSpell());
    public static final Supplier<ArcaneSpell> CORRUPTED_ZOLTRAAK = holder(new CorruptedZoltraakSpell());
    public static final Supplier<ArcaneSpell> CONVERGENT_ZOLTRAAK = holder(new ConvergentZoltraakSpell());
    public static final Supplier<ArcaneSpell> CORRUPTED_CONVERGENT_ZOLTRAAK = holder(new CorruptedConvergentZoltraakSpell());
    public static final Supplier<ArcaneSpell> ZOLTRAAK_BARRAGE = holder(new FernBarrageSpell());
    public static final Supplier<ArcaneSpell> CORRUPTED_BARRAGE = holder(new CorruptedBarrageSpell());
    public static final Supplier<ArcaneSpell> DEFENSE_MAGIC = holder(new DefensiveMagicSpell());
    public static final Supplier<ArcaneSpell> FLIGHT = holder(new FlightMagicSpell());
    public static final Supplier<ArcaneSpell> GARGANTUA = holder(new GargantuaSpell());
    public static final Supplier<ArcaneSpell> EXPLOSION = holder(new ExplosionSpell());
    public static final Supplier<ArcaneSpell> MIRROR_REFRACTION = holder(new MirrorRefractionSpell());
    public static final Supplier<ArcaneSpell> MIRROR_CLONE = holder(new MirrorCloneSpell());

    private static final List<Supplier<ArcaneSpell>> ALL_SPELLS = List.of(
            ZOLTRAAK,
            CORRUPTED_ZOLTRAAK,
            CONVERGENT_ZOLTRAAK,
            CORRUPTED_CONVERGENT_ZOLTRAAK,
            ZOLTRAAK_BARRAGE,
            CORRUPTED_BARRAGE,
            DEFENSE_MAGIC,
            FLIGHT,
            GARGANTUA,
            EXPLOSION,
            MIRROR_REFRACTION,
            MIRROR_CLONE
    );

    private static volatile boolean registered = false;

    private ModCinematicSpells() {}

    private static Supplier<ArcaneSpell> holder(ArcaneSpell spell) {
        return () -> spell;
    }

    public static List<ArcaneSpell> all() {
        return ALL_SPELLS.stream().map(Supplier::get).toList();
    }

    public static synchronized void register(IEventBus eventBus) {
        if (registered) {
            return;
        }
        for (Supplier<ArcaneSpell> supplier : ALL_SPELLS) {
            ArcaneRegistries.registerSpell(supplier.get());
        }
        registered = true;
    }
}
