package com.gugas749.abysscore.api.geckolib;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.AnimatableManager;

public abstract class AbyssGeoEntity extends Entity implements AbyssGeoBase, GeoEntity {
    private final AnimatableInstanceCache cache = createCache();



    public AbyssGeoEntity(EntityType<?> entityType, Level level) {
        super(entityType, level);
    }

    @Override
    public double getTick(Object o) {
        return tickCount;
    }

    @Override
    public abstract void registerControllers(AnimatableManager.ControllerRegistrar controllers);

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return cache;
    }
}
