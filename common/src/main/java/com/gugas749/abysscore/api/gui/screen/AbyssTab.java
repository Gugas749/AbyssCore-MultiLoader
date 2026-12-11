package com.gugas749.abysscore.api.gui.screen;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

import java.util.function.Consumer;

// init() runs on every show and resize: keep state in fields
public interface AbyssTab {
    Component title();

    /** Add this tab's widgets with ctx.add(...) / ctx.column(...) */
    void init(TabContext ctx);

    /** Once per client tick (20 times a second) while the tab is visible - e.g. to refresh data */
    default void tick(TabContext ctx) {
    }

    /** Draw extra things (text, section titles). Called BEFORE widgets, so widgets are on top */
    default void render(GuiGraphics g, TabContext ctx, int mouseX, int mouseY, float partialTick) {
    }

    /** Draw things ON TOP of the widgets (e.g. a colour swatch inside a button). Called after them */
    default void renderAfter(GuiGraphics g, TabContext ctx, int mouseX, int mouseY, float partialTick) {
    }

    static AbyssTab of(Component title, Consumer<TabContext> init) {
        return new AbyssTab() {
            @Override
            public Component title() {
                return title;
            }

            @Override
            public void init(TabContext ctx) {
                init.accept(ctx);
            }
        };
    }
}
