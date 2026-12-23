package com.gugas749.abysscore.features.bulk;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.reflect.TypeToken;
import com.gugas749.abysscore.Constants;
import com.gugas749.abysscore.platform.Services;
import net.minecraft.commands.CommandSourceStack;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.lang.reflect.Type;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;

public class BulkCommandManager {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Path SAVE_PATH =
        Services.PLATFORM.getConfigDir().resolve("abysscore/abysscore_bulk_commands.json");

    // name -> BulkCommandData
    private static final Map<String, BulkCommandData> commands = new LinkedHashMap<>();



    // Load / Save

    /** False = the file is broken and the bulk commands in memory were kept */
    public static boolean load() {
        try {
            Files.createDirectories(SAVE_PATH.getParent());
        } catch (IOException e) {
            Constants.LOG.error("[AbyssCore] Failed to create config directory: {}", e.getMessage());
        }

        if (!Files.exists(SAVE_PATH)) {
            commands.clear();
            Constants.LOG.info("[AbyssCore] No bulk commands file found, starting fresh.");
            return true;
        }
        Map<String, BulkCommandData> loaded = new LinkedHashMap<>();
        try (Reader reader = Files.newBufferedReader(SAVE_PATH)) {
            Type listType = new TypeToken<List<BulkCommandData>>() {}.getType();
            List<BulkCommandData> list = GSON.fromJson(reader, listType);
            if (list != null) {
                for (BulkCommandData cmd : list) {
                    if (cmd == null || cmd.name == null || cmd.name.isBlank()) {
                        Constants.LOG.warn("[AbyssCore] Skipping a bulk command without a name.");
                        continue;
                    }
                    if (cmd.commands == null) {
                        cmd.commands = new ArrayList<>();
                    }
                    loaded.put(cmd.name.toLowerCase(), cmd);
                }
            }
        } catch (IOException | RuntimeException e) {
            Constants.LOG.error("[AbyssCore] Failed to load bulk commands, keeping the old ones: {}", e.getMessage());
            return false;
        }
        commands.clear();
        commands.putAll(loaded);
        Constants.LOG.info("[AbyssCore] Loaded {} bulk command(s).", commands.size());
        return true;
    }

    public static void save() {
        try (Writer writer = Files.newBufferedWriter(SAVE_PATH)) {
            GSON.toJson(new ArrayList<>(commands.values()), writer);
            Constants.LOG.debug("[AbyssCore] Bulk commands saved.");
        } catch (IOException e) {
            Constants.LOG.error("[AbyssCore] Failed to save bulk commands: {}", e.getMessage());
        }
    }



    // Crud

    public static boolean add(BulkCommandData data) {
        if (commands.containsKey(data.name.toLowerCase())) {
            return false;
        }
        commands.put(data.name.toLowerCase(), data);
        save();
        return true;
    }

    public static boolean remove(String name) {
        boolean removed = commands.remove(name.toLowerCase()) != null;
        if (removed) {
            save();
        }
        return removed;
    }

    public static Optional<BulkCommandData> get(String name) {
        return Optional.ofNullable(commands.get(name.toLowerCase()));
    }

    public static Collection<BulkCommandData> getAll() {
        return Collections.unmodifiableCollection(commands.values());
    }

    public static Set<String> getNames() {
        return Collections.unmodifiableSet(commands.keySet());
    }



    // Execution

    /** Runs one command like typed in chat: a leading "/" is optional and errors are shown to the source */
    public static boolean runCommand(CommandSourceStack source, String command) {
        String cmd = command.trim();
        if (cmd.isEmpty()) {
            return false;
        }
        source.getServer().getCommands().performPrefixedCommand(source, cmd);
        return true;
    }

    /** Runs every sub-command in order; returns how many were run. No permission check */
    public static int runAll(BulkCommandData data, CommandSourceStack source) {
        int ran = 0;
        for (String cmd : data.commands) {
            if (runCommand(source, cmd)) {
                ran++;
            }
        }
        return ran;
    }
}
