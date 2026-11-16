package com.gugas749.abysscore.api.network;

import net.minecraft.network.FriendlyByteBuf;

import java.util.function.BiConsumer;
import java.util.function.Function;

/** How a packet is written to / read from the network. Argument order matches StreamCodec.of. */
public record AbyssPacketCodec<T>(
        BiConsumer<FriendlyByteBuf, T> encoder,
        Function<FriendlyByteBuf, T> decoder
) {

    public static <T> AbyssPacketCodec<T> of(BiConsumer<FriendlyByteBuf, T> encoder,
                                             Function<FriendlyByteBuf, T> decoder) {
        return new AbyssPacketCodec<>(encoder, decoder);
    }

    /** For packets with no fields: writes nothing, always returns the same instance. */
    public static <T> AbyssPacketCodec<T> unit(T instance) {
        return new AbyssPacketCodec<>((buf, pkt) -> {}, buf -> instance);
    }
}
