package com.gugas749.abysscore.platform;

import com.gugas749.abysscore.Constants;
import com.gugas749.abysscore.platform.services.IAttachmentPlatform;
import com.gugas749.abysscore.platform.services.INetworkPlatform;
import com.gugas749.abysscore.platform.services.IPlatformHelper;

import java.util.ServiceLoader;

public class Services {

    public static final IPlatformHelper PLATFORM = load(IPlatformHelper.class);

    /** Loader networking, so common code has no PacketDistributor imports. */
    public static final INetworkPlatform NETWORK = load(INetworkPlatform.class);

    /** Where AbyssSyncedAttachment values are saved: data attachments (NeoForge) / persistent NBT (Forge). */
    public static final IAttachmentPlatform ATTACHMENTS = load(IAttachmentPlatform.class);

    public static <T> T load(Class<T> clazz) {
        final T loadedService = ServiceLoader.load(clazz).findFirst().orElseThrow(() -> new NullPointerException("Failed to load service for " + clazz.getName()));
        Constants.LOG.debug("Loaded {} for service {}", loadedService, clazz);
        return loadedService;
    }
}
