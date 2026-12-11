package com.gugas749.abysscore.api.attachment;

import net.minecraft.world.entity.player.Player;

public interface AttachmentStorage<T> {
    T get(Player player);

    void set(Player player, T value);
}
