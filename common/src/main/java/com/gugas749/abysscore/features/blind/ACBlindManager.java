package com.gugas749.abysscore.features.blind;

import com.gugas749.abysscore.network.AbyssNetwork;
import com.gugas749.abysscore.network.blind.BlindSyncPacket;
import net.minecraft.server.level.ServerPlayer;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

public class ACBlindManager {
    // Not cleared on leave, so the blind persists on reconnect
    private static final Set<UUID> blindedPlayers = new HashSet<>();



    public static void blind(ServerPlayer player) {
        blindedPlayers.add(player.getUUID());
        AbyssNetwork.sendToPlayer(player, new BlindSyncPacket(true));
    }

    public static void unblind(ServerPlayer player) {
        blindedPlayers.remove(player.getUUID());
        AbyssNetwork.sendToPlayer(player, new BlindSyncPacket(false));
    }

    public static boolean isBlinded(UUID uuid) {
        return blindedPlayers.contains(uuid);
    }

    /** Re-syncs their blind state */
    public static void onPlayerJoin(ServerPlayer player) {
        AbyssNetwork.sendToPlayer(player,
            new BlindSyncPacket(blindedPlayers.contains(player.getUUID())));
    }
}
