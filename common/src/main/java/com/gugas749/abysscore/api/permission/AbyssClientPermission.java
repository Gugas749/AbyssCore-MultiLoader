package com.gugas749.abysscore.api.permission;

import com.gugas749.abysscore.api.network.AbyssPacketContext;

// For the UI only: the server must still check every action
public final class AbyssClientPermission {
    private static AbyssPermissionLevel level = AbyssPermissionLevel.PLAYER;



    private AbyssClientPermission() {
    }

    public static AbyssPermissionLevel get() {
        return level;
    }

    public static boolean has(AbyssPermissionLevel required) {
        return level.isAtLeast(required);
    }

    public static void handle(PermissionSyncPacket packet, AbyssPacketContext ctx) {
        ctx.enqueueWork(() -> level = packet.level());
    }

    /** Loader hook: player logout. Resets to PLAYER */
    public static void onLoggingOut() {
        level = AbyssPermissionLevel.PLAYER;
    }
}
