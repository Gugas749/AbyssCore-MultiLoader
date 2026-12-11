package com.gugas749.abysscore.client;

import com.gugas749.abysscore.client.gui.demo.AbyssGuiDemoCommand;
import com.mojang.brigadier.CommandDispatcher;
import net.minecraft.commands.CommandSourceStack;

public final class ClientCommands {
    private ClientCommands() {
    }

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        CorruptionHudOverlay.registerCommand(dispatcher);   // /corruptionhud
        AbyssGuiDemoCommand.register(dispatcher);           // /abyssgui
    }
}
