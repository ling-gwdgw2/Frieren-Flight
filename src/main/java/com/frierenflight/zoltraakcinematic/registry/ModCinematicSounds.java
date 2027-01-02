// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.registry;

import com.frierenflight.zoltraakcinematic.ZoltraakCinematicMod;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Registers all 25 Zoltraak: Cinematic Edition sound events using MC 26.4 {@link Identifier}.
 */
public final class ModCinematicSounds {

    public static final DeferredRegister<SoundEvent> SOUND_EVENTS =
            DeferredRegister.create(Registries.SOUND_EVENT, ZoltraakCinematicMod.MODID);

    public static final DeferredHolder<SoundEvent, SoundEvent> ZOLTRAAK_FIRE = registerSound("zoltraak_fire");
    public static final DeferredHolder<SoundEvent, SoundEvent> ZOLTRAAK_IMPACT = registerSound("zoltraak_impact");
    public static final DeferredHolder<SoundEvent, SoundEvent> ZOLTRAAK_GREAT_FIRE = registerSound("zoltraak_great_fire");

    // --- Boss Qual (Elder Sage of Corruption) Sound Events ---
    public static final DeferredHolder<SoundEvent, SoundEvent> QUAL_SPAWN = registerSound("qual_spawn");
    public static final DeferredHolder<SoundEvent, SoundEvent> QUAL_AMBIENT = registerSound("qual_ambient");
    public static final DeferredHolder<SoundEvent, SoundEvent> QUAL_HURT = registerSound("qual_hurt");
    public static final DeferredHolder<SoundEvent, SoundEvent> QUAL_DEATH = registerSound("qual_death");
    public static final DeferredHolder<SoundEvent, SoundEvent> QUAL_PHASE_TRANSITION = registerSound("qual_phase_transition");
    public static final DeferredHolder<SoundEvent, SoundEvent> QUAL_CATACLYSMIC_CHARGE = registerSound("qual_cataclysmic_charge");
    public static final DeferredHolder<SoundEvent, SoundEvent> QUAL_TELEPORT = registerSound("qual_teleport");

    // --- Gargantua Singularity Sound Events ---
    public static final DeferredHolder<SoundEvent, SoundEvent> SINGULARITY_CHARGE = registerSound("singularity_charge");
    public static final DeferredHolder<SoundEvent, SoundEvent> SINGULARITY_ACTIVE = registerSound("singularity_active");
    public static final DeferredHolder<SoundEvent, SoundEvent> SINGULARITY_EXPLODE = registerSound("singularity_explode");

    // --- Explosion Magic (Crimson Demon Ultimate) Sound Events ---
    public static final DeferredHolder<SoundEvent, SoundEvent> EXPLOSION_CHARGE = registerSound("explosion_charge");
    public static final DeferredHolder<SoundEvent, SoundEvent> EXPLOSION_LAUNCH = registerSound("explosion_launch");
    public static final DeferredHolder<SoundEvent, SoundEvent> EXPLOSION_PILLAR = registerSound("explosion_pillar");
    public static final DeferredHolder<SoundEvent, SoundEvent> EXPLOSION_DETONATE = registerSound("explosion_detonate");

    // --- Spiegel (Water-Mirror Demon) & Mirror Spell Sound Events ---
    public static final DeferredHolder<SoundEvent, SoundEvent> SPIEGEL_AWAKEN = registerSound("spiegel_awaken");
    public static final DeferredHolder<SoundEvent, SoundEvent> SPIEGEL_SHIELD_DEFLECT = registerSound("spiegel_shield_deflect");
    public static final DeferredHolder<SoundEvent, SoundEvent> SPIEGEL_BLINDSPOT_CHIME = registerSound("spiegel_blindspot_chime");
    public static final DeferredHolder<SoundEvent, SoundEvent> SPIEGEL_CORE_SHATTER = registerSound("spiegel_core_shatter");
    public static final DeferredHolder<SoundEvent, SoundEvent> MIRROR_REFRACTION_CAST = registerSound("mirror_refraction_cast");
    public static final DeferredHolder<SoundEvent, SoundEvent> MIRROR_CLONE_SWAP = registerSound("mirror_clone_swap");

    // --- Ruins of the King's Tomb Vault Gate Sound Events ---
    public static final DeferredHolder<SoundEvent, SoundEvent> KINGS_VAULT_LOCKED = registerSound("kings_vault_locked");
    public static final DeferredHolder<SoundEvent, SoundEvent> KINGS_VAULT_UNSEAL = registerSound("kings_vault_unseal");

    private ModCinematicSounds() {}

    private static DeferredHolder<SoundEvent, SoundEvent> registerSound(String path) {
        return SOUND_EVENTS.register(path, () ->
                SoundEvent.createVariableRangeEvent(Identifier.fromNamespaceAndPath(ZoltraakCinematicMod.MODID, path)));
    }

    public static void register(IEventBus eventBus) {
        SOUND_EVENTS.register(eventBus);
    }
}
