package com.gugas749.abysscore.api.network;

import com.gugas749.abysscore.platform.Services;

import java.util.function.Consumer;

public final class AbyssNetworking {
    private AbyssNetworking() {
    }

    /** version must match on both sides: bump it when packets change */
    public static AbyssChannel createChannel(String modId, String version, Consumer<AbyssPacketRegistrar> register) {
        return createChannel(modId, "main", version, register);
    }

    /** Same, for a mod that needs more than one channel. Packet names must be unique across them */
    public static AbyssChannel createChannel(String modId, String channelName, String version,
                                             Consumer<AbyssPacketRegistrar> register) {
        return Services.NETWORK.createChannel(modId, channelName, version, register);
    }
}
