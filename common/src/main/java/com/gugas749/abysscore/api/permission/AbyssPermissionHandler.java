package com.gugas749.abysscore.api.permission;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.gugas749.abysscore.Constants;
import com.gugas749.abysscore.platform.Services;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;

public class AbyssPermissionHandler {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Path CONFIG_FILE =
            Services.PLATFORM.getConfigDir().resolve("abysscore/abysscore_permissions.json");

    private static final Map<UUID, AbyssPermissionLevel> permissions = new HashMap<>();



    public static void grant(UUID uuid, AbyssPermissionLevel level) {
        permissions.put(uuid, level);
        save();
    }

    public static void revoke(UUID uuid) {
        permissions.put(uuid, AbyssPermissionLevel.PLAYER);
        save();
    }

    public static boolean has(ServerPlayer player, AbyssPermissionLevel required) {
        // OP status is read live, so /op and /deop work without a relog
        if (player.hasPermissions(2)) {
            return true;
        }
        if (required == AbyssPermissionLevel.ADMIN) {
            return false;
        }

        AbyssPermissionLevel level = permissions.getOrDefault(
                player.getUUID(), AbyssPermissionLevel.PLAYER);
        // A stored ADMIN without OP is not trusted (same rule as onPlayerJoin)
        if (level == AbyssPermissionLevel.ADMIN) {
            level = AbyssPermissionLevel.PLAYER;
        }
        return level.isAtLeast(required);
    }

    /** For command .requires(...). Non-player sources count as ADMIN with vanilla permission level 2 */
    public static boolean sourceHas(CommandSourceStack source, AbyssPermissionLevel required) {
        if (source.getEntity() instanceof ServerPlayer player) {
            return has(player, required);
        }
        return source.hasPermission(2);
    }

    /** For packet handlers: checks the level and tells the player if they are missing it */
    public static boolean require(ServerPlayer player, AbyssPermissionLevel required) {
        if (has(player, required)) {
            return true;
        }
        player.sendSystemMessage(Component.translatable(
                "message.abysscore.no_permission", required.name()));
        return false;
    }



    // Load / Save

    public static void load() {
        reload();
    }

    /** Reads the file again. False = the file is broken and the permissions in memory were kept */
    public static boolean reload() {
        try {
            Files.createDirectories(CONFIG_FILE.getParent());
        } catch (IOException e) {
            Constants.LOG.error("[AbyssCore] Failed to create config directory: {}", e.getMessage());
        }

        if (!Files.exists(CONFIG_FILE)) {
            permissions.clear();
            return true;
        }
        Map<UUID, AbyssPermissionLevel> loaded = new HashMap<>();
        try (Reader reader = Files.newBufferedReader(CONFIG_FILE)) {
            var obj = GSON.fromJson(reader, com.google.gson.JsonObject.class);
            if (obj != null) {
                for (var e : obj.entrySet()) {
                    try {
                        loaded.put(UUID.fromString(e.getKey()),
                                AbyssPermissionLevel.valueOf(e.getValue().getAsString().toUpperCase(Locale.ROOT)));
                    } catch (RuntimeException ex) {
                        Constants.LOG.warn("[AbyssCore] Skipping bad permission entry '{}': {}", e.getKey(), ex.getMessage());
                    }
                }
            }
        } catch (IOException | RuntimeException e) {
            Constants.LOG.error("[AbyssCore] Failed to load permissions, keeping the old ones: {}", e.getMessage());
            return false;
        }
        permissions.clear();
        permissions.putAll(loaded);
        Constants.LOG.info("[AbyssCore] Loaded {} permission(s).", permissions.size());
        return true;
    }

    public static void save() {
        var obj = new com.google.gson.JsonObject();
        permissions.forEach((uuid, level) -> obj.addProperty(uuid.toString(), level.name()));
        try (Writer writer = Files.newBufferedWriter(CONFIG_FILE)) {
            GSON.toJson(obj, writer);
        } catch (IOException e) {
            Constants.LOG.error("[AbyssCore] Failed to save permissions: {}", e.getMessage());
        }
    }



    // Init op players

    public static void onPlayerJoin(ServerPlayer player) {
        UUID uuid = player.getUUID();

        if (player.hasPermissions(2)) {
            // OP - grant ADMIN if not already in map
            if (!permissions.containsKey(uuid)) {
                permissions.put(uuid, AbyssPermissionLevel.ADMIN);
                save();
                Constants.LOG.info("[AbyssCore] Auto-granted ADMIN to OP player {}", player.getName().getString());
            }
        } else {
            // Not OP - if they somehow have ADMIN in the map, strip it down to PLAYER
            if (permissions.getOrDefault(uuid, AbyssPermissionLevel.PLAYER) == AbyssPermissionLevel.ADMIN) {
                permissions.put(uuid, AbyssPermissionLevel.PLAYER);
                save();
                Constants.LOG.info("[AbyssCore] Stripped ADMIN from non-OP player {}", player.getName().getString());
            }
        }
    }
}
