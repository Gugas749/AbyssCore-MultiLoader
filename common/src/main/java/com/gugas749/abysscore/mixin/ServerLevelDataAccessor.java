package com.gugas749.abysscore.mixin;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.storage.ServerLevelData;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(ServerLevel.class)
public interface ServerLevelDataAccessor {
    @Mutable
    @Accessor("serverLevelData")
    void abysscore$setServerLevelData(ServerLevelData data);
}
