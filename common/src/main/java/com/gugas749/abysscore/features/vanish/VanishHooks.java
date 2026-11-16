package com.gugas749.abysscore.features.vanish;

import com.mojang.authlib.GameProfile;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientboundPlayerInfoUpdatePacket;
import net.minecraft.network.protocol.status.ServerStatus;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.PlayerList;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;

/** The logic behind the vanish mixins. */
public final class VanishHooks {

    private VanishHooks() {}

    //-----------------------------------------------------------------------------------
    //                         TAB LIST (outgoing packet filter)
    //-----------------------------------------------------------------------------------

    /**
     * Called for every packet sent to {@code receiver}.
     * Returns the same packet, a new packet or null (send nothing).
     */
    @Nullable
    public static Packet<?> filterOutgoing(ServerPlayer receiver, Packet<?> packet) {
        if (VanishManager.nobodyVanished()) return packet;
        if (!(packet instanceof ClientboundPlayerInfoUpdatePacket info)) return packet;

        PlayerList playerList = receiver.getServer().getPlayerList();
        List<ServerPlayer> keep = new ArrayList<>();
        boolean removedSomeone = false;

        for (ClientboundPlayerInfoUpdatePacket.Entry entry : info.entries()) {
            ServerPlayer player = playerList.getPlayer(entry.profileId());
            if (player == null) continue;   // not online anymore, nothing to show
            if (VanishManager.canSee(receiver, player)) keep.add(player);
            else removedSomeone = true;
        }

        if (!removedSomeone) return packet;
        if (keep.isEmpty()) return null;
        // The entries' fields are private, so rebuild the packet from the players that stay.
        return new ClientboundPlayerInfoUpdatePacket(info.actions(), keep);
    }

    //-----------------------------------------------------------------------------------
    //                        SOUNDS & BLOCK EFFECTS (SILENT_SOUNDS)
    //-----------------------------------------------------------------------------------

    /**
     * Sounds and level events caused by a vanished {@code except} go only to who can see them.
     * True = cancel vanilla.
     */
    public static boolean broadcastNear(PlayerList list, @Nullable Player except, double x, double y, double z,
                                        double radius, ResourceKey<Level> dimension, Packet<?> packet) {
        if (!VanishManager.isActive(except, VanishOption.SILENT_SOUNDS)) return false;

        for (ServerPlayer player : list.getPlayers()) {
            if (player == except || player.level().dimension() != dimension) continue;
            double dx = x - player.getX();
            double dy = y - player.getY();
            double dz = z - player.getZ();
            if (dx * dx + dy * dy + dz * dz < radius * radius && VanishManager.canSee(player, except)) {
                player.connection.send(packet);
            }
        }
        return true;
    }

    //-----------------------------------------------------------------------------------
    //                               SERVER LIST (ping)
    //-----------------------------------------------------------------------------------

    /** Removes online vanished players from the player count and the hover list. Null = unchanged. */
    @Nullable
    public static ServerStatus.Players filterStatus(PlayerList list, ServerStatus.Players players) {
        if (VanishManager.nobodyVanished()) return null;

        int hiddenOnline = 0;
        for (ServerPlayer player : list.getPlayers()) {
            if (VanishManager.isVanished(player)) hiddenOnline++;
        }
        if (hiddenOnline == 0) return null;

        List<GameProfile> sample = new ArrayList<>();
        for (GameProfile profile : players.sample()) {
            if (!VanishManager.isVanished(profile.getId())) sample.add(profile);
        }
        return new ServerStatus.Players(players.max(), Math.max(0, players.online() - hiddenOnline), sample);
    }

    //-----------------------------------------------------------------------------------
    //                          COMMAND SELECTORS (@a, names)
    //-----------------------------------------------------------------------------------

    /**
     * Leaves vanished players the command source can't see out of selector results.
     * Console, command blocks and staff are not affected. Null = unchanged.
     */
    @Nullable
    public static <T extends Entity> List<T> filterSelected(CommandSourceStack source, List<T> found) {
        if (VanishManager.nobodyVanished() || found.isEmpty()) return null;
        if (!(source.getEntity() instanceof ServerPlayer viewer)) return null;

        List<T> visible = new ArrayList<>(found.size());
        for (T entity : found) {
            if (VanishManager.canSee(viewer, entity)) visible.add(entity);
        }
        return visible.size() == found.size() ? null : visible;
    }

    //-----------------------------------------------------------------------------------
    //                         CONTAINERS (SILENT_CONTAINERS)
    //-----------------------------------------------------------------------------------

    public static boolean isSilentOpener(Player player) {
        return VanishManager.isActive(player, VanishOption.SILENT_CONTAINERS);
    }
}
