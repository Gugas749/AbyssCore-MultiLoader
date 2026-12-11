package com.gugas749.abysscore.platform.services;

import com.gugas749.abysscore.api.attachment.AttachmentStorage;
import com.mojang.serialization.Codec;
import net.minecraft.resources.ResourceLocation;

public interface IAttachmentPlatform {
    /** Called while mods are being constructed */
    <T> AttachmentStorage<T> createStorage(ResourceLocation id, T defaultValue, Codec<T> codec);
}
