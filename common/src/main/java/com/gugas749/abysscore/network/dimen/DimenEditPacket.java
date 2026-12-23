package com.gugas749.abysscore.network.dimen;

import com.gugas749.abysscore.api.network.AbyssPacketCodec;

public record DimenEditPacket(Action action, String dim, String key, String value) {
    public enum Action {
        OPEN,             // answer with the config screen
        SET_NAME,         // value = display name
        SET_DIFFICULTY,   // value = vanilla name or "world"
        SET_ACCESS,       // value = AbyssPermissionLevel
        SET_TAG,          // key = region tag, value = true / false
        SET_MOBS,         // key = hostile / passive, value = true / false
        SET_RULE,         // key = gamerule, value = new value
        CLEAR_RULE,       // key = gamerule: follow the world again
        SPAWN_HERE,       // where the sender stands (must be inside)
        CLEAR_SPAWN,
        LOAD,
        UNLOAD,
        DELETE
    }

    public static DimenEditPacket of(Action action, String dim) {
        return new DimenEditPacket(action, dim, "", "");
    }

    public static final AbyssPacketCodec<DimenEditPacket> CODEC = AbyssPacketCodec.of(
            (buf, pkt) -> {
                buf.writeEnum(pkt.action());
                buf.writeUtf(pkt.dim());
                buf.writeUtf(pkt.key());
                buf.writeUtf(pkt.value());
            },
            buf -> new DimenEditPacket(buf.readEnum(Action.class), buf.readUtf(), buf.readUtf(), buf.readUtf()));
}
