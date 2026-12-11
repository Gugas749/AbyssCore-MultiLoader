package com.gugas749.abysscore.api.gui.hud;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import org.lwjgl.glfw.GLFW;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;

import static com.gugas749.abysscore.api.gui.hud.HudPaint.*;

public class HudEditorScreen extends Screen {
    private static final int HANDLE = 6, SNAP_RANGE = 4, EDGE_MARGIN = 4;
    private static final int NUDGE = 1, NUDGE_SHIFT = 5;
    private static final int PAD = 6, ROW = 12, TOOL_BUTTON = 64;



    private enum Drag {
        NONE, MOVE, RESIZE
    }

    private record Hit(int x, int y, int w, int h, Runnable action) {}

    private final AbyssHud hud;
    private final List<Hit> toolbarHits = new ArrayList<>();
    private HudBox toolbar = new HudBox(0, 0, 0, 0);

    @Nullable private AbyssHudElement selected;
    @Nullable private HudSettingsPopup popup;
    private Drag drag = Drag.NONE;
    private float grabX, grabY;
    @Nullable private Float guideX, guideY;
    /** True between opening and Done/Cancel, so a close from elsewhere can still be cleaned up */
    private boolean sessionOpen;

    public HudEditorScreen(AbyssHud hud) {
        super(hud.title());
        this.hud = hud;
    }

    public AbyssHud hud() {
        return hud;
    }



    // Session

    @Override
    public void added() {
        if (!sessionOpen) {
            sessionOpen = true;
            hud.onEditorOpened();
        }
    }

    /** Closed without Done or Cancel (e.g. disconnected): treated as Cancel */
    @Override
    public void removed() {
        if (sessionOpen) {
            hud.revert();
            endSession();
        }
    }

    /** Done and Esc save */
    @Override
    public void onClose() {
        hud.save();
        endSession();
        super.onClose();
    }

    private void cancel() {
        hud.revert();
        endSession();
        super.onClose();
    }

    private void endSession() {
        sessionOpen = false;
        hud.onEditorClosed();
    }

    @Override
    public boolean isPauseScreen() {
        return true;
    }



    // Actions (also used by the popup)

    void openPopup(AbyssHudElement element) {
        selected = element;
        popup = new HudSettingsPopup(this, hud, element);
    }

    void closePopup() {
        popup = null;
    }

    void setVisible(AbyssHudElement element, boolean visible) {
        hud.setPlacement(element, hud.placement(element).withVisible(visible));
    }

    void resetElement(AbyssHudElement element) {
        hud.resetElement(element);
    }

    /** A setting changed the element's size: keep an ORIGIN-positioned element fully on screen */
    void settingChanged(AbyssHudElement element) {
        if (hud.positioning() == HudPositioning.ORIGIN && !hud.placement(element).isAuto()) {
            HudBox box = hud.box(element, true);
            moveTo(element, box.x(), box.y());
        }
    }

    /** Resizes about the element's centre */
    void scaleAroundCentre(AbyssHudElement element, float scale) {
        HudBox box = hud.box(element, true);
        HudBounds bounds = element.bounds(true);
        float snapped = snapScale(scale);
        float w = hud.positioning().scaledWidth(bounds, snapped), h = hud.positioning().scaledHeight(bounds, snapped);
        applyScale(element, snapped, box.x() + (box.w() - w) / 2f, box.y() + (box.h() - h) / 2f);
    }

    /** AUTO elements stay in their spot, placed ones are re-pinned at (x, y) */
    private void applyScale(AbyssHudElement element, float scale, float x, float y) {
        HudPlacement placement = hud.placement(element).withScale(snapScale(scale));
        hud.setPlacement(element, placement);
        if (!placement.isAuto()) {
            moveTo(element, x, y);
        }
    }

    private float snapScale(float scale) {
        return HudLayoutMath.snapToStep(scale, hud.minScale(), hud.maxScale(), hud.scaleStep());
    }

    private void moveTo(AbyssHudElement element, float x, float y) {
        HudPlacement placement = hud.placement(element);
        hud.setPlacement(element, hud.positioning().moveTo(placement, element.bounds(true), hud.scaleOf(element),
                x, y, width, height));
    }

    private void resetAll() {
        hud.resetAll();
        selected = null;
        popup = null;
    }



    // Rendering

    @Override
    public void render(GuiGraphics g, int mx, int my, float partialTick) {
        hud.renderEditorBackdrop(g, width, height);
        int accent = hud.accentColor();

        List<AbyssHudElement> elements = hud.availableElements();
        if (selected != null && !elements.contains(selected)) {
            selected = null;
        }
        if (popup != null && !elements.contains(popup.element)) {
            popup = null;
        }

        if (guideX != null) {
            g.fill(Math.round(guideX), 0, Math.round(guideX) + 1, height, withAlpha(accent, 170));
        }
        if (guideY != null) {
            g.fill(0, Math.round(guideY), width, Math.round(guideY) + 1, withAlpha(accent, 170));
        }

        boolean idle = drag == Drag.NONE && popup == null;
        AbyssHudElement hovered = idle && !toolbar.contains(mx, my) ? elementAt(mx, my) : null;

        for (AbyssHudElement element : elements) {
            HudBox box = hud.box(element, true);
            drawGhostable(g, element, box, partialTick);
            int x = floor(box.x()), y = floor(box.y()), w = ceil(box.right()) - x, h = ceil(box.bottom()) - y;
            if (element == selected) {
                border(g, x - 1, y - 1, w + 2, h + 2, accent);
                int hx = x + w - HANDLE / 2, hy = y + h - HANDLE / 2;
                g.fill(hx - 1, hy - 1, hx + HANDLE + 1, hy + HANDLE + 1, 0xFF06050C);
                g.fill(hx, hy, hx + HANDLE, hy + HANDLE, accent);
            } else if (element == hovered) {
                border(g, x - 1, y - 1, w + 2, h + 2, alpha(TEXT, 0.6f));
            } else {
                border(g, x - 1, y - 1, w + 2, h + 2, 0x50FFFFFF);
            }
        }
        // Icons and the label on top of every element
        for (AbyssHudElement element : elements) {
            HudBox box = hud.box(element, true);
            Icons icons = icons(box);
            boolean lit = element == selected || element == hovered || inside(mx, my, icons.gearX, icons.y, ICON, ICON);
            gearIcon(g, icons.gearX, icons.y, lit ? accent : alpha(TEXT, 0.55f));
            if (element == selected) {
                eyeIcon(g, icons.eyeX, icons.y, hud.placement(element).visible(), accent);
                drawLabel(g, element, box, icons);
            }
        }

        toolbarHits.clear();
        if (idle) {
            drawHints(g, accent);
            drawToolbar(g, mx, my, accent);
        }
        if (popup != null) {
            popup.render(g, font, mx, my, width, height);
        }
    }

    /** No @Override: on 1.21.1 it replaces vanilla's blurred background with nothing (render() draws ours) */
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
    }

    /** Hidden elements stay on screen as ghosts, so they can be found and brought back */
    private void drawGhostable(GuiGraphics g, AbyssHudElement element, HudBox box, float partialTick) {
        boolean hidden = !hud.placement(element).visible();
        if (hidden) {
            g.flush();
            g.setColor(1f, 1f, 1f, 0.3f);
        }
        hud.drawElement(g, element, box, partialTick, true);
        if (hidden) {
            g.flush();
            g.setColor(1f, 1f, 1f, 1f);
        }
    }

    /** Label with name, scale % and "hidden" tag - below the element if there is room, above it otherwise */
    private void drawLabel(GuiGraphics g, AbyssHudElement element, HudBox box, Icons icons) {
        HudPlacement placement = hud.placement(element);
        MutableComponent label = Component.empty().append(element.displayName())
                .append(" \u00b7 " + Math.round(hud.scaleOf(element) * 100) + "%");
        if (!placement.visible()) {
            label.append(" \u00b7 ").append(Component.translatable("gui.abysscore.hud.hidden"));
        }
        int below = ceil(box.bottom()) + (icons.below ? ICON + 5 : 4);
        int above = floor(box.y()) - 11 - (icons.above ? ICON + 3 : 0);
        int ly = below + 9 <= height || above < 0 ? below : above;
        int lw = font.width(label);
        int lx = Math.max(2, Math.min(floor(box.x()), width - lw - 2));
        g.fill(lx - 2, ly - 1, lx + lw + 2, ly + 9, 0xC0080611);
        g.drawString(font, label, lx, ly, TEXT, false);
    }

    private void drawHints(GuiGraphics g, int accent) {
        int w = Math.max(font.width(Component.translatable("gui.abysscore.hud.hint.mouse")),
                font.width(Component.translatable("gui.abysscore.hud.hint.keys")));
        g.fill(width / 2 - w / 2 - 4, 3, width / 2 + w / 2 + 4, 39, 0x90080611);   // readable over the elements
        centered(g, font, title, width / 2, 6, accent);
        g.drawCenteredString(font, Component.translatable("gui.abysscore.hud.hint.mouse"), width / 2, 18, TEXT);
        g.drawCenteredString(font, Component.translatable("gui.abysscore.hud.hint.keys"), width / 2, 29, TEXT_DIM);
    }

    /** Reset All | Cancel | Done, at the bottom (or wherever it doesn't cover the selected element) */
    private void drawToolbar(GuiGraphics g, int mx, int my, int accent) {
        int w = TOOL_BUTTON * 3 + 4 + PAD * 2, h = ROW + PAD * 2;
        toolbar = placeToolbar(w, h);
        int x = (int) toolbar.x(), y = (int) toolbar.y();
        panel(g, x, y, w, h, accent);
        int bx = x + PAD, by = y + PAD;
        toolButton(g, mx, my, bx, by, Component.translatable("gui.abysscore.hud.reset_all"), BAD, this::resetAll);
        toolButton(g, mx, my, bx + TOOL_BUTTON + 2, by, Component.translatable("gui.cancel"), accent, this::cancel);
        toolButton(g, mx, my, bx + (TOOL_BUTTON + 2) * 2, by, Component.translatable("gui.done"), GOOD, this::onClose);
    }

    private HudBox placeToolbar(int w, int h) {
        HudBox[] spots = {
                new HudBox((width - w) / 2f, height - h - EDGE_MARGIN, w, h),
                new HudBox((width - w) / 2f, 42, w, h),
                new HudBox(EDGE_MARGIN, height - h - EDGE_MARGIN, w, h),
                new HudBox(width - w - EDGE_MARGIN, height - h - EDGE_MARGIN, w, h),
        };
        if (selected == null) {
            return spots[0];
        }
        HudBox target = hud.box(selected, true);
        for (HudBox spot : spots) {
            if (!spot.overlaps(target)) {
                return spot;
            }
        }
        return spots[0];
    }

    private void toolButton(GuiGraphics g, int mx, int my, int x, int y, Component label, int color, Runnable action) {
        boolean hover = inside(mx, my, x, y, TOOL_BUTTON, ROW);
        g.fill(x, y, x + TOOL_BUTTON, y + ROW, hover ? PANEL_HI : CONTROL);
        border(g, x, y, TOOL_BUTTON, ROW, hover ? color : EDGE);
        fitted(g, font, label, x, y, TOOL_BUTTON, ROW, hover ? TEXT : TEXT_DIM);
        toolbarHits.add(new Hit(x, y, TOOL_BUTTON, ROW, action));
    }



    // Icon positions (same maths for drawing and clicking)

    private record Icons(int eyeX, int gearX, int y, boolean above, boolean below) {}

    /** Just outside the element so they never cover it */
    private Icons icons(HudBox box) {
        int left = floor(box.x()), top = floor(box.y()), right = ceil(box.right()), bottom = ceil(box.bottom());
        int row = ICON * 2 + 4;   // eye, gap, gear
        if (top - ICON - 3 >= 0) {
            int gearX = Math.max(1 + ICON + 4, Math.min(right - ICON, width - ICON - 1));
            return new Icons(gearX - ICON - 4, gearX, top - ICON - 3, true, false);
        }
        int y = Math.max(1, top);
        if (right + 4 + row <= width - 1) {
            return new Icons(right + 4, right + 4 + ICON + 4, y, false, false);
        }
        if (left - 4 - row >= 1) {
            return new Icons(left - 4 - row, left - 4 - ICON, y, false, false);
        }
        int gearX = Math.max(1 + ICON + 4, Math.min(right - ICON, width - ICON - 1));
        return new Icons(gearX - ICON - 4, gearX, bottom + 3, false, true);
    }



    // Input

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (popup != null) {
            return popup.mouseClicked(mx, my, button);
        }

        if (button == GLFW.GLFW_MOUSE_BUTTON_RIGHT) {
            AbyssHudElement target = elementAt(mx, my);
            if (target == null) {
                return false;
            }
            selected = target;
            setVisible(target, !hud.placement(target).visible());
            return true;
        }
        if (button != GLFW.GLFW_MOUSE_BUTTON_LEFT) {
            return false;
        }

        if (toolbar.contains(mx, my)) {
            for (Hit hit : List.copyOf(toolbarHits)) {
                if (inside(mx, my, hit.x, hit.y, hit.w, hit.h)) {
                    hit.action.run();
                }
            }
            return true;
        }

        // Icons first: they sit outside the boxes and may overlap other elements
        AbyssHudElement gearOf = gearAt(mx, my);
        if (gearOf != null) {
            openPopup(gearOf);
            return true;
        }
        if (selected != null) {
            HudBox box = hud.box(selected, true);
            Icons icons = icons(box);
            if (inside(mx, my, icons.eyeX - 1, icons.y - 1, ICON + 2, ICON + 2)) {
                setVisible(selected, !hud.placement(selected).visible());
                return true;
            }
            if (onHandle(mx, my, box)) {
                drag = Drag.RESIZE;
                return true;
            }
        }

        AbyssHudElement target = elementAt(mx, my);
        selected = target;
        if (target != null) {
            HudBox box = hud.box(target, true);
            grabX = (float) mx - box.x();
            grabY = (float) my - box.y();
            drag = Drag.MOVE;
        }
        return true;
    }

    @Override
    public boolean mouseDragged(double mx, double my, int button, double dx, double dy) {
        if (popup != null) {
            return popup.mouseDragged(mx);
        }
        if (selected == null) {
            return false;
        }
        switch (drag) {
            case MOVE -> dragMove((float) mx, (float) my);
            case RESIZE -> dragResize(mx, my);
            default -> { return false; }
        }
        return true;
    }

    @Override
    public boolean mouseReleased(double mx, double my, int button) {
        if (popup != null) {
            popup.mouseReleased();
        }
        drag = Drag.NONE;
        guideX = guideY = null;
        return true;
    }

    /** 1.21.1 signature (no @Override: on 1.20.1 this is just an extra method) */
    public boolean mouseScrolled(double mx, double my, double scrollX, double scrollY) {
        return scroll(mx, my, scrollY);
    }

    /** 1.20.1 signature (no @Override: on 1.21.1 this is just an extra method) */
    public boolean mouseScrolled(double mx, double my, double delta) {
        return scroll(mx, my, delta);
    }

    private boolean scroll(double mx, double my, double amount) {
        AbyssHudElement target;
        if (popup != null) {
            if (!popup.contains(mx, my)) {
                return false;
            }
            target = popup.element;
        } else {
            target = elementAt(mx, my);
            if (target == null) {
                target = selected;
            }
        }
        if (target == null || amount == 0) {
            return false;
        }
        selected = target;
        scaleAroundCentre(target, hud.scaleOf(target) + (float) Math.signum(amount) * hud.scaleStep());
        return true;
    }

    @Override
    public boolean keyPressed(int key, int scan, int modifiers) {
        if (popup != null && key == GLFW.GLFW_KEY_ESCAPE) {
            closePopup();
            return true;
        }
        if (selected != null) {
            int step = hasShiftDown() ? NUDGE_SHIFT : NUDGE;
            int dx = 0;
            if (key == GLFW.GLFW_KEY_LEFT) {
                dx = -step;
            } else if (key == GLFW.GLFW_KEY_RIGHT) {
                dx = step;
            }
            int dy = 0;
            if (key == GLFW.GLFW_KEY_UP) {
                dy = -step;
            } else if (key == GLFW.GLFW_KEY_DOWN) {
                dy = step;
            }
            if (dx != 0 || dy != 0) {
                HudBox box = hud.box(selected, true);
                moveTo(selected, box.x() + dx, box.y() + dy);
                return true;
            }
            if (key == GLFW.GLFW_KEY_R && popup == null) {
                resetElement(selected);
                return true;
            }
        }
        if (key == GLFW.GLFW_KEY_TAB && popup == null) {
            List<AbyssHudElement> elements = hud.availableElements();
            if (!elements.isEmpty()) {
                selected = elements.get((elements.indexOf(selected) + 1) % elements.size());
            }
            return true;
        }
        return super.keyPressed(key, scan, modifiers);
    }



    // Moving and sizing

    private void dragMove(float mx, float my) {
        HudBox box = hud.box(selected, true);
        float x = HudPositioning.clamp(mx - grabX, 0, Math.max(0, width - box.w()));
        float y = HudPositioning.clamp(my - grabY, 0, Math.max(0, height - box.h()));
        guideX = guideY = null;
        if (!hasShiftDown()) {   // Shift moves freely
            HudLayoutMath.Snap sx = HudLayoutMath.snap(x, box.w(), snapLines(true), SNAP_RANGE);
            HudLayoutMath.Snap sy = HudLayoutMath.snap(y, box.h(), snapLines(false), SNAP_RANGE);
            x = sx.start();
            y = sy.start();
            guideX = sx.guide();
            guideY = sy.guide();
        }
        moveTo(selected, x, y);
    }

    /** The screen's edges and centre, then the edges and centres of the other elements */
    private List<Float> snapLines(boolean horizontal) {
        int size = horizontal ? width : height;
        List<Float> lines = new ArrayList<>(List.of((float) EDGE_MARGIN, size / 2f, (float) (size - EDGE_MARGIN)));
        for (AbyssHudElement element : hud.availableElements()) {
            if (element == selected) {
                continue;
            }
            HudBox other = hud.box(element, true);
            if (horizontal) {
                lines.add(other.x());
                lines.add(other.centerX());
                lines.add(other.right());
            } else {
                lines.add(other.y());
                lines.add(other.centerY());
                lines.add(other.bottom());
            }
        }
        return lines;
    }

    /** Pulling the corner keeps the opposite corner where it is */
    private void dragResize(double mx, double my) {
        HudBox box = hud.box(selected, true);
        HudBounds bounds = selected.bounds(true);
        float scale = Math.max((float) (mx - box.x()) / Math.max(1f, bounds.width()),
                (float) (my - box.y()) / Math.max(1f, bounds.height()));
        applyScale(selected, scale, box.x(), box.y());
    }



    // Lookups

    /** The element under the point: the selected one wins (so it stays grabbable), then the smallest */
    @Nullable
    private AbyssHudElement elementAt(double mx, double my) {
        if (selected != null && hud.box(selected, true).contains(mx, my)) {
            return selected;
        }
        AbyssHudElement best = null;
        float bestArea = Float.MAX_VALUE;
        for (AbyssHudElement element : hud.availableElements()) {
            HudBox box = hud.box(element, true);
            float area = box.w() * box.h();
            if (box.contains(mx, my) && area < bestArea) {
                best = element;
                bestArea = area;
            }
        }
        return best;
    }

    @Nullable
    private AbyssHudElement gearAt(double mx, double my) {
        List<AbyssHudElement> elements = hud.availableElements();
        if (selected != null && elements.remove(selected)) {
            // drawn last = on top
            elements.add(0, selected);
        }
        for (AbyssHudElement element : elements) {
            Icons icons = icons(hud.box(element, true));
            if (inside(mx, my, icons.gearX - 1, icons.y - 1, ICON + 2, ICON + 2)) {
                return element;
            }
        }
        return null;
    }

    private static boolean onHandle(double mx, double my, HudBox box) {
        double hx = box.right(), hy = box.bottom();
        return Math.abs(mx - hx) <= HANDLE && Math.abs(my - hy) <= HANDLE;
    }

    private static int floor(float v) {
        return (int) Math.floor(v);
    }

    private static int ceil(float v) {
        return (int) Math.ceil(v);
    }
}
