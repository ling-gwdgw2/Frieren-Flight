// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.client.renderer;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

/**
 * Forge 1.20.1 client skin resolver for {@link MirrorHumanoidRenderer}.
 */
public final class MirrorCloneSkinResolver {

    public record ResolvedSkin(ResourceLocation texture, boolean slim) {}

    private MirrorCloneSkinResolver() {}

    public static ResolvedSkin resolve(@Nullable UUID playerUuid, boolean defaultSlim) {
        if (playerUuid == null) {
            return new ResolvedSkin(DefaultPlayerSkin.getDefaultSkin(), defaultSlim);
        }
        Minecraft mc = Minecraft.getInstance();
        ClientPacketListener conn = mc.getConnection();
        if (conn != null) {
            PlayerInfo info = conn.getPlayerInfo(playerUuid);
            if (info != null) {
                ResourceLocation loc = info.getSkinLocation();
                if (loc != null) {
                    boolean slim = "slim".equalsIgnoreCase(info.getModelName());
                    return new ResolvedSkin(loc, slim);
                }
            }
        }
        ResourceLocation fallback = DefaultPlayerSkin.getDefaultSkin(playerUuid);
        boolean slim = defaultSlim || "slim".equalsIgnoreCase(DefaultPlayerSkin.getSkinModelName(playerUuid));
        return new ResolvedSkin(fallback, slim);
    }
}
