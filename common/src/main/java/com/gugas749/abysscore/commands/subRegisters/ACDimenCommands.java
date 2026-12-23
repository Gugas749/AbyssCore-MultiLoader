package com.gugas749.abysscore.commands.subRegisters;

import com.gugas749.abysscore.network.AbyssNetwork;
import com.gugas749.abysscore.api.permission.AbyssPermissionHandler;
import com.gugas749.abysscore.api.permission.AbyssPermissionLevel;
import com.gugas749.abysscore.features.dimen.ACDimensionManager;
import com.gugas749.abysscore.features.dimen.ACDimensionTeleport;
import com.gugas749.abysscore.network.dimen.OpenDimenCreateScreenPacket;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.commands.arguments.ResourceLocationArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

import java.util.ArrayList;
import javax.annotation.Nullable;
import java.util.List;
import java.util.function.Predicate;

public class ACDimenCommands {
    private static final Predicate<CommandSourceStack> ADMIN =
            source -> AbyssPermissionHandler.sourceHas(source, AbyssPermissionLevel.ADMIN);



    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(
            Commands.literal("abysscore")
                // ADMIN on each sub-literal: Brigadier keeps only the first .requires of a shared node, and
                // "abysscore" / "dimen" are shared (dimen settings is MODERATOR)
                .then(Commands.literal("dimen")

                    // tp
                    .then(Commands.literal("tp")
                        .requires(ADMIN)
                        .then(Commands.argument("dimension", ResourceLocationArgument.id())
                            .suggests((ctx, builder) -> SharedSuggestionProvider.suggest(
                                getAllLoadedDimKeys(ctx.getSource().getServer()), builder
                            ))
                            .executes(ACDimenCommands::executeTp)
                            .then(Commands.argument("players", EntityArgument.players())
                                .executes(ACDimenCommands::executePull)
                            )
                        )
                    )

                    // list
                    .then(Commands.literal("list")
                        .requires(ADMIN)
                        .executes(ACDimenCommands::executeList)
                    )

                    // create
                    .then(Commands.literal("create")
                        .requires(ADMIN)
                        .executes(ACDimenCommands::executeCreate)
                    )

                    // unload
                    .then(Commands.literal("unload")
                        .requires(ADMIN)
                        .then(Commands.argument("dimension", ResourceLocationArgument.id())
                            .suggests((ctx, builder) -> SharedSuggestionProvider.suggest(
                                getUnloadableDimKeys(ctx.getSource().getServer()), builder
                            ))
                            .executes(ACDimenCommands::executeUnload)
                        )
                    )

                    // load
                    .then(Commands.literal("load")
                        .requires(ADMIN)
                        .then(Commands.argument("dimension", ResourceLocationArgument.id())
                            .suggests((ctx, builder) -> SharedSuggestionProvider.suggest(
                                getManagedUnloadedDimNames(ctx.getSource().getServer()), builder
                            ))
                            .executes(ACDimenCommands::executeLoad)
                        )
                    )

                    // remove
                    .then(Commands.literal("remove")
                        .requires(ADMIN)
                        .then(Commands.argument("dimension", ResourceLocationArgument.id())
                            .suggests((ctx, builder) -> SharedSuggestionProvider.suggest(
                                getManagedDimNames(), builder
                            ))
                            .executes(ACDimenCommands::executeRemove)
                        )
                    )
                )
        );
    }



    // /abysscore dimen tp <dimension>

    private static int executeTp(CommandContext<CommandSourceStack> ctx) {
        CommandSourceStack source = ctx.getSource();
        String dimArg = ResourceLocationArgument.getId(ctx, "dimension").toString();

        if (!(source.getEntity() instanceof ServerPlayer player)) {
            source.sendFailure(Component.translatable("message.abysscore.dimen.player_only"));
            return 0;
        }

        MinecraftServer server = source.getServer();

        // Accepts "the_nether", "minecraft:the_nether" or "my_world" -> "abysscore:my_world"
        ServerLevel target = findLevel(server, dimArg);

        if (target == null) {
            source.sendFailure(Component.translatable("message.abysscore.dimen.not_found_or_unloaded", dimArg));
            return 0;
        }

        if (!ACDimensionTeleport.send(player, target)) {
            source.sendFailure(Component.translatable("message.abysscore.dimen.pull_failed", player.getName(), dimArg));
            return 0;
        }

        source.sendSuccess(
            () -> Component.translatable("message.abysscore.dimen.teleported",
                target.dimension().location().toString()),
            false
        );
        return 1;
    }



    // /abysscore dimen tp <dimension> <players>

    private static int executePull(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        CommandSourceStack source = ctx.getSource();
        String dimArg = ResourceLocationArgument.getId(ctx, "dimension").toString();
        ServerLevel level = findLevel(source.getServer(), dimArg);
        if (level == null) {
            source.sendFailure(Component.translatable("message.abysscore.dimen.not_found_or_unloaded", dimArg));
            return 0;
        }

        String key = level.dimension().location().toString();
        int moved = 0;
        for (ServerPlayer target : EntityArgument.getPlayers(ctx, "players")) {
            boolean arrived = source.getEntity() instanceof ServerPlayer staff
                    ? ACDimensionTeleport.pull(staff, target, level) : ACDimensionTeleport.send(target, level);
            if (arrived) {
                moved++;
                source.sendSuccess(() -> Component.translatable("message.abysscore.dimen.pulled", target.getName(), key), true);
            } else {
                source.sendFailure(Component.translatable("message.abysscore.dimen.pull_failed", target.getName(), key));
            }
        }
        return moved;
    }



    // /abysscore dimen list

    private static int executeList(CommandContext<CommandSourceStack> ctx) {
        CommandSourceStack source = ctx.getSource();
        MinecraftServer server = source.getServer();

        source.sendSuccess(
            () -> Component.translatable("message.abysscore.dimen.list_header"),
            false
        );

        // All loaded levels - vanilla + modded + AbyssCore
        server.getAllLevels().forEach(level -> {
            String key = level.dimension().location().toString();
            String stateTag = "";

            if (managedName(level.dimension().location()) != null) {
                stateTag = " [abysscore]";
            }

            final String line = "  " + key + stateTag;
            source.sendSuccess(() -> Component.literal(line), false);
        });

        ACDimensionManager.getAll().forEach(data -> {
            if (ACDimensionManager.findLevel(server, data.name) == null) {
                source.sendSuccess(() -> Component.literal("  abysscore:" + data.name + " [unloaded]"), false);
            }
        });

        return 1;
    }



    // /abysscore dimen create

    private static int executeCreate(CommandContext<CommandSourceStack> ctx) {
        CommandSourceStack source = ctx.getSource();

        if (!(source.getEntity() instanceof ServerPlayer player)) {
            source.sendFailure(Component.translatable("message.abysscore.dimen.player_only"));
            return 0;
        }

        AbyssNetwork.sendToPlayer(player, new OpenDimenCreateScreenPacket());
        return 1;
    }



    // /abysscore dimen unload <dimension>

    private static int executeUnload(CommandContext<CommandSourceStack> ctx) {
        CommandSourceStack source = ctx.getSource();
        String dimArg  = ResourceLocationArgument.getId(ctx, "dimension").toString();
        String dimName = managedName(ResourceLocationArgument.getId(ctx, "dimension"));

        if (isVanillaDim(dimArg)) {
            source.sendFailure(Component.translatable("message.abysscore.dimen.cannot_unload_vanilla", dimArg));
            return 0;
        }
        if (dimName == null) {
            source.sendFailure(Component.translatable("message.abysscore.dimen.cannot_unload_external", dimArg));
            return 0;
        }
        if (!ACDimensionManager.unload(dimName, source.getServer(), ok -> report(source, ok, "unloaded", dimName))) {
            source.sendFailure(Component.translatable("message.abysscore.dimen.not_found_or_unloaded", dimArg));
            return 0;
        }
        return 1;
    }



    // /abysscore dimen load <dimension>

    private static int executeLoad(CommandContext<CommandSourceStack> ctx) {
        CommandSourceStack source = ctx.getSource();
        String dimArg  = ResourceLocationArgument.getId(ctx, "dimension").toString();
        String dimName = managedName(ResourceLocationArgument.getId(ctx, "dimension"));

        if (dimName == null
                || !ACDimensionManager.load(dimName, source.getServer(), ok -> report(source, ok, "loaded", dimName))) {
            source.sendFailure(Component.translatable("message.abysscore.dimen.not_found_or_loaded", dimArg));
            return 0;
        }
        return 1;
    }



    // /abysscore dimen remove <dimension>

    private static int executeRemove(CommandContext<CommandSourceStack> ctx) {
        CommandSourceStack source = ctx.getSource();
        String dimArg  = ResourceLocationArgument.getId(ctx, "dimension").toString();
        String dimName = managedName(ResourceLocationArgument.getId(ctx, "dimension"));

        if (!(source.getEntity() instanceof ServerPlayer player)) {
            source.sendFailure(Component.translatable("message.abysscore.dimen.player_only"));
            return 0;
        }

        if (isVanillaDim(dimArg)) {
            source.sendFailure(Component.translatable("message.abysscore.dimen.cannot_remove_vanilla", dimArg));
            return 0;
        }

        if (dimName == null) {
            source.sendFailure(Component.translatable("message.abysscore.dimen.not_found", dimArg));
            return 0;
        }

        if (!ACDimensionManager.hasPendingConfirm(player.getUUID(), dimName)) {
            ACDimensionManager.startRemoveConfirm(player.getUUID(), dimName);
            source.sendSuccess(
                    () -> Component.translatable("message.abysscore.dimen.remove_confirm", dimArg),
                    false
            );
            return 0;
        }

        if (!ACDimensionManager.delete(dimName, source.getServer(), ok -> report(source, ok, "removed", dimName))) {
            source.sendFailure(Component.translatable("message.abysscore.dimen.remove_failed", dimArg));
            return 0;
        }
        return 1;
    }



    // Helpers

    /** Runs at the end of the tick, when the level was really opened or closed */
    private static void report(CommandSourceStack source, boolean ok, String action, String name) {
        if (ok) {
            source.sendSuccess(() -> Component.translatable("message.abysscore.dimen." + action, name), true);
        } else {
            source.sendFailure(Component.translatable("message.abysscore.dimen.action_failed", name));
        }
    }

    /** "abysscore:x" or just "x" -> "x" if AbyssCore made it, otherwise null (other mods' dimensions) */
    @Nullable
    private static String managedName(ResourceLocation id) {
        boolean ours = id.getNamespace().equals("abysscore") || id.getNamespace().equals("minecraft");
        return ours && ACDimensionManager.exists(id.getPath()) ? id.getPath() : null;
    }

    private static ServerLevel findLevel(MinecraftServer server, String dimArg) {
        for (ServerLevel level : server.getAllLevels()) {
            String key = level.dimension().location().toString();
            String path = level.dimension().location().getPath();

            if (key.equals(dimArg) || path.equals(dimArg)
                    || key.equals("minecraft:" + dimArg)
                    || key.equals("abysscore:" + dimArg)) {
                return level;
            }
        }
        return null;
    }

    private static List<String> getAllLoadedDimKeys(MinecraftServer server) {
        List<String> keys = new ArrayList<>();
        server.getAllLevels().forEach(l -> keys.add(l.dimension().location().toString()));
        return keys;
    }

    private static List<String> getManagedDimNames() {
        return ACDimensionManager.getAll().stream()
            .map(d -> d.name)
            .toList();
    }

    private static List<String> getManagedUnloadedDimNames(MinecraftServer server) {
        return ACDimensionManager.getAll().stream()
            .filter(d -> ACDimensionManager.findLevel(server, d.name) == null)
            .map(d -> d.name)
            .toList();
    }

    private static boolean isVanillaDim(String name) {
        return name.equals("overworld") || name.equals("the_nether") || name.equals("the_end")
            || name.equals("minecraft:overworld") || name.equals("minecraft:the_nether")
            || name.equals("minecraft:the_end");
    }

    private static List<String> getUnloadableDimKeys(MinecraftServer server) {
        List<String> keys = new ArrayList<>();
        server.getAllLevels().forEach(level -> {
            String key = level.dimension().location().toString();
            if (!isVanillaDim(key)) {
                keys.add(key);
            }
        });
        return keys;
    }
}
