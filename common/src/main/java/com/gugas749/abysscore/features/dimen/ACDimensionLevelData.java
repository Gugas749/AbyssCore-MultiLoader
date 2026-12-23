package com.gugas749.abysscore.features.dimen;

import com.mojang.serialization.Dynamic;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.storage.DerivedLevelData;

import javax.annotation.Nullable;

public class ACDimensionLevelData extends DerivedLevelData {
    private final MinecraftServer server;
    private ACDimensionData data;
    @Nullable private GameRules ownRules;   // null = no override, use the world's rules
    @Nullable private CompoundTag ownRulesTag;
    @Nullable private Difficulty lastDifficulty;



    public ACDimensionLevelData(MinecraftServer server, ACDimensionData data) {
        super(server.getWorldData(), server.getWorldData().overworldData());
        this.server = server;
        this.data = data;
        refresh(data);
    }

    /** World rules + this dimension's overrides. Called every second, so world rule changes are followed */
    public void refresh(ACDimensionData current) {
        data = current;
        if (data.rules.isEmpty()) {
            ownRules = null;
            ownRulesTag = null;
            return;
        }
        CompoundTag tag = super.getGameRules().createTag();
        data.rules.forEach(tag::putString);
        if (!tag.equals(ownRulesTag)) {
            ownRulesTag = tag;
            ownRules = new GameRules(new Dynamic<>(NbtOps.INSTANCE, tag));
        }
    }

    @Override
    public GameRules getGameRules() {
        return ownRules != null ? ownRules : super.getGameRules();
    }

    @Override
    public Difficulty getDifficulty() {
        Difficulty own = Difficulty.byName(data.difficulty);
        return own != null ? own : super.getDifficulty();
    }

    /** True once after every change */
    public boolean difficultyChanged() {
        Difficulty now = getDifficulty();
        boolean changed = now != lastDifficulty;
        lastDifficulty = now;
        return changed;
    }



    // Spawn: getSpawnPos is 1.21.1, getX/Y/ZSpawn are 1.20.1. Both written, no @Override

    private BlockPos spawn() {
        return data.spawn != null ? data.spawn : server.overworld().getSharedSpawnPos();
    }

    public BlockPos getSpawnPos() {
        return spawn();
    }

    public int getXSpawn() {
        return spawn().getX();
    }

    public int getYSpawn() {
        return spawn().getY();
    }

    public int getZSpawn() {
        return spawn().getZ();
    }
}
