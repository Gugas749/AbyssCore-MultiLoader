package com.gugas749.abysscore.network.menu;

import com.gugas749.abysscore.api.permission.AbyssPermissionHandler;
import com.gugas749.abysscore.api.permission.AbyssPermissionLevel;
import com.gugas749.abysscore.commands.subRegisters.ACGodCommands;
import com.gugas749.abysscore.features.bind.BindManager;
import com.gugas749.abysscore.features.blind.ACBlindManager;
import com.gugas749.abysscore.features.bulk.BulkCommandManager;
import com.gugas749.abysscore.features.dimen.ACDimensionManager;
import com.gugas749.abysscore.features.dimen.ACDimensionTeleport;
import com.gugas749.abysscore.features.help.ACHelpManager;
import com.gugas749.abysscore.features.movement.ACMovementSettings;
import com.gugas749.abysscore.features.title.ACTitle;
import com.gugas749.abysscore.features.title.ACTitleManager;
import com.gugas749.abysscore.features.vanish.ACVanishExtras;
import com.gugas749.abysscore.features.vanish.VanishManager;
import com.gugas749.abysscore.features.vanish.VanishOption;
import com.gugas749.abysscore.network.menu.packets.MenuActionPacket;
import com.gugas749.abysscore.network.menu.packets.OpenMainMenuPacket;
import com.gugas749.abysscore.network.menu.packets.SaveTitlePacket;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import com.gugas749.abysscore.api.network.AbyssPacketContext;

import javax.annotation.Nullable;
import java.util.*;

public class MenuPacketHandlers {
    // Build packet
    public static OpenMainMenuPacket buildMenuPacket(ServerPlayer viewer) {
        var server = viewer.getServer();

        List<OpenMainMenuPacket.PlayerState> players = server.getPlayerList().getPlayers().stream()
                .map(p -> new OpenMainMenuPacket.PlayerState(
                        p.getUUID(), p.getName().getString(),
                        VanishManager.isVanished(p),
                        ACGodCommands.hasGodMode(p.getUUID()),
                        ACBlindManager.isBlinded(p.getUUID()),
                        p.getAbilities().mayfly,
                        p.isCreative() || p.isSpectator(),
                        ACMovementSettings.flySpeedPercent(p),
                        ACMovementSettings.walkSpeedPercent(p)
                )).toList();

        List<OpenMainMenuPacket.TitleEntry> titles = ACTitleManager.getAll().stream()
                .map(t -> new OpenMainMenuPacket.TitleEntry(
                        t.id, t.name, t.titleText, t.subtitleText, t.fadeIn, t.stay, t.fadeOut))
                .toList();

        // Loaded levels first (vanilla, then by id), then managed ones that are not loaded
        List<String> loaded = new ArrayList<>();
        server.getAllLevels().forEach(level -> loaded.add(level.dimension().location().toString()));
        loaded.sort(Comparator.comparingInt(MenuPacketHandlers::vanillaOrder).thenComparing(Comparator.naturalOrder()));

        List<OpenMainMenuPacket.DimEntry> dims = new ArrayList<>();
        for (String key : loaded) {
            var managed = key.startsWith("abysscore:")
                    ? ACDimensionManager.get(key.substring("abysscore:".length())).orElse(null) : null;
            dims.add(new OpenMainMenuPacket.DimEntry(key, "LOADED",
                    managed != null ? managed.displayName : "", managed != null));
        }
        ACDimensionManager.getAll().forEach(d -> {
            String key = "abysscore:" + d.name;
            if (!loaded.contains(key)) {
                dims.add(new OpenMainMenuPacket.DimEntry(key, "UNLOADED", d.displayName, true));
            }
        });

        List<OpenMainMenuPacket.HelpEntry> help = ACHelpManager.getAll().stream()
                .map(r -> new OpenMainMenuPacket.HelpEntry(r.playerUUID, r.playerName, r.reason))
                .toList();

        List<OpenMainMenuPacket.BulkEntry> bulk = BulkCommandManager.getAll().stream()
                .map(b -> new OpenMainMenuPacket.BulkEntry(b.name))
                .toList();

        Map<Integer, String> binds = new LinkedHashMap<>();
        for (int i = 1; i <= 9; i++) {
            String bound = BindManager.getBinding(viewer.getUUID(), i);
            if (bound != null && !bound.isBlank()) {
                binds.put(i, bound);
            }
        }

        // The viewer's own vanish options and exceptions (for the Vanish tab)
        UUID me = viewer.getUUID();
        var vanish = new OpenMainMenuPacket.VanishInfo(
                VanishManager.getOptionBits(me),
                List.copyOf(ACVanishExtras.getShownTo(me)),
                List.copyOf(ACVanishExtras.getHiddenFrom(me)));

        return new OpenMainMenuPacket(players, titles, dims, help, bulk, binds,
                ACVanishExtras.isTeamVisibilityEnabled(), vanish);
    }



    // Handle action

    /** Vanish and dimensions need ADMIN, the rest MODERATOR */
    static AbyssPermissionLevel requiredLevel(MenuActionPacket.Action action) {
        return switch (action) {
            case TOGGLE_VANISH, TOGGLE_TEAM_VISIBILITY,
                 VANISH_SHOW_TO, VANISH_HIDE_FROM, VANISH_CLEAR, VANISH_SET_OPTION,
                 DIMEN_TP, DIMEN_CREATE, DIMEN_PULL -> AbyssPermissionLevel.ADMIN;
            default -> AbyssPermissionLevel.MODERATOR;
        };
    }

    public static void handleAction(MenuActionPacket packet, AbyssPacketContext ctx) {
        ctx.enqueueWork(() -> {
            if (!(ctx.player() instanceof ServerPlayer op)) {
                return;
            }
            if (!AbyssPermissionHandler.require(op, requiredLevel(packet.action()))) {
                return;
            }
            var server = op.getServer();

            switch (packet.action()) {
                // Player toggles
                case TOGGLE_VANISH -> toggleVanish(server, packet.targetUUID());
                case TOGGLE_GOD -> {
                    UUID uid = packet.targetUUID();
                    if (ACGodCommands.hasGodMode(uid)) {
                        ACGodCommands.godModePlayers().remove(uid);
                    } else {
                        ACGodCommands.godModePlayers().add(uid);
                    }
                }
                case TOGGLE_BLIND -> {
                    ServerPlayer t = getPlayer(server, packet.targetUUID());
                    if (t == null) {
                        return;
                    }
                    if (ACBlindManager.isBlinded(t.getUUID())) {
                        ACBlindManager.unblind(t);
                    } else {
                        ACBlindManager.blind(t);
                    }
                }

                // Title actions
                case DELETE_TITLE -> ACTitleManager.delete(packet.stringArg1());
                case SEND_TITLE_ALL -> ACTitleManager.get(packet.stringArg1())
                        .ifPresent(t -> ACTitleManager.sendToAll(t, server));
                case SEND_TITLE_TAG -> ACTitleManager.get(packet.stringArg1())
                        .ifPresent(t -> ACTitleManager.sendToTag(t, packet.stringArg2(), server));
                case SEND_TITLE_TEAM -> ACTitleManager.get(packet.stringArg1())
                        .ifPresent(t -> ACTitleManager.sendToTeam(t, packet.stringArg2(), server));
                case SEND_TITLE_PLAYER -> {
                    ServerPlayer t = getPlayer(server, packet.targetUUID());
                    if (t == null) {
                        return;
                    }
                    ACTitleManager.get(packet.stringArg1())
                            .ifPresent(title -> ACTitleManager.sendTo(title, List.of(t)));
                }

                // Vanish
                case TOGGLE_TEAM_VISIBILITY -> ACVanishExtras.toggleTeamVisibility(server);
                case VANISH_SHOW_TO -> {
                    UUID vanished = UUID.fromString(packet.stringArg1());
                    ACVanishExtras.showTo(vanished, packet.targetUUID(), server);
                }
                case VANISH_HIDE_FROM -> {
                    UUID vanished = UUID.fromString(packet.stringArg1());
                    ACVanishExtras.hideTo(vanished, packet.targetUUID(), server);
                }
                case VANISH_CLEAR -> {
                    UUID vanished = UUID.fromString(packet.stringArg1());
                    ACVanishExtras.clearExceptions(vanished, server);
                }
                case VANISH_SET_OPTION -> {
                    // Always the SENDER's option: nobody changes another player's settings
                    VanishOption option = VanishOption.byId(packet.stringArg1());
                    if (option != null) {
                        VanishManager.setOption(op, option, packet.intArg() != 0);
                    }
                }

                // Dimen
                case DIMEN_TP -> {
                    ServerLevel level = findLevel(server, packet.stringArg1());
                    if (level != null) {
                        ACDimensionTeleport.send(op, level);
                    }
                }
                case DIMEN_PULL -> {
                    ServerLevel level = findLevel(server, packet.stringArg1());
                    ServerPlayer target = getPlayer(server, packet.targetUUID());
                    if (level == null || target == null) {
                        return;
                    }
                    boolean arrived = ACDimensionTeleport.pull(op, target, level);
                    op.sendSystemMessage(Component.translatable(arrived ? "message.abysscore.dimen.pulled"
                            : "message.abysscore.dimen.pull_failed", target.getName(), packet.stringArg1()));
                }

                // Player movement settings
                case SET_MAY_FLY, SET_FLY_SPEED, SET_WALK_SPEED, RESET_MOVEMENT -> {
                    ServerPlayer t = getPlayer(server, packet.targetUUID());
                    if (t == null) {
                        return;
                    }
                    switch (packet.action()) {
                        case SET_MAY_FLY    -> ACMovementSettings.setMayFly(t, packet.intArg() != 0);
                        case SET_FLY_SPEED  -> ACMovementSettings.setFlySpeed(t, packet.intArg());
                        case SET_WALK_SPEED -> ACMovementSettings.setWalkSpeed(t, packet.intArg());
                        default             -> ACMovementSettings.reset(t);
                    }
                }

                // Help
                case HELP_ACCEPT -> ACHelpManager.accept(op, packet.targetUUID());

                // Bulk
                case BULK_RUN -> BulkCommandManager.get(packet.stringArg1()).ifPresent(bulk -> {
                    // Same rule as /abysscore run: the bulk command's own permLevel applies
                    if (!op.hasPermissions(bulk.permLevel)) {
                        op.sendSystemMessage(Component.translatable("message.abysscore.bulk.no_permission"));
                        return;
                    }
                    BulkCommandManager.runAll(bulk, op.createCommandSourceStack());
                });
                case BULK_BIND -> BindManager.setBinding(op.getUUID(),
                        packet.intArg(), packet.stringArg1());
                case BULK_UNBIND -> BindManager.clearBinding(op.getUUID(), packet.intArg());
            }
        });
    }



    // Handle save title

    public static void handleSaveTitle(SaveTitlePacket packet, AbyssPacketContext ctx) {
        ctx.enqueueWork(() -> {
            if (!(ctx.player() instanceof ServerPlayer op)) {
                return;
            }
            if (!AbyssPermissionHandler.require(op, AbyssPermissionLevel.MODERATOR)) {
                return;
            }
            ACTitle title = new ACTitle(
                    packet.id().isBlank() ? null : packet.id(),
                    packet.name(), packet.titleText(), packet.subtitleText(),
                    packet.fadeIn(), packet.stay(), packet.fadeOut());
            ACTitleManager.save(title);
        });
    }



    // Helpers

    private static ServerPlayer getPlayer(MinecraftServer server, UUID uuid) {
        return uuid != null ? server.getPlayerList().getPlayer(uuid) : null;
    }

    @Nullable
    private static ServerLevel findLevel(MinecraftServer server, String key) {
        for (ServerLevel level : server.getAllLevels()) {
            if (level.dimension().location().toString().equals(key)) {
                return level;
            }
        }
        return null;
    }

    private static void toggleVanish(MinecraftServer server, UUID uuid) {
        ServerPlayer target = getPlayer(server, uuid);
        if (target != null) {
            VanishManager.toggle(target);
        }
    }

    /** 0-2 for overworld / nether / end, 3 for everything else (sort key for the dimension list) */
    private static int vanillaOrder(String key) {
        return switch (key) {
            case "minecraft:overworld"  -> 0;
            case "minecraft:the_nether" -> 1;
            case "minecraft:the_end"    -> 2;
            default -> 3;
        };
    }
}
