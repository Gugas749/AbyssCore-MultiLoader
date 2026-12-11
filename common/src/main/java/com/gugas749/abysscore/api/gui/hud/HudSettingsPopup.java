package com.gugas749.abysscore.api.gui.hud;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;
import java.util.function.IntConsumer;

import static com.gugas749.abysscore.api.gui.hud.HudPaint.*;

final class HudSettingsPopup {
    static final int WIDTH = 192;
    private static final int PAD = 6, ROW = 12, CHOICE_ROW = 15, EDGE_MARGIN = 4;



    private record Hit(int x, int y, int w, int h, IntConsumer action) {}

    private final HudEditorScreen editor;
    private final AbyssHud hud;
    final AbyssHudElement element;
    private final List<Hit> hits = new ArrayList<>();
    private HudBox panel = new HudBox(0, 0, 0, 0);

    @Nullable private HudSetting.Slider dragging;
    private int dragX, dragWidth;

    HudSettingsPopup(HudEditorScreen editor, AbyssHud hud, AbyssHudElement element) {
        this.editor = editor;
        this.hud = hud;
        this.element = element;
    }

    boolean contains(double mx, double my) {
        return panel.contains(mx, my);
    }



    // Content

    /** Built-in rows first, then the element's own settings */
    private List<HudSetting> settings() {
        List<HudSetting> all = new ArrayList<>();
        all.add(HudSetting.slider(Component.translatable("gui.abysscore.hud.size"),
                hud.minScale(), hud.maxScale(), hud.scaleStep(),
                () -> hud.scaleOf(element), v -> editor.scaleAroundCentre(element, v),
                v -> Math.round(v * 100) + "%"));
        all.addAll(element.settings());
        return all;
    }

    private static int heightOf(HudSetting setting) {
        if (setting instanceof HudSetting.Toggle) {
            return ROW;
        }
        if (setting instanceof HudSetting.Choice<?> choice) {
            return (choice.title != null ? ROW : 0) + choice.values.size() * choiceRow(choice) + 2;
        }
        return ROW + 2;   // cycle, slider
    }

    private static int choiceRow(HudSetting.Choice<?> choice) {
        return Math.max(CHOICE_ROW, choice.previewHeight + 3);
    }

    private int height(List<HudSetting> settings) {
        int h = PAD + (ROW + 2) + (ROW + 2);   // title, visible/reset
        for (HudSetting setting : settings) {
            h += heightOf(setting);
        }
        return h + 4 + ROW + PAD;               // done
    }

    /** Centred vertically, in the first column that doesn't cover the element being edited */
    private HudBox place(int h, int width, int height) {
        int y = (int) HudPositioning.clamp((height - h) / 2, 2, Math.max(2, height - h - 2));
        int[] columns = {(width - WIDTH) / 2, EDGE_MARGIN, width - WIDTH - EDGE_MARGIN};
        HudBox target = hud.box(element, true);
        for (int x : columns) {
            HudBox candidate = new HudBox(x, y, WIDTH, h);
            if (!candidate.overlaps(target)) {
                return candidate;
            }
        }
        return new HudBox(columns[0], y, WIDTH, h);
    }



    // Rendering

    void render(GuiGraphics g, Font font, int mx, int my, int screenWidth, int screenHeight) {
        int accent = hud.accentColor();
        List<HudSetting> settings = settings();
        if (dragging == null) {
            // don't pull a slider from the mouse
            panel = place(height(settings), screenWidth, screenHeight);
        }
        hits.clear();

        int x = (int) panel.x(), y = (int) panel.y(), w = (int) panel.w(), h = (int) panel.h();
        panel(g, x, y, w, h, accent);
        int inner = WIDTH - PAD * 2;
        int ix = x + PAD;
        int cy = y + PAD;

        // Title + close
        centered(g, font, element.displayName(), x + WIDTH / 2, cy, lighten(accent, 0.3f));
        int closeX = x + w - PAD - 8;
        boolean closeHover = inside(mx, my, closeX - 1, cy - 1, 10, 10);
        g.drawString(font, "\u2715", closeX, cy, closeHover ? TEXT : TEXT_DIM, false);
        hits.add(new Hit(closeX - 1, cy - 1, 10, 10, b -> editor.closePopup()));
        cy += ROW + 2;

        // Visible | Reset this
        int half = inner / 2;
        boolean visible = hud.placement(element).visible();
        checkbox(g, font, mx, my, ix, cy, half, Component.translatable("gui.abysscore.hud.visible"), visible, accent,
                () -> editor.setVisible(element, !visible));
        button(g, font, mx, my, ix + half, cy, inner - half, ROW, Component.translatable("gui.abysscore.hud.reset_element"),
                false, accent, () -> editor.resetElement(element));
        cy += ROW + 2;

        for (HudSetting setting : settings) {
            cy = drawSetting(g, font, mx, my, setting, ix, cy, inner, accent);
        }

        // Back to the editor
        int by = y + h - PAD - ROW;
        button(g, font, mx, my, ix, by, inner, ROW, Component.translatable("gui.done"), false, GOOD, editor::closePopup);
    }

    private int drawSetting(GuiGraphics g, Font font, int mx, int my, HudSetting setting, int ix, int cy, int inner, int accent) {
        if (setting instanceof HudSetting.Toggle toggle) {
            boolean on = toggle.get.getAsBoolean();
            checkbox(g, font, mx, my, ix, cy, inner, toggle.label, on, accent, () -> toggle.set.accept(!on));
        } else if (setting instanceof HudSetting.Cycle<?> cycle) {
            drawCycle(g, font, mx, my, cycle, ix, cy, inner, accent);
        } else if (setting instanceof HudSetting.Slider slider) {
            drawSlider(g, font, mx, my, slider, ix, cy, inner, accent);
        } else if (setting instanceof HudSetting.Choice<?> choice) {
            drawChoice(g, font, mx, my, choice, ix, cy, inner, accent);
        }
        return cy + heightOf(setting);
    }

    private void drawCycle(GuiGraphics g, Font font, int mx, int my, HudSetting.Cycle<?> cycle, int x, int y, int w, int accent) {
        boolean hover = inside(mx, my, x, y, w, ROW);
        g.fill(x, y, x + w, y + ROW, hover ? PANEL_HI : CONTROL);
        border(g, x, y, w, ROW, hover ? accent : EDGE);
        fitted(g, font, cycle.currentLabel(), x, y, w, ROW, hover ? TEXT : TEXT_DIM);
        hits.add(new Hit(x, y, w, ROW, button -> {
            cycle.step(button == GLFW.GLFW_MOUSE_BUTTON_RIGHT ? -1 : 1);
            editor.settingChanged(element);
        }));
    }

    private void drawSlider(GuiGraphics g, Font font, int mx, int my, HudSetting.Slider slider,
                            int ix, int cy, int inner, int accent) {
        String value = slider.format.apply(slider.get.get());
        int valueWidth = Math.max(30, font.width(value) + 4);
        g.drawString(font, slider.label, ix, cy + 2, TEXT_DIM, false);
        int sx = ix + font.width(slider.label) + 6;
        int sw = Math.max(10, inner - font.width(slider.label) - 6 - valueWidth);
        float t = slider.fraction();
        g.fill(sx, cy + 5, sx + sw, cy + 6, EDGE);
        g.fill(sx, cy + 5, sx + (int) (sw * t), cy + 6, accent);
        diamond(g, sx + sw * t, cy + 5.5f, 4f, accent);
        g.drawString(font, value, ix + inner - font.width(value), cy + 2, TEXT, false);
        hits.add(new Hit(sx - 3, cy, sw + 6, ROW, button -> {
            if (button != GLFW.GLFW_MOUSE_BUTTON_LEFT) {
                return;
            }
            dragging = slider;
            dragX = sx;
            dragWidth = sw;
        }));
    }

    private <T> void drawChoice(GuiGraphics g, Font font, int mx, int my, HudSetting.Choice<T> choice,
                                int ix, int cy, int inner, int accent) {
        if (choice.title != null) {
            g.drawString(font, choice.title, ix, cy + 2, TEXT_DIM, false);
            cy += ROW;
        }
        int rowH = choiceRow(choice);
        for (T value : choice.values) {
            boolean chosen = choice.isCurrent(value);
            boolean hover = inside(mx, my, ix, cy, inner, rowH);
            if (chosen || hover) {
                g.fill(ix, cy, ix + inner, cy + rowH - 1, withAlpha(accent, chosen ? 60 : 28));
            }
            if (chosen) {
                border(g, ix, cy, inner, rowH - 1, accent);
            }

            int textX = ix + 4;
            if (choice.preview != null) {
                choice.preview.draw(g, value, ix + 3, cy + (rowH - 1 - choice.previewHeight) / 2,
                        choice.previewWidth, choice.previewHeight);
                textX = ix + 3 + choice.previewWidth + 5;
            }
            g.drawString(font, choice.name.apply(value), textX, cy + (rowH - 8) / 2, chosen ? TEXT : TEXT_DIM, false);
            hits.add(new Hit(ix, cy, inner, rowH, button -> {
                if (button != GLFW.GLFW_MOUSE_BUTTON_LEFT) {
                    return;
                }
                choice.set.accept(value);
                editor.settingChanged(element);
            }));
            cy += rowH;
        }
    }

    private void button(GuiGraphics g, Font font, int mx, int my, int x, int y, int w, int h, Component label,
                        boolean active, int accent, Runnable action) {
        boolean hover = inside(mx, my, x, y, w, h);
        int background = CONTROL;
        if (active) {
            background = withAlpha(accent, 90);
        } else if (hover) {
            background = PANEL_HI;
        }
        g.fill(x, y, x + w, y + h, background);
        border(g, x, y, w, h, active || hover ? accent : EDGE);
        fitted(g, font, label, x, y, w, h, active || hover ? TEXT : TEXT_DIM);
        hits.add(new Hit(x, y, w, h, button -> {
            if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
                action.run();
            }
        }));
    }

    private void checkbox(GuiGraphics g, Font font, int mx, int my, int x, int y, int w, Component label, boolean on,
                          int accent, Runnable toggle) {
        boolean hover = inside(mx, my, x, y, w, ROW);
        g.fill(x, y + 2, x + 8, y + 10, CONTROL);
        border(g, x, y + 2, 8, 8, hover ? accent : EDGE);
        if (on) {
            g.fill(x + 2, y + 4, x + 6, y + 8, accent);
        }
        g.drawString(font, label, x + 12, y + 2, hover || on ? TEXT : TEXT_DIM, false);
        hits.add(new Hit(x, y, w, ROW, button -> {
            if (button != GLFW.GLFW_MOUSE_BUTTON_LEFT) {
                return;
            }
            toggle.run();
            editor.settingChanged(element);
        }));
    }



    // Input

    /** Always consumes the click: the popup is modal. A click outside closes it */
    boolean mouseClicked(double mx, double my, int button) {
        if (!panel.contains(mx, my)) {
            editor.closePopup();
            return true;
        }
        for (Hit hit : List.copyOf(hits)) {
            if (inside(mx, my, hit.x, hit.y, hit.w, hit.h)) {
                hit.action.accept(button);
                if (dragging != null) {
                    dragTo(mx);
                }
                return true;
            }
        }
        return true;
    }

    boolean mouseDragged(double mx) {
        if (dragging == null) {
            return false;
        }
        dragTo(mx);
        return true;
    }

    void mouseReleased() {
        dragging = null;
    }

    private void dragTo(double mx) {
        if (dragging == null || dragWidth <= 0) {
            return;
        }
        dragging.setFraction((float) (mx - dragX) / dragWidth);
        editor.settingChanged(element);
    }
}
