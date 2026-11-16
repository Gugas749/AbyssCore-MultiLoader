package com.gugas749.abysscore.mixin;

import com.gugas749.abysscore.api.weather.AbyssWeather;
import net.minecraft.server.level.ServerLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** No natural lightning when the weather settings forbid it (the only isThundering() call in tickChunk, both versions). */
@Mixin(ServerLevel.class)
public abstract class ServerLevelLightningMixin {

    @Redirect(method = "tickChunk",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/server/level/ServerLevel;isThundering()Z"))
    private boolean abysscore$lightning(ServerLevel level) {
        return AbyssWeather.lightningAllowed() && level.isThundering();
    }
}
