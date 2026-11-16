package com.gugas749.abysscore.api.network;

import net.minecraft.world.entity.player.Player;

/** Loader-neutral packet handling context passed to every packet handler. */
public interface AbyssPacketContext {

    /** Schedules work on the main game thread. Always call this inside handlers. */
    void enqueueWork(Runnable runnable);

    /** Sender for C2S, local player for S2C. */
    Player player();
}
