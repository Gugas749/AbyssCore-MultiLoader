package com.gugas749.abysscore.api.sky;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.gugas749.abysscore.Constants;
import com.gugas749.abysscore.network.PacketHandler;
import com.gugas749.abysscore.platform.Services;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;

import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/**
 * SERVER. Sky colours. Two layers per player:
 *  - the DIMENSION sky (saved in config/abysscore/abysscore_sky.json, everyone in that dimension sees it);
 *  - a PERSONAL sky (one player, optionally for a time), drawn over the dimension sky - e.g. a ceremony.
 * Plus named presets (saved in the same file; the defaults are written the first time).
 *
 *   AbyssSky.set(player, AbyssSkySpec.tint(0xC0182E, 0.8f), 20 * 120);   // red sky for two minutes
 *   AbyssSky.set(player, AbyssSky.preset("starry_night"), 0);             // until cleared
 *   AbyssSky.clear(player);
 *   AbyssSky.setDimension(Level.OVERWORLD, AbyssSky.preset("blood_moon"));
 */
public final class AbyssSky {

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Path SAVE_PATH = Services.PLATFORM.getConfigDir().resolve("abysscore/abysscore_sky.json");

    private static final Map<String, AbyssSkySpec> PRESETS = new LinkedHashMap<>();
    private static final Map<ResourceLocation, AbyssSkySpec> DIMENSIONS = new LinkedHashMap<>();

    private record Personal(AbyssSkySpec spec, long endTick) {}   // endTick -1 = until cleared

    private static final Map<UUID, Personal> PERSONAL = new HashMap<>();

    private AbyssSky() {}

    // -- Personal sky ---------------------------------------------------------

    /** Shows {@code spec} to this player only, for {@code durationTicks} (<= 0 = until {@link #clear}). */
    public static void set(ServerPlayer player, AbyssSkySpec spec, int durationTicks) {
        if (spec == null) { clear(player); return; }
        long end = durationTicks > 0 ? now(player) + durationTicks : -1;
        PERSONAL.put(player.getUUID(), new Personal(spec, end));
        PacketHandler.CHANNEL.sendToPlayer(player, new SkyPacket(true, spec, Math.max(0, durationTicks)));
    }

    public static void set(Collection<ServerPlayer> players, AbyssSkySpec spec, int durationTicks) {
        for (ServerPlayer p : players) set(p, spec, durationTicks);
    }

    /** Removes the player's personal sky (it fades back to the dimension sky). */
    public static void clear(ServerPlayer player) {
        PERSONAL.remove(player.getUUID());
        PacketHandler.CHANNEL.sendToPlayer(player, new SkyPacket(true, null, 0));
    }

    /** The player's personal sky, or null (expired ones count as none). */
    public static AbyssSkySpec get(ServerPlayer player) {
        Personal p = PERSONAL.get(player.getUUID());
        if (p == null) return null;
        if (p.endTick >= 0 && now(player) >= p.endTick) {
            PERSONAL.remove(player.getUUID());
            return null;
        }
        return p.spec;
    }

    /** What this player sees: their personal sky, else their dimension's sky, else null (vanilla). */
    public static AbyssSkySpec effective(ServerPlayer player) {
        AbyssSkySpec p = get(player);
        return p != null ? p : getDimension(player.level().dimension());
    }

    private static long now(ServerPlayer player) {
        MinecraftServer server = player.getServer();
        return server == null ? 0 : server.getTickCount();
    }

    // -- Dimension sky (saved) ------------------------------------------------

    public static AbyssSkySpec getDimension(ResourceKey<Level> dimension) {
        return DIMENSIONS.get(dimension.location());
    }

    public static AbyssSkySpec getDimension(ResourceLocation dimension) {
        return DIMENSIONS.get(dimension);
    }

    /** Every dimension with its own sky (read-only). */
    public static Map<ResourceLocation, AbyssSkySpec> dimensions() {
        return Collections.unmodifiableMap(DIMENSIONS);
    }

    /** Sets (null = removes) a dimension's sky, saves, and updates everyone in it. */
    public static void setDimension(MinecraftServer server, ResourceLocation dimension, AbyssSkySpec spec) {
        if (spec == null) DIMENSIONS.remove(dimension);
        else DIMENSIONS.put(dimension, spec);
        save();
        if (server == null) return;
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            if (p.level().dimension().location().equals(dimension)) sendWorld(p);
        }
    }

    public static void setDimension(MinecraftServer server, ResourceKey<Level> dimension, AbyssSkySpec spec) {
        setDimension(server, dimension.location(), spec);
    }

    public static void clearDimension(MinecraftServer server, ResourceLocation dimension) {
        setDimension(server, dimension, null);
    }

    // -- Presets (saved) ------------------------------------------------------

    /** The preset called {@code name} (case-insensitive), or null. */
    public static AbyssSkySpec preset(String name) {
        return name == null ? null : PRESETS.get(name.toLowerCase(Locale.ROOT));
    }

    /** All presets in order (read-only). */
    public static Map<String, AbyssSkySpec> presets() {
        return Collections.unmodifiableMap(PRESETS);
    }

    /** Adds or replaces a preset and saves. Names: lowercase letters, digits, '_' and '-'. */
    public static boolean savePreset(String name, AbyssSkySpec spec) {
        String key = name == null ? "" : name.trim().toLowerCase(Locale.ROOT);
        if (!isValidName(key) || spec == null) return false;
        PRESETS.put(key, spec);
        save();
        return true;
    }

    public static boolean deletePreset(String name) {
        boolean removed = PRESETS.remove(name.toLowerCase(Locale.ROOT)) != null;
        if (removed) save();
        return removed;
    }

    public static boolean isValidName(String name) {
        return name != null && name.matches("[a-z0-9_\\-]{1,32}");
    }

    private static void addDefaults() {
        PRESETS.put("blood_moon", new AbyssSkySpec(0xC0182E, AbyssSkySpec.AUTO, AbyssSkySpec.AUTO, 0.85f, true, 0.5f, 0, 60));
        PRESETS.put("void", new AbyssSkySpec(0x9B6BFF, AbyssSkySpec.AUTO, AbyssSkySpec.AUTO, 0.85f, true, 0.3f, 0.3f, 60));
        PRESETS.put("starry_night", new AbyssSkySpec(0x030309, 0x06060F, 0x29263D, 1f, false, 1f, 1f, 60));
        PRESETS.put("inferno", new AbyssSkySpec(0xFF6A1F, AbyssSkySpec.AUTO, AbyssSkySpec.AUTO, 0.8f, true, 0, 0, 60));
        PRESETS.put("radiant", new AbyssSkySpec(0xF6D77A, AbyssSkySpec.AUTO, AbyssSkySpec.AUTO, 0.8f, true, 0, 0, 60));
        PRESETS.put("abyss", new AbyssSkySpec(0x2A0F4F, 0x1A0A30, 0x3A2A5A, 0.95f, true, 0.6f, 0.5f, 60));
        PRESETS.put("aurora", new AbyssSkySpec(0x3FB58A, AbyssSkySpec.AUTO, AbyssSkySpec.AUTO, 0.7f, true, 0.4f, 0.4f, 60));
    }

    // -- Sync (loader hooks) --------------------------------------------------

    /** Login, respawn, dimension change: sends this player both layers. */
    public static void sync(ServerPlayer player) {
        sendWorld(player);
        Personal p = PERSONAL.get(player.getUUID());
        if (p == null || get(player) == null) return;
        int remaining = p.endTick < 0 ? 0 : (int) Math.max(1, p.endTick - now(player));
        PacketHandler.CHANNEL.sendToPlayer(player, new SkyPacket(true, p.spec, remaining));
    }

    private static void sendWorld(ServerPlayer player) {
        PacketHandler.CHANNEL.sendToPlayer(player, new SkyPacket(false, getDimension(player.level().dimension()), 0));
    }

    public static void onLogout(ServerPlayer player) {
        // Keep the personal sky (with its end time) so it comes back on a quick relog; drop finished ones
        get(player);
    }

    // -- Load / save ----------------------------------------------------------

    /**
     * Loader hook: server stopped. Personal skies only live while the server runs: in singleplayer the same game
     * hosts every world, so without this a sky from the last world (or its end tick, measured against the old
     * server's tick counter) would follow the player into the next one. A new world starts with the vanilla sky.
     */
    public static void onServerStopped() {
        PERSONAL.clear();
    }

    public static void load() {
        PRESETS.clear();
        DIMENSIONS.clear();
        if (!Files.exists(SAVE_PATH)) {
            addDefaults();
            save();
            return;
        }
        try (Reader r = Files.newBufferedReader(SAVE_PATH, StandardCharsets.UTF_8)) {
            JsonObject root = GSON.fromJson(r, JsonObject.class);
            if (root == null) return;
            if (root.has("presets")) {
                for (Map.Entry<String, JsonElement> e : root.getAsJsonObject("presets").entrySet()) {
                    try {
                        PRESETS.put(e.getKey().toLowerCase(Locale.ROOT), AbyssSkySpec.fromJson(e.getValue().getAsJsonObject()));
                    } catch (Exception ex) {
                        Constants.LOG.warn("[AbyssCore] Skipping bad sky preset '{}': {}", e.getKey(), ex.getMessage());
                    }
                }
            }
            if (root.has("dimensions")) {
                for (Map.Entry<String, JsonElement> e : root.getAsJsonObject("dimensions").entrySet()) {
                    ResourceLocation id = ResourceLocation.tryParse(e.getKey());
                    if (id == null) continue;
                    try {
                        DIMENSIONS.put(id, AbyssSkySpec.fromJson(e.getValue().getAsJsonObject()));
                    } catch (Exception ex) {
                        Constants.LOG.warn("[AbyssCore] Skipping bad sky for '{}': {}", e.getKey(), ex.getMessage());
                    }
                }
            }
        } catch (Exception e) {
            Constants.LOG.error("[AbyssCore] Could not read {}", SAVE_PATH, e);
        }
    }

    public static void save() {
        JsonObject root = new JsonObject();
        JsonObject presets = new JsonObject();
        PRESETS.forEach((k, v) -> presets.add(k, v.toJson()));
        JsonObject dims = new JsonObject();
        DIMENSIONS.forEach((k, v) -> dims.add(k.toString(), v.toJson()));
        root.add("presets", presets);
        root.add("dimensions", dims);
        try {
            Files.createDirectories(SAVE_PATH.getParent());
            try (Writer w = Files.newBufferedWriter(SAVE_PATH, StandardCharsets.UTF_8)) {
                GSON.toJson(root, w);
            }
        } catch (Exception e) {
            Constants.LOG.error("[AbyssCore] Could not save {}", SAVE_PATH, e);
        }
    }
}
