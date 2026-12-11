package com.gugas749.abysscore.api.damages;

import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;

public class AbyssDamage {
    public static void deal(LivingEntity target, DamageSource source, float damage) {
        target.hurt(source, damage);
    }

    /** Damages the target, plus the effect if the hit landed */
    public static void deal(LivingEntity target, DamageSource source, float damage, MobEffectInstance effect) {
        if (target.hurt(source, damage)) {
            target.addEffect(effect);
        }
    }
}
