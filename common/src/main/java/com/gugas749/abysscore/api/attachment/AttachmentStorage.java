package com.gugas749.abysscore.api.attachment;

import net.minecraft.world.entity.player.Player;

/**
 * Where one synced attachment's value is saved on the server. Made by the loader:
 *   NeoForge -> a data attachment (AttachmentType)
 *   Forge    -> the player's persistent NBT
 */
public interface AttachmentStorage<T> {

    T get(Player player);

    void set(Player player, T value);
}
