package com.gugas749.abysscore.api.weather.client;

import com.gugas749.abysscore.api.network.AbyssPacketContext;
import com.gugas749.abysscore.api.weather.WeatherSyncPacket;

/** CLIENT. The weather visuals the server allows; read by LevelRendererWeatherMixin. */
public final class AbyssWeatherClient {

    private static boolean clouds = true, precipitation = true;

    private AbyssWeatherClient() {}

    public static boolean clouds() { return clouds; }

    public static boolean precipitation() { return precipitation; }

    public static void handle(WeatherSyncPacket packet, AbyssPacketContext ctx) {
        ctx.enqueueWork(() -> {
            clouds = packet.clouds();
            precipitation = packet.precipitation();
        });
    }

    public static void onLoggingOut() {
        clouds = precipitation = true;
    }
}
