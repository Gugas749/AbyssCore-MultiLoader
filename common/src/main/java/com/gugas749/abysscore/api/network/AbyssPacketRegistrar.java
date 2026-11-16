package com.gugas749.abysscore.api.network;

import java.util.function.BiConsumer;
import java.util.function.Supplier;

/**
 * Declare every packet of your mod here, once.
 *
 *   r.s2c("my_sync", MySyncPacket.class, MySyncPacket.CODEC, () -> MyClientHandler::handle);
 *   r.c2s("my_click", MyClickPacket.class, MyClickPacket.CODEC, MyServerHandler::handle);
 *
 * ORDER MATTERS on Forge: always add new packets at the END.
 */
public interface AbyssPacketRegistrar {

    /** Server -> client. The handler is a Supplier so it's only resolved on the client. */
    <T> void s2c(String name, Class<T> type, AbyssPacketCodec<T> codec,
                 Supplier<BiConsumer<T, AbyssPacketContext>> clientHandler);

    /** Client -> server. */
    <T> void c2s(String name, Class<T> type, AbyssPacketCodec<T> codec,
                 BiConsumer<T, AbyssPacketContext> serverHandler);
}
