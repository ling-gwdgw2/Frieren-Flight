// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.client.renderer;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

/**
 * NeoForge 1.21.1 client skin resolver for {@link MirrorHumanoidRenderer}.
 * Isolated from trunk renderers because MC 1.21.1 uses {@code PlayerSkin} whereas MC 1.20.1 uses
 * {@code getSkinLocation()} / {@code getModelName()}.
 */
public final class MirrorCloneSkinResolver {

    public record ResolvedSkin(ResourceLocation texture, boolean slim) {}

    private MirrorCloneSkinResolver() {}

    public static ResolvedSkin resolve(@Nullable UUID playerUuid, boolean defaultSlim) {
        if (playerUuid == null) {
            return new ResolvedSkin(DefaultPlayerSkin.getDefaultTexture(), defaultSlim);
        }
        Minecraft mc = Minecraft.getInstance();
        ClientPacketListener conn = mc.getConnection();
        if (conn != null) {
            PlayerInfo info = conn.getPlayerInfo(playerUuid);
            if (info != null) {
                PlayerSkin skin = info.getSkin();
                if (skin != null && skin.texture() != null) {
                    return new ResolvedSkin(skin.texture(), skin.model() == PlayerSkin.Model.SLIM);
                }
            }
        }
        PlayerSkin fallback = DefaultPlayerSkin.get(playerUuid);
        return new ResolvedSkin(
                fallback.texture(),
                defaultSlim || fallback.model() == PlayerSkin.Model.SLIM
        );
    }
}
