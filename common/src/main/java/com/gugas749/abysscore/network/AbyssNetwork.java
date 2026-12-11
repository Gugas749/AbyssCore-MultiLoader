package com.gugas749.abysscore.network;

import net.minecraft.server.level.ServerPlayer;

public class AbyssNetwork {
    public static void sendToPlayer(ServerPlayer player, Object packet) {
        PacketHandler.CHANNEL.sendToPlayer(player, packet);
    }

    public static void sendToServer(Object packet) {
        PacketHandler.CHANNEL.sendToServer(packet);
    }
}
