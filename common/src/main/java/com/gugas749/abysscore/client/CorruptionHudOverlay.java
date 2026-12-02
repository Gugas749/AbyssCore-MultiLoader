package com.gugas749.abysscore.client;

import com.gugas749.abysscore.Constants;
import com.gugas749.abysscore.api.cinematic.client.AbyssCinematicsClient;
import com.gugas749.abysscore.api.corruption.AbyssCorruption;
import com.gugas749.abysscore.api.corruption.CorruptionData;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.brigadier.CommandDispatcher;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

/**
 * CLIENT. ABY-16 - corruption bar (violet ribbons twisting around each other), left of the hotbar's offhand slot. Hidden while the player has no
 * corruption and during cinematics that hide the HUD.
 * /corruptionhud toggles it.
 */
public final class CorruptionHudOverlay {

    private static boolean showBar = true;

    private static final ResourceLocation TEXTURE = Constants.asResource("textures/gui/corruption_bar.png");

    // The texture is 384x96: the empty ribbon bar on top (48 px), the full (glowing) one below it
    private static final int BAR_WIDTH  = 384;
    private static final int BAR_HEIGHT = 48;
    private static final int TEX_WIDTH  = 384;
    private static final int TEX_HEIGHT = 96;
    private static final float SCALE    = 1f / 3f;
    /** The ribbons' span inside the texture: the fill runs from FILL_START (0%) to FILL_END (100%). */
    private static final int FILL_START = 6, FILL_END = 378;
    /** Texture pixels over which the end of the fill fades out (no hard cut). */
    private static final int FILL_SOFT = 10;
    /** Vanilla draws the offhand slot 29 px left of the hotbar (24 px wide plus the gap). */
    private static final int OFFHAND_SLOT_WIDTH = 29;
    /** The % number is drawn at 0.75x the font size. */
    private static final float TEXT_SCALE = 0.75f;

    private CorruptionHudOverlay() {}

    public static void registerCommand(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("corruptionhud").executes(ctx -> {
            showBar = !showBar;
            ctx.getSource().sendSuccess(() -> Component.translatable(
                    "command.abysscore.corruption.hud", showBar ? "visible" : "hidden"), false);
            return 1;
        }));
    }

    public static void render(GuiGraphics gfx) {
        if (!showBar) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.options.hideGui || AbyssCinematicsClient.hudHidden()) return;

        CorruptionData data = AbyssCorruption.data(mc.player);   // client copy, synced by the server
        if (data.level() == 0 && data.progress() == 0) return;
        int corruption = data.level();

        int hotbarLeft = (gfx.guiWidth() - 182) / 2;   // the hotbar is 182 px wide, centred
        // Always leave room for the offhand slot (or the attack indicator, for left-handed players), so the bar never
        // overlaps it and does not move when the offhand gets an item.
        int rightEdge = hotbarLeft - OFFHAND_SLOT_WIDTH;
        float scale = Math.min(SCALE, Math.max(1, rightEdge - 5) / (float) BAR_WIDTH);   // shrink on narrow windows
        int scaledWidth  = (int) (BAR_WIDTH  * scale);
        int scaledHeight = (int) (BAR_HEIGHT * scale);
        int barX = rightEdge - scaledWidth - 3;
        int barY = gfx.guiHeight() - scaledHeight - 2;

        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();

        gfx.pose().pushPose();
        gfx.pose().translate(barX, barY, 0);
        gfx.pose().scale(scale, scale, 1.0f);
        gfx.blit(TEXTURE, 0, 0, 0, 0, BAR_WIDTH, BAR_HEIGHT, TEX_WIDTH, TEX_HEIGHT);           // empty bar
        int fillWidth = corruption <= 0 ? 0
                : FILL_START + (int) Math.ceil((corruption / (double) AbyssCorruption.MAX) * (FILL_END - FILL_START));
        if (corruption >= AbyssCorruption.MAX) fillWidth = BAR_WIDTH;
        if (fillWidth > 0) {
            int solid = fillWidth >= BAR_WIDTH ? BAR_WIDTH : Math.max(0, fillWidth - FILL_SOFT);
            if (solid > 0) gfx.blit(TEXTURE, 0, 0, 0, BAR_HEIGHT, solid, BAR_HEIGHT, TEX_WIDTH, TEX_HEIGHT); // filled part
            for (int x = solid; x < Math.min(fillWidth, BAR_WIDTH); x++) {                       // soft edge
                RenderSystem.setShaderColor(1f, 1f, 1f, 1f - (x - solid + 0.5f) / (fillWidth - solid));
                gfx.blit(TEXTURE, x, 0, x, BAR_HEIGHT, 1, BAR_HEIGHT, TEX_WIDTH, TEX_HEIGHT);
            }
            RenderSystem.setShaderColor(1f, 1f, 1f, 1f);
        }
        gfx.pose().popPose();

        String text = corruption + "%";
        gfx.pose().pushPose();
        gfx.pose().translate(barX + scaledWidth / 2f - mc.font.width(text) * TEXT_SCALE / 2f,
                barY + scaledHeight / 2f - 4 * TEXT_SCALE, 0);
        gfx.pose().scale(TEXT_SCALE, TEXT_SCALE, 1.0f);
        gfx.drawString(mc.font, text, 0, 0, textColor(corruption), true);   // shadow: readable over the ribbons
        gfx.pose().popPose();

        RenderSystem.disableBlend();
    }

    /** white -> lavender -> violet -> magenta -> red at 100% (light shades: the ribbons behind are dark). */
    private static int textColor(int corruption) {
        if (corruption >= 100) return 0xFFFF4060;
        if (corruption >= 75)  return 0xFFFF7AE0;
        if (corruption >= 50)  return 0xFFD58CFF;
        if (corruption >= 25)  return 0xFFE0C8FF;
        return 0xFFFFFFFF;
    }
}
