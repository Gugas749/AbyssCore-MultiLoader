package com.gugas749.abysscore.mixin;

import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.WritableLevelData;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(Level.class)
public interface LevelDataAccessor {
    @Mutable
    @Accessor("levelData")
    void abysscore$setLevelData(WritableLevelData data);
}
