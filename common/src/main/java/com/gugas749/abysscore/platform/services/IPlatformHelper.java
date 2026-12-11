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
    String getPlatformName();

    /** e.g. .minecraft/config/ */
    Path getConfigDir();

    boolean isModLoaded(String modId);

    boolean isDevelopmentEnvironment();

    /** Loads the saved data called name, or creates it with factory */
    <T extends SavedData> T getSavedData(ServerLevel level, String name, Supplier<T> factory,
                                         Function<CompoundTag, T> loader);

    /** null if the effect isn't registered */
    ResourceLocation getEffectId(MobEffectInstance effect);

    default String getEnvironmentName() {
        return isDevelopmentEnvironment() ? "development" : "production";
    }
}
