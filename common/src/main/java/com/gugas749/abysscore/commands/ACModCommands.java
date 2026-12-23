package com.gugas749.abysscore.commands;

import com.gugas749.abysscore.AbyssCoreReload;
import com.gugas749.abysscore.api.permission.AbyssPermissionHandler;
import com.gugas749.abysscore.api.permission.AbyssPermissionLevel;
import com.gugas749.abysscore.commands.subRegisters.*;
import com.gugas749.abysscore.features.chat.ACChatLockListener;
import com.gugas749.abysscore.network.AbyssNetwork;
import com.gugas749.abysscore.network.menu.MenuPacketHandlers;
import com.mojang.brigadier.CommandDispatcher;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

public class ACModCommands {
    /** Loader hook: RegisterCommandsEvent */
    public static void registerAll(CommandDispatcher<CommandSourceStack> dispatcher) {
        register(dispatcher);

        ACBindCommands.register(dispatcher);
        ACBlindCommands.register(dispatcher);
        ACBulkCommands.register(dispatcher);
        ACCorruptionCommands.register(dispatcher);
        ACDimenCommands.register(dispatcher);
        ACDimenSettingsCommands.register(dispatcher);
        ACGodCommands.register(dispatcher);
        ACHelpCommands.register(dispatcher);
        ACPermissionCommands.register(dispatcher);
        ACRegionCommands.register(dispatcher);
        ACSkyCommands.register(dispatcher);
        ACVanishCommands.register(dispatcher);
        ACVfxCommands.register(dispatcher);
        ACVoicesCommands.register(dispatcher);
        ACWeatherCommands.register(dispatcher);
    }

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(
                Commands.literal("abysscore")
                        .requires(source -> AbyssPermissionHandler.sourceHas(source, AbyssPermissionLevel.MODERATOR))
                        .executes(ctx -> {
                            if (!(ctx.getSource().getEntity() instanceof ServerPlayer player)) {
                                return 0;
                            }
                            AbyssNetwork.sendToPlayer(player,
                                    MenuPacketHandlers.buildMenuPacket(player));
                            return 1;
                        })

                        // /abysscore reload: every AbyssCore file, no restart needed
                        .then(Commands.literal("reload")
                                .requires(source -> AbyssPermissionHandler.sourceHas(source, AbyssPermissionLevel.ADMIN))
                                .executes(ctx -> {
                                    var result = AbyssCoreReload.reloadAll(ctx.getSource().getServer());
                                    ctx.getSource().sendSuccess(() -> Component.translatable(
                                            "message.abysscore.reload.done",
                                            String.join(", ", result.loaded())), true);
                                    if (!result.failed().isEmpty()) {
                                        ctx.getSource().sendFailure(Component.translatable(
                                                "message.abysscore.reload.failed",
                                                String.join(", ", result.failed())));
                                    }
                                    return result.failed().isEmpty() ? 1 : 0;
                                })
                        )

                        .then(Commands.literal("chat")
                                .requires(source -> AbyssPermissionHandler.sourceHas(source, AbyssPermissionLevel.ADMIN))
                                .executes(ctx -> {
                                    if (!(ctx.getSource().getEntity() instanceof ServerPlayer player)) {
                                        return 0;
                                    }
                                    ACChatLockListener.toggleAdminMute(player.getUUID());
                                    boolean muted = ACChatLockListener.isAdminMuted(player.getUUID());
                                    ctx.getSource().sendSuccess(
                                            () -> Component.literal("[AbyssCore] Your chat is now "
                                                    + (muted ? "muted" : "active") + "."),
                                            false);
                                    return 1;
                                })
                        )
        );
    }
}
