package com.gugas749.abysscore.features.vanish;

import net.minecraft.server.level.ServerPlayer;

public class ACVanishStateListener {
    public void onPlayerJoin(ServerPlayer player) {
        VanishManager.onJoin(player);
    }

    public void onPlayerLeave(ServerPlayer player) {
        VanishManager.onLeave(player);
        // ACVanishExtras.onPlayerLeave(uuid) is called separately by the loader listeners
    }

    public void onPlayerTick(ServerPlayer player) {
        VanishMessages.reset();   // safety net, see VanishMessages
        VanishManager.onTick(player);
    }

    /** True = cancel the message (BLOCK_CHAT) */
    public boolean onChat(ServerPlayer player) {
        return VanishManager.onChat(player);
    }

    /** Kept for old callers */
    public static boolean isVanished(ServerPlayer player) {
        return VanishManager.isVanished(player);
    }
}
