package com.gugas749.abysscore.platform.services;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

import java.nio.file.Path;
import java.util.function.Function;
import java.util.function.Supplier;

public interface IPlatformHelper {

    /**
     * Gets the name of the current platform
     *
     * @return The name of the current platform.
     */
    String getPlatformName();

    /** The loader's config directory (e.g. .minecraft/config/). */
    Path getConfigDir();

    /**
     * Checks if a mod with the given id is loaded.
     *
     * @param modId The mod to check if it is loaded.
     * @return True if the mod is loaded, false otherwise.
     */
    boolean isModLoaded(String modId);

    /**
     * Check if the game is currently in a development environment.
     *
     * @return True if in a development environment, false otherwise.
     */
    boolean isDevelopmentEnvironment();

    /** Loads the saved data called {@code name}, or creates it with {@code factory}. */
    <T extends SavedData> T getSavedData(ServerLevel level, String name, Supplier<T> factory,
                                         Function<CompoundTag, T> loader);

    /** The registry id of an active effect, or null if it isn't registered. */
    ResourceLocation getEffectId(MobEffectInstance effect);

    /**
     * Gets the name of the environment type as a string.
     *
     * @return The name of the environment type.
     */
    default String getEnvironmentName() {
        return isDevelopmentEnvironment() ? "development" : "production";
    }
}
