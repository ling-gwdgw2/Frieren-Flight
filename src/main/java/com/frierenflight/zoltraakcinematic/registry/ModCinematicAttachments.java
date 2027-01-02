// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.registry;

import com.frierenflight.zoltraakcinematic.ZoltraakCinematicMod;
import com.frierenflight.zoltraakcinematic.arcane.data.ArcanePlayerData;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

/**
 * Registers NeoForge 26.4 entity attachments for Standalone Arcane Core persistence.
 */
public final class ModCinematicAttachments {

    public static final DeferredRegister<AttachmentType<?>> ATTACHMENT_TYPES =
            DeferredRegister.create(NeoForgeRegistries.Keys.ATTACHMENT_TYPES, ZoltraakCinematicMod.MODID);

    public static final DeferredHolder<AttachmentType<?>, AttachmentType<ArcanePlayerData>> ARCANE_PLAYER_DATA =
            ATTACHMENT_TYPES.register(
                    "arcane_player_data",
                    () -> AttachmentType.builder(ArcanePlayerData::new)
                            .serialize(ArcanePlayerData.MAP_CODEC)
                            .copyOnDeath()
                            .build()
            );

    private ModCinematicAttachments() {}

    public static void register(IEventBus modEventBus) {
        ATTACHMENT_TYPES.register(modEventBus);
    }
}
