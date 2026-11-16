package com.gugas749.abysscore.api.weather;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.gugas749.abysscore.Constants;
import com.gugas749.abysscore.network.PacketHandler;
import com.gugas749.abysscore.platform.Services;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.storage.ServerLevelData;

import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * SERVER. Server-wide weather: the rules ({@link AbyssWeatherSettings}, saved in config/abysscore/abysscore_weather.json),
 * the weather right now, and the weather cycle game rule. Staff use the Weather tab of the AbyssCore menu,
 * {@code /abysscore weather panel} or {@code /abysscore weather ...}.
 *
 *   AbyssWeather.set(server, AbyssWeather.settings().withRain(false));   // never rain again
 *   AbyssWeather.setWeather(server, AbyssWeather.Type.THUNDER, 20 * 60); // a storm for one minute
 */
public final class AbyssWeather {

    public enum Type { CLEAR, RAIN, THUNDER }

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Path SAVE_PATH = Services.PLATFORM.getConfigDir().resolve("abysscore/abysscore_weather.json");
    private static final RandomSource RANDOM = RandomSource.create();

    private static AbyssWeatherSettings settings = AbyssWeatherSettings.DEFAULT;

    private AbyssWeather() {}

    // -- Rules ----------------------------------------------------------------

    public static AbyssWeatherSettings settings() { return settings; }

    /** Changes the rules: saves, tells every player (clouds, rain/snow) and applies them to the weather at once. */
    public static void set(MinecraftServer server, AbyssWeatherSettings newSettings) {
        settings = newSettings == null ? AbyssWeatherSettings.DEFAULT : newSettings;
        save();
        if (server == null) return;
        WeatherSyncPacket packet = packet();
        for (ServerPlayer p : server.getPlayerList().getPlayers()) PacketHandler.CHANNEL.sendToPlayer(p, packet);
        enforce(server);
    }

    /** Used by the lightning mixin: false = storms don't strike. */
    public static boolean lightningAllowed() { return settings.lightning(); }

    // -- The weather now ------------------------------------------------------

    /**
     * Sets the weather like /weather. {@code ticks} <= 0 = a vanilla-like random length. The rules still win:
     * with rain off the weather stays clear, with thunder off a storm becomes rain.
     */
    public static void setWeather(MinecraftServer server, Type type, int ticks) {
        ServerLevel level = server.overworld();
        switch (type) {
            case CLEAR:
                level.setWeatherParameters(ticks > 0 ? ticks : RANDOM.nextIntBetweenInclusive(12_000, 180_000), 0, false, false);
                break;
            case RAIN:
                level.setWeatherParameters(0, ticks > 0 ? ticks : RANDOM.nextIntBetweenInclusive(12_000, 24_000), true, false);
                break;
            default:
                level.setWeatherParameters(0, ticks > 0 ? ticks : RANDOM.nextIntBetweenInclusive(3_600, 15_600), true, true);
                break;
        }
        enforce(server);
    }

    /** The weather right now (the Overworld's, which every dimension with weather follows). */
    public static Type current(MinecraftServer server) {
        ServerLevel level = server.overworld();
        if (level.isThundering()) return Type.THUNDER;
        return level.isRaining() ? Type.RAIN : Type.CLEAR;
    }

    /** Ticks until the current weather changes by itself (0 = unknown / the cycle is off). */
    public static int remainingTicks(MinecraftServer server) {
        ServerLevelData data = (ServerLevelData) server.overworld().getLevelData();
        if (data.getClearWeatherTime() > 0) return data.getClearWeatherTime();
        Type t = current(server);
        return t == Type.THUNDER ? Math.min(data.getRainTime(), data.getThunderTime()) : data.getRainTime();
    }

    public static boolean weatherCycle(MinecraftServer server) {
        return server.getGameRules().getBoolean(GameRules.RULE_WEATHER_CYCLE);
    }

    /** The doWeatherCycle game rule: false freezes the current weather. */
    public static void setWeatherCycle(MinecraftServer server, boolean on) {
        server.getGameRules().getRule(GameRules.RULE_WEATHER_CYCLE).set(on, server);
    }

    // -- Loader hooks ---------------------------------------------------------

    /** Server tick: keeps the weather inside the rules (also against /weather and the natural cycle). */
    public static void onServerTick(MinecraftServer server) {
        if (server.getTickCount() % 20 == 0) enforce(server);
    }

    private static void enforce(MinecraftServer server) {
        ServerLevel level = server.overworld();
        if (level == null) return;
        if (!settings.rain() && level.isRaining()) {
            level.setWeatherParameters(RANDOM.nextIntBetweenInclusive(12_000, 180_000), 0, false, false);
        } else if (!settings.thunder() && level.isThundering()) {
            ServerLevelData data = (ServerLevelData) level.getLevelData();
            level.setWeatherParameters(0, Math.max(1, data.getRainTime()), true, false);
        }
    }

    /** Login: this player's weather visuals. */
    public static void sync(ServerPlayer player) {
        PacketHandler.CHANNEL.sendToPlayer(player, packet());
    }

    private static WeatherSyncPacket packet() {
        return new WeatherSyncPacket(settings.clouds(), settings.precipitation());
    }

    // -- Load / save ----------------------------------------------------------

    public static void load() {
        settings = AbyssWeatherSettings.DEFAULT;
        if (!Files.exists(SAVE_PATH)) return;
        try (Reader r = Files.newBufferedReader(SAVE_PATH, StandardCharsets.UTF_8)) {
            JsonObject o = GSON.fromJson(r, JsonObject.class);
            if (o != null) settings = AbyssWeatherSettings.fromJson(o);
        } catch (Exception e) {
            Constants.LOG.error("[AbyssCore] Could not read {}", SAVE_PATH, e);
        }
    }

    public static void save() {
        try {
            Files.createDirectories(SAVE_PATH.getParent());
            try (Writer w = Files.newBufferedWriter(SAVE_PATH, StandardCharsets.UTF_8)) {
                GSON.toJson(settings.toJson(), w);
            }
        } catch (Exception e) {
            Constants.LOG.error("[AbyssCore] Could not save {}", SAVE_PATH, e);
        }
    }
}
