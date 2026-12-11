package com.gugas749.abysscore.network.weather;

import com.gugas749.abysscore.api.network.AbyssPacketContext;
import com.gugas749.abysscore.api.permission.AbyssPermissionHandler;
import com.gugas749.abysscore.api.permission.AbyssPermissionLevel;
import com.gugas749.abysscore.api.weather.AbyssWeather;
import com.gugas749.abysscore.api.weather.AbyssWeatherSettings;
import com.gugas749.abysscore.network.AbyssNetwork;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

public final class WeatherPanelHandlers {
    private WeatherPanelHandlers() {
    }

    public static void open(ServerPlayer player) {
        AbyssNetwork.sendToPlayer(player, data(player.getServer(), true));
    }

    private static WeatherPanelPacket data(MinecraftServer server, boolean open) {
        return new WeatherPanelPacket(open, AbyssWeather.settings(), AbyssWeather.weatherCycle(server),
                AbyssWeather.current(server).ordinal(), AbyssWeather.remainingTicks(server));
    }

    public static void handleEdit(WeatherEditPacket pkt, AbyssPacketContext ctx) {
        ctx.enqueueWork(() -> {
            if (!(ctx.player() instanceof ServerPlayer player)) {
                return;
            }
            if (!AbyssPermissionHandler.require(player, AbyssPermissionLevel.ADMIN)) {
                return;
            }
            MinecraftServer server = player.getServer();
            if (server == null) {
                return;
            }
            switch (pkt.action()) {
                case SET_SETTINGS:
                    AbyssWeather.set(server, pkt.settings());
                    break;
                case SET_CYCLE:
                    AbyssWeather.setWeatherCycle(server, pkt.arg() != 0);
                    break;
                case SET_CLEAR:
                    AbyssWeather.setWeather(server, AbyssWeather.Type.CLEAR, pkt.arg());
                    break;
                case SET_RAIN:
                    AbyssWeather.setWeather(server, AbyssWeather.Type.RAIN, pkt.arg());
                    break;
                case SET_THUNDER:
                    AbyssWeather.setWeather(server, AbyssWeather.Type.THUNDER, pkt.arg());
                    break;
                case RESET:
                    AbyssWeather.set(server, AbyssWeatherSettings.DEFAULT);
                    AbyssWeather.setWeatherCycle(server, true);
                    break;
                default: break;
            }
            AbyssNetwork.sendToPlayer(player, data(server, false));
        });
    }
}
