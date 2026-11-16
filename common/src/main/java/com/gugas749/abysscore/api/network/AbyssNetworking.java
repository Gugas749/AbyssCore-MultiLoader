package com.gugas749.abysscore.api.network;

import com.gugas749.abysscore.platform.Services;

import java.util.function.Consumer;

/**
 * Entry point of the network API.
 *
 *   public static final AbyssChannel CHANNEL =
 *       AbyssNetworking.createChannel("abyssevents", "1", ModPackets::register);
 *
 * Create the channel while your mod is being constructed.
 */
public final class AbyssNetworking {

    private AbyssNetworking() {}

    /**
     * @param modId    your mod id (channel / packet ids use it)
     * @param version  protocol version; client and server must match. Bump it when packets change.
     * @param register declares every packet, see {@link AbyssPacketRegistrar}
     */
    public static AbyssChannel createChannel(String modId, String version, Consumer<AbyssPacketRegistrar> register) {
        return createChannel(modId, "main", version, register);
    }

    /** Same, for a mod that needs more than one channel. Packet names must be unique across them. */
    public static AbyssChannel createChannel(String modId, String channelName, String version,
                                             Consumer<AbyssPacketRegistrar> register) {
        return Services.NETWORK.createChannel(modId, channelName, version, register);
    }
}
