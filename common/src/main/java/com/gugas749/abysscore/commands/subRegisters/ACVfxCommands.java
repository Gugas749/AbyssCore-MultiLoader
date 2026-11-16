package com.gugas749.abysscore.commands.subRegisters;

import com.gugas749.abysscore.Constants;
import com.gugas749.abysscore.api.cinematic.AbyssCinematic;
import com.gugas749.abysscore.api.cinematic.AbyssCinematics;
import com.gugas749.abysscore.api.cinematic.CinematicText;
import com.gugas749.abysscore.api.cinematic.Ease;
import com.gugas749.abysscore.api.cinematic.Keyframes;
import com.gugas749.abysscore.api.permission.AbyssPermissionHandler;
import com.gugas749.abysscore.api.permission.AbyssPermissionLevel;
import com.gugas749.abysscore.api.sky.AbyssSky;
import com.gugas749.abysscore.api.sky.AbyssSkySpec;
import com.gugas749.abysscore.api.vfx.AbyssVfx;
import com.gugas749.abysscore.api.vfx.VfxType;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.FloatArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.commands.arguments.ResourceLocationArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

import java.util.Arrays;
import java.util.Collection;
import java.util.List;

/**
 * Test commands for the VFX and cinematic APIs (ADMIN):
 *   /abysscore vfx <type> [scale] [color] [color2] [ticks]     - plays an effect where you stand / look
 *   /abysscore cinematic demo [targets]                         - the showcase cinematic (orbit, text, flash, VFX, sky)
 *   /abysscore cinematic stop [targets]
 *   /abysscore cinematic quake [radius] [seconds] [strength]
 */
public class ACVfxCommands {

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("abysscore")
                .then(Commands.literal("vfx")
                        .requires(source -> AbyssPermissionHandler.sourceHas(source, AbyssPermissionLevel.ADMIN))
                        .then(Commands.argument("type", ResourceLocationArgument.id())
                                .suggests((ctx, b) -> SharedSuggestionProvider.suggestResource(
                                        Arrays.stream(VfxType.values()).map(VfxType::id), b))
                                .executes(ctx -> vfx(ctx, -1, -1, -1, -1))
                                .then(Commands.argument("scale", FloatArgumentType.floatArg(0.05f, 64))
                                        .executes(ctx -> vfx(ctx, FloatArgumentType.getFloat(ctx, "scale"), -1, -1, -1))
                                        .then(Commands.argument("color", StringArgumentType.word())
                                                .executes(ctx -> vfx(ctx, FloatArgumentType.getFloat(ctx, "scale"), color(ctx, "color"), -1, -1))
                                                .then(Commands.argument("color2", StringArgumentType.word())
                                                        .executes(ctx -> vfx(ctx, FloatArgumentType.getFloat(ctx, "scale"),
                                                                color(ctx, "color"), color(ctx, "color2"), -1))
                                                        .then(Commands.argument("ticks", IntegerArgumentType.integer(1, 1200))
                                                                .executes(ctx -> vfx(ctx, FloatArgumentType.getFloat(ctx, "scale"),
                                                                        color(ctx, "color"), color(ctx, "color2"),
                                                                        IntegerArgumentType.getInteger(ctx, "ticks")))))))))

                .then(Commands.literal("cinematic")
                        .requires(source -> AbyssPermissionHandler.sourceHas(source, AbyssPermissionLevel.ADMIN))
                        .then(Commands.literal("demo")
                                .executes(ctx -> demo(ctx, List.of(ctx.getSource().getPlayerOrException())))
                                .then(Commands.argument("targets", EntityArgument.players())
                                        .executes(ctx -> demo(ctx, EntityArgument.getPlayers(ctx, "targets")))))
                        .then(Commands.literal("stop")
                                .executes(ctx -> stop(List.of(ctx.getSource().getPlayerOrException())))
                                .then(Commands.argument("targets", EntityArgument.players())
                                        .executes(ctx -> stop(EntityArgument.getPlayers(ctx, "targets")))))
                        .then(Commands.literal("quake")
                                .executes(ctx -> quake(ctx, 8, 2, 1))
                                .then(Commands.argument("radius", FloatArgumentType.floatArg(1, 128))
                                        .executes(ctx -> quake(ctx, FloatArgumentType.getFloat(ctx, "radius"), 2, 1))
                                        .then(Commands.argument("seconds", IntegerArgumentType.integer(1, 30))
                                                .executes(ctx -> quake(ctx, FloatArgumentType.getFloat(ctx, "radius"),
                                                        IntegerArgumentType.getInteger(ctx, "seconds"), 1))
                                                .then(Commands.argument("strength", FloatArgumentType.floatArg(0.05f, 3))
                                                        .executes(ctx -> quake(ctx, FloatArgumentType.getFloat(ctx, "radius"),
                                                                IntegerArgumentType.getInteger(ctx, "seconds"),
                                                                FloatArgumentType.getFloat(ctx, "strength"))))))))
        );

        Constants.LOG.info("[AbyssCore] Registered: /abysscore vfx, /abysscore cinematic <demo|stop|quake>");
    }

    /** RRGGBB, or -2 when invalid (-1 = not given). */
    private static int color(CommandContext<CommandSourceStack> ctx, String name) {
        try {
            int c = AbyssSkySpec.parseColor(StringArgumentType.getString(ctx, name));
            return c == AbyssSkySpec.AUTO ? -2 : c;
        } catch (NumberFormatException e) {
            return -2;
        }
    }

    // -- /abysscore vfx -------------------------------------------------------

    private static int vfx(CommandContext<CommandSourceStack> ctx, float scale, int c1, int c2, int ticks) {
        CommandSourceStack src = ctx.getSource();
        if (c1 == -2 || c2 == -2) {
            src.sendFailure(Component.translatable("command.abysscore.sky.bad_color", "RRGGBB"));
            return 0;
        }
        ResourceLocation id = ResourceLocationArgument.getId(ctx, "type");
        VfxType type = VfxType.byId(id);
        if (type == null && id.getNamespace().equals("minecraft")) {   // "/abysscore vfx burst" parses as minecraft:burst
            type = VfxType.byId(Constants.asResource(id.getPath()));
            if (type != null) id = type.id();
        }
        Entity e = src.getEntity();
        Vec3 pos = src.getPosition();
        Vec3 look = Vec3.directionFromRotation(src.getRotation());   // honours "execute rotated"
        int color = c1 >= 0 ? c1 : 0x9B6BFF, color2 = c2 >= 0 ? c2 : (c1 >= 0 ? c1 : 0xE0D0FF);
        int duration = ticks > 0 ? ticks : 30;

        AbyssVfx.Builder b = AbyssVfx.of(id).at(pos).colors(color, color2).duration(duration);
        if (scale > 0) b.scale(scale);
        if (type != null) {
            switch (type) {
                case BEAM:
                case BOLT:
                    Vec3 from = type == VfxType.BOLT ? pos.add(look.scale(6)).add(0, 12, 0) : pos.add(0, 1.4, 0);
                    b.at(from).to(type == VfxType.BOLT ? pos.add(look.scale(6)) : pos.add(0, 1.4, 0).add(look.scale(12)))
                            .extra(0.3f);
                    break;
                case SLASH:
                case CRESCENT:
                case RIFT:
                case SPARKS:
                    b.at(pos.add(0, 1.2, 0).add(look.scale(type == VfxType.CRESCENT ? 0.5 : 2))).dir(look);
                    if (type == VfxType.SLASH) b.extra(200);
                    if (type == VfxType.CRESCENT) { if (scale <= 0) b.scale(12); b.extra(2); }
                    break;
                case WINGS:
                case MARK:
                case TRAIL:
                case HELIX:
                case AURA:
                    if (e != null) b.follow(e);
                    break;
                case SIGIL:
                    b.extra(6);
                    break;
                default:
                    break;
            }
        }
        b.send(src.getLevel());
        ResourceLocation shown = id;
        src.sendSuccess(() -> Component.translatable("command.abysscore.vfx.played", shown.toString()), false);
        return 1;
    }

    // -- /abysscore cinematic -------------------------------------------------

    private static int demo(CommandContext<CommandSourceStack> ctx, Collection<ServerPlayer> targets) {
        for (ServerPlayer p : targets) playDemo(p);
        ctx.getSource().sendSuccess(() -> Component.translatable("command.abysscore.cinematic.demo",
                String.valueOf(targets.size())), false);
        return targets.size();
    }

    private static int stop(Collection<ServerPlayer> targets) {
        for (ServerPlayer p : targets) AbyssCinematics.stopAll(p);
        return targets.size();
    }

    private static int quake(CommandContext<CommandSourceStack> ctx, float radius, int seconds, float strength) {
        AbyssCinematics.quake(ctx.getSource().getLevel(), ctx.getSource().getPosition(), radius, seconds * 20, strength);
        return 1;
    }

    /** The showcase: an 8 s orbit with letterbox, text, a burst at tick 90 and a violet sky. */
    public static void playDemo(ServerPlayer player) {
        int total = 170, burst = 90;
        int violet = 0x9B6BFF, pale = 0xE0D0FF;
        AbyssCinematic c = AbyssCinematic.builder("abysscore:demo", total)
                .focus(player)
                .hideHud(4, total - 10)
                .lockView(0, burst + 40)
                .fullBright(0, burst + 40)
                .fill(0x07050F, Keyframes.start(0).to(30, 0.38f, Ease.SMOOTH).to(burst, 0.38f).to(burst + 10, 0, Ease.SMOOTH).build())
                .vignette(0x000000, 0.33f, Keyframes.window(0, total, 12, 22, 0.85f))
                .vignette(0x2A1260, 0.2f, Keyframes.window(0, total, 12, 22, 0.6f))
                .flash(0xF6F2FF, burst, 0.95f, 16)
                .letterbox(Keyframes.window(0, total, 12, 22, 0.12f))
                .text(CinematicText.translatable("abysscore.cinematic.demo.line"), AbyssCinematic.TextAnchor.SUBTITLE,
                        0xE4DAFF, 1.4f, 16, burst - 4, 5)
                .title(CinematicText.translatable("abysscore.cinematic.demo.title"), pale, 2.5f, burst + 8, total - 12, 8, 8)
                .orbit(Keyframes.start(160).to(total - 30, 380, Ease.IN_OUT).build(),
                        Keyframes.start(18).to(burst, 4, Ease.SMOOTH).to(total - 30, 12, Ease.SMOOTH).build(),
                        Keyframes.start(8).to(burst, 4.5f, Ease.SMOOTH).to(burst + 3, 7f).to(total - 30, 10f, Ease.OUT).build(),
                        Keyframes.window(0, total - 2, 18, 22, 1f))
                .shake(Keyframes.startAt(burst, 0).to(burst + 1, 1.6f).to(burst + 20, 0, Ease.OUT).build(), 1f)
                .fov(Keyframes.start(1).to(burst, 0.92f, Ease.SMOOTH).to(burst + 3, 1.12f).to(burst + 33, 1f, Ease.SMOOTH).build())
                .build();
        AbyssCinematics.play(player, c);
        AbyssSky.set(player, AbyssSkySpec.tint(violet, 0.85f), total + 20 * 20);

        ServerLevel level = player.serverLevel();
        AbyssVfx.of(VfxType.HELIX).follow(player).scale(2.6f).colors(violet, pale).duration(burst).send(level);
        AbyssVfx.of(VfxType.SIGIL).at(player.position()).scale(3.2f).extra(6).colors(violet, pale).duration(burst + 30).send(level);
        AbyssCinematics.schedule(player.getServer(), burst, () -> {
            AbyssVfx.burst(level, player.position().add(0, 1.2, 0), 2.2f, violet, pale);
            AbyssVfx.shockwave(level, player.position(), 7, violet, pale, 24);
            AbyssVfx.of(VfxType.PILLAR).at(player.position()).scale(14).extra(1.2f).colors(violet, 0xFFFFFF).duration(40).send(level);
        });
    }
}
