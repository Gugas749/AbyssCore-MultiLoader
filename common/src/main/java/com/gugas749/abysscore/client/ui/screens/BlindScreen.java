package com.gugas749.abysscore.client.ui.screens;

import com.gugas749.abysscore.api.network.AbyssPacketContext;
import com.gugas749.abysscore.network.blind.BlindSyncPacket;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;

/**
 * Full opaque black overlay when the player is blinded.
 * Rendered in both Pre and Post to also cover chat backgrounds.
 */
public class BlindScreen {

    private static boolean blinded = false;

    public static void handleSync(BlindSyncPacket packet, AbyssPacketContext ctx) {
        ctx.enqueueWork(() -> blinded = packet.blinded());
    }

    public static boolean isBlinded() { return blinded; }

    /** Called on both Pre and Post render GUI events by NeoForgeClientEventListeners. */
    public static void renderBlack(GuiGraphics g) {
        if (!blinded) return;
        if (Minecraft.getInstance().player == null) return;
        Minecraft mc = Minecraft.getInstance();
        // Alpha MUST be FF
        g.fill(0, 0,
            mc.getWindow().getGuiScaledWidth(),
            mc.getWindow().getGuiScaledHeight(),
            0xFF000000
        );
    }
}
