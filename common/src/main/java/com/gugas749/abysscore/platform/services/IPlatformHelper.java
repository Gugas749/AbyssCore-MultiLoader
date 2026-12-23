package com.gugas749.abysscore.platform.services;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

import java.nio.file.Path;
import java.util.function.Function;
import java.util.function.Supplier;

public interface IPlatformHelper {
    String getPlatformName();

    /** e.g. .minecraft/config/ */
    Path getConfigDir();

    boolean isModLoaded(String modId);

    /** Loads the saved data called name, or creates it with factory */
    <T extends SavedData> T getSavedData(ServerLevel level, String name, Supplier<T> factory,
                                         Function<CompoundTag, T> loader);

    /** null if the effect isn't registered */
    ResourceLocation getEffectId(MobEffectInstance effect);

    // Dimensions opened and closed while the server runs

    /** The level was just added to the server: refresh the tick list, fire the load event */
    void onLevelOpened(MinecraftServer server, ServerLevel level);

    /** Fires the unload event, right before the level is closed */
    void onLevelClosing(ServerLevel level);

    /** The level was removed from the server: refresh the tick list */
    void onLevelClosed(MinecraftServer server);
}
