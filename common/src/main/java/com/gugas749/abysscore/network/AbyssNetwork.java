package com.gugas749.abysscore.network;

import net.minecraft.server.level.ServerPlayer;

/** Short static helpers for sending AbyssCore's own packets. Forward to PacketHandler.CHANNEL. */
public class AbyssNetwork {

    public static void sendToPlayer(ServerPlayer player, Object packet) {
        PacketHandler.CHANNEL.sendToPlayer(player, packet);
    }

    public static void sendToAll(Object packet) {
        PacketHandler.CHANNEL.sendToAll(packet);
    }

    public static void sendToServer(Object packet) {
        PacketHandler.CHANNEL.sendToServer(packet);
    }
}
