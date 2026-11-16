package com.gugas749.abysscore.api.attachment;

import com.gugas749.abysscore.Constants;
import com.gugas749.abysscore.network.PacketHandler;
import com.gugas749.abysscore.platform.Services;
import com.mojang.serialization.Codec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Per-player data saved with the player and synced to that player's client.
 *
 *   public static final AbyssSyncedAttachment<Integer> MANA =
 *           AbyssSyncedAttachment.register("mymod", "mana", 0, Codec.INT);
 *
 *   MANA.get(player);            // server: the saved value - client: the last synced value
 *   MANA.set(serverPlayer, 50);  // server: save + send to that player's client
 *
 * Values must be IMMUTABLE: changing an object in place skips set() and the client never hears about it.
 */
public final class AbyssSyncedAttachment<T> {

    private static final Map<ResourceLocation, AbyssSyncedAttachment<?>> REGISTRY = new LinkedHashMap<>();

    private final ResourceLocation id;
    private final T defaultValue;
    private final Codec<T> codec;
    private final AttachmentStorage<T> storage;

    /** Only written on the client (SyncAttachmentClientHandler). volatile: read by the render thread. */
    private volatile T clientValue;

    private AbyssSyncedAttachment(ResourceLocation id, T defaultValue, Codec<T> codec, AttachmentStorage<T> storage) {
        this.id = id;
        this.defaultValue = defaultValue;
        this.codec = codec;
        this.storage = storage;
        this.clientValue = defaultValue;
    }

    // -- Registration ----------------------------------------------------------

    /** Registers under YOUR mod's namespace (modId:name). Call while your mod is being constructed. */
    public static <T> AbyssSyncedAttachment<T> register(String modId, String name, T defaultValue, Codec<T> codec) {
        ResourceLocation id = Constants.id(modId, name);
        if (REGISTRY.containsKey(id)) {
            throw new IllegalStateException("Duplicate AbyssSyncedAttachment id: " + id);
        }
        AttachmentStorage<T> storage = Services.ATTACHMENTS.createStorage(id, defaultValue, codec);
        AbyssSyncedAttachment<T> attachment = new AbyssSyncedAttachment<>(id, defaultValue, codec, storage);
        REGISTRY.put(id, attachment);
        return attachment;
    }

    /** Registers under the abysscore namespace (kept so old callers still compile). */
    public static <T> AbyssSyncedAttachment<T> register(String name, T defaultValue, Codec<T> codec) {
        return register(Constants.MOD_ID, name, defaultValue, codec);
    }

    public static Map<ResourceLocation, AbyssSyncedAttachment<?>> all() {
        return Collections.unmodifiableMap(REGISTRY);
    }

    public static AbyssSyncedAttachment<?> byId(ResourceLocation id) {
        return REGISTRY.get(id);
    }

    public ResourceLocation id() {
        return id;
    }

    public T defaultValue() {
        return defaultValue;
    }

    // -- Read ------------------------------------------------------------------

    /**
     * Server player -> the saved value. Client player -> the last synced value
     * (only your own player's values are synced; other players read as the default).
     */
    public T get(Player player) {
        if (player.level().isClientSide()) {
            return player.isLocalPlayer() ? clientValue : defaultValue;
        }
        return storage.get(player);
    }

    /** Same as get(Player). Kept for binary compatibility with mods compiled against get(ServerPlayer). */
    public T get(ServerPlayer player) {
        return get((Player) player);
    }

    /** Client: the last value the server synced to this client. */
    public T getClient() {
        return clientValue;
    }

    // -- Write (server) --------------------------------------------------------

    /** Saves the value and sends it to that player's client. */
    public void set(ServerPlayer player, T value) {
        storage.set(player, value);
        sync(player);
    }

    /** Saves without telling the client. Call sync(player) when it matters. */
    public void setSilently(ServerPlayer player, T value) {
        storage.set(player, value);
    }

    /** Sends the current saved value to that player's client. */
    public void sync(ServerPlayer player) {
        PacketHandler.CHANNEL.sendToPlayer(player, new SyncAttachmentPacket(id, AttachmentNbt.encode(codec, get(player), id)));
    }

    public static void syncAll(ServerPlayer player) {
        for (AbyssSyncedAttachment<?> attachment : REGISTRY.values()) attachment.sync(player);
    }

    // -- Client side -----------------------------------------------------------

    /** Called by SyncAttachmentClientHandler with the packet's data. */
    void applyClientValue(net.minecraft.nbt.CompoundTag data) {
        this.clientValue = AttachmentNbt.decode(codec, data, defaultValue, id);
    }

    //-----------------------------------------------------------------------------------
    //                         EVENTS (called from the loader listeners)
    //-----------------------------------------------------------------------------------

    /** Respawn and End return create a new player object: copy every value. */
    public static void onPlayerClone(ServerPlayer original, ServerPlayer clone) {
        for (AbyssSyncedAttachment<?> attachment : REGISTRY.values()) attachment.copy(original, clone);
    }

    private void copy(Player original, Player clone) {
        storage.set(clone, storage.get(original));
    }

    /** Login, respawn, dimension change: send everything again. */
    public static void onLogin(ServerPlayer player)           { syncAll(player); }
    public static void onRespawn(ServerPlayer player)         { syncAll(player); }
    public static void onChangeDimension(ServerPlayer player) { syncAll(player); }

    /** Client left a world/server: forget the values the old server sent. */
    public static void onClientLogout() {
        for (AbyssSyncedAttachment<?> attachment : REGISTRY.values()) attachment.resetClient();
    }

    private void resetClient() {
        this.clientValue = defaultValue;
    }
}
