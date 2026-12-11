package com.gugas749.abysscore.api.gui.hud;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

import java.util.List;

public interface AbyssHudElement {
    /** Stable id, unique within its HUD (e.g. for config keys) */
    String id();

    /** Shown in the editor (frame label, settings popup title) */
    Component displayName();

    /** Area drawn at scale 1 around its origin. preview = in the layout editor */
    HudBounds bounds(boolean preview);

    /** Draws with the origin at (0, 0). preview = in the layout editor */
    void render(GuiGraphics g, float partialTick, boolean preview);

    /** False = neither drawn nor listed in the editor */
    default boolean isAvailable() {
        return true;
    }

    /** Where "Reset" puts this element. HudPlacement.auto() = its autoBox */
    HudPlacement defaultPlacement();

    /** The box used while the placement is AUTO. Default: the top-left corner */
    default HudBox autoBox(AbyssHud hud, float width, float height, boolean preview) {
        return new HudBox(4, 4, width, height);
    }

    /** This element's own options, shown in its settings popup. Asked every frame */
    default List<HudSetting> settings() {
        return List.of();
    }

    /** Puts this element's own options (not its placement) back to their defaults */
    default void resetSettings() {
    }
}
