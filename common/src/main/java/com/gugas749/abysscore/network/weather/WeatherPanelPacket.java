package com.gugas749.abysscore.network.weather;

import com.gugas749.abysscore.api.network.AbyssPacketCodec;
import com.gugas749.abysscore.api.weather.AbyssWeatherSettings;

/**
 * Server -> client: what the weather panel shows. {@code open} = open the standalone panel; otherwise it only
 * refreshes an open weather tab. {@code current} = AbyssWeather.Type ordinal.
 */
public record WeatherPanelPacket(boolean open, AbyssWeatherSettings settings, boolean cycle, int current, int remainingTicks) {

    public static final AbyssPacketCodec<WeatherPanelPacket> CODEC = AbyssPacketCodec.of(
            (buf, pkt) -> {
                buf.writeBoolean(pkt.open());
                pkt.settings().write(buf);
                buf.writeBoolean(pkt.cycle());
                buf.writeVarInt(pkt.current());
                buf.writeVarInt(Math.max(0, pkt.remainingTicks()));
            },
            buf -> new WeatherPanelPacket(buf.readBoolean(), AbyssWeatherSettings.read(buf), buf.readBoolean(),
                    buf.readVarInt(), buf.readVarInt()));
}
