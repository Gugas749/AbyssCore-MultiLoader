package com.gugas749.abysscore.api.damages;

import net.minecraft.resources.ResourceKey;
import net.minecraft.world.damagesource.DamageEffects;
import net.minecraft.world.damagesource.DamageScaling;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.damagesource.DeathMessageType;

import java.util.function.BiConsumer;

public class DamageTypeBuilder {
    protected final ResourceKey<DamageType> key;

    protected String msgId;
    protected DamageScaling scaling;
    protected float exhaustion = 0.0f;
    protected DamageEffects effects;
    protected DeathMessageType deathMessageType;



    public DamageTypeBuilder(ResourceKey<DamageType> key) {
        this.key = key;
    }

    /** Whether difficulty scales the damage */
    public DamageTypeBuilder scaling(DamageScaling scaling) {
        this.scaling = scaling;
        return this;
    }

    /** Hunger consumed when an entity is damaged */
    public DamageTypeBuilder exhaustion(float exhaustion) {
        this.exhaustion = exhaustion;
        return this;
    }

    /** Sound played when damaged */
    public DamageTypeBuilder effects(DamageEffects effects) {
        this.effects = effects;
        return this;
    }

    /** How the death message lang key is built */
    public DamageTypeBuilder deathMessageType(DeathMessageType deathMessageType) {
        this.deathMessageType = deathMessageType;
        return this;
    }

    public DamageType build() {
        if (msgId == null) {
            this.msgId = key.location().getNamespace() + "." + key.location().getPath();
        }
        if (scaling == null) {
            scaling(DamageScaling.WHEN_CAUSED_BY_LIVING_NON_PLAYER);
        }
        if (effects == null) {
            effects(DamageEffects.HURT);
        }
        if (deathMessageType == null) {
            deathMessageType(DeathMessageType.DEFAULT);
        }
        return new DamageType(msgId, scaling, exhaustion, effects, deathMessageType);
    }

    /** Registers the built type. In datagen: builder.register(ctx::register) */
    public DamageType register(BiConsumer<ResourceKey<DamageType>, DamageType> registerer) {
        DamageType type = build();
        registerer.accept(key, type);
        return type;
    }
}
