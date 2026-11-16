package com.gugas749.abysscore.client.gui.demo;

import com.gugas749.abysscore.api.permission.AbyssClientPermission;
import com.gugas749.abysscore.api.permission.AbyssPermissionLevel;
import com.mojang.brigadier.CommandDispatcher;
import net.minecraft.client.Minecraft;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;

/** /abyssgui - a CLIENT command that opens the GUI demo for staff. */
public final class AbyssGuiDemoCommand {

    private AbyssGuiDemoCommand() {}

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("abyssgui").executes(ctx -> {
            if (!AbyssClientPermission.has(AbyssPermissionLevel.MODERATOR)) {
                ctx.getSource().sendFailure(Component.translatable("gui.abysscore.no_permission"));
                return 0;
            }
            // The chat screen closes after the command; tell() opens ours next frame.
            Minecraft mc = Minecraft.getInstance();
            mc.tell(() -> mc.setScreen(new AbyssGuiDemoScreen()));
            return 1;
        }));
    }
}
