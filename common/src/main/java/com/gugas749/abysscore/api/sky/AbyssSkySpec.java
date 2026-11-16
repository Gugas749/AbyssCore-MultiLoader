package com.gugas749.abysscore.api.sky;

import com.google.gson.JsonObject;
import net.minecraft.network.FriendlyByteBuf;

import java.util.Locale;

/**
 * How the sky looks: colours (RGB, 0xRRGGBB) and settings. Immutable; change it with the {@code with...} copies.
 * Only drawn in dimensions with a normal sky (the Overworld and dimensions like it).
 *
 * @param sky            sky colour
 * @param fog            horizon / fog colour, or {@link #AUTO} to follow the sky colour
 * @param clouds         cloud colour, or {@link #AUTO} to follow the sky colour
 * @param strength       0..1, how much the colours replace the vanilla ones
 * @param keepBrightness true: the colour follows the vanilla brightness (day stays bright, night dark);
 *                       false: the colour is used as it is at any hour
 * @param stars          0..1, minimum brightness of the vanilla stars (1 = stars even at noon)
 * @param starField      0..1, an extra dense, coloured star field over the sky
 * @param fadeTicks      how long it takes to fade in / out / into another sky
 */
public record AbyssSkySpec(int sky, int fog, int clouds, float strength, boolean keepBrightness,
                           float stars, float starField, int fadeTicks) {

    /** Fog / cloud colour that follows the sky colour. */
    public static final int AUTO = -1;

    public AbyssSkySpec {
        sky &= 0xFFFFFF;
        if (fog != AUTO) fog &= 0xFFFFFF;
        if (clouds != AUTO) clouds &= 0xFFFFFF;
        strength = clamp01(strength);
        stars = clamp01(stars);
        starField = clamp01(starField);
        fadeTicks = Math.max(0, Math.min(fadeTicks, 20 * 60));
    }

    /** A tinted sky that keeps the day/night brightness (like an ascension sky), 2.5 s fade. */
    public static AbyssSkySpec tint(int rgb, float strength) {
        return new AbyssSkySpec(rgb, AUTO, AUTO, strength, true, 0, 0, 50);
    }

    /** A flat sky colour at any hour. */
    public static AbyssSkySpec solid(int sky, int fog, int clouds) {
        return new AbyssSkySpec(sky, fog, clouds, 1, false, 0, 0, 50);
    }

    public AbyssSkySpec withSky(int rgb)            { return new AbyssSkySpec(rgb, fog, clouds, strength, keepBrightness, stars, starField, fadeTicks); }
    public AbyssSkySpec withFog(int rgb)            { return new AbyssSkySpec(sky, rgb, clouds, strength, keepBrightness, stars, starField, fadeTicks); }
    public AbyssSkySpec withClouds(int rgb)         { return new AbyssSkySpec(sky, fog, rgb, strength, keepBrightness, stars, starField, fadeTicks); }
    public AbyssSkySpec withStrength(float v)       { return new AbyssSkySpec(sky, fog, clouds, v, keepBrightness, stars, starField, fadeTicks); }
    public AbyssSkySpec withKeepBrightness(boolean v) { return new AbyssSkySpec(sky, fog, clouds, strength, v, stars, starField, fadeTicks); }
    public AbyssSkySpec withStars(float v)          { return new AbyssSkySpec(sky, fog, clouds, strength, keepBrightness, v, starField, fadeTicks); }
    public AbyssSkySpec withStarField(float v)      { return new AbyssSkySpec(sky, fog, clouds, strength, keepBrightness, stars, v, fadeTicks); }
    public AbyssSkySpec withFadeTicks(int v)        { return new AbyssSkySpec(sky, fog, clouds, strength, keepBrightness, stars, starField, v); }

    private static float clamp01(float v) { return v < 0 ? 0 : v > 1 ? 1 : v; }

    // -- Network --------------------------------------------------------------

    public void write(FriendlyByteBuf buf) {
        buf.writeInt(sky); buf.writeInt(fog); buf.writeInt(clouds);
        buf.writeFloat(strength); buf.writeBoolean(keepBrightness);
        buf.writeFloat(stars); buf.writeFloat(starField);
        buf.writeVarInt(fadeTicks);
    }

    public static AbyssSkySpec read(FriendlyByteBuf buf) {
        return new AbyssSkySpec(buf.readInt(), buf.readInt(), buf.readInt(), buf.readFloat(), buf.readBoolean(),
                buf.readFloat(), buf.readFloat(), buf.readVarInt());
    }

    public static void writeNullable(FriendlyByteBuf buf, AbyssSkySpec spec) {
        buf.writeBoolean(spec != null);
        if (spec != null) spec.write(buf);
    }

    public static AbyssSkySpec readNullable(FriendlyByteBuf buf) {
        return buf.readBoolean() ? read(buf) : null;
    }

    // -- JSON (config/abysscore/abysscore_sky.json) ---------------------------

    public JsonObject toJson() {
        JsonObject o = new JsonObject();
        o.addProperty("sky", hex(sky));
        o.addProperty("fog", fog == AUTO ? "auto" : hex(fog));
        o.addProperty("clouds", clouds == AUTO ? "auto" : hex(clouds));
        o.addProperty("strength", strength);
        o.addProperty("keep_brightness", keepBrightness);
        o.addProperty("stars", stars);
        o.addProperty("star_field", starField);
        o.addProperty("fade_ticks", fadeTicks);
        return o;
    }

    public static AbyssSkySpec fromJson(JsonObject o) {
        return new AbyssSkySpec(
                parseColor(str(o, "sky", "FFFFFF")),
                parseColor(str(o, "fog", "auto")),
                parseColor(str(o, "clouds", "auto")),
                o.has("strength") ? o.get("strength").getAsFloat() : 1f,
                !o.has("keep_brightness") || o.get("keep_brightness").getAsBoolean(),
                o.has("stars") ? o.get("stars").getAsFloat() : 0f,
                o.has("star_field") ? o.get("star_field").getAsFloat() : 0f,
                o.has("fade_ticks") ? o.get("fade_ticks").getAsInt() : 50);
    }

    private static String str(JsonObject o, String key, String def) {
        return o.has(key) ? o.get(key).getAsString() : def;
    }

    /** "RRGGBB", "#RRGGBB", "0xRRGGBB" or "auto" (= {@link #AUTO}). Throws on anything else. */
    public static int parseColor(String s) {
        String t = s.trim().toLowerCase(Locale.ROOT);
        if (t.equals("auto")) return AUTO;
        if (t.startsWith("#")) t = t.substring(1);
        else if (t.startsWith("0x")) t = t.substring(2);
        if (t.length() != 6) throw new NumberFormatException("Not an RRGGBB colour: " + s);
        return Integer.parseInt(t, 16);
    }

    public static String hex(int rgb) {
        return String.format(Locale.ROOT, "%06X", rgb & 0xFFFFFF);
    }
}
