package com.gugas749.abysscore;

import net.minecraft.resources.ResourceLocation;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class Constants {
    public static final String MOD_ID = "abysscore";
    public static final String MOD_NAME = "AbyssCore";
    public static final Logger LOG = LoggerFactory.getLogger(MOD_NAME);



    public static ResourceLocation asResource(String path) {
        return id(MOD_ID, path);
    }

    /** namespace:path -> ResourceLocation, on both versions. Throws on invalid characters */
    public static ResourceLocation id(String namespace, String path) {
        ResourceLocation id = ResourceLocation.tryBuild(namespace, path);
        if (id == null) {
            throw new IllegalArgumentException("Invalid resource location: " + namespace + ":" + path);
        }
        return id;
    }
}
