package com.gugas749.abysscore.api.gui.hud;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

import java.util.List;

/**
 * CLIENT. One part of a mod's HUD that players can move, resize, hide and configure.
 * The element owns WHAT is drawn; {@link AbyssHud} owns WHERE.
 */
public interface AbyssHudElement {

    /** Stable id, unique within its HUD (e.g. for config keys). */
    String id();

    /** Shown in the editor (frame label, settings popup title). */
    Component displayName();

    /**
     * The area this element draws in at scale 1, around its origin (0, 0). Keep it cheap.
     * @param preview true in the layout editor
     */
    HudBounds bounds(boolean preview);

    /**
     * Draws the element with its origin at (0, 0).
     * @param preview true in the layout editor (sample values are fine)
     */
    void render(GuiGraphics g, float partialTick, boolean preview);

    /** False = neither drawn nor listed in the editor. */
    default boolean isAvailable() {
        return true;
    }

    /** Where "Reset" puts this element. {@link HudPlacement#auto()} = its {@link #autoBox}. */
    HudPlacement defaultPlacement();

    /** The box used while the placement is AUTO. Default: the top-left corner. */
    default HudBox autoBox(AbyssHud hud, float width, float height, boolean preview) {
        return new HudBox(4, 4, width, height);
    }

    /** This element's own options, shown in its settings popup. Asked every frame. */
    default List<HudSetting> settings() {
        return List.of();
    }

    /** Puts this element's own options (not its placement) back to their defaults. */
    default void resetSettings() {
    }
}
