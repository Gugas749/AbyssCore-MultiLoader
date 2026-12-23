package com.gugas749.abysscore.commands.subRegisters;

import com.gugas749.abysscore.Constants;
import com.gugas749.abysscore.api.permission.AbyssPermissionHandler;
import com.gugas749.abysscore.api.permission.AbyssPermissionLevel;
import com.gugas749.abysscore.features.dimen.ACDimensionData;
import com.gugas749.abysscore.features.dimen.ACDimensionManager;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.BoolArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.ResourceLocationArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.GameRules;

import java.util.ArrayList;
import java.util.List;

public class ACDimenSettingsCommands {
    // Boolean gamerules for tab completion
    private static final List<String> BOOL_GAMERULES = List.of(
            "doFireTick", "mobGriefing", "keepInventory", "doMobSpawning",
            "doMobLoot", "doTileDrops", "commandBlockOutput", "naturalRegeneration",
            "doDaylightCycle", "logAdminCommands", "showDeathMessages",
            "doWeatherCycle", "doLimitedCrafting", "doInsomnia",
            "doImmediateRespawn", "drowningDamage", "fallDamage", "fireDamage",
            "freezeDamage", "doPatrolSpawning", "doTraderSpawning",
            "doWardenSpawning", "forgiveDeadPlayers", "universalAnger",
            "announceAdvancements", "disableRaids", "doEntityDrops",
            "pvp", "sendCommandFeedback", "reducedDebugInfo"
    );

    // Integer gamerules for tab completion
    private static final List<String> INT_GAMERULES = List.of(
            "randomTickSpeed", "spawnRadius", "maxEntityCramming",
            "maxCommandChainLength", "playersSleepingPercentage"
    );



    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(
                Commands.literal("abysscore")
                        .requires(source -> AbyssPermissionHandler.sourceHas(source, AbyssPermissionLevel.MODERATOR))

                        .then(Commands.literal("dimen")
                                .then(Commands.literal("settings")

                                        .then(Commands.argument("dimension", ResourceLocationArgument.id())
                                                .suggests((ctx, builder) -> SharedSuggestionProvider.suggest(
                                                        getAllLoadedDimKeys(ctx.getSource().getServer()), builder
                                                ))

                                                .then(Commands.literal("list")
                                                        .executes(ACDimenSettingsCommands::executeList)
                                                )

                                                .then(Commands.literal("set")
                                                        .then(Commands.argument("gamerule", StringArgumentType.word())
                                                                .suggests((ctx, builder) -> {
                                                                    List<String> all = new ArrayList<>(BOOL_GAMERULES);
                                                                    all.addAll(INT_GAMERULES);
                                                                    return SharedSuggestionProvider.suggest(all, builder);
                                                                })

                                                                .then(Commands.argument("bool_value", BoolArgumentType.bool())
                                                                        .executes(ACDimenSettingsCommands::executeSetBool)
                                                                )

                                                                .then(Commands
                                                                        .argument("int_value", IntegerArgumentType.integer(0))
                                                                        .executes(ACDimenSettingsCommands::executeSetInt)
                                                                )
                                                        )
                                                )
                                        )
                                )
                        )
        );
    }



    // list

    private static int executeList(CommandContext<CommandSourceStack> ctx) {
        CommandSourceStack source = ctx.getSource();
        ResourceLocation dimId = ResourceLocationArgument.getId(ctx, "dimension");

        ServerLevel level = findLevel(source.getServer(), dimId.toString());
        if (level == null) {
            source.sendFailure(Component.translatable("message.abysscore.dimen.not_found_or_unloaded", dimId));
            return 0;
        }

        source.sendSuccess(
                () -> Component.literal("\u00a71[AbyssCore] \u00a7fGamerules for \u00a7e" + dimId + "\u00a7f:"),
                false
        );

        GameRules rules = level.getGameRules();

        GameRules.visitGameRuleTypes(new GameRules.GameRuleTypeVisitor() {
            @Override
            public <T extends GameRules.Value<T>> void visit(
                    GameRules.Key<T> key, GameRules.Type<T> type) {
                T value = rules.getRule(key);
                source.sendSuccess(
                        () -> Component.literal("  " + key.getId() + " : " + value.serialize()),
                        false
                );
            }
        });

        return 1;
    }



    // set bool

    private static int executeSetBool(CommandContext<CommandSourceStack> ctx) {
        CommandSourceStack source = ctx.getSource();
        ResourceLocation dimId = ResourceLocationArgument.getId(ctx, "dimension");
        String ruleName = StringArgumentType.getString(ctx, "gamerule");
        boolean value = BoolArgumentType.getBool(ctx, "bool_value");

        ServerLevel level = findLevel(source.getServer(), dimId.toString());
        if (level == null) {
            source.sendFailure(Component.translatable("message.abysscore.dimen.not_found_or_unloaded", dimId));
            return 0;
        }

        ACDimensionData data = managed(dimId);
        if (data != null) {
            return setOwnRule(source, data, dimId, ruleName, String.valueOf(value));
        }

        boolean[] found = {false};
        GameRules.visitGameRuleTypes(new GameRules.GameRuleTypeVisitor() {
            @Override
            public void visitBoolean(GameRules.Key<GameRules.BooleanValue> key,
                                     GameRules.Type<GameRules.BooleanValue> type) {
                if (key.getId().equals(ruleName)) {
                    level.getGameRules().getRule(key).set(value, null);
                    found[0] = true;
                    source.sendSuccess(
                            () -> Component.literal(
                                    "\u00a7e[AbyssCore] \u00a7fSet \u00a7e" + ruleName + "\u00a7f to \u00a7a" + value
                                            + "\u00a7f in the whole world (only AbyssCore dimensions have their own gamerules)."
                            ),
                            true
                    );
                }
            }
        });

        if (!found[0]) {
            source.sendFailure(Component.literal(
                    "[AbyssCore] '" + ruleName + "' is not a boolean gamerule. Use an integer value instead."
            ));
            return 0;
        }

        Constants.LOG.info("[AbyssCore] Set gamerule {} = {} in dimension {}",
                ruleName, value, dimId);
        return 1;
    }



    // set int

    private static int executeSetInt(CommandContext<CommandSourceStack> ctx) {
        CommandSourceStack source = ctx.getSource();
        ResourceLocation dimId = ResourceLocationArgument.getId(ctx, "dimension");
        String ruleName = StringArgumentType.getString(ctx, "gamerule");
        int value = IntegerArgumentType.getInteger(ctx, "int_value");

        ServerLevel level = findLevel(source.getServer(), dimId.toString());
        if (level == null) {
            source.sendFailure(Component.translatable("message.abysscore.dimen.not_found_or_unloaded", dimId));
            return 0;
        }

        ACDimensionData data = managed(dimId);
        if (data != null) {
            return setOwnRule(source, data, dimId, ruleName, String.valueOf(value));
        }

        boolean[] found = {false};
        GameRules.visitGameRuleTypes(new GameRules.GameRuleTypeVisitor() {
            @Override
            public void visitInteger(GameRules.Key<GameRules.IntegerValue> key,
                                     GameRules.Type<GameRules.IntegerValue> type) {
                if (key.getId().equals(ruleName)) {
                    level.getGameRules().getRule(key).set(value, null);
                    found[0] = true;
                    source.sendSuccess(
                            () -> Component.literal(
                                    "\u00a7e[AbyssCore] \u00a7fSet \u00a7e" + ruleName + "\u00a7f to \u00a7a" + value
                                            + "\u00a7f in the whole world (only AbyssCore dimensions have their own gamerules)."
                            ),
                            true
                    );
                }
            }
        });

        if (!found[0]) {
            source.sendFailure(Component.literal(
                    "[AbyssCore] '" + ruleName + "' is not an integer gamerule. Use a boolean value instead."
            ));
            return 0;
        }

        Constants.LOG.info("[AbyssCore] Set gamerule {} = {} in dimension {}",
                ruleName, value, dimId);
        return 1;
    }



    // Helpers

    private static ACDimensionData managed(ResourceLocation id) {
        return id.getNamespace().equals(Constants.MOD_ID) ? ACDimensionManager.get(id.getPath()).orElse(null) : null;
    }

    /** AbyssCore dimensions keep their own value, saved in the dimension registry */
    private static int setOwnRule(CommandSourceStack source, ACDimensionData data, ResourceLocation dimId,
                                  String rule, String value) {
        if (!ACDimensionManager.setRule(data, source.getServer(), rule, value)) {
            source.sendFailure(Component.translatable("message.abysscore.dimen.bad_rule", rule, value));
            return 0;
        }
        source.sendSuccess(() -> Component.translatable("message.abysscore.dimen.rule_set", rule, value,
                dimId.toString()), true);
        return 1;
    }

    private static ServerLevel findLevel(MinecraftServer server, String dimArg) {
        for (ServerLevel level : server.getAllLevels()) {
            String key = level.dimension().location().toString();
            if (key.equals(dimArg)) {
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
}
