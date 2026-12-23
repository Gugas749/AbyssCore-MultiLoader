package com.gugas749.abysscore.network.binds;

import com.gugas749.abysscore.api.network.AbyssPacketContext;
import com.gugas749.abysscore.features.bind.BindManager;
import com.gugas749.abysscore.features.bulk.BulkCommandData;
import com.gugas749.abysscore.features.bulk.BulkCommandManager;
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
            // Older menu versions saved "" when unbinding
            if (binding == null || binding.isBlank()) {
                return;
            }

            // Bulk command names win over raw commands
            Optional<BulkCommandData> bulk = BulkCommandManager.get(binding.trim());

            if (bulk.isPresent()) {
                BulkCommandData data = bulk.get();
                if (!player.hasPermissions(data.permLevel)) {
                    player.sendSystemMessage(
                            Component.translatable("message.abysscore.bulk.no_permission")
                    );
                    return;
                }
                BulkCommandManager.runAll(data, player.createCommandSourceStack());
            } else {
                BulkCommandManager.runCommand(player.createCommandSourceStack(), binding);
            }
        });
    }
}
