package com.gugas749.abysscore.api.command;

import com.mojang.brigadier.CommandDispatcher;
import net.minecraft.commands.CommandSourceStack;

import java.util.List;

public abstract class AbyssCommandRegistrar {
    protected abstract List<AbyssCommand> commands();

    /** Called from the loader's RegisterCommandsEvent handler */
    public void registerAll(CommandDispatcher<CommandSourceStack> dispatcher) {
        commands().forEach(cmd -> cmd.register(dispatcher));
    }
}
