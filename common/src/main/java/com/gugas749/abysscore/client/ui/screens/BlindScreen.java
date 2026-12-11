package com.gugas749.abysscore.client.ui.screens;

import com.gugas749.abysscore.api.network.AbyssPacketContext;
import com.gugas749.abysscore.network.blind.BlindSyncPacket;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;

public class BlindScreen {
    private static boolean blinded = false;



    public static void handleSync(BlindSyncPacket packet, AbyssPacketContext ctx) {
        ctx.enqueueWork(() -> blinded = packet.blinded());
    }

    /** Loader hook: GUI render, Pre and Post */
    public static void renderBlack(GuiGraphics g) {
        if (!blinded) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) {
            return;
        }
        // Alpha MUST be FF
        g.fill(0, 0,
            mc.getWindow().getGuiScaledWidth(),
            mc.getWindow().getGuiScaledHeight(),
            0xFF000000
        );
    }
}
