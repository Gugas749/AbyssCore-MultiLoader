package com.gugas749.abysscore;

import com.gugas749.abysscore.api.permission.AbyssPermissionHandler;
import com.gugas749.abysscore.api.sky.AbyssSky;
import com.gugas749.abysscore.api.weather.AbyssWeather;
import com.gugas749.abysscore.features.bind.BindManager;
import com.gugas749.abysscore.features.bulk.BulkCommandManager;
import com.gugas749.abysscore.features.dimen.ACDimensionManager;
import com.gugas749.abysscore.features.title.ACTitleManager;
import com.gugas749.abysscore.features.vanish.VanishManager;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;

public final class AbyssCoreReload {
    /** loaded / failed = the names of the files, e.g. "permissions" */
    public record Result(List<String> loaded, List<String> failed) {}



    private AbyssCoreReload() {
    }

    /** Reads every AbyssCore file again and pushes the changes to online players. A broken file keeps its old data */
    public static Result reloadAll(MinecraftServer server) {
        List<String> loaded = new ArrayList<>();
        List<String> failed = new ArrayList<>();

        // Config + permissions first: vanish visibility depends on both
        step("config", AbysscoreServerConfig::load, loaded, failed);
        step("permissions", AbyssPermissionHandler::reload, loaded, failed);
        step("bulk commands", BulkCommandManager::load, loaded, failed);
        step("titles", ACTitleManager::load, loaded, failed);
        step("dimensions", ACDimensionManager::load, loaded, failed);
        step("sky", AbyssSky::reload, loaded, failed);
        step("weather", AbyssWeather::reload, loaded, failed);
        step("vanish", () -> VanishManager.reload(server), loaded, failed);
        step("binds", () -> {
            BindManager.clearCache();
            return true;
        }, loaded, failed);

        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            AbyssSky.sync(player);
            AbyssWeather.sync(player);
            // Command tree: commands appear / disappear for players whose permission changed
            server.getCommands().sendCommands(player);
        }

        Constants.LOG.info("[AbyssCore] Reload: loaded {}, failed {}.", loaded, failed);
        return new Result(loaded, failed);
    }

    private static void step(String name, BooleanSupplier loader, List<String> loaded, List<String> failed) {
        boolean ok;
        try {
            ok = loader.getAsBoolean();
        } catch (RuntimeException e) {
            Constants.LOG.error("[AbyssCore] Reload of {} failed", name, e);
            ok = false;
        }
        (ok ? loaded : failed).add(name);
    }
}
