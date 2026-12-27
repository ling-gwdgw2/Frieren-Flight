// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.platform;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

import java.util.List;
import java.util.function.Consumer;

/**
 * Cross-loader handle wrapping a FakePlayer subclass used by the live-server QA harness.
 * Captures server messages and exposes mutable Creative mode without sending client packets.
 */
public record SelfTestPlayerHandle(
        ServerPlayer player,
        List<Component> capturedMessages,
        Consumer<Boolean> setCreativeMode
) {}
