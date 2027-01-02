// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.network;

import com.frierenflight.zoltraakcinematic.ZoltraakCinematicMod;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

/**
 * Registers all 6 Zoltraak: Cinematic Edition v4.0 custom network payloads on NeoForge 26.4.
 *
 * <p>S2C payloads ({@link ArcaneStateSyncPayload}, {@link ServerConfigSyncPayload}) use the 2-arg
 * {@code playToClient(Type, StreamCodec)} overload so client handlers live exclusively in
 * {@code RegisterClientPayloadHandlersEvent} (zero dedicated-server dist leaks).</p>
 */
public final class ModCinematicNetworking {

    private ModCinematicNetworking() {}

    public static void register(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar registrar = event.registrar(ZoltraakCinematicMod.MODID).versioned("4");

        // C2S payloads (4)
        registrar.playToServer(
                ArcaneCastActionPayload.TYPE,
                ArcaneCastActionPayload.STREAM_CODEC,
                ArcaneCastActionPayload::handle
        );
        registrar.playToServer(
                DefenseCastPayload.TYPE,
                DefenseCastPayload.STREAM_CODEC,
                DefenseCastPayload::handle
        );
        registrar.playToServer(
                FlightTogglePayload.TYPE,
                FlightTogglePayload.STREAM_CODEC,
                FlightTogglePayload::handle
        );
        registrar.playToServer(
                ZoltraakChargeActionPayload.TYPE,
                ZoltraakChargeActionPayload.STREAM_CODEC,
                ZoltraakChargeActionPayload::handle
        );

        // S2C payloads (2) — 2-arg playToClient avoids referencing client classes on Dedicated Server!
        registrar.playToClient(
                ArcaneStateSyncPayload.TYPE,
                ArcaneStateSyncPayload.STREAM_CODEC
        );
        registrar.playToClient(
                ServerConfigSyncPayload.TYPE,
                ServerConfigSyncPayload.STREAM_CODEC
        );
    }
}
