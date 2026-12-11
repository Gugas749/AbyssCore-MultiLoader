package com.gugas749.abysscore.api.voices;

import com.gugas749.abysscore.api.network.AbyssPacketCodec;

// spec null = clear them all
public record VoicePacket(AbyssVoiceSpec spec) {
    public static final AbyssPacketCodec<VoicePacket> CODEC = AbyssPacketCodec.of(
            (buf, pkt) -> {
                buf.writeBoolean(pkt.spec() != null);
                if (pkt.spec() != null) {
                    pkt.spec().write(buf);
                }
            },
            buf -> new VoicePacket(buf.readBoolean() ? AbyssVoiceSpec.read(buf) : null));
}
