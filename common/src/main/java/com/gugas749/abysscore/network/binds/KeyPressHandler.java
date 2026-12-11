package com.gugas749.abysscore.network.binds;

import com.gugas749.abysscore.Constants;
import com.gugas749.abysscore.api.network.AbyssPacketContext;
import com.gugas749.abysscore.features.bind.BindManager;
import com.gugas749.abysscore.features.bulk.BulkCommandData;
import com.gugas749.abysscore.features.bulk.BulkCommandManager;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

import java.util.Optional;

public class KeyPressHandler {
    public static void handle(KeyPressPacket packet, AbyssPacketContext ctx) {
        ctx.enqueueWork(() -> {
            if (!(ctx.player() instanceof ServerPlayer player)) {
                return;
            }

            int slot = packet.slot();
            if (slot < 1 || slot > 9) {
                return;
            }

            String binding = BindManager.getBinding(player.getUUID(), slot);
            if (binding == null) {
                // not bound
                return;
            }

            CommandSourceStack source = player.createCommandSourceStack();

            // Bulk command names win over raw commands
            Optional<BulkCommandData> bulk = BulkCommandManager.get(binding);

            if (bulk.isPresent()) {
                BulkCommandData data = bulk.get();
                if (!player.hasPermissions(data.permLevel)) {
                    player.sendSystemMessage(
                            Component.translatable("message.abysscore.bulk.no_permission")
                    );
                    return;
                }

                for (String cmd : data.commands) {
                    try {
                        player.getServer().getCommands().getDispatcher().execute(cmd, source);
                    } catch (Exception e) {
                        Constants.LOG.warn(
                                "[AbyssCore] Bind slot {} bulk sub-command failed for {}: {}",
                                slot, player.getName().getString(), e.getMessage()
                        );
                    }
                }
            } else {
                try {
                    player.getServer().getCommands().getDispatcher().execute(binding, source);
                } catch (Exception e) {
                    Constants.LOG.warn(
                            "[AbyssCore] Bind slot {} raw command failed for {}: {}",
                            slot, player.getName().getString(), e.getMessage()
                    );
                    player.sendSystemMessage(
                            Component.translatable("message.abysscore.bind.exec_failed", binding)
                    );
                }
            }
        });
    }
}
