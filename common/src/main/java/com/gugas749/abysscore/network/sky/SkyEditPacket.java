package com.gugas749.abysscore.network.sky;

import com.gugas749.abysscore.api.network.AbyssPacketCodec;
import com.gugas749.abysscore.api.sky.AbyssSkySpec;

/** Client -> server: a sky panel button. {@code arg} = dimension id, preset name or player name, depending on the action. */
public record SkyEditPacket(Action action, AbyssSkySpec spec, String arg) {

    public enum Action {
        APPLY_SELF, APPLY_ALL, SET_DIMENSION, CLEAR_SELF, CLEAR_ALL, CLEAR_DIMENSION, SAVE_PRESET, DELETE_PRESET, REFRESH,
        /** Opens the sky panel (from another screen, e.g. the AbyssCore menu's Weather tab). */
        OPEN,
        /** Personal sky for one online player; {@code arg} = their name. */
        APPLY_PLAYER, CLEAR_PLAYER
    }

    public static final AbyssPacketCodec<SkyEditPacket> CODEC = AbyssPacketCodec.of(
            (buf, pkt) -> {
                buf.writeEnum(pkt.action());
                AbyssSkySpec.writeNullable(buf, pkt.spec());
                buf.writeUtf(pkt.arg() == null ? "" : pkt.arg());
            },
            buf -> new SkyEditPacket(buf.readEnum(Action.class), AbyssSkySpec.readNullable(buf), buf.readUtf()));
}
