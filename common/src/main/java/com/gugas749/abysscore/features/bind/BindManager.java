package com.gugas749.abysscore.features.bind;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.reflect.TypeToken;
import com.gugas749.abysscore.Constants;
import com.gugas749.abysscore.platform.Services;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.lang.reflect.Type;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;

// config/abysscore_binds/<uuid>.json: {"1": "morning_routine", "3": "time set day"}
public class BindManager {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Path BINDS_DIR =
            Services.PLATFORM.getConfigDir().resolve("abysscore_binds");

    // uuid -> (slot -> command or bulk name)
    private static final Map<UUID, Map<String, String>> cache = new HashMap<>();



    // Public API

    /** null = not bound */
    public static String getBinding(UUID uuid, int slot) {
        Map<String, String> binds = getOrLoad(uuid);
        return binds.get(String.valueOf(slot));
    }

    public static void setBinding(UUID uuid, int slot, String value) {
        Map<String, String> binds = getOrLoad(uuid);
        binds.put(String.valueOf(slot), value);
        save(uuid, binds);
    }

    public static void clearBinding(UUID uuid, int slot) {
        Map<String, String> binds = getOrLoad(uuid);
        binds.remove(String.valueOf(slot));
        save(uuid, binds);
    }

    /** Unmodifiable */
    public static Map<String, String> getAllBindings(UUID uuid) {
        return Collections.unmodifiableMap(getOrLoad(uuid));
    }

    /** /abysscore reload: binds are read again from the files the next time they are used */
    public static void clearCache() {
        cache.clear();
    }



    // Internal

    private static Map<String, String> getOrLoad(UUID uuid) {
        return cache.computeIfAbsent(uuid, BindManager::load);
    }

    private static Map<String, String> load(UUID uuid) {
        Path file = playerFile(uuid);
        if (!Files.exists(file)) {
            return new LinkedHashMap<>();
        }

        try (Reader reader = Files.newBufferedReader(file)) {
            Type type = new TypeToken<LinkedHashMap<String, String>>() {}.getType();
            Map<String, String> result = GSON.fromJson(reader, type);
            return result != null ? result : new LinkedHashMap<>();
        } catch (IOException | RuntimeException e) {
            // RuntimeException: hand-edited file with bad JSON
            Constants.LOG.error("[AbyssCore] Failed to load binds for {}: {}", uuid, e.getMessage());
            return new LinkedHashMap<>();
        }
    }

    private static void save(UUID uuid, Map<String, String> binds) {
        try {
            Files.createDirectories(BINDS_DIR);
            try (Writer writer = Files.newBufferedWriter(playerFile(uuid))) {
                GSON.toJson(binds, writer);
            }
        } catch (IOException e) {
            Constants.LOG.error("[AbyssCore] Failed to save binds for {}: {}", uuid, e.getMessage());
        }
    }

    private static Path playerFile(UUID uuid) {
        return BINDS_DIR.resolve(uuid + ".json");
    }
}
