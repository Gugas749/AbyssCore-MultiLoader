package com.gugas749.abysscore.api.network;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;

public interface AbyssChannel {
    void sendToPlayer(ServerPlayer player, Object packet);

    void sendToAll(Object packet);

    /** Every player that can see (is tracking) entity - not the entity itself */
    void sendToTracking(Entity entity, Object packet);

    /** Every player tracking entity, AND the entity itself if it's a player */
    void sendToTrackingAndSelf(Entity entity, Object packet);

    /** Client side only */
    void sendToServer(Object packet);
}
