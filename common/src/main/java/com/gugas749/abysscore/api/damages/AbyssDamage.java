package com.gugas749.abysscore.api.damages;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;

public class AbyssDamage {

    public static void deal(LivingEntity target, DamageSource source, float damage) {
        target.hurt(source, damage);
    }

    /**
     * Damage + an effect if the hit landed:
     *   AbyssDamage.deal(target, source, 4f, new MobEffectInstance(MobEffects.WITHER, 100, 1));
     */
    public static void deal(LivingEntity target, DamageSource source, float damage, MobEffectInstance effect) {
        if (target.hurt(source, damage)) {
            target.addEffect(effect);
        }
    }
}
