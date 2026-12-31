// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.registry;

import com.frierenflight.zoltraakcinematic.ZoltraakCinematicMod;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public class ModCinematicSounds {
    public static final DeferredRegister<SoundEvent> SOUND_EVENTS =
            DeferredRegister.create(Registries.SOUND_EVENT, ZoltraakCinematicMod.MODID);

    public static final DeferredHolder<SoundEvent, SoundEvent> ZOLTRAAK_FIRE =
            SOUND_EVENTS.register("zoltraak_fire", () ->
                    SoundEvent.createVariableRangeEvent(ResourceLocation.fromNamespaceAndPath(ZoltraakCinematicMod.MODID, "zoltraak_fire")));

    public static final DeferredHolder<SoundEvent, SoundEvent> ZOLTRAAK_IMPACT =
            SOUND_EVENTS.register("zoltraak_impact", () ->
                    SoundEvent.createVariableRangeEvent(ResourceLocation.fromNamespaceAndPath(ZoltraakCinematicMod.MODID, "zoltraak_impact")));

    public static final DeferredHolder<SoundEvent, SoundEvent> ZOLTRAAK_GREAT_FIRE =
            SOUND_EVENTS.register("zoltraak_great_fire", () ->
                    SoundEvent.createVariableRangeEvent(ResourceLocation.fromNamespaceAndPath(ZoltraakCinematicMod.MODID, "zoltraak_great_fire")));

    // --- Boss Qual (Elder Sage of Corruption) Sound Events ---
    public static final DeferredHolder<SoundEvent, SoundEvent> QUAL_SPAWN =
            SOUND_EVENTS.register("qual_spawn", () ->
                    SoundEvent.createVariableRangeEvent(ResourceLocation.fromNamespaceAndPath(ZoltraakCinematicMod.MODID, "qual_spawn")));

    public static final DeferredHolder<SoundEvent, SoundEvent> QUAL_AMBIENT =
            SOUND_EVENTS.register("qual_ambient", () ->
                    SoundEvent.createVariableRangeEvent(ResourceLocation.fromNamespaceAndPath(ZoltraakCinematicMod.MODID, "qual_ambient")));

    public static final DeferredHolder<SoundEvent, SoundEvent> QUAL_HURT =
            SOUND_EVENTS.register("qual_hurt", () ->
                    SoundEvent.createVariableRangeEvent(ResourceLocation.fromNamespaceAndPath(ZoltraakCinematicMod.MODID, "qual_hurt")));

    public static final DeferredHolder<SoundEvent, SoundEvent> QUAL_DEATH =
            SOUND_EVENTS.register("qual_death", () ->
                    SoundEvent.createVariableRangeEvent(ResourceLocation.fromNamespaceAndPath(ZoltraakCinematicMod.MODID, "qual_death")));

    public static final DeferredHolder<SoundEvent, SoundEvent> QUAL_PHASE_TRANSITION =
            SOUND_EVENTS.register("qual_phase_transition", () ->
                    SoundEvent.createVariableRangeEvent(ResourceLocation.fromNamespaceAndPath(ZoltraakCinematicMod.MODID, "qual_phase_transition")));

    public static final DeferredHolder<SoundEvent, SoundEvent> QUAL_CATACLYSMIC_CHARGE =
            SOUND_EVENTS.register("qual_cataclysmic_charge", () ->
                    SoundEvent.createVariableRangeEvent(ResourceLocation.fromNamespaceAndPath(ZoltraakCinematicMod.MODID, "qual_cataclysmic_charge")));

    public static final DeferredHolder<SoundEvent, SoundEvent> QUAL_TELEPORT =
            SOUND_EVENTS.register("qual_teleport", () ->
                    SoundEvent.createVariableRangeEvent(ResourceLocation.fromNamespaceAndPath(ZoltraakCinematicMod.MODID, "qual_teleport")));

    // --- Gargantua Singularity Sound Events ---
    public static final DeferredHolder<SoundEvent, SoundEvent> SINGULARITY_CHARGE =
            SOUND_EVENTS.register("singularity_charge", () ->
                    SoundEvent.createVariableRangeEvent(ResourceLocation.fromNamespaceAndPath(ZoltraakCinematicMod.MODID, "singularity_charge")));

    public static final DeferredHolder<SoundEvent, SoundEvent> SINGULARITY_ACTIVE =
            SOUND_EVENTS.register("singularity_active", () ->
                    SoundEvent.createVariableRangeEvent(ResourceLocation.fromNamespaceAndPath(ZoltraakCinematicMod.MODID, "singularity_active")));

    public static final DeferredHolder<SoundEvent, SoundEvent> SINGULARITY_EXPLODE =
            SOUND_EVENTS.register("singularity_explode", () ->
                    SoundEvent.createVariableRangeEvent(ResourceLocation.fromNamespaceAndPath(ZoltraakCinematicMod.MODID, "singularity_explode")));

    // --- Explosion Magic (Crimson Demon Ultimate) Sound Events ---
    public static final DeferredHolder<SoundEvent, SoundEvent> EXPLOSION_CHARGE =
            SOUND_EVENTS.register("explosion_charge", () ->
                    SoundEvent.createVariableRangeEvent(ResourceLocation.fromNamespaceAndPath(ZoltraakCinematicMod.MODID, "explosion_charge")));

    public static final DeferredHolder<SoundEvent, SoundEvent> EXPLOSION_LAUNCH =
            SOUND_EVENTS.register("explosion_launch", () ->
                    SoundEvent.createVariableRangeEvent(ResourceLocation.fromNamespaceAndPath(ZoltraakCinematicMod.MODID, "explosion_launch")));

    public static final DeferredHolder<SoundEvent, SoundEvent> EXPLOSION_PILLAR =
            SOUND_EVENTS.register("explosion_pillar", () ->
                    SoundEvent.createVariableRangeEvent(ResourceLocation.fromNamespaceAndPath(ZoltraakCinematicMod.MODID, "explosion_pillar")));

    public static final DeferredHolder<SoundEvent, SoundEvent> EXPLOSION_DETONATE =
            SOUND_EVENTS.register("explosion_detonate", () ->
                    SoundEvent.createVariableRangeEvent(ResourceLocation.fromNamespaceAndPath(ZoltraakCinematicMod.MODID, "explosion_detonate")));

    // --- Spiegel (Water-Mirror Demon) & Mirror Spell Sound Events ---
    public static final DeferredHolder<SoundEvent, SoundEvent> SPIEGEL_AWAKEN =
            SOUND_EVENTS.register("spiegel_awaken", () ->
                    SoundEvent.createVariableRangeEvent(ResourceLocation.fromNamespaceAndPath(ZoltraakCinematicMod.MODID, "spiegel_awaken")));

    public static final DeferredHolder<SoundEvent, SoundEvent> SPIEGEL_SHIELD_DEFLECT =
            SOUND_EVENTS.register("spiegel_shield_deflect", () ->
                    SoundEvent.createVariableRangeEvent(ResourceLocation.fromNamespaceAndPath(ZoltraakCinematicMod.MODID, "spiegel_shield_deflect")));

    public static final DeferredHolder<SoundEvent, SoundEvent> SPIEGEL_BLINDSPOT_CHIME =
            SOUND_EVENTS.register("spiegel_blindspot_chime", () ->
                    SoundEvent.createVariableRangeEvent(ResourceLocation.fromNamespaceAndPath(ZoltraakCinematicMod.MODID, "spiegel_blindspot_chime")));

    public static final DeferredHolder<SoundEvent, SoundEvent> SPIEGEL_CORE_SHATTER =
            SOUND_EVENTS.register("spiegel_core_shatter", () ->
                    SoundEvent.createVariableRangeEvent(ResourceLocation.fromNamespaceAndPath(ZoltraakCinematicMod.MODID, "spiegel_core_shatter")));

    public static final DeferredHolder<SoundEvent, SoundEvent> MIRROR_REFRACTION_CAST =
            SOUND_EVENTS.register("mirror_refraction_cast", () ->
                    SoundEvent.createVariableRangeEvent(ResourceLocation.fromNamespaceAndPath(ZoltraakCinematicMod.MODID, "mirror_refraction_cast")));

    public static final DeferredHolder<SoundEvent, SoundEvent> MIRROR_CLONE_SWAP =
            SOUND_EVENTS.register("mirror_clone_swap", () ->
                    SoundEvent.createVariableRangeEvent(ResourceLocation.fromNamespaceAndPath(ZoltraakCinematicMod.MODID, "mirror_clone_swap")));

    // --- Ruins of the King's Tomb Vault Gate Sound Events ---
    public static final DeferredHolder<SoundEvent, SoundEvent> KINGS_VAULT_LOCKED =
            SOUND_EVENTS.register("kings_vault_locked", () ->
                    SoundEvent.createVariableRangeEvent(ResourceLocation.fromNamespaceAndPath(ZoltraakCinematicMod.MODID, "kings_vault_locked")));

    public static final DeferredHolder<SoundEvent, SoundEvent> KINGS_VAULT_UNSEAL =
            SOUND_EVENTS.register("kings_vault_unseal", () ->
                    SoundEvent.createVariableRangeEvent(ResourceLocation.fromNamespaceAndPath(ZoltraakCinematicMod.MODID, "kings_vault_unseal")));

    public static void register(IEventBus eventBus) {
        SOUND_EVENTS.register(eventBus);
    }
}
