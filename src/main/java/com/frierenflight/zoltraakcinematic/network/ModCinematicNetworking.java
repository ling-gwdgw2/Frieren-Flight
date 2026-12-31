// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.network;

import com.frierenflight.zoltraakcinematic.ZoltraakCinematicMod;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

public class ModCinematicNetworking {

    @SubscribeEvent
    public static void register(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar registrar = event.registrar(ZoltraakCinematicMod.MODID).versioned("2");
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
        registrar.playToClient(
                ServerConfigSyncPayload.TYPE,
                ServerConfigSyncPayload.STREAM_CODEC,
                ServerConfigSyncPayload::handle
        );
    }
}
