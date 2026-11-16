package com.gugas749.abysscore.api.vfx;

import com.gugas749.abysscore.api.network.AbyssPacketCodec;

/** Server -> client: play one 3D effect. Handled by {@code AbyssVfxClient.handle}. */
public record VfxPacket(VfxSpec spec) {

    public static final AbyssPacketCodec<VfxPacket> CODEC =
            AbyssPacketCodec.of((buf, pkt) -> pkt.spec().write(buf), buf -> new VfxPacket(VfxSpec.read(buf)));
}
