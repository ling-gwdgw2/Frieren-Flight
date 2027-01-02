// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.client.renderer;

import com.frierenflight.zoltraakcinematic.ZoltraakCinematicMod;
import com.mojang.authlib.GameProfile;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.client.resources.SkinManager;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.PlayerModelType;
import net.minecraft.world.entity.player.PlayerSkin;
import org.jspecify.annotations.Nullable;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;

/**
 * MC 26.4 client skin resolver for {@link MirrorHumanoidRenderer}.
 *
 * <p>Resolves skins cleanly using verified MC 26.4 {@link PlayerSkin}, {@link PlayerModelType},
 * {@link ClientPacketListener#getPlayerInfo(UUID)}, {@link SkinManager#createLookup(GameProfile, boolean)},
 * and {@link DefaultPlayerSkin}, plus the anime-faithful {@link #FRIEREN_ECHO_SKIN} texture for Frieren Echo.</p>
 */
public final class MirrorCloneSkinResolver {

    public static final Identifier FRIEREN_ECHO_SKIN =
            ZoltraakCinematicMod.id("textures/entity/frieren_echo.png");

    private static final int MAX_CACHED_LOOKUPS = 128;
    private static final Map<UUID, Supplier<PlayerSkin>> SKIN_LOOKUPS = new ConcurrentHashMap<>();

    public record ResolvedSkin(Identifier texture, boolean slim) {}

    private MirrorCloneSkinResolver() {}

    /** Resolves skin texture and slim/wide arm model flag for either Frieren Echo or a copied player UUID. */
    public static ResolvedSkin resolve(
            boolean frierenEcho,
            @Nullable UUID playerUuid,
            @Nullable String playerName,
            boolean defaultSlim
    ) {
        if (frierenEcho) {
            return new ResolvedSkin(FRIEREN_ECHO_SKIN, true);
        }
        return resolve(playerUuid, playerName, defaultSlim);
    }

    /** Resolves skin texture and slim/wide arm model flag for a copied player UUID. */
    public static ResolvedSkin resolve(@Nullable UUID playerUuid, boolean defaultSlim) {
        return resolve(playerUuid, null, defaultSlim);
    }

    /** Resolves skin texture and slim/wide arm model flag via PlayerInfo -> SkinManager -> DefaultPlayerSkin. */
    public static ResolvedSkin resolve(
            @Nullable UUID playerUuid,
            @Nullable String playerName,
            boolean defaultSlim
    ) {
        if (playerUuid == null) {
            return new ResolvedSkin(DefaultPlayerSkin.getDefaultTexture(), defaultSlim);
        }

        Minecraft mc = Minecraft.getInstance();
        if (mc != null) {
            // 1. Live tab-list PlayerInfo (instant skin texture + exact SLIM/WIDE model type)
            ClientPacketListener conn = mc.getConnection();
            if (conn != null) {
                PlayerInfo info = conn.getPlayerInfo(playerUuid);
                if (info != null) {
                    PlayerSkin skin = info.getSkin();
                    if (skin != null && skin.body() != null && skin.body().texturePath() != null) {
                        return new ResolvedSkin(skin.body().texturePath(), skin.model() == PlayerModelType.SLIM);
                    }
                }
            }

            // 2. Non-blocking SkinManager lookup fallback for disconnected/cross-dimension copied profiles
            SkinManager skinManager = mc.getSkinManager();
            if (skinManager != null) {
                if (SKIN_LOOKUPS.size() >= MAX_CACHED_LOOKUPS && !SKIN_LOOKUPS.containsKey(playerUuid)) {
                    SKIN_LOOKUPS.clear();
                }
                String safeName = (playerName != null && !playerName.isEmpty()) ? playerName : "MirrorClone";
                Supplier<PlayerSkin> lookup = SKIN_LOOKUPS.computeIfAbsent(
                        playerUuid,
                        id -> skinManager.createLookup(new GameProfile(id, safeName), false)
                );
                PlayerSkin resolved = lookup != null ? lookup.get() : null;
                if (resolved != null && resolved.body() != null && resolved.body().texturePath() != null) {
                    boolean isSlim = resolved.model() == PlayerModelType.SLIM
                            || (defaultSlim && resolved.body().texturePath().equals(DefaultPlayerSkin.get(playerUuid).body().texturePath()));
                    return new ResolvedSkin(resolved.body().texturePath(), isSlim);
                }
            }
        }

        // 3. Deterministic DefaultPlayerSkin fallback
        PlayerSkin fallback = DefaultPlayerSkin.get(playerUuid);
        Identifier fallbackTex = (fallback != null && fallback.body() != null && fallback.body().texturePath() != null)
                ? fallback.body().texturePath()
                : DefaultPlayerSkin.getDefaultTexture();
        boolean fallbackSlim = defaultSlim || (fallback != null && fallback.model() == PlayerModelType.SLIM);
        return new ResolvedSkin(fallbackTex, fallbackSlim);
    }

    /** Clears cached SkinManager lookup suppliers on world unload / disconnect. */
    public static void clearCache() {
        SKIN_LOOKUPS.clear();
    }
}
