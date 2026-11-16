package com.gugas749.abysscore.api.gui.hud;

import com.gugas749.abysscore.api.gui.theme.AbyssTheme;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;

/**
 * CLIENT. A mod's movable HUD: its elements, where they sit, and the layout editor.
 * AbyssCore draws and edits; the mod keeps its data and its config file.
 *
 *   public final class MyHud extends AbyssHud {
 *       public static final MyHud INSTANCE = new MyHud();
 *       public Component title() { return Component.translatable("hud.mymod.layout"); }
 *       public List<MyHudElement> elements() { return List.of(MyHudElement.values()); }
 *       public HudPlacement placement(AbyssHudElement e) { return MyConfig.placements.get(e.id()); }
 *       public void setPlacement(AbyssHudElement e, HudPlacement p) { MyConfig.placements.put(e.id(), p); }
 *       public void save()   { MyConfig.write(); }
 *       public void revert() { MyConfig.reload(); }
 *   }
 *
 *   MyHud.INSTANCE.render(guiGraphics, partialTick);   // HUD layer
 *   MyHud.INSTANCE.openEditor();                       // key / button
 *   dispatcher.register(MyHud.INSTANCE.editorCommand("myhud"));
 */
public abstract class AbyssHud {

    // -- What a mod defines -----------------------------------------------------

    /** Shown at the top of the editor. */
    public abstract Component title();

    /** Every element, in drawing order (later ones on top). Unavailable ones are skipped. */
    public abstract List<? extends AbyssHudElement> elements();

    /** The element's LIVE placement (what the HUD draws now). Must not return null. */
    public abstract HudPlacement placement(AbyssHudElement element);

    /** Changes the live placement (the editor calls this; nothing is written to disk yet). */
    public abstract void setPlacement(AbyssHudElement element, HudPlacement placement);

    /** Writes the live placements and element settings to the mod's config. */
    public abstract void save();

    /** Throws away live changes since the last save (editor Cancel). */
    public abstract void revert();

    // -- Optional ---------------------------------------------------------------

    /** What placement offsets mean. Must match how the mod's saved layouts were written. */
    public HudPositioning positioning() {
        return HudPositioning.ALIGNED;
    }

    public float minScale()  { return 0.5f; }
    public float maxScale()  { return 2f; }

    /** Scale change per scroll notch / slider step; resizing snaps to it too. */
    public float scaleStep() { return 0.05f; }

    /** Editor highlight colour (ARGB): selection frame, guides, popup crest. */
    public int accentColor() {
        return AbyssTheme.ACCENT;
    }

    /** What the editor draws over the game, under the elements. Default: a light fog. */
    public void renderEditorBackdrop(GuiGraphics g, int width, int height) {
        g.fillGradient(0, 0, width, height / 2, 0x80303A50, 0x50303A50);
        g.fillGradient(0, height / 2, width, height, 0x50303A50, 0x80303A50);
    }

    /** Non-null = the editor can't open now; this is shown to the player instead. */
    @Nullable
    public Component editorUnavailableReason() {
        return null;
    }

    /** Whether {@link #render} draws anything at all. Default: in a world, HUD not hidden (F1). */
    protected boolean shouldRender() {
        Minecraft mc = Minecraft.getInstance();
        return mc.player != null && !mc.options.hideGui;
    }

    /** The editor opened (e.g. stop a config reload from wiping the edit in progress). */
    protected void onEditorOpened() {}

    /** The editor closed, after save() or revert(). */
    protected void onEditorClosed() {}

    /** Chat feedback for the "reset" sub-command of {@link #editorCommand}. */
    protected Component resetMessage() {
        return Component.translatable("gui.abysscore.hud.reset_done", title());
    }

    /** Every element back to its default placement and settings (live values; save() writes them). */
    public void resetAll() {
        for (AbyssHudElement element : elements()) resetElement(element);
    }

    /** One element back to its default placement (shown, size 100 %) and its default settings. */
    public void resetElement(AbyssHudElement element) {
        setPlacement(element, element.defaultPlacement());
        element.resetSettings();
    }

    // -- Using it ---------------------------------------------------------------

    /** Draws every available, visible element. Draws nothing while the editor is open. */
    public final void render(GuiGraphics g, float partialTick) {
        if (!shouldRender() || isEditing()) return;
        for (AbyssHudElement element : elements()) {
            if (!element.isAvailable() || !placement(element).visible()) continue;
            drawElement(g, element, box(element, false), partialTick, false);
        }
    }

    /** Draws one element in a box (as returned by {@link #box}), at its scale. */
    public final void drawElement(GuiGraphics g, AbyssHudElement element, HudBox box, float partialTick, boolean preview) {
        HudBounds bounds = element.bounds(preview);
        float scale = scaleOf(element);
        g.pose().pushPose();
        g.pose().translate(box.x() - bounds.x0() * scale, box.y() - bounds.y0() * scale, 0f);
        g.pose().scale(scale, scale, 1f);
        element.render(g, partialTick, preview);
        g.pose().popPose();
    }

    /** Where an element is on screen now, scale included. */
    public final HudBox box(AbyssHudElement element, boolean preview) {
        int sw = screenWidth(), sh = screenHeight();
        HudPlacement placement = placement(element);
        HudBounds bounds = element.bounds(preview);
        float scale = scaleOf(element);
        HudPositioning positioning = positioning();
        if (!placement.isAuto()) return positioning.place(placement, bounds, scale, sw, sh);

        float w = positioning.scaledWidth(bounds, scale), h = positioning.scaledHeight(bounds, scale);
        HudBox auto = element.autoBox(this, w, h, preview);
        return new HudBox(auto.x(), auto.y(), w, h).clampedTo(sw, sh);
    }

    /** The element's scale, clamped to this HUD's range. */
    public final float scaleOf(AbyssHudElement element) {
        return HudPositioning.clamp(placement(element).scale(), minScale(), maxScale());
    }

    /** The elements that apply right now, in drawing order. */
    public final List<AbyssHudElement> availableElements() {
        List<AbyssHudElement> out = new ArrayList<>();
        for (AbyssHudElement element : elements()) if (element.isAvailable()) out.add(element);
        return out;
    }

    /** Opens the layout editor, or tells the player why it can't open. */
    public final void openEditor() {
        Minecraft mc = Minecraft.getInstance();
        Component reason = editorUnavailableReason();
        if (reason != null) {
            if (mc.player != null) mc.player.displayClientMessage(reason, true);
            return;
        }
        mc.setScreen(new HudEditorScreen(this));
    }

    /** True while this HUD's editor is the open screen. */
    public final boolean isEditing() {
        return Minecraft.getInstance().screen instanceof HudEditorScreen editor && editor.hud() == this;
    }

    /** A client command: {@code /<name>} opens the editor, {@code /<name> reset} resets and saves. */
    public final LiteralArgumentBuilder<CommandSourceStack> editorCommand(String name) {
        return Commands.literal(name)
                .executes(ctx -> {
                    // The chat screen closes after the command; tell() opens the editor next frame.
                    Minecraft mc = Minecraft.getInstance();
                    mc.tell(this::openEditor);
                    return 1;
                })
                .then(Commands.literal("reset").executes(ctx -> {
                    resetAll();
                    save();
                    ctx.getSource().sendSuccess(this::resetMessage, false);
                    return 1;
                }));
    }

    public static int screenWidth() {
        return Minecraft.getInstance().getWindow().getGuiScaledWidth();
    }

    public static int screenHeight() {
        return Minecraft.getInstance().getWindow().getGuiScaledHeight();
    }
}
