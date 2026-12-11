package com.gugas749.abysscore.api.geckolib;

import net.minecraft.world.item.Item;
import software.bernie.geckolib.animatable.GeoItem;
import software.bernie.geckolib.animatable.SingletonGeoAnimatable;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.util.RenderUtils;

public abstract class AbyssGeoItem extends Item implements AbyssGeoBase, GeoItem {
    private final AnimatableInstanceCache cache = createCache();



    public AbyssGeoItem(Properties properties) {
        super(properties);
        // Static interface methods aren't inherited: call it on SingletonGeoAnimatable
        SingletonGeoAnimatable.registerSyncedAnimatable(this);
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return cache;
    }

    @Override
    public double getTick(Object o) {
        return RenderUtils.getCurrentTick();
    }

    @Override
    public abstract void registerControllers(AnimatableManager.ControllerRegistrar controllers);
}
