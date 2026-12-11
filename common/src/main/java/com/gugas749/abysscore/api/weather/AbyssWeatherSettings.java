package com.gugas749.abysscore.api.weather;

import com.google.gson.JsonObject;
import net.minecraft.network.FriendlyByteBuf;

public record AbyssWeatherSettings(boolean clouds, boolean precipitation, boolean rain, boolean thunder, boolean lightning) {
    /** Vanilla behaviour: everything on */
    public static final AbyssWeatherSettings DEFAULT = new AbyssWeatherSettings(true, true, true, true, true);



    public AbyssWeatherSettings withClouds(boolean v) {
        return new AbyssWeatherSettings(v, precipitation, rain, thunder, lightning);
    }

    public AbyssWeatherSettings withPrecipitation(boolean v) {
        return new AbyssWeatherSettings(clouds, v, rain, thunder, lightning);
    }

    public AbyssWeatherSettings withRain(boolean v) {
        return new AbyssWeatherSettings(clouds, precipitation, v, thunder, lightning);
    }

    public AbyssWeatherSettings withThunder(boolean v) {
        return new AbyssWeatherSettings(clouds, precipitation, rain, v, lightning);
    }

    public AbyssWeatherSettings withLightning(boolean v) {
        return new AbyssWeatherSettings(clouds, precipitation, rain, thunder, v);
    }

    public void write(FriendlyByteBuf buf) {
        buf.writeBoolean(clouds);
        buf.writeBoolean(precipitation);
        buf.writeBoolean(rain);
        buf.writeBoolean(thunder);
        buf.writeBoolean(lightning);
    }

    public static AbyssWeatherSettings read(FriendlyByteBuf buf) {
        return new AbyssWeatherSettings(buf.readBoolean(), buf.readBoolean(), buf.readBoolean(),
                buf.readBoolean(), buf.readBoolean());
    }

    public JsonObject toJson() {
        JsonObject o = new JsonObject();
        o.addProperty("clouds", clouds);
        o.addProperty("precipitation", precipitation);
        o.addProperty("rain", rain);
        o.addProperty("thunder", thunder);
        o.addProperty("lightning", lightning);
        return o;
    }

    public static AbyssWeatherSettings fromJson(JsonObject o) {
        return new AbyssWeatherSettings(bool(o, "clouds"), bool(o, "precipitation"), bool(o, "rain"),
                bool(o, "thunder"), bool(o, "lightning"));
    }

    private static boolean bool(JsonObject o, String key) {
        return !o.has(key) || o.get(key).getAsBoolean();
    }
}
