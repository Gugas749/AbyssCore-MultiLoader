package com.gugas749.abysscore.mixin.client;

import com.gugas749.abysscore.api.sky.client.AbyssSkyClient;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Hands the sky, cloud and star values to AbyssSkyClient (same signatures on 1.20.1 and 1.21.1). */
@Mixin(ClientLevel.class)
public abstract class ClientLevelSkyMixin {

    @Inject(method = "getSkyColor", at = @At("RETURN"), cancellable = true)
    private void abysscore$sky(Vec3 pos, float partialTick, CallbackInfoReturnable<Vec3> cir) {
        cir.setReturnValue(AbyssSkyClient.sky((ClientLevel) (Object) this, cir.getReturnValue(), partialTick));
    }

    @Inject(method = "getCloudColor", at = @At("RETURN"), cancellable = true)
    private void abysscore$clouds(float partialTick, CallbackInfoReturnable<Vec3> cir) {
        cir.setReturnValue(AbyssSkyClient.clouds((ClientLevel) (Object) this, cir.getReturnValue(), partialTick));
    }

    @Inject(method = "getStarBrightness", at = @At("RETURN"), cancellable = true)
    private void abysscore$stars(float partialTick, CallbackInfoReturnable<Float> cir) {
        cir.setReturnValue(AbyssSkyClient.stars((ClientLevel) (Object) this, cir.getReturnValue(), partialTick));
    }
}
