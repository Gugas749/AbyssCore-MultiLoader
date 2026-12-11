package com.gugas749.abysscore.api.network;

import java.util.function.BiConsumer;
import java.util.function.Supplier;

// Order matters on Forge: always add new packets at the END
public interface AbyssPacketRegistrar {
    /** Server -> client. The handler is a Supplier so it only resolves on the client */
    <T> void s2c(String name, Class<T> type, AbyssPacketCodec<T> codec,
                 Supplier<BiConsumer<T, AbyssPacketContext>> clientHandler);

    /** Client -> server */
    <T> void c2s(String name, Class<T> type, AbyssPacketCodec<T> codec,
                 BiConsumer<T, AbyssPacketContext> serverHandler);
}
