package com.gugas749.abysscore.features.vanish;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.PlayerList;
import net.minecraft.world.entity.player.Player;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.function.Function;

// Mixins push(player) around vanilla's senders, handleBroadcast() then filters the message
public final class VanishMessages {
    private static final Deque<ServerPlayer> subjects = new ArrayDeque<>();



    private VanishMessages() {
    }

    public static void push(ServerPlayer player) {
        subjects.push(player);
    }

    public static void pop() {
        subjects.poll();   // poll, not pop: no exception if it's already empty
    }

    public static void reset() {
        subjects.clear();
    }

    /** HEAD of PlayerList.broadcastSystemMessage(Component, Function, boolean). True = cancel vanilla */
    public static boolean handleBroadcast(PlayerList list, Component consoleMessage,
                                          Function<ServerPlayer, Component> perPlayer, boolean bypassHiddenChat) {
        ServerPlayer who = subjects.peek();
        if (!VanishManager.isActive(who, VanishOption.SILENT_MESSAGES)) {
            return false;
        }

        list.getServer().sendSystemMessage(withSuffix(consoleMessage));   // server log, like vanilla
        for (ServerPlayer viewer : list.getPlayers()) {
            if (!VanishManager.canSee(viewer, who)) {
                continue;
            }
            Component message = perPlayer.apply(viewer);
            if (message != null) {
                viewer.sendSystemMessage(withSuffix(message), bypassHiddenChat);
            }
        }
        return true;
    }

    /** HEAD of broadcastSystemToTeam / broadcastSystemToAllExceptTeam */
    public static boolean handleTeamBroadcast(PlayerList list, Player who, Component message, boolean onlyTeam) {
        if (!VanishManager.isActive(who, VanishOption.SILENT_MESSAGES)) {
            return false;
        }

        list.getServer().sendSystemMessage(withSuffix(message));
        for (ServerPlayer viewer : list.getPlayers()) {
            if (viewer == who || !VanishManager.canSee(viewer, who)) {
                continue;
            }
            boolean sameTeam = who.getTeam() != null && viewer.getTeam() == who.getTeam();
            if (sameTeam == onlyTeam) {
                viewer.sendSystemMessage(withSuffix(message));
            }
        }
        return true;
    }

    private static Component withSuffix(Component message) {
        return Component.empty().append(message)
                .append(Component.translatable("message.abysscore.vanish.staff_suffix").withStyle(ChatFormatting.GRAY));
    }
}
