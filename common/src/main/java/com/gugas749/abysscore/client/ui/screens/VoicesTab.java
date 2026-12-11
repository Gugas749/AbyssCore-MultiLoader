package com.gugas749.abysscore.client.ui.screens;

import com.gugas749.abysscore.api.gui.render.AbyssDraw;
import com.gugas749.abysscore.api.gui.screen.AbyssTab;
import com.gugas749.abysscore.api.gui.screen.TabContext;
import com.gugas749.abysscore.api.gui.theme.AbyssTheme;
import com.gugas749.abysscore.api.gui.widget.AbyssButton;
import com.gugas749.abysscore.api.gui.widget.AbyssScrollList;
import com.gugas749.abysscore.api.gui.widget.AbyssSlider;
import com.gugas749.abysscore.api.gui.widget.AbyssTextField;
import com.gugas749.abysscore.api.gui.widget.AbyssToggle;
import com.gugas749.abysscore.api.voices.AbyssVoiceSpec;
import com.gugas749.abysscore.api.voices.client.AbyssVoicesClient;
import com.gugas749.abysscore.network.AbyssNetwork;
import com.gugas749.abysscore.network.voices.VoiceSendPacket;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Supplier;

public class VoicesTab implements AbyssTab {
    public record Target(UUID uuid, String name) {}

    // Editor state survives closing the menu while the game runs
    private static String text = "";
    private static int count = 3;
    private static int color = AbyssVoiceSpec.DEFAULT.color();
    private static float size = 1.1f;
    private static boolean randomSize = true;
    private static int lifeTicks = AbyssVoiceSpec.DEFAULT.lifeTicks();
    private static int interval = 10;
    private static boolean sound = true;
    private static UUID selected;   // null = everyone

    private final Supplier<List<Target>> players;

    public VoicesTab(Supplier<List<Target>> players) {
        this.players = players;
    }

    private static Component tr(String key, Object... args) {
        return Component.translatable("gui.abysscore.voices." + key, args);
    }

    /** What the editor describes. '|' separates several lines */
    public static AbyssVoiceSpec spec() {
        List<String> lines = new ArrayList<>();
        for (String s : text.split("\\|")) {
            if (!s.isBlank()) {
                lines.add(s.trim());
            }
        }
        float min = randomSize ? size * 0.65f : size;
        float max = randomSize ? size * 1.45f : size;
        return new AbyssVoiceSpec(lines, count, color, lifeTicks, min, max, interval, sound);
    }

    @Override
    public Component title() {
        return Component.literal("\u2727 ").append(tr("tab"));
    }

    @Override
    public void init(TabContext ctx) {
        var font = ctx.font();
        int listW = 104;
        List<Target> targets = new ArrayList<>();
        targets.add(new Target(null, tr("everyone").getString()));
        targets.addAll(players.get());
        if (selected != null && targets.stream().noneMatch(t -> selected.equals(t.uuid()))) {
            selected = null;
        }

        AbyssScrollList<Target> list = ctx.add(new AbyssScrollList<Target>(ctx.x, ctx.y + 10, listW, ctx.height - 10, 13,
                (g, t, x, y, w, h, hover, sel) -> {
                    int textColor = AbyssTheme.TEXT;
                    if (sel) {
                        textColor = AbyssTheme.TEXT_BRIGHT;
                    } else if (t.uuid() == null) {
                        textColor = AbyssTheme.ACCENT;
                    }
                    g.drawString(font, AbyssDraw.trimmed(font, Component.literal(t.name()), w - 2), x, y + 3, textColor, false);
                }));
        list.setItems(targets);
        list.setSelected(targets.stream().filter(t -> Objects.equals(t.uuid(), selected)).findFirst().orElse(targets.get(0)));
        list.onSelect(t -> selected = t.uuid());

        int x = ctx.x + listW + 8, w = ctx.x + ctx.width - x, half = (w - 4) / 2;

        AbyssTextField field = ctx.add(new AbyssTextField(x, ctx.y + 10, w, tr("text_hint")));
        field.setMaxLength(256);
        field.setValue(text);
        field.setResponder(s -> text = s);

        ctx.add(new AbyssSlider(x, ctx.y + 46, half, (count - 1) / 19.0,
                v -> tr("count", 1 + (int) Math.round(v * 19)), v -> count = 1 + (int) Math.round(v * 19)));
        ctx.add(new AbyssSlider(x + half + 4, ctx.y + 46, half, (size - 0.5f) / 2.5f,
                v -> tr("size", String.format(Locale.ROOT, "%.1f", 0.5 + v * 2.5)), v -> size = (float) (0.5 + v * 2.5)));

        AbyssTextField hex = ctx.add(new AbyssTextField(x, ctx.y + 70, 64, Component.literal("RRGGBB")));
        hex.setMaxLength(7);
        hex.setValue(String.format(Locale.ROOT, "%06X", color));
        hex.setResponder(s -> {
            String t = s.trim().startsWith("#") ? s.trim().substring(1) : s.trim();
            if (t.length() == 6) {
                try {
                    color = Integer.parseInt(t, 16);
                } catch (NumberFormatException ignored) { /* still typing */ }
            }
        });
        ctx.add(new AbyssSlider(x + half + 4, ctx.y + 70, half, (lifeTicks - 20) / 280.0,
                v -> tr("life", String.format(Locale.ROOT, "%.1f", (20 + v * 280) / 20.0)),
                v -> lifeTicks = 20 + (int) Math.round(v * 280)));

        ctx.add(new AbyssSlider(x, ctx.y + 94, half, interval / 100.0,
                v -> tr("interval", String.format(Locale.ROOT, "%.1f", v * 5)), v -> interval = (int) Math.round(v * 100)));
        ctx.add(new AbyssToggle(x + half + 4, ctx.y + 94, tr("sound"), sound, on -> sound = on));
        ctx.add(new AbyssToggle(x, ctx.y + 118, tr("random_size"), randomSize, on -> randomSize = on));

        // Colour presets: little swatch buttons (the colours are drawn over them in renderAfter)
        for (int i = 0; i < PRESETS.length; i++) {
            int c = PRESETS[i];
            ctx.add(new AbyssButton(x + half + 4 + i * 18, ctx.y + 118, 16, Component.empty(), b -> {
                color = c;
                ctx.rebuild();
            }));
        }

        int by = ctx.y + ctx.height - AbyssButton.HEIGHT, third = (w - 8) / 3;
        ctx.add(new AbyssButton(x, by, third, tr("preview"), b -> AbyssVoicesClient.show(spec())));
        ctx.add(new AbyssButton(x + third + 4, by, third, tr("clear"), AbyssButton.Style.DANGER,
                b -> AbyssNetwork.sendToServer(new VoiceSendPacket(selected, null))));
        ctx.add(new AbyssButton(x + 2 * (third + 4), by, third, tr("send"),
                b -> AbyssNetwork.sendToServer(new VoiceSendPacket(selected, spec()))));
    }

    /** Colour presets: AbyssMagic's whisper purple, blood, void violet, pale, ember, sickly green */
    private static final int[] PRESETS = {0x5A1488, 0xC0182E, 0x9B6BFF, 0xE8E0F0, 0xFF6A1F, 0x7CD957};

    @Override
    public void render(GuiGraphics g, TabContext ctx, int mouseX, int mouseY, float partialTick) {
        var font = ctx.font();
        int listW = 104, x = ctx.x + listW + 8;
        AbyssDraw.sectionTitle(g, font, tr("targets"), ctx.x, ctx.y);
        AbyssDraw.sectionTitle(g, font, tr("message"), x, ctx.y);
        g.drawString(font, tr("lines_hint"), x, ctx.y + 34, AbyssTheme.TEXT_DIM, false);
        Component targetName = tr("everyone");
        if (selected != null) {
            targetName = Component.literal(players.get().stream()
                    .filter(t -> selected.equals(t.uuid()))
                    .map(Target::name)
                    .findFirst().orElse("?"));
        }
        Component target = tr("target", targetName);
        g.drawString(font, target, x, ctx.y + ctx.height - AbyssButton.HEIGHT - 12, AbyssTheme.TEXT, false);
    }

    @Override
    public void renderAfter(GuiGraphics g, TabContext ctx, int mouseX, int mouseY, float partialTick) {
        int listW = 104, x = ctx.x + listW + 8, w = ctx.x + ctx.width - x, half = (w - 4) / 2;
        g.fill(x + 68, ctx.y + 72, x + 84, ctx.y + 88, 0xFF000000 | color);
        AbyssDraw.outline(g, x + 68, ctx.y + 72, 16, 16, 0xFF46506E);
        for (int i = 0; i < PRESETS.length; i++) {
            int bx = x + half + 4 + i * 18, y = ctx.y + 118;
            g.fill(bx + 3, y + 4, bx + 13, y + 16, 0xFF000000 | PRESETS[i]);
            if (PRESETS[i] == color) {
                AbyssDraw.outline(g, bx, y, 16, 20, AbyssTheme.ACCENT);
            }
        }
    }
}
