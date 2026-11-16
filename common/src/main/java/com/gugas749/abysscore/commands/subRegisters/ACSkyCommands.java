package com.gugas749.abysscore.commands.subRegisters;

import com.gugas749.abysscore.Constants;
import com.gugas749.abysscore.api.permission.AbyssPermissionHandler;
import com.gugas749.abysscore.api.permission.AbyssPermissionLevel;
import com.gugas749.abysscore.api.sky.AbyssSky;
import com.gugas749.abysscore.api.sky.AbyssSkySpec;
import com.gugas749.abysscore.network.sky.SkyPanelHandlers;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.FloatArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.ArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.DimensionArgument;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

import java.util.Collection;

/**
 * /abysscore sky ...   (ADMIN)
 *   panel                                              - open the sky panel
 *   presets                                            - list the presets
 *   player <targets> preset <name> [seconds]           - personal sky (0 / none = until cleared)
 *   player <targets> color <RRGGBB> [strength] [seconds]
 *   player <targets> clear
 *   dimension <dimension> preset <name>                - saved dimension sky
 *   dimension <dimension> color <RRGGBB> [strength]
 *   dimension <dimension> clear
 */
public class ACSkyCommands {

    private static final SuggestionProvider<CommandSourceStack> PRESETS =
            (ctx, b) -> SharedSuggestionProvider.suggest(AbyssSky.presets().keySet(), b);

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("abysscore")
                .then(Commands.literal("sky")
                        .requires(source -> AbyssPermissionHandler.sourceHas(source, AbyssPermissionLevel.ADMIN))

                        .then(Commands.literal("panel").executes(ctx -> {
                            SkyPanelHandlers.open(ctx.getSource().getPlayerOrException());
                            return 1;
                        }))

                        .then(Commands.literal("presets").executes(ACSkyCommands::listPresets))

                        .then(Commands.literal("player")
                                .then(Commands.argument("targets", EntityArgument.players())
                                        .then(Commands.literal("preset")
                                                .then(Commands.argument("name", StringArgumentType.word()).suggests(PRESETS)
                                                        .executes(ctx -> playerPreset(ctx, 0))
                                                        .then(Commands.argument("seconds", IntegerArgumentType.integer(0, 86400))
                                                                .executes(ctx -> playerPreset(ctx, IntegerArgumentType.getInteger(ctx, "seconds"))))))
                                        .then(Commands.literal("color")
                                                .then(colorArgs(true)))
                                        .then(Commands.literal("clear").executes(ACSkyCommands::playerClear))))

                        .then(Commands.literal("dimension")
                                .then(Commands.argument("dimension", DimensionArgument.dimension())
                                        .then(Commands.literal("preset")
                                                .then(Commands.argument("name", StringArgumentType.word()).suggests(PRESETS)
                                                        .executes(ACSkyCommands::dimensionPreset)))
                                        .then(Commands.literal("color")
                                                .then(colorArgs(false)))
                                        .then(Commands.literal("clear").executes(ACSkyCommands::dimensionClear))))
                )
        );

        Constants.LOG.info("[AbyssCore] Registered: /abysscore sky <panel|presets|player|dimension>");
    }

    /** <RRGGBB> [strength] (+ [seconds] for players). */
    private static ArgumentBuilder<CommandSourceStack, ?> colorArgs(boolean player) {
        var strength = Commands.argument("strength", FloatArgumentType.floatArg(0, 1))
                .executes(ctx -> color(ctx, player, FloatArgumentType.getFloat(ctx, "strength"), 0));
        if (player) {
            strength.then(Commands.argument("seconds", IntegerArgumentType.integer(0, 86400))
                    .executes(ctx -> color(ctx, true, FloatArgumentType.getFloat(ctx, "strength"),
                            IntegerArgumentType.getInteger(ctx, "seconds"))));
        }
        return Commands.argument("rgb", StringArgumentType.word())
                .executes(ctx -> color(ctx, player, 0.85f, 0))
                .then(strength);
    }

    // -- Handlers -------------------------------------------------------------

    private static int listPresets(CommandContext<CommandSourceStack> ctx) {
        String names = String.join(", ", AbyssSky.presets().keySet());
        ctx.getSource().sendSuccess(() -> Component.translatable("command.abysscore.sky.presets",
                names.isEmpty() ? "-" : names), false);
        return AbyssSky.presets().size();
    }

    private static AbyssSkySpec presetOrFail(CommandContext<CommandSourceStack> ctx) {
        String name = StringArgumentType.getString(ctx, "name");
        AbyssSkySpec spec = AbyssSky.preset(name);
        if (spec == null) ctx.getSource().sendFailure(Component.translatable("command.abysscore.sky.no_preset", name));
        return spec;
    }

    private static int playerPreset(CommandContext<CommandSourceStack> ctx, int seconds) throws CommandSyntaxException {
        AbyssSkySpec spec = presetOrFail(ctx);
        if (spec == null) return 0;
        return applyToPlayers(ctx, spec, seconds);
    }

    private static int applyToPlayers(CommandContext<CommandSourceStack> ctx, AbyssSkySpec spec, int seconds) throws CommandSyntaxException {
        Collection<ServerPlayer> targets = EntityArgument.getPlayers(ctx, "targets");
        AbyssSky.set(targets, spec, seconds * 20);
        ctx.getSource().sendSuccess(() -> Component.translatable("command.abysscore.sky.player_set",
                String.valueOf(targets.size()), AbyssSkySpec.hex(spec.sky())), true);
        return targets.size();
    }

    private static int playerClear(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        Collection<ServerPlayer> targets = EntityArgument.getPlayers(ctx, "targets");
        for (ServerPlayer p : targets) AbyssSky.clear(p);
        ctx.getSource().sendSuccess(() -> Component.translatable("command.abysscore.sky.player_clear",
                String.valueOf(targets.size())), true);
        return targets.size();
    }

    private static int color(CommandContext<CommandSourceStack> ctx, boolean player, float strength, int seconds)
            throws CommandSyntaxException {
        int rgb;
        String text = StringArgumentType.getString(ctx, "rgb");
        try {
            rgb = AbyssSkySpec.parseColor(text);
        } catch (NumberFormatException e) {
            rgb = AbyssSkySpec.AUTO;
        }
        if (rgb == AbyssSkySpec.AUTO) {
            ctx.getSource().sendFailure(Component.translatable("command.abysscore.sky.bad_color", text));
            return 0;
        }
        AbyssSkySpec spec = AbyssSkySpec.tint(rgb, strength);
        return player ? applyToPlayers(ctx, spec, seconds) : setDimension(ctx, spec);
    }

    private static int dimensionPreset(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        AbyssSkySpec spec = presetOrFail(ctx);
        return spec == null ? 0 : setDimension(ctx, spec);
    }

    private static int dimensionClear(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        return setDimension(ctx, null);
    }

    private static int setDimension(CommandContext<CommandSourceStack> ctx, AbyssSkySpec spec) throws CommandSyntaxException {
        ResourceLocation dim = DimensionArgument.getDimension(ctx, "dimension").dimension().location();
        AbyssSky.setDimension(ctx.getSource().getServer(), dim, spec);
        ctx.getSource().sendSuccess(() -> spec == null
                ? Component.translatable("command.abysscore.sky.dimension_clear", dim.toString())
                : Component.translatable("command.abysscore.sky.dimension_set", dim.toString(), AbyssSkySpec.hex(spec.sky())), true);
        return 1;
    }
}
