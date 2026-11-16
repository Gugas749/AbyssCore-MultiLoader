package com.gugas749.abysscore.api.cinematic;

import com.gugas749.abysscore.api.network.AbyssPacketCodec;

/**
 * Server -> client: play a cinematic ({@code cinematic} set) or stop one ({@code stopId}; "" = all).
 * Handled by {@code AbyssCinematicsClient.handle}.
 */
public record CinematicPacket(AbyssCinematic cinematic, String stopId) {

    public static CinematicPacket play(AbyssCinematic c) { return new CinematicPacket(c, ""); }

    public static CinematicPacket stop(String id) { return new CinematicPacket(null, id == null ? "" : id); }

    public static final AbyssPacketCodec<CinematicPacket> CODEC = AbyssPacketCodec.of(
            (buf, pkt) -> {
                buf.writeBoolean(pkt.cinematic() != null);
                if (pkt.cinematic() != null) pkt.cinematic().write(buf);
                else buf.writeUtf(pkt.stopId());
            },
            buf -> buf.readBoolean()
                    ? new CinematicPacket(AbyssCinematic.read(buf), "")
                    : new CinematicPacket(null, buf.readUtf()));
}
