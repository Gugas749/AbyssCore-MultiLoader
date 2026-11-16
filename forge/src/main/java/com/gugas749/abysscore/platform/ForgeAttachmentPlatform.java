package com.gugas749.abysscore.platform;

import com.gugas749.abysscore.api.attachment.AttachmentNbt;
import com.gugas749.abysscore.api.attachment.AttachmentStorage;
import com.gugas749.abysscore.platform.services.IAttachmentPlatform;
import com.mojang.serialization.Codec;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;

/**
 * Forge 1.20.1: values are stored in the player's persistent data:
 *   persistentData / "abysscore_attachments" / "<namespace>:<name>" = {"v": <encoded value>}
 */
public class ForgeAttachmentPlatform implements IAttachmentPlatform {

    private static final String ROOT_KEY = "abysscore_attachments";

    @Override
    public <T> AttachmentStorage<T> createStorage(ResourceLocation id, T defaultValue, Codec<T> codec) {
        String key = id.toString();

        return new AttachmentStorage<>() {
            @Override
            public T get(Player player) {
                CompoundTag root = player.getPersistentData().getCompound(ROOT_KEY);
                if (!root.contains(key)) return defaultValue;
                return AttachmentNbt.decode(codec, root.getCompound(key), defaultValue, id);
            }

            @Override
            public void set(Player player, T value) {
                CompoundTag persistent = player.getPersistentData();
                CompoundTag root = persistent.getCompound(ROOT_KEY);   // a new empty tag if missing
                root.put(key, AttachmentNbt.encode(codec, value, id));
                persistent.put(ROOT_KEY, root);
            }
        };
    }
}
