package com.gugas749.abysscore.platform;

import com.gugas749.abysscore.platform.services.IClientRenderPlatform;

// Separate from Services so a dedicated server never loads it
public final class ClientServices {
    public static final IClientRenderPlatform RENDER = Services.load(IClientRenderPlatform.class);



    private ClientServices() {
    }
}
