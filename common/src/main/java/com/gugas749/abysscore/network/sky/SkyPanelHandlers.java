package com.gugas749.abysscore.network.sky;

import com.gugas749.abysscore.api.network.AbyssPacketContext;
import com.gugas749.abysscore.api.permission.AbyssPermissionHandler;
import com.gugas749.abysscore.api.permission.AbyssPermissionLevel;
import com.gugas749.abysscore.api.sky.AbyssSky;
import com.gugas749.abysscore.api.sky.AbyssSkySpec;
import com.gugas749.abysscore.network.AbyssNetwork;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class SkyPanelHandlers {
    private SkyPanelHandlers() {
    }

    public static void open(ServerPlayer player) {
        AbyssNetwork.sendToPlayer(player, data(player, true));
    }

    private static SkyPanelPacket data(ServerPlayer player, boolean open) {
        Map<String, AbyssSkySpec> dims = new LinkedHashMap<>();
        AbyssSky.dimensions().forEach((k, v) -> dims.put(k.toString(), v));
        MinecraftServer server = player.getServer();
        List<String> players = server == null ? List.of() : server.getPlayerList().getPlayers().stream()
                .map(p -> p.getGameProfile().getName()).sorted(String.CASE_INSENSITIVE_ORDER).toList();
        return new SkyPanelPacket(open, player.level().dimension().location().toString(), AbyssSky.get(player),
                new LinkedHashMap<>(AbyssSky.presets()), dims, players);
    }

    public static void handleEdit(SkyEditPacket pkt, AbyssPacketContext ctx) {
        ctx.enqueueWork(() -> {
            if (!(ctx.player() instanceof ServerPlayer player)) {
                return;
            }
            if (!AbyssPermissionHandler.require(player, AbyssPermissionLevel.ADMIN)) {
                return;
            }
            if (pkt.action() == SkyEditPacket.Action.OPEN) {
                open(player);
                return;
            }
            MinecraftServer server = player.getServer();
            AbyssSkySpec spec = pkt.spec();
            String arg = pkt.arg();
            switch (pkt.action()) {
                case APPLY_SELF:
                    if (spec != null) {
                        AbyssSky.set(player, spec, 0);
                    }
                    break;
                case APPLY_ALL:
                    if (spec != null && server != null) {
                        AbyssSky.set(server.getPlayerList().getPlayers(), spec, 0);
                    }
                    break;
                case SET_DIMENSION:
                    if (spec != null) {
                        AbyssSky.setDimension(server, dimension(player, arg), spec);
                    }
                    break;
                case CLEAR_SELF:
                    AbyssSky.clear(player);
                    break;
                case APPLY_PLAYER: {
                    ServerPlayer target = online(server, player, arg);
                    if (target != null && spec != null) {
                        AbyssSky.set(target, spec, 0);
                        player.sendSystemMessage(Component.translatable("message.abysscore.sky.applied_to",
                                target.getGameProfile().getName()));
                    }
                    break;
                }
                case CLEAR_PLAYER: {
                    ServerPlayer target = online(server, player, arg);
                    if (target != null) {
                        AbyssSky.clear(target);
                        player.sendSystemMessage(Component.translatable("message.abysscore.sky.cleared_for",
                                target.getGameProfile().getName()));
                    }
                    break;
                }
                case CLEAR_ALL:
                    if (server != null) {
                        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
                            AbyssSky.clear(p);
                        }
                    }
                    break;
                case CLEAR_DIMENSION:
                    AbyssSky.clearDimension(server, dimension(player, arg));
                    break;
                case SAVE_PRESET:
                    if (!AbyssSky.savePreset(arg, spec)) {
                        player.sendSystemMessage(Component.translatable("message.abysscore.sky.bad_name", arg));
                    }
                    break;
                case DELETE_PRESET:
                    AbyssSky.deletePreset(arg);
                    break;
                default:
                    break;
            }
            AbyssNetwork.sendToPlayer(player, data(player, false));
        });
    }

    /** The online player called name, or null (and tells admin so) */
    private static ServerPlayer online(MinecraftServer server, ServerPlayer admin, String name) {
        ServerPlayer target = null;
        if (server != null && name != null && !name.isEmpty()) {
            target = server.getPlayerList().getPlayerByName(name);
        }
        if (target == null) {
            admin.sendSystemMessage(Component.translatable("message.abysscore.sky.no_player", name));
        }
        return target;
    }

    private static ResourceLocation dimension(ServerPlayer player, String arg) {
        ResourceLocation id = arg == null || arg.isEmpty() ? null : ResourceLocation.tryParse(arg);
        return id != null ? id : player.level().dimension().location();
    }
}
