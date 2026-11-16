package com.gugas749.abysscore;

import net.fabricmc.api.ModInitializer;

public class Abysscore implements ModInitializer {

    @Override
    public void onInitialize() {
        Constants.LOG.info("Hello Fabric world!");
        CommonClass.init();
    }
}
