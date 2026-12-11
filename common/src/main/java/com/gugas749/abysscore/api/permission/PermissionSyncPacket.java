package com.gugas749.abysscore.api.permission;

import com.gugas749.abysscore.api.network.AbyssPacketCodec;

public record PermissionSyncPacket(AbyssPermissionLevel level) {
    public static final AbyssPacketCodec<PermissionSyncPacket> CODEC = AbyssPacketCodec.of(
            (buf, pkt) -> buf.writeEnum(pkt.level()),
            buf -> new PermissionSyncPacket(buf.readEnum(AbyssPermissionLevel.class))
    );
}
