package com.gugas749.abysscore.api.weather;

import com.gugas749.abysscore.api.network.AbyssPacketCodec;

/** Server -> client: the weather visuals (clouds, rain/snow). Handled by {@code AbyssWeatherClient.handle}. */
public record WeatherSyncPacket(boolean clouds, boolean precipitation) {

    public static final AbyssPacketCodec<WeatherSyncPacket> CODEC = AbyssPacketCodec.of(
            (buf, pkt) -> { buf.writeBoolean(pkt.clouds()); buf.writeBoolean(pkt.precipitation()); },
            buf -> new WeatherSyncPacket(buf.readBoolean(), buf.readBoolean()));
}
