package com.gugas749.abysscore.network.menu;

import com.gugas749.abysscore.api.permission.AbyssPermissionHandler;
import com.gugas749.abysscore.api.permission.AbyssPermissionLevel;
import com.gugas749.abysscore.commands.subRegisters.ACGodCommands;
import com.gugas749.abysscore.features.bind.BindManager;
import com.gugas749.abysscore.features.blind.ACBlindManager;
import com.gugas749.abysscore.features.bulk.BulkCommandManager;
import com.gugas749.abysscore.features.dimen.ACDimensionManager;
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
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.levelgen.Heightmap;
import com.gugas749.abysscore.api.network.AbyssPacketContext;

import java.util.*;

public class MenuPacketHandlers {

    // -- Build packet ----------------------------------------------------------

    public static OpenMainMenuPacket buildMenuPacket(ServerPlayer viewer) {
        var server = viewer.getServer();

        // Players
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

        // Titles
        List<OpenMainMenuPacket.TitleEntry> titles = ACTitleManager.getAll().stream()
                .map(t -> new OpenMainMenuPacket.TitleEntry(
                        t.id, t.name, t.titleText, t.subtitleText, t.fadeIn, t.stay, t.fadeOut))
                .toList();

        // Dims - every loaded level (vanilla first, then by id), then the managed ones
        // that are not loaded right now (pending create / unloaded).
        List<String> loaded = new ArrayList<>();
        server.getAllLevels().forEach(level -> loaded.add(level.dimension().location().toString()));
        loaded.sort(Comparator.comparingInt(MenuPacketHandlers::vanillaOrder).thenComparing(Comparator.naturalOrder()));

        List<OpenMainMenuPacket.DimEntry> dims = new ArrayList<>();
        for (String key : loaded) {
            // A loaded AbyssCore dim shows its registry state (e.g. PENDING_REMOVE until the restart)
            String state = key.startsWith("abysscore:")
                    ? ACDimensionManager.get(key.substring("abysscore:".length())).map(d -> d.state.name()).orElse("LOADED")
                    : "LOADED";
            dims.add(new OpenMainMenuPacket.DimEntry(key, state));
        }
        ACDimensionManager.getAll().forEach(d -> {
            String key = "abysscore:" + d.name;
            if (!loaded.contains(key)) dims.add(new OpenMainMenuPacket.DimEntry(key, d.state.name()));
        });

        // Help requests
        List<OpenMainMenuPacket.HelpEntry> help = ACHelpManager.getAll().stream()
                .map(r -> new OpenMainMenuPacket.HelpEntry(r.playerUUID, r.playerName, r.reason))
                .toList();

        // Bulk commands
        List<OpenMainMenuPacket.BulkEntry> bulk = BulkCommandManager.getAll().stream()
                .map(b -> new OpenMainMenuPacket.BulkEntry(b.name))
                .toList();

        // Bind slots (1-9)
        Map<Integer, String> binds = new LinkedHashMap<>();
        for (int i = 1; i <= 9; i++) {
            String bound = BindManager.getBinding(viewer.getUUID(), i);
            if (bound != null && !bound.isBlank()) binds.put(i, bound);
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

    // -- Handle action ---------------------------------------------------------

    /**
     * Which level each menu action needs.
     * vanish, dimensions -> ADMIN; everything else the menu does -> MODERATOR.
     */
    static AbyssPermissionLevel requiredLevel(MenuActionPacket.Action action) {
        return switch (action) {
            case TOGGLE_VANISH, TOGGLE_TEAM_VISIBILITY,
                 VANISH_SHOW_TO, VANISH_HIDE_FROM, VANISH_CLEAR, VANISH_SET_OPTION,
                 DIMEN_TP, DIMEN_CREATE -> AbyssPermissionLevel.ADMIN;
            default -> AbyssPermissionLevel.MODERATOR;
        };
    }

    public static void handleAction(MenuActionPacket packet, AbyssPacketContext ctx) {
        ctx.enqueueWork(() -> {
            if (!(ctx.player() instanceof ServerPlayer op)) return;
            if (!AbyssPermissionHandler.require(op, requiredLevel(packet.action()))) return;
            var server = op.getServer();

            switch (packet.action()) {
                // -- Player toggles --------------------------------------------
                case TOGGLE_VANISH -> toggleVanish(server, packet.targetUUID());
                case TOGGLE_GOD -> {
                    UUID uid = packet.targetUUID();
                    if (ACGodCommands.hasGodMode(uid)) ACGodCommands.godModePlayers().remove(uid);
                    else ACGodCommands.godModePlayers().add(uid);
                }
                case TOGGLE_BLIND -> {
                    ServerPlayer t = getPlayer(server, packet.targetUUID()); if (t == null) return;
                    if (ACBlindManager.isBlinded(t.getUUID())) ACBlindManager.unblind(t);
                    else ACBlindManager.blind(t);
                }
                // -- Title actions ---------------------------------------------
                case DELETE_TITLE -> ACTitleManager.delete(packet.stringArg1());
                case SEND_TITLE_ALL -> ACTitleManager.get(packet.stringArg1())
                        .ifPresent(t -> ACTitleManager.sendToAll(t, server));
                case SEND_TITLE_TAG -> ACTitleManager.get(packet.stringArg1())
                        .ifPresent(t -> ACTitleManager.sendToTag(t, packet.stringArg2(), server));
                case SEND_TITLE_TEAM -> ACTitleManager.get(packet.stringArg1())
                        .ifPresent(t -> ACTitleManager.sendToTeam(t, packet.stringArg2(), server));
                case SEND_TITLE_PLAYER -> {
                    ServerPlayer t = getPlayer(server, packet.targetUUID()); if (t == null) return;
                    ACTitleManager.get(packet.stringArg1())
                            .ifPresent(title -> ACTitleManager.sendTo(title, List.of(t)));
                }
                // -- Vanish ----------------------------------------------------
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
                    if (option != null) VanishManager.setOption(op, option, packet.intArg() != 0);
                }
                // -- Dimen -----------------------------------------------------
                case DIMEN_TP -> {
                    String dimKey = packet.stringArg1();
                    for (ServerLevel level : server.getAllLevels()) {
                        if (level.dimension().location().toString().equals(dimKey)) {
                            BlockPos at = arrivalPos(level);
                            op.teleportTo(level, at.getX() + 0.5, at.getY(), at.getZ() + 0.5,
                                    op.getYRot(), op.getXRot());
                            break;
                        }
                    }
                }
                // -- Player movement settings ----------------------------------
                case SET_MAY_FLY, SET_FLY_SPEED, SET_WALK_SPEED, RESET_MOVEMENT -> {
                    ServerPlayer t = getPlayer(server, packet.targetUUID()); if (t == null) return;
                    switch (packet.action()) {
                        case SET_MAY_FLY    -> ACMovementSettings.setMayFly(t, packet.intArg() != 0);
                        case SET_FLY_SPEED  -> ACMovementSettings.setFlySpeed(t, packet.intArg());
                        case SET_WALK_SPEED -> ACMovementSettings.setWalkSpeed(t, packet.intArg());
                        default             -> ACMovementSettings.reset(t);
                    }
                }
                // -- Help ------------------------------------------------------
                case HELP_ACCEPT -> ACHelpManager.accept(op, packet.targetUUID());
                // -- Bulk ------------------------------------------------------
                case BULK_RUN -> BulkCommandManager.get(packet.stringArg1()).ifPresent(bulk -> {
                    // Same rule as /abysscore run: the bulk command's own permLevel applies
                    if (!op.hasPermissions(bulk.permLevel)) {
                        op.sendSystemMessage(Component.translatable("message.abysscore.bulk.no_permission"));
                        return;
                    }
                    for (String cmd : bulk.commands) {
                        try {
                            op.getServer().getCommands().performPrefixedCommand(
                                    op.createCommandSourceStack(), cmd);
                        } catch (Exception ignored) {}
                    }
                });
                case BULK_BIND -> BindManager.setBinding(op.getUUID(),
                        packet.intArg(), packet.stringArg1());
                case BULK_UNBIND -> BindManager.setBinding(op.getUUID(), packet.intArg(), "");
            }
        });
    }

    // -- Handle save title -----------------------------------------------------

    public static void handleSaveTitle(SaveTitlePacket packet, AbyssPacketContext ctx) {
        ctx.enqueueWork(() -> {
            if (!(ctx.player() instanceof ServerPlayer op)) return;
            if (!AbyssPermissionHandler.require(op, AbyssPermissionLevel.MODERATOR)) return;
            ACTitle title = new ACTitle(
                    packet.id().isBlank() ? null : packet.id(),
                    packet.name(), packet.titleText(), packet.subtitleText(),
                    packet.fadeIn(), packet.stay(), packet.fadeOut());
            ACTitleManager.save(title);
        });
    }

    // -- Helpers ---------------------------------------------------------------

    private static ServerPlayer getPlayer(MinecraftServer server, UUID uuid) {
        return uuid != null ? server.getPlayerList().getPlayer(uuid) : null;
    }

    private static void toggleVanish(MinecraftServer server, UUID uuid) {
        ServerPlayer target = getPlayer(server, uuid);
        if (target != null) VanishManager.toggle(target);
    }

    /** 0-2 for overworld / nether / end, 3 for everything else (sort key for the dimension list). */
    private static int vanillaOrder(String key) {
        return switch (key) {
            case "minecraft:overworld"  -> 0;
            case "minecraft:the_nether" -> 1;
            case "minecraft:the_end"    -> 2;
            default -> 3;
        };
    }

    /**
     * Where the Dimensions tab "Teleport" lands. Every level shares the overworld's spawn x/z,
     * which in the Nether is usually inside netherrack and in the End usually over the void, so:
     * - levels with a ceiling (Nether): the highest spot under the roof with solid ground and 2 air blocks;
     * - open levels: the top block at spawn x/z, or at 0/0 if spawn x/z is void (End main island);
     * - nothing found: the raw shared spawn, as before.
     */
    private static BlockPos arrivalPos(ServerLevel level) {
        BlockPos spawn = level.getSharedSpawnPos();
        if (level.dimensionType().hasCeiling()) {
            // Start under the 5-block bedrock roof: it has air pockets you'd be stuck in
            BlockPos found = standingSpotBelow(level, spawn.getX(), spawn.getZ(),
                    level.getMinBuildHeight() + level.getLogicalHeight() - 7);
            return found != null ? found : spawn;
        }
        for (BlockPos column : List.of(spawn, BlockPos.ZERO)) {
            level.getChunk(column.getX() >> 4, column.getZ() >> 4);   // getHeight reads min height for unloaded chunks
            int top = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, column.getX(), column.getZ());
            if (top > level.getMinBuildHeight()) return new BlockPos(column.getX(), top, column.getZ());
        }
        return spawn;
    }

    /** Scans down from startY for solid, fluid-free ground with two air blocks above it. */
    @javax.annotation.Nullable
    private static BlockPos standingSpotBelow(ServerLevel level, int x, int z, int startY) {
        for (int y = startY; y > level.getMinBuildHeight(); y--) {
            BlockPos feet = new BlockPos(x, y, z);
            BlockPos ground = feet.below();
            if (level.getBlockState(feet).isAir() && level.getBlockState(feet.above()).isAir()
                    && level.getFluidState(ground).isEmpty()
                    && level.getBlockState(ground).isFaceSturdy(level, ground, Direction.UP)) {
                return feet;
            }
        }
        return null;
    }
}