package com.gugas749.abysscore.api.voices;

import com.gugas749.abysscore.api.network.AbyssPacketCodec;

/** Server -> client: show voices ({@code spec}), or clear them all ({@code spec} null). Handled by {@code AbyssVoicesClient}. */
public record VoicePacket(AbyssVoiceSpec spec) {

    public static final AbyssPacketCodec<VoicePacket> CODEC = AbyssPacketCodec.of(
            (buf, pkt) -> {
                buf.writeBoolean(pkt.spec() != null);
                if (pkt.spec() != null) pkt.spec().write(buf);
            },
            buf -> new VoicePacket(buf.readBoolean() ? AbyssVoiceSpec.read(buf) : null));
}
