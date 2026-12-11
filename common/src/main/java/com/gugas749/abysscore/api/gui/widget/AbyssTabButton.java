package com.gugas749.abysscore.api.gui.widget;

import com.gugas749.abysscore.api.gui.render.AbyssDraw;
import com.gugas749.abysscore.api.gui.theme.AbyssTheme;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.network.chat.Component;

import java.util.function.BooleanSupplier;

public class AbyssTabButton extends AbstractButton {
    public static final int HEIGHT = 18;

    private final BooleanSupplier selected;
    private final Runnable onSelect;



    public AbyssTabButton(int x, int y, int width, Component label, BooleanSupplier selected, Runnable onSelect) {
        super(x, y, width, HEIGHT, label);
        this.selected = selected;
        this.onSelect = onSelect;
    }

    @Override
    public void onPress() {
        if (!selected.getAsBoolean()) {
            onSelect.run();
        }
    }

    @Override
    protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        boolean isSelected = selected.getAsBoolean();
        boolean hover = isHoveredOrFocused();
        AbyssTheme.Sprite sprite = AbyssTheme.TAB;
        int color = AbyssTheme.TEXT_DIM;
        if (isSelected) {
            sprite = AbyssTheme.TAB_SELECTED;
            color = AbyssTheme.TEXT_BRIGHT;
        } else if (hover) {
            sprite = AbyssTheme.TAB_HOVER;
            color = AbyssTheme.TEXT;
        }
        AbyssDraw.nineSlice(g, sprite, AbyssTheme.TAB_BORDER, getX(), getY(), getWidth(), getHeight());

        var font = Minecraft.getInstance().font;
        g.drawString(font, AbyssDraw.trimmed(font, getMessage(), getWidth() - 12), getX() + 8, getY() + 5, color, true);
    }

    @Override
    protected void updateWidgetNarration(NarrationElementOutput output) {
        defaultButtonNarrationText(output);
    }
}
