package com.gugas749.abysscore.mixin.vanish;

import com.gugas749.abysscore.features.vanish.VanishMessages;
import net.minecraft.server.PlayerAdvancements;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * "X has made the advancement [...]" -> only staff, see VanishMessages.
 */
@Mixin(PlayerAdvancements.class)
public abstract class PlayerAdvancementsVanishMixin {

    @Shadow private ServerPlayer player;

    @Inject(method = "award", at = @At("HEAD"))
    private void abysscore$awardStart(CallbackInfoReturnable<Boolean> cir) {
        VanishMessages.push(this.player);
    }

    @Inject(method = "award", at = @At("RETURN"))
    private void abysscore$awardEnd(CallbackInfoReturnable<Boolean> cir) {
        VanishMessages.pop();
    }
}
