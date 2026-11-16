package com.gugas749.abysscore.commands.subRegisters;

import com.gugas749.abysscore.Constants;
import com.gugas749.abysscore.api.permission.AbyssPermissionHandler;
import com.gugas749.abysscore.api.permission.AbyssPermissionLevel;
import com.gugas749.abysscore.api.weather.AbyssWeather;
import com.gugas749.abysscore.api.weather.AbyssWeatherSettings;
import com.gugas749.abysscore.network.weather.WeatherPanelHandlers;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.BoolArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;

import java.util.Locale;
import java.util.function.BiFunction;

/**
 * /abysscore weather ...   (ADMIN)
 *   panel                                    - open the weather panel
 *   status                                   - rules, cycle and the weather now
 *   set <clear|rain|thunder> [seconds]       - the weather now (no seconds = random length)
 *   cycle <true|false>                       - the doWeatherCycle game rule
 *   rain|thunder|lightning <true|false>      - what may happen
 *   clouds|precipitation <true|false>        - what every player sees
 *   reset                                    - everything back to vanilla
 */
public class ACWeatherCommands {

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("abysscore")
                .then(Commands.literal("weather")
                        .requires(source -> AbyssPermissionHandler.sourceHas(source, AbyssPermissionLevel.ADMIN))
                        .then(Commands.literal("panel").executes(ctx -> {
                            WeatherPanelHandlers.open(ctx.getSource().getPlayerOrException());
                            return 1;
                        }))
                        .then(Commands.literal("status").executes(ACWeatherCommands::status))
                        .then(Commands.literal("set")
                                .then(type(AbyssWeather.Type.CLEAR))
                                .then(type(AbyssWeather.Type.RAIN))
                                .then(type(AbyssWeather.Type.THUNDER)))
                        .then(Commands.literal("cycle")
                                .then(Commands.argument("value", BoolArgumentType.bool()).executes(ctx -> {
                                    boolean on = BoolArgumentType.getBool(ctx, "value");
                                    AbyssWeather.setWeatherCycle(ctx.getSource().getServer(), on);
                                    return changed(ctx, "cycle", on);
                                })))
                        .then(rule("rain", AbyssWeatherSettings::withRain))
                        .then(rule("thunder", AbyssWeatherSettings::withThunder))
                        .then(rule("lightning", AbyssWeatherSettings::withLightning))
                        .then(rule("clouds", AbyssWeatherSettings::withClouds))
                        .then(rule("precipitation", AbyssWeatherSettings::withPrecipitation))
                        .then(Commands.literal("reset").executes(ctx -> {
                            AbyssWeather.set(ctx.getSource().getServer(), AbyssWeatherSettings.DEFAULT);
                            AbyssWeather.setWeatherCycle(ctx.getSource().getServer(), true);
                            ctx.getSource().sendSuccess(() -> Component.translatable("command.abysscore.weather.reset"), true);
                            return 1;
                        }))
                )
        );

        Constants.LOG.info("[AbyssCore] Registered: /abysscore weather <panel|status|set|cycle|rain|thunder|lightning|clouds|precipitation|reset>");
    }

    private static LiteralArgumentBuilder<CommandSourceStack> type(AbyssWeather.Type type) {
        String name = type.name().toLowerCase(Locale.ROOT);
        return Commands.literal(name)
                .executes(ctx -> setWeather(ctx, type, 0))
                .then(Commands.argument("seconds", IntegerArgumentType.integer(1, 1_000_000))
                        .executes(ctx -> setWeather(ctx, type, IntegerArgumentType.getInteger(ctx, "seconds") * 20)));
    }

    private static LiteralArgumentBuilder<CommandSourceStack> rule(String name,
            BiFunction<AbyssWeatherSettings, Boolean, AbyssWeatherSettings> with) {
        return Commands.literal(name)
                .then(Commands.argument("value", BoolArgumentType.bool()).executes(ctx -> {
                    boolean on = BoolArgumentType.getBool(ctx, "value");
                    AbyssWeather.set(ctx.getSource().getServer(), with.apply(AbyssWeather.settings(), on));
                    return changed(ctx, name, on);
                }));
    }

    private static int setWeather(CommandContext<CommandSourceStack> ctx, AbyssWeather.Type type, int ticks) {
        AbyssWeather.setWeather(ctx.getSource().getServer(), type, ticks);
        AbyssWeather.Type now = AbyssWeather.current(ctx.getSource().getServer());
        ctx.getSource().sendSuccess(() -> Component.translatable("command.abysscore.weather.set",
                Component.translatable("gui.abysscore.weather.type." + now.name().toLowerCase(Locale.ROOT))), true);
        return 1;
    }

    private static int changed(CommandContext<CommandSourceStack> ctx, String rule, boolean on) {
        ctx.getSource().sendSuccess(() -> Component.translatable("command.abysscore.weather.changed",
                Component.translatable("gui.abysscore.weather." + rule),
                Component.translatable(on ? "options.on" : "options.off")), true);
        return 1;
    }

    private static int status(CommandContext<CommandSourceStack> ctx) {
        var server = ctx.getSource().getServer();
        AbyssWeatherSettings s = AbyssWeather.settings();
        ctx.getSource().sendSuccess(() -> Component.translatable("command.abysscore.weather.status",
                Component.translatable("gui.abysscore.weather.type." + AbyssWeather.current(server).name().toLowerCase(Locale.ROOT)),
                String.valueOf(AbyssWeather.remainingTicks(server) / 20),
                onOff(AbyssWeather.weatherCycle(server)), onOff(s.rain()), onOff(s.thunder()), onOff(s.lightning()),
                onOff(s.clouds()), onOff(s.precipitation())), false);
        return 1;
    }

    private static Component onOff(boolean on) {
        return Component.translatable(on ? "options.on" : "options.off");
    }
}
