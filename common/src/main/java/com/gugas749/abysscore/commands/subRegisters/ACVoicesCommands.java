package com.gugas749.abysscore.commands.subRegisters;

import com.gugas749.abysscore.Constants;
import com.gugas749.abysscore.api.permission.AbyssPermissionHandler;
import com.gugas749.abysscore.api.permission.AbyssPermissionLevel;
import com.gugas749.abysscore.api.voices.AbyssVoiceSpec;
import com.gugas749.abysscore.api.voices.AbyssVoices;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

/**
 * /abysscore voices ...   (ADMIN)
 *   <targets> [count] [RRGGBB] [text]   - whispers on their screens (no text = random built-in whispers;
 *                                         several texts separated with '|')
 *   clear <targets>
 */
public class ACVoicesCommands {

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("abysscore")
                .then(Commands.literal("voices")
                        .requires(source -> AbyssPermissionHandler.sourceHas(source, AbyssPermissionLevel.ADMIN))
                        .then(Commands.literal("clear")
                                .then(Commands.argument("targets", EntityArgument.players()).executes(ctx -> {
                                    Collection<ServerPlayer> targets = EntityArgument.getPlayers(ctx, "targets");
                                    for (ServerPlayer p : targets) AbyssVoices.clear(p);
                                    ctx.getSource().sendSuccess(() -> Component.translatable("command.abysscore.voices.cleared",
                                            String.valueOf(targets.size())), true);
                                    return targets.size();
                                })))
                        .then(Commands.argument("targets", EntityArgument.players())
                                .executes(ctx -> send(ctx, 1, null, null))
                                .then(Commands.argument("count", IntegerArgumentType.integer(1, AbyssVoiceSpec.MAX_COUNT))
                                        .executes(ctx -> send(ctx, IntegerArgumentType.getInteger(ctx, "count"), null, null))
                                        .then(Commands.argument("color", StringArgumentType.word())
                                                .executes(ctx -> send(ctx, IntegerArgumentType.getInteger(ctx, "count"),
                                                        StringArgumentType.getString(ctx, "color"), null))
                                                .then(Commands.argument("text", StringArgumentType.greedyString())
                                                        .executes(ctx -> send(ctx, IntegerArgumentType.getInteger(ctx, "count"),
                                                                StringArgumentType.getString(ctx, "color"),
                                                                StringArgumentType.getString(ctx, "text")))))))
                )
        );

        Constants.LOG.info("[AbyssCore] Registered: /abysscore voices <targets> [count] [color] [text] | clear <targets>");
    }

    private static int send(CommandContext<CommandSourceStack> ctx, int count, String color, String text) throws CommandSyntaxException {
        AbyssVoiceSpec spec = AbyssVoiceSpec.DEFAULT.withCount(count).withInterval(count > 1 ? 10 : 0);
        if (color != null) {
            String c = color.startsWith("#") ? color.substring(1) : color.startsWith("0x") ? color.substring(2) : color;
            try {
                if (c.length() != 6) throw new NumberFormatException();
                spec = spec.withColor(Integer.parseInt(c, 16));
            } catch (NumberFormatException e) {
                ctx.getSource().sendFailure(Component.translatable("command.abysscore.sky.bad_color", color));
                return 0;
            }
        }
        if (text != null) {
            List<String> lines = new ArrayList<>();
            for (String s : text.split("\\|")) if (!s.isBlank()) lines.add(s.trim());
            spec = spec.withLines(lines);
        }
        Collection<ServerPlayer> targets = EntityArgument.getPlayers(ctx, "targets");
        AbyssVoices.send(targets, spec);
        int n = spec.count();
        ctx.getSource().sendSuccess(() -> Component.translatable("command.abysscore.voices.sent",
                String.valueOf(n), String.valueOf(targets.size())), true);
        return targets.size();
    }
}
