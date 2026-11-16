package com.gugas749.abysscore.mixin.client;

import com.gugas749.abysscore.api.cinematic.client.AbyssCinematicsClient;
import net.minecraft.client.Camera;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Places the detached camera on a cinematic's orbit / pull-back (same signature on 1.20.1 and 1.21.1). */
@Mixin(Camera.class)
public abstract class CameraCinematicMixin {

    @Shadow protected abstract void setPosition(double x, double y, double z);

    @Inject(method = "setup", at = @At("TAIL"))
    private void abysscore$cinematicPosition(BlockGetter level, Entity entity, boolean detached, boolean mirrored,
                                             float partialTick, CallbackInfo ci) {
        Vec3 p = AbyssCinematicsClient.cameraPosition((Camera) (Object) this, entity, partialTick);
        if (p != null) setPosition(p.x, p.y, p.z);
    }
}
