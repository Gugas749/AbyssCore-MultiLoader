package com.gugas749.abysscore.features.dimen;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.gugas749.abysscore.Constants;
import com.gugas749.abysscore.api.permission.AbyssPermissionHandler;
import com.gugas749.abysscore.features.regions.ACBlockProtectionListener;
import com.gugas749.abysscore.platform.Services;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.storage.LevelResource;

import javax.annotation.Nullable;
import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.function.Consumer;
import java.util.regex.Pattern;
import java.util.stream.Stream;

public class ACDimensionManager {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    private static final Path CONFIG_FILE =
        Services.PLATFORM.getConfigDir().resolve("abysscore_dimensions.json");

    // name -> data
    private static final Map<String, ACDimensionData> dimensions = new LinkedHashMap<>();

    private static final Pattern VALID_NAME = Pattern.compile("[a-z0-9_]+");
    private static final String REMOVED_SUFFIX = ".removed";
    /** Time, weather and server settings are shared by every dimension */
    private static final Set<String> WORLD_ONLY_RULES = Set.of("doDaylightCycle", "doWeatherCycle", "spawnRadius",
            "spawnChunkRadius", "maxCommandChainLength", "maxCommandForkCount", "logAdminCommands");

    // Levels to open / close at the end of the tick
    private static final Queue<Runnable> QUEUE = new ArrayDeque<>();

    // Players that staff moved this tick
    private static final Set<UUID> AUTHORIZED = new HashSet<>();

    // Pending remove-confirmations: player UUID -> dimension name, expires after 30s
    private static final Map<UUID, PendingConfirm> pendingConfirms = new HashMap<>();



    private record PendingConfirm(String dimName, long expiresAt) {}



    // Load / Save registry

    /** False = the file is broken and the registry in memory was kept */
    public static boolean load() {
        if (!Files.exists(CONFIG_FILE)) {
            dimensions.clear();
            Constants.LOG.info("[AbyssCore] No dimension registry found, starting fresh.");
            return true;
        }
        Map<String, ACDimensionData> loaded = new LinkedHashMap<>();
        try (Reader reader = Files.newBufferedReader(CONFIG_FILE)) {
            JsonArray array = GSON.fromJson(reader, JsonArray.class);
            if (array != null) {
                for (JsonElement el : array) {
                    ACDimensionData d = ACDimensionData.fromJson(el.getAsJsonObject());
                    loaded.put(d.name, d);
                }
            }
        } catch (IOException | RuntimeException e) {
            Constants.LOG.error("[AbyssCore] Failed to load dimension registry, keeping the old one: {}", e.getMessage());
            return false;
        }
        dimensions.clear();
        dimensions.putAll(loaded);
        Constants.LOG.info("[AbyssCore] Loaded {} managed dimension(s).", dimensions.size());
        return true;
    }

    public static void save() {
        JsonArray array = new JsonArray();
        dimensions.values().forEach(d -> array.add(d.toJson()));
        try (Writer writer = Files.newBufferedWriter(CONFIG_FILE)) {
            GSON.toJson(array, writer);
        } catch (IOException e) {
            Constants.LOG.error("[AbyssCore] Failed to save dimension registry: {}", e.getMessage());
        }
    }



    // Crud

    public static Collection<ACDimensionData> getAll() {
        return Collections.unmodifiableCollection(dimensions.values());
    }

    public static Optional<ACDimensionData> get(String name) {
        return Optional.ofNullable(dimensions.get(name));
    }

    public static boolean exists(String name) {
        return dimensions.containsKey(name);
    }

    /** False = nothing was started. done runs at the end of the tick, with false if it failed */
    public static boolean create(ACDimensionData data, MinecraftServer server, Consumer<Boolean> done) {
        if (!VALID_NAME.matcher(data.name).matches() || dimensions.containsKey(data.name)
                || findLevel(server, data.name) != null) {
            return false;
        }
        try {
            if (Files.exists(removedMarker(server, data.name))) {
                ACDimensionLevels.deleteFiles(server, data.name);   // never start with old chunks
            }
            writeDatapackFiles(data, server);
            Files.deleteIfExists(removedMarker(server, data.name));
        } catch (IOException e) {
            Constants.LOG.error("[AbyssCore] Failed to write datapack for '{}': {}", data.name, e.getMessage());
            return false;
        }
        data.state = ACDimensionData.State.LOADED;
        dimensions.put(data.name, data);
        save();
        QUEUE.add(() -> done.accept(open(data, server)));
        return true;
    }

    /** Saves and closes the dimension; its players go to the overworld. It stays unloaded after a restart */
    public static boolean unload(String name, MinecraftServer server, Consumer<Boolean> done) {
        ACDimensionData data = dimensions.get(name);
        if (data == null || findLevel(server, name) == null) {
            return false;
        }
        QUEUE.add(() -> {
            boolean closed = close(name, server);
            if (closed) {
                data.state = ACDimensionData.State.UNLOADED;
                save();
            }
            done.accept(closed);
        });
        return true;
    }

    public static boolean load(String name, MinecraftServer server, Consumer<Boolean> done) {
        ACDimensionData data = dimensions.get(name);
        if (data == null || findLevel(server, name) != null) {
            return false;
        }
        QUEUE.add(() -> {
            boolean opened = open(data, server);
            if (opened) {
                data.state = ACDimensionData.State.LOADED;
                save();
            }
            done.accept(opened);
        });
        return true;
    }

    public static void startRemoveConfirm(UUID playerUUID, String dimName) {
        pendingConfirms.put(playerUUID, new PendingConfirm(
            dimName, System.currentTimeMillis() + 30_000
        ));
    }

    public static boolean hasPendingConfirm(UUID playerUUID, String dimName) {
        PendingConfirm confirm = pendingConfirms.get(playerUUID);
        if (confirm == null) {
            return false;
        }
        if (!confirm.dimName().equals(dimName)) {
            return false;
        }
        if (System.currentTimeMillis() > confirm.expiresAt()) {
            pendingConfirms.remove(playerUUID);
            return false;
        }
        return true;
    }

    /** Closes the dimension and deletes it with its world data. There is no undo */
    public static boolean delete(String name, MinecraftServer server, Consumer<Boolean> done) {
        ACDimensionData data = dimensions.get(name);
        if (data == null || !VALID_NAME.matcher(name).matches()) {
            return false;
        }
        pendingConfirms.values().removeIf(confirm -> confirm.dimName().equals(name));
        QUEUE.add(() -> {
            if (dimensions.get(name) != data || !close(name, server)) {
                done.accept(false);
                return;
            }
            dimensions.remove(name);
            save();
            try {
                // level.dat remembers datapack dimensions: the marker removes it again on every start
                Files.createDirectories(getDatapackDimPath(server));
                Files.writeString(removedMarker(server, name), "removed");
                Files.deleteIfExists(getDatapackDimPath(server).resolve(name + ".json"));
                Files.deleteIfExists(getDatapackDimPath(server).resolve(name + ".disabled"));
                ACDimensionLevels.deleteFiles(server, name);
                Constants.LOG.info("[AbyssCore] Dimension '{}' deleted.", name);
                done.accept(true);
            } catch (IOException e) {
                Constants.LOG.error("[AbyssCore] Could not delete all files of dimension '{}' (retried on the next start): {}",
                        name, e.toString());
                done.accept(false);
            }
        });
        return true;
    }

    /** Opens the level now. False (and logged) if it can't be created */
    private static boolean open(ACDimensionData data, MinecraftServer server) {
        if (findLevel(server, data.name) != null) {
            return true;
        }
        try {
            Path file = getDatapackDimPath(server).resolve(data.name + ".json");
            if (!Files.exists(file)) {
                writeDatapackFiles(data, server);
            }
            ACDimensionLevels.open(server, data, Files.readString(file));
            Constants.LOG.info("[AbyssCore] Dimension '{}' loaded.", data.name);
            return true;
        } catch (IOException | RuntimeException e) {
            Constants.LOG.error("[AbyssCore] Could not load dimension '{}'", data.name, e);
            return false;
        }
    }

    /** True if the level is not loaded afterwards */
    private static boolean close(String name, MinecraftServer server) {
        ServerLevel level = findLevel(server, name);
        if (level == null) {
            return true;
        }
        for (ServerPlayer player : List.copyOf(level.players())) {
            ACDimensionTeleport.send(player, server.overworld());
            player.sendSystemMessage(Component.translatable("message.abysscore.dimen.ejected", name));
        }
        if (!level.players().isEmpty()) {
            Constants.LOG.error("[AbyssCore] Dimension '{}' not unloaded: a player could not be moved out.", name);
            return false;
        }
        ACDimensionLevels.close(server, level);
        Constants.LOG.info("[AbyssCore] Dimension '{}' unloaded.", name);
        return true;
    }



    // Settings (saved and applied right away)

    /** False = unknown gamerule, wrong value, or a rule that only works for the whole world */
    public static boolean setRule(ACDimensionData data, MinecraftServer server, String rule, String value) {
        Boolean isBool = ruleTypes().get(rule);
        if (isBool == null) {
            return false;
        }
        String allowed = isBool ? "true|false" : "-?\\d{1,9}";
        if (!value.matches(allowed)) {
            return false;
        }
        data.rules.put(rule, value);
        settingsChanged(server);
        return true;
    }

    public static void settingsChanged(MinecraftServer server) {
        save();
        applySettings(server);
    }

    /** Gamerules a dimension can have for itself: id -> true for boolean, false for integer */
    public static Map<String, Boolean> ruleTypes() {
        Map<String, Boolean> types = new TreeMap<>();
        GameRules.visitGameRuleTypes(new GameRules.GameRuleTypeVisitor() {
            @Override
            public void visitBoolean(GameRules.Key<GameRules.BooleanValue> key, GameRules.Type<GameRules.BooleanValue> type) {
                types.put(key.getId(), true);
            }

            @Override
            public void visitInteger(GameRules.Key<GameRules.IntegerValue> key, GameRules.Type<GameRules.IntegerValue> type) {
                types.put(key.getId(), false);
            }
        });
        types.keySet().removeAll(WORLD_ONLY_RULES);
        return types;
    }

    /** Also picks up a reloaded registry file and changed world gamerules */
    private static void applySettings(MinecraftServer server) {
        for (ACDimensionData data : dimensions.values()) {
            ServerLevel level = findLevel(server, data.name);
            if (level != null) {
                ACDimensionLevels.applySettings(server, level, data);
            }
        }
    }

    /** True if the whole dimension has this region tag */
    public static boolean hasTag(ServerLevel level, String tag) {
        ACDimensionData data = getManaged(level.dimension().location());
        if (data == null) {
            return false;
        }
        return switch (tag) {
            case ACBlockProtectionListener.NO_MOBSPAWNING_HOSTILE_TAG -> !data.spawnMobs;
            case ACBlockProtectionListener.NO_MOBSPAWNING_PACIFIC_TAG -> !data.spawnAnimals;
            default -> data.tags.contains(tag);
        };
    }



    // Access

    /** Staff is moving this player: access rules don't apply until the end of the tick */
    public static void authorizeEntry(ServerPlayer player) {
        AUTHORIZED.add(player.getUUID());
    }

    /** Loader hook, before a player changes dimension. True = cancel */
    public static boolean checkEntry(ServerPlayer player, ResourceLocation target) {
        ACDimensionData data = getManaged(target);
        if (data == null || AUTHORIZED.contains(player.getUUID()) || AbyssPermissionHandler.has(player, data.access)) {
            return false;
        }
        player.sendSystemMessage(Component.translatable("message.abysscore.dimen.no_access", data.displayName));
        return true;
    }



    // Loader hooks

    /** End of the tick: levels can't be added or closed while the server is ticking them */
    public static void onServerTick(MinecraftServer server) {
        AUTHORIZED.clear();
        while (!QUEUE.isEmpty()) {
            QUEUE.poll().run();
        }
        if (server.getTickCount() % 20 == 0) {
            applySettings(server);
        }
    }

    public static void onServerStopped() {
        QUEUE.clear();
        AUTHORIZED.clear();
        pendingConfirms.clear();
    }

    /** The registry file is shared by every world: only dimensions with files in THIS world are opened */
    public static void onServerStarted(MinecraftServer server) {
        boolean changed = false;
        for (ACDimensionData data : List.copyOf(dimensions.values())) {
            ServerLevel level = findLevel(server, data.name);
            boolean inThisWorld = level != null || Files.exists(getDatapackDimPath(server).resolve(data.name + ".json"));
            if (!inThisWorld) {
                continue;
            }
            switch (data.state) {
                case PENDING_REMOVE -> {
                    // Written by versions that deleted on restart
                    delete(data.name, server, ok -> {});
                }
                case UNLOADED -> {
                    if (level != null) {
                        close(data.name, server);
                    }
                }
                default -> {
                    if ((level != null || open(data, server)) && data.state != ACDimensionData.State.LOADED) {
                        data.state = ACDimensionData.State.LOADED;
                        changed = true;
                    }
                }
            }
        }
        if (changed) {
            save();
        }
        applySettings(server);
        clearRemoved(server);
    }

    /** Deleted dimensions that vanilla loaded again from level.dat, or whose files were locked */
    private static void clearRemoved(MinecraftServer server) {
        Path folder = getDatapackDimPath(server);
        if (!Files.isDirectory(folder)) {
            return;
        }
        List<String> names;
        try (Stream<Path> files = Files.list(folder)) {
            names = files.map(f -> f.getFileName().toString()).filter(f -> f.endsWith(REMOVED_SUFFIX))
                    .map(f -> f.substring(0, f.length() - REMOVED_SUFFIX.length())).toList();
        } catch (IOException e) {
            Constants.LOG.warn("[AbyssCore] Could not check for deleted dimensions: {}", e.toString());
            return;
        }
        for (String name : names) {
            if (dimensions.containsKey(name) || !VALID_NAME.matcher(name).matches() || !close(name, server)) {
                continue;
            }
            try {
                ACDimensionLevels.deleteFiles(server, name);
            } catch (IOException e) {
                Constants.LOG.warn("[AbyssCore] Could not delete the files of dimension '{}': {}", name, e.toString());
            }
        }
    }



    // Datapack writing

    private static void writeDatapackFiles(ACDimensionData data, MinecraftServer server) throws IOException {
        Path datapackRoot = getDatapackRoot(server);

        Path packMeta = datapackRoot.resolve("pack.mcmeta");
        if (!Files.exists(packMeta)) {
            Files.createDirectories(packMeta.getParent());
            Files.writeString(packMeta, """
                {
                  "pack": {
                    "pack_format": 48,
                    "description": "AbyssCore managed dimensions"
                  }
                }
                """);
        }

        Path dimPath = getDatapackDimPath(server);
        Files.createDirectories(dimPath);
        Path dimFile = dimPath.resolve(data.name + ".json");
        Files.writeString(dimFile, buildDimensionJson(data));

        Constants.LOG.debug("[AbyssCore] Wrote datapack files for dimension '{}'.", data.name);
    }

    private static String buildDimensionJson(ACDimensionData data) {
        return switch (data.style) {
            case VOID -> """
                {
                  "type": "minecraft:overworld",
                  "generator": {
                    "type": "minecraft:flat",
                    "settings": {
                      "biome": "minecraft:the_void",
                      "layers": [],
                      "structure_overrides": [],
                      "features": false,
                      "lakes": false
                    }
                  }
                }
                """;

            case SUPERFLAT -> """
                {
                  "type": "minecraft:overworld",
                  "generator": {
                    "type": "minecraft:flat",
                    "settings": {
                      "biome": "minecraft:plains",
                      "layers": [
                        { "block": "minecraft:bedrock",   "height": 1 },
                        { "block": "minecraft:dirt",      "height": 3 },
                        { "block": "minecraft:grass_block","height": 1 }
                      ],
                      "structure_overrides": ["minecraft:villages"],
                      "features": %s,
                      "lakes": false
                    }
                  }
                }
                """.formatted(data.generateStructures);

            case NORMAL -> """
                {
                  "type": "minecraft:overworld",
                  "generator": {
                    "type": "minecraft:noise",
                    "seed": %d,
                    "settings": "minecraft:overworld",
                    "biome_source": {
                      "type": "minecraft:multi_noise",
                      "preset": "minecraft:overworld"
                    }
                  }
                }
                """.formatted(data.seed);
        };
    }



    // Helpers

    /** The loaded level of an AbyssCore dimension, or null */
    @Nullable
    public static ServerLevel findLevel(MinecraftServer server, String name) {
        return server.getLevel(ACDimensionLevels.key(name));
    }

    /** The data of an AbyssCore dimension, or null for any other */
    @Nullable
    static ACDimensionData getManaged(ResourceLocation id) {
        return id.getNamespace().equals(Constants.MOD_ID) ? dimensions.get(id.getPath()) : null;
    }

    private static Path removedMarker(MinecraftServer server, String name) {
        return getDatapackDimPath(server).resolve(name + REMOVED_SUFFIX);
    }

    private static Path getDatapackRoot(MinecraftServer server) {
        return server.getWorldPath(LevelResource.DATAPACK_DIR)
            .resolve("abysscore_dims");
    }

    private static Path getDatapackDimPath(MinecraftServer server) {
        return getDatapackRoot(server)
            .resolve("data")
            .resolve("abysscore")
            .resolve("dimension");
    }
}
