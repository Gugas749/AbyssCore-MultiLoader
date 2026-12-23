package com.gugas749.abysscore.network.dimen;

import com.gugas749.abysscore.Constants;
import com.gugas749.abysscore.api.network.AbyssPacketContext;
import com.gugas749.abysscore.api.permission.AbyssPermissionHandler;
import com.gugas749.abysscore.api.permission.AbyssPermissionLevel;
import com.gugas749.abysscore.features.dimen.ACDimensionData;
import com.gugas749.abysscore.features.dimen.ACDimensionManager;
import com.gugas749.abysscore.network.AbyssNetwork;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.function.Consumer;
import java.util.function.Predicate;

public class DimenPacketHandlers {
    public static void handleCreate(SubmitDimenCreatePacket packet, AbyssPacketContext ctx) {
        ctx.enqueueWork(() -> {
            if (!(ctx.player() instanceof ServerPlayer player)) {
                return;
            }
            if (!AbyssPermissionHandler.require(player, AbyssPermissionLevel.ADMIN)) {
                // same as /abysscore dimen
                return;
            }

            String name = packet.name().trim().toLowerCase().replaceAll("[^a-z0-9_]", "_");
            if (name.isEmpty()) {
                player.sendSystemMessage(Component.translatable("message.abysscore.dimen.invalid_name"));
                return;
            }

            if (ACDimensionManager.exists(name)) {
                player.sendSystemMessage(
                        Component.translatable("message.abysscore.dimen.already_exists", name));
                return;
            }

            // Seed 0 = random
            long seed = packet.seed() == 0 ? new Random().nextLong() : packet.seed();

            String displayName = packet.displayName().isBlank() ? name : packet.displayName().trim();

            ACDimensionData data = new ACDimensionData(
                    name,
                    displayName,
                    ACDimensionData.Style.fromString(packet.style()),
                    seed
            );

            boolean started = ACDimensionManager.create(data, player.getServer(), ok -> {
                if (ok) {
                    player.sendSystemMessage(Component.translatable("message.abysscore.dimen.created", name));
                    Constants.LOG.info("[AbyssCore] {} created dimension '{}'.",
                            player.getName().getString(), name);
                    sendConfig(player, data, true);
                } else {
                    player.sendSystemMessage(Component.translatable("message.abysscore.dimen.create_failed", name));
                }
            });
            if (!started) {
                player.sendSystemMessage(Component.translatable("message.abysscore.dimen.create_failed", name));
            }
        });
    }



    // Config panel

    public static void handleEdit(DimenEditPacket packet, AbyssPacketContext ctx) {
        ctx.enqueueWork(() -> {
            if (!(ctx.player() instanceof ServerPlayer player)) {
                return;
            }
            if (!AbyssPermissionHandler.require(player, AbyssPermissionLevel.ADMIN)) {
                return;
            }
            ACDimensionData data = ACDimensionManager.get(packet.dim()).orElse(null);
            if (data == null) {
                player.sendSystemMessage(Component.translatable("message.abysscore.dimen.not_found", packet.dim()));
                return;
            }
            MinecraftServer server = player.getServer();
            switch (packet.action()) {
                case OPEN -> sendConfig(player, data, true);
                case LOAD -> lifecycle(player, data, "loaded", done -> ACDimensionManager.load(data.name, server, done));
                case UNLOAD -> lifecycle(player, data, "unloaded", done -> ACDimensionManager.unload(data.name, server, done));
                case DELETE -> {
                    Constants.LOG.info("[AbyssCore] {} deletes dimension '{}'.", player.getName().getString(), data.name);
                    lifecycle(player, data, "removed", done -> ACDimensionManager.delete(data.name, server, done));
                }
                default -> {
                    if (applyEdit(player, data, packet)) {
                        ACDimensionManager.settingsChanged(server);
                    }
                    sendConfig(player, data, false);
                }
            }
        });
    }

    /** The result arrives at the end of the tick */
    private static void lifecycle(ServerPlayer player, ACDimensionData data, String message,
                                  Predicate<Consumer<Boolean>> action) {
        boolean started = action.test(ok -> {
            player.sendSystemMessage(Component.translatable(
                    "message.abysscore.dimen." + (ok ? message : "action_failed"), data.name));
            sendConfig(player, data, false);
        });
        if (!started) {
            player.sendSystemMessage(Component.translatable("message.abysscore.dimen.action_failed", data.name));
            sendConfig(player, data, false);
        }
    }

    /** False = invalid value, nothing changed */
    private static boolean applyEdit(ServerPlayer player, ACDimensionData data, DimenEditPacket packet) {
        String value = packet.value();
        switch (packet.action()) {
            case SET_NAME -> {
                String name = value.trim();
                if (name.isEmpty() || name.length() > 64) {
                    return false;
                }
                data.displayName = name;
            }
            case SET_DIFFICULTY -> {
                if (!value.equals(ACDimensionData.WORLD_DIFFICULTY) && Difficulty.byName(value) == null) {
                    return false;
                }
                data.difficulty = value;
            }
            case SET_ACCESS -> {
                for (AbyssPermissionLevel level : AbyssPermissionLevel.values()) {
                    if (level.name().equals(value)) {
                        data.access = level;
                        return true;
                    }
                }
                return false;
            }
            case SET_TAG -> {
                if (!ACDimensionData.TAGS.contains(packet.key())) {
                    return false;
                }
                if (value.equals("true")) {
                    data.tags.add(packet.key());
                } else {
                    data.tags.remove(packet.key());
                }
            }
            case SET_MOBS -> {
                if (packet.key().equals("hostile")) {
                    data.spawnMobs = value.equals("true");
                } else {
                    data.spawnAnimals = value.equals("true");
                }
            }
            case SET_RULE -> {
                if (!ACDimensionManager.setRule(data, player.getServer(), packet.key(), value)) {
                    player.sendSystemMessage(Component.translatable("message.abysscore.dimen.bad_rule", packet.key(), value));
                    return false;
                }
            }
            case CLEAR_RULE -> data.rules.remove(packet.key());
            case SPAWN_HERE -> {
                if (player.level() != ACDimensionManager.findLevel(player.getServer(), data.name)) {
                    player.sendSystemMessage(Component.translatable("message.abysscore.dimen.not_inside", data.displayName));
                    return false;
                }
                data.spawn = player.blockPosition();
            }
            case CLEAR_SPAWN -> data.spawn = null;
            default -> {
                return false;
            }
        }
        return true;
    }

    private static void sendConfig(ServerPlayer player, ACDimensionData data, boolean open) {
        MinecraftServer server = player.getServer();
        ServerLevel level = ACDimensionManager.findLevel(server, data.name);
        CompoundTag world = server.getGameRules().createTag();
        List<DimenConfigPacket.Rule> rules = new ArrayList<>();
        ACDimensionManager.ruleTypes().forEach((id, bool) -> {
            String own = data.rules.get(id);
            rules.add(new DimenConfigPacket.Rule(id, own != null ? own : world.getString(id), bool, own != null));
        });
        AbyssNetwork.sendToPlayer(player, new DimenConfigPacket(
                open, !ACDimensionManager.exists(data.name), data.name, data.displayName, data.style.name(), data.seed,
                level != null,
                level == null ? List.of() : level.players().stream().map(p -> p.getName().getString()).toList(),
                data.difficulty, data.access, List.copyOf(data.tags), data.spawnMobs, data.spawnAnimals,
                data.spawn != null, data.spawn != null ? data.spawn : server.overworld().getSharedSpawnPos(), rules));
    }
}
