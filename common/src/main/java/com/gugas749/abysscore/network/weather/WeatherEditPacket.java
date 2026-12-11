package com.gugas749.abysscore.network.weather;

import com.gugas749.abysscore.api.network.AbyssPacketCodec;
import com.gugas749.abysscore.api.weather.AbyssWeatherSettings;

// arg = ticks for SET_*, 1 / 0 for SET_CYCLE
public record WeatherEditPacket(Action action, AbyssWeatherSettings settings, int arg) {
    public enum Action {
        REFRESH, SET_SETTINGS, SET_CYCLE, SET_CLEAR, SET_RAIN, SET_THUNDER, RESET
    }

    public static WeatherEditPacket of(Action action, int arg) {
        return new WeatherEditPacket(action, AbyssWeatherSettings.DEFAULT, arg);
    }

    public static final AbyssPacketCodec<WeatherEditPacket> CODEC = AbyssPacketCodec.of(
            (buf, pkt) -> {
                buf.writeEnum(pkt.action());
                pkt.settings().write(buf);
                buf.writeVarInt(pkt.arg());
            },
            buf -> new WeatherEditPacket(buf.readEnum(Action.class), AbyssWeatherSettings.read(buf), buf.readVarInt()));
}
