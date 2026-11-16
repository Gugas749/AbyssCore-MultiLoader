package com.gugas749.abysscore.platform;

import com.gugas749.abysscore.platform.services.IClientRenderPlatform;

/** CLIENT ONLY. Client services, in their own class so a dedicated server never loads them. */
public final class ClientServices {

    public static final IClientRenderPlatform RENDER = Services.load(IClientRenderPlatform.class);

    private ClientServices() {}
}
