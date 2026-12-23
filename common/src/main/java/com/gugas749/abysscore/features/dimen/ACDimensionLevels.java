package com.gugas749.abysscore.features.dimen;

import com.google.gson.JsonParser;
import com.gugas749.abysscore.Constants;
import com.gugas749.abysscore.mixin.LevelDataAccessor;
import com.gugas749.abysscore.mixin.MinecraftServerAccessor;
import com.gugas749.abysscore.mixin.ServerLevelDataAccessor;
import com.gugas749.abysscore.platform.Services;
import com.mojang.serialization.JsonOps;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.protocol.game.ClientboundChangeDifficultyPacket;
import net.minecraft.resources.RegistryOps;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerChunkCache;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.progress.ChunkProgressListener;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.BiomeManager;
import net.minecraft.world.level.border.BorderChangeListener;
import net.minecraft.world.level.dimension.LevelStem;
import net.minecraft.world.level.storage.LevelResource;

import java.io.IOException;
import java.lang.reflect.Proxy;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.locks.LockSupport;
import java.util.stream.Stream;

final class ACDimensionLevels {
    private static final long CLOSE_TIMEOUT_NANOS = TimeUnit.SECONDS.toNanos(15);

    // Nobody watches the loading progress. A proxy, because ChunkStatus is in another package on 1.20.1
    private static final ChunkProgressListener NO_PROGRESS = (ChunkProgressListener) Proxy.newProxyInstance(
            ChunkProgressListener.class.getClassLoader(), new Class<?>[] {ChunkProgressListener.class},
            (proxy, method, args) -> null);



    private ACDimensionLevels() {
    }

    static ResourceKey<Level> key(String name) {
        return ResourceKey.create(Registries.DIMENSION, Constants.id(Constants.MOD_ID, name));
    }

    /** Same steps as MinecraftServer.createLevels. Only between ticks */
    static void open(MinecraftServer server, ACDimensionData data, String stemJson) {
        LevelStem stem = LevelStem.CODEC
                .parse(RegistryOps.create(JsonOps.INSTANCE, server.registryAccess()), JsonParser.parseString(stemJson))
                .resultOrPartial(error -> Constants.LOG.error("[AbyssCore] Bad dimension file for '{}': {}", data.name, error))
                .orElseThrow(() -> new IllegalStateException("invalid dimension file"));

        MinecraftServerAccessor access = (MinecraftServerAccessor) server;
        ServerLevel overworld = server.overworld();
        ServerLevel level = new ServerLevel(server, access.abysscore$executor(), access.abysscore$storageSource(),
                new ACDimensionLevelData(server, data), key(data.name), stem, NO_PROGRESS, false,
                BiomeManager.obfuscateSeed(server.getWorldData().worldGenOptions().seed()), List.of(), false,
                overworld.getRandomSequences());

        level.getWorldBorder().applySettings(overworld.getWorldBorder().createSettings());
        overworld.getWorldBorder().addListener(new BorderChangeListener.DelegateBorderChangeListener(level.getWorldBorder()));
        level.setSpawnSettings(server.isSpawningMonsters(), server.isSpawningAnimals());

        access.abysscore$levels().put(level.dimension(), level);
        Services.PLATFORM.onLevelOpened(server, level);

        for (long chunk : level.getForcedChunks().toLongArray()) {
            level.getChunkSource().updateChunkForced(new ChunkPos(chunk), true);
        }
    }

    /** Same steps as MinecraftServer.stopServer. Only between ticks, with the players already out */
    static void close(MinecraftServer server, ServerLevel level) {
        level.noSave = false;   // /save-off must not lose the data
        level.save(null, true, false);

        // Let every chunk unload first, closing with chunks in progress can hang
        ServerChunkCache chunks = level.getChunkSource();
        long deadline = System.nanoTime() + CLOSE_TIMEOUT_NANOS;
        while (chunks.chunkMap.hasWork() && System.nanoTime() < deadline) {
            chunks.removeTicketsOnClosing();
            chunks.tick(() -> true, false);
            if (!chunks.pollTask()) {
                LockSupport.parkNanos(100_000);
            }
        }

        Services.PLATFORM.onLevelClosing(level);
        try {
            level.close();
        } catch (IOException e) {
            Constants.LOG.error("[AbyssCore] Error while closing {}", level.dimension().location(), e);
        }
        ((MinecraftServerAccessor) server).abysscore$levels().remove(level.dimension());
        Services.PLATFORM.onLevelClosed(server);
    }

    /** Gives a level loaded by vanilla our level data, or refreshes it */
    static void applySettings(MinecraftServer server, ServerLevel level, ACDimensionData data) {
        ACDimensionLevelData own;
        if (level.getLevelData() instanceof ACDimensionLevelData current) {
            own = current;
            own.refresh(data);
        } else {
            own = new ACDimensionLevelData(server, data);
            ((LevelDataAccessor) level).abysscore$setLevelData(own);
            ((ServerLevelDataAccessor) level).abysscore$setServerLevelData(own);
        }
        // The client only hears about it when entering the dimension
        if (own.difficultyChanged()) {
            level.players().forEach(p -> p.connection.send(
                    new ClientboundChangeDifficultyPacket(own.getDifficulty(), own.isDifficultyLocked())));
        }
    }

    /** Deletes <world>/dimensions/abysscore/<name> */
    static void deleteFiles(MinecraftServer server, String name) throws IOException {
        Path folder = server.getWorldPath(LevelResource.ROOT).resolve("dimensions").resolve(Constants.MOD_ID).resolve(name);
        if (!Files.exists(folder)) {
            return;
        }
        List<Path> files;
        try (Stream<Path> walk = Files.walk(folder)) {
            files = walk.sorted(Comparator.reverseOrder()).toList();
        }
        for (Path file : files) {
            Files.delete(file);
        }
    }
}
