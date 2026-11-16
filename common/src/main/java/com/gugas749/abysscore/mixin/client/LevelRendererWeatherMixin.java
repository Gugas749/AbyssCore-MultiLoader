package com.gugas749.abysscore.mixin.client;

import com.gugas749.abysscore.api.weather.client.AbyssWeatherClient;
import net.minecraft.client.renderer.LevelRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Hides clouds / rain and snow when the server's weather settings say so. The handlers take only CallbackInfo
 * because renderClouds has a different signature on 1.20.1 and 1.21.1.
 */
@Mixin(LevelRenderer.class)
public abstract class LevelRendererWeatherMixin {

    @Inject(method = "renderClouds", at = @At("HEAD"), cancellable = true)
    private void abysscore$clouds(CallbackInfo ci) {
        if (!AbyssWeatherClient.clouds()) ci.cancel();
    }

    @Inject(method = "renderSnowAndRain", at = @At("HEAD"), cancellable = true)
    private void abysscore$precipitation(CallbackInfo ci) {
        if (!AbyssWeatherClient.precipitation()) ci.cancel();
    }

    /** Rain splashes and the rain sound. */
    @Inject(method = "tickRain", at = @At("HEAD"), cancellable = true)
    private void abysscore$rainTick(CallbackInfo ci) {
        if (!AbyssWeatherClient.precipitation()) ci.cancel();
    }
}
