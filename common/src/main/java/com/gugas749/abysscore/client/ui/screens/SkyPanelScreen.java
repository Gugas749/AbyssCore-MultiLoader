package com.gugas749.abysscore.client.ui.screens;

import com.gugas749.abysscore.api.gui.dialog.AbyssDialog;
import com.gugas749.abysscore.api.gui.layout.AbyssLayout;
import com.gugas749.abysscore.api.gui.render.AbyssDraw;
import com.gugas749.abysscore.api.gui.screen.AbyssPanelScreen;
import com.gugas749.abysscore.api.gui.screen.AbyssTab;
import com.gugas749.abysscore.api.gui.screen.TabContext;
import com.gugas749.abysscore.api.gui.theme.AbyssTheme;
import com.gugas749.abysscore.api.gui.widget.AbyssButton;
import com.gugas749.abysscore.api.gui.widget.AbyssScrollList;
import com.gugas749.abysscore.api.gui.widget.AbyssSlider;
import com.gugas749.abysscore.api.gui.widget.AbyssTextField;
import com.gugas749.abysscore.api.gui.widget.AbyssToggle;
import com.gugas749.abysscore.api.network.AbyssPacketContext;
import com.gugas749.abysscore.api.permission.AbyssPermissionLevel;
import com.gugas749.abysscore.api.sky.AbyssSkySpec;
import com.gugas749.abysscore.api.sky.client.AbyssSkyClient;
import com.gugas749.abysscore.network.AbyssNetwork;
import com.gugas749.abysscore.network.sky.SkyEditPacket;
import com.gugas749.abysscore.network.sky.SkyPanelPacket;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class SkyPanelScreen extends AbyssPanelScreen {
    private static final int SKY = 0, FOG = 1, CLOUDS = 2;

    /** Editor state survives closing the panel while the game runs */
    private static AbyssSkySpec edit = AbyssSkySpec.tint(0x9B6BFF, 0.85f);
    private static int target = SKY;
    private static boolean previewOn = true;

    private static SkyPanelPacket data = new SkyPanelPacket(false, "minecraft:overworld", null,
            new LinkedHashMap<>(), new LinkedHashMap<>(), List.of());

    private TabContext current;
    /** Where the next panel opened by the server goes back to (set by openFrom) */
    private static Screen pendingParent;



    public SkyPanelScreen() {
        this(null);
    }

    public SkyPanelScreen(Screen parent) {
        super(Component.translatable("gui.abysscore.sky.title"), parent);
    }

    /** Asks the server for the panel; closing it comes back to parent */
    public static void openFrom(Screen parent) {
        pendingParent = parent;
        send(SkyEditPacket.Action.OPEN, null, "");
    }



    // Packet

    public static void handle(SkyPanelPacket packet, AbyssPacketContext ctx) {
        ctx.enqueueWork(() -> {
            data = packet;
            Minecraft mc = Minecraft.getInstance();
            if (packet.open()) {
                mc.setScreen(new SkyPanelScreen(pendingParent));
                pendingParent = null;
            } else if (mc.screen instanceof SkyPanelScreen s && s.current != null) {
                s.current.rebuild();
            }
        });
    }

    private static void send(SkyEditPacket.Action action, AbyssSkySpec spec, String arg) {
        AbyssNetwork.sendToServer(new SkyEditPacket(action, spec, arg));
    }



    // Screen

    @Override
    protected void addTabs(List<AbyssTab> tabs) {
        tabs.add(new EditorTab());
        tabs.add(new PresetsTab());
        tabs.add(new ActiveTab());
    }

    @Override
    protected int panelWidth() {
        return 372;
    }

    @Override
    protected int panelHeight() {
        return 262;
    }

    @Override
    protected AbyssPermissionLevel requiredLevel() {
        return AbyssPermissionLevel.ADMIN;
    }

    /** Light dim so the previewed sky shows around the panel */
    @Override
    protected int backgroundDim() {
        return previewOn ? 0x28000000 : 0x90000000;
    }

    @Override
    protected void init() {
        super.init();
        updatePreview();
    }

    @Override
    public void removed() {
        super.removed();
        AbyssSkyClient.setPreview(null);
    }

    private static void updatePreview() {
        AbyssSkyClient.setPreview(previewOn ? edit : null);
    }

    private static void setEdit(AbyssSkySpec spec) {
        edit = spec;
        updatePreview();
    }



    // Helpers

    private static int targetColor() {
        switch (target) {
            case FOG:    return edit.fog();
            case CLOUDS: return edit.clouds();
            default:     return edit.sky();
        }
    }

    /** The colour actually used for the target (AUTO resolves to the sky colour) */
    private static int resolved(int which) {
        int c = edit.sky();
        if (which == FOG) {
            c = edit.fog();
        } else if (which == CLOUDS) {
            c = edit.clouds();
        }
        return c == AbyssSkySpec.AUTO ? edit.sky() : c;
    }

    private static void setTargetColor(int rgb) {
        switch (target) {
            case FOG:
                setEdit(edit.withFog(rgb));
                break;
            case CLOUDS:
                setEdit(edit.withClouds(rgb));
                break;
            default:
                setEdit(edit.withSky(rgb));
                break;
        }
    }

    private static int channel(int rgb, int shift) {
        return (rgb >> shift) & 0xFF;
    }

    private static Component tr(String key, Object... args) {
        return Component.translatable("gui.abysscore.sky." + key, args);
    }

    /** Picks an online player and sends the action with their name */
    private static void pickPlayer(TabContext ctx, String key, SkyEditPacket.Action action, AbyssSkySpec spec) {
        String looking = Minecraft.getInstance().crosshairPickEntity instanceof Player p ? p.getGameProfile().getName() : null;
        ctx.open(AbyssDialog.choose(ctx.screen(), tr(key), tr("pick_player"), data.players(), looking,
                name -> send(action, spec, name)));
    }

    private static void swatch(GuiGraphics g, int x, int y, int w, int h, int rgb) {
        g.fill(x, y, x + w, y + h, 0xFF000000 | rgb);
        AbyssDraw.outline(g, x, y, w, h, 0xFF46506E);
    }



    // Editor tab

    private class EditorTab implements AbyssTab {
        @Override
        public Component title() {
            return tr("tab.editor");
        }

        @Override
        public void init(TabContext ctx) {
            current = ctx;
            int x = ctx.x, y = ctx.y, w = ctx.width;
            int third = (w - 8) / 3, half = (w - 4) / 2;

            // Which colour the sliders edit
            String[] names = {"sky", "fog", "clouds"};
            for (int i = 0; i < 3; i++) {
                int idx = i;
                AbyssButton b = ctx.add(new AbyssButton(x + i * 54, y, 52, tr("target." + names[i]), btn -> {
                    target = idx;
                    ctx.rebuild();
                }));
                b.active = target != i;
            }

            // Auto (fog / clouds follow the sky) + hex field
            boolean auto = target != SKY && targetColor() == AbyssSkySpec.AUTO;
            if (target != SKY) {
                ctx.add(new AbyssToggle(x + 166, y, tr("auto"), auto, on -> {
                    setTargetColor(on ? AbyssSkySpec.AUTO : edit.sky());
                    ctx.rebuild();
                }));
            }
            AbyssTextField hex = ctx.add(new AbyssTextField(x, y + 24, 70, Component.literal("RRGGBB")));
            hex.setMaxLength(7);
            hex.setValue(AbyssSkySpec.hex(auto ? edit.sky() : targetColor()));
            hex.setEditable(!auto);
            hex.setResponder(text -> {
                try {
                    int rgb = AbyssSkySpec.parseColor(text);
                    if (rgb != AbyssSkySpec.AUTO && rgb != (auto ? edit.sky() : targetColor())) {
                        setTargetColor(rgb);
                        ctx.rebuild();
                    }
                } catch (NumberFormatException ignored) {
                    // still typing
                }
            });

            // R / G / B
            int color = auto ? edit.sky() : targetColor();
            String[] rgbNames = {"R", "G", "B"};
            int[] shifts = {16, 8, 0};
            for (int i = 0; i < 3; i++) {
                int shift = shifts[i];
                String n = rgbNames[i];
                AbyssSlider s = ctx.add(new AbyssSlider(x + i * (third + 4), y + 48, third, channel(color, shift) / 255.0,
                        v -> Component.literal(n + ": " + (int) Math.round(v * 255)),
                        v -> {
                            int c = targetColor() == AbyssSkySpec.AUTO ? edit.sky() : targetColor();
                            int val = (int) Math.round(v * 255);
                            setTargetColor((c & ~(0xFF << shift)) | (val << shift));
                            hex.setValue(AbyssSkySpec.hex(targetColor()));
                        }));
                s.active = !auto;
            }

            // Settings
            ctx.add(new AbyssSlider(x, y + 72, half, edit.strength(),
                    v -> tr("strength", Math.round(v * 100)), v -> setEdit(edit.withStrength((float) v))));
            ctx.add(new AbyssSlider(x + half + 4, y + 72, half, edit.stars(),
                    v -> tr("stars", Math.round(v * 100)), v -> setEdit(edit.withStars((float) v))));
            ctx.add(new AbyssSlider(x, y + 96, half, edit.starField(),
                    v -> tr("star_field", Math.round(v * 100)), v -> setEdit(edit.withStarField((float) v))));
            ctx.add(new AbyssSlider(x + half + 4, y + 96, half, edit.fadeTicks() / 200.0,
                    v -> tr("fade", String.format(Locale.ROOT, "%.1f", v * 10)),
                    v -> setEdit(edit.withFadeTicks((int) Math.round(v * 200)))));

            ctx.add(new AbyssToggle(x, y + 120, tr("keep_brightness"), edit.keepBrightness(),
                    on -> setEdit(edit.withKeepBrightness(on))));
            ctx.add(new AbyssToggle(x + half + 4, y + 120, tr("preview"), previewOn, on -> {
                previewOn = on;
                updatePreview();
            }));

            // Actions
            ctx.add(new AbyssButton(x, y + 146, third, tr("apply_self"),
                    b -> send(SkyEditPacket.Action.APPLY_SELF, edit, "")));
            ctx.add(new AbyssButton(x + third + 4, y + 146, third, tr("apply_to"),
                    b -> pickPlayer(ctx, "apply_to", SkyEditPacket.Action.APPLY_PLAYER, edit)))
                    .active = !data.players().isEmpty();
            ctx.add(new AbyssButton(x + 2 * (third + 4), y + 146, third, tr("apply_all"),
                    b -> send(SkyEditPacket.Action.APPLY_ALL, edit, "")));
            ctx.add(new AbyssButton(x, y + 170, third, tr("set_dimension"),
                    b -> send(SkyEditPacket.Action.SET_DIMENSION, edit, data.dimension())));
            ctx.add(new AbyssButton(x + third + 4, y + 170, third, tr("save_preset"), b -> ctx.open(
                    AbyssDialog.input(ctx.screen(), tr("save_preset"), tr("preset_name"), "",
                            name -> name.trim().toLowerCase(Locale.ROOT).matches("[a-z0-9_-]{1,32}"),
                            name -> send(SkyEditPacket.Action.SAVE_PRESET, edit, name.trim().toLowerCase(Locale.ROOT))))));
            ctx.add(new AbyssButton(x + 2 * (third + 4), y + 170, third, tr("reset_editor"), b -> {
                setEdit(AbyssSkySpec.tint(0x9B6BFF, 0.85f));
                target = SKY;
                ctx.rebuild();
            }));
            ctx.add(new AbyssButton(x, y + 194, third, tr("clear_self"),
                    b -> send(SkyEditPacket.Action.CLEAR_SELF, null, "")));
            ctx.add(new AbyssButton(x + third + 4, y + 194, third, tr("clear_for"),
                    b -> pickPlayer(ctx, "clear_for", SkyEditPacket.Action.CLEAR_PLAYER, null)))
                    .active = !data.players().isEmpty();
        }

        @Override
        public void render(GuiGraphics g, TabContext ctx, int mouseX, int mouseY, float partialTick) {
            // Swatches of the three colours, right of the target buttons / hex field
            int sx = ctx.x + ctx.width - 3 * 22, sy = ctx.y + 26;
            for (int i = 0; i < 3; i++) {
                swatch(g, sx + i * 22, sy, 18, 16, resolved(i));
                if (i == target) {
                    g.fill(sx + i * 22, sy + 17, sx + i * 22 + 18, sy + 18, AbyssTheme.ACCENT);
                }
            }
            g.drawString(ctx.font(), tr("hint"), ctx.x + 78, ctx.y + 30, AbyssTheme.TEXT_DIM, false);
        }
    }



    // Presets tab

    private class PresetsTab implements AbyssTab {
        private String selected;

        @Override
        public Component title() {
            return tr("tab.presets");
        }

        @Override
        public void init(TabContext ctx) {
            current = ctx;
            Map<String, AbyssSkySpec> presets = data.presets();
            int listW = 130;
            var font = ctx.font();
            AbyssScrollList<String> list = ctx.add(new AbyssScrollList<String>(ctx.x, ctx.y, listW, ctx.height, 14,
                    (g, name, x, y, w, h, hovered, isSelected) -> {
                        AbyssSkySpec s = presets.get(name);
                        if (s != null) {
                            swatch(g, x, y + 2, 10, 9, s.sky());
                        }
                        g.drawString(font, name, x + 14, y + 3, isSelected ? AbyssTheme.TEXT_BRIGHT : AbyssTheme.TEXT, false);
                    }));
            list.setItems(new ArrayList<>(presets.keySet()));
            list.setSelected(selected);
            list.onSelect(name -> {
                selected = name;
                ctx.rebuild();
            });

            int bx = ctx.x + listW + 8, bw = ctx.width - listW - 8;
            var col = AbyssLayout.column(bx, ctx.y + 40, 4);
            AbyssSkySpec spec = selected == null ? null : presets.get(selected);
            List<AbyssButton> buttons = new ArrayList<>();
            buttons.add(col.add(ctx.add(new AbyssButton(0, 0, bw, tr("load"), b -> {
                setEdit(spec);
                target = SKY;
                ctx.screen().selectTab(0);
            }))));
            buttons.add(col.add(ctx.add(new AbyssButton(0, 0, bw, tr("apply_self"),
                    b -> send(SkyEditPacket.Action.APPLY_SELF, spec, "")))));
            buttons.add(col.add(ctx.add(new AbyssButton(0, 0, bw, tr("apply_to"),
                    b -> pickPlayer(ctx, "apply_to", SkyEditPacket.Action.APPLY_PLAYER, spec)))));
            buttons.add(col.add(ctx.add(new AbyssButton(0, 0, bw, tr("apply_all"),
                    b -> send(SkyEditPacket.Action.APPLY_ALL, spec, "")))));
            buttons.add(col.add(ctx.add(new AbyssButton(0, 0, bw, tr("set_dimension"),
                    b -> send(SkyEditPacket.Action.SET_DIMENSION, spec, data.dimension())))));
            buttons.add(col.add(ctx.add(new AbyssButton(0, 0, bw, tr("delete"), AbyssButton.Style.DANGER, b -> ctx.open(
                    AbyssDialog.confirmDanger(ctx.screen(), tr("delete_title"), tr("delete_message", selected),
                            () -> {
                                send(SkyEditPacket.Action.DELETE_PRESET, null, selected);
                                selected = null;
                            }))))));
            for (AbyssButton b : buttons) {
                b.active = spec != null;
            }
        }

        @Override
        public void render(GuiGraphics g, TabContext ctx, int mouseX, int mouseY, float partialTick) {
            int bx = ctx.x + 138;
            AbyssSkySpec spec = selected == null ? null : data.presets().get(selected);
            if (spec == null) {
                g.drawString(ctx.font(), tr("pick_preset"), bx, ctx.y + 4, AbyssTheme.TEXT_DIM, false);
                return;
            }
            AbyssDraw.sectionTitle(g, ctx.font(), Component.literal(selected), bx, ctx.y);
            swatch(g, bx, ctx.y + 12, 16, 14, spec.sky());
            swatch(g, bx + 20, ctx.y + 12, 16, 14, spec.fog() == AbyssSkySpec.AUTO ? spec.sky() : spec.fog());
            swatch(g, bx + 40, ctx.y + 12, 16, 14, spec.clouds() == AbyssSkySpec.AUTO ? spec.sky() : spec.clouds());
            g.drawString(ctx.font(), summary(spec), bx + 62, ctx.y + 16, AbyssTheme.TEXT_DIM, false);
        }
    }

    private static Component summary(AbyssSkySpec s) {
        return tr("summary", Math.round(s.strength() * 100), Math.round(s.stars() * 100), Math.round(s.starField() * 100));
    }



    // Active tab

    private class ActiveTab implements AbyssTab {
        private String selected;

        @Override
        public Component title() {
            return tr("tab.active");
        }

        @Override
        public void init(TabContext ctx) {
            current = ctx;
            var font = ctx.font();
            Map<String, AbyssSkySpec> dims = data.dimensions();
            int listY = ctx.y + 62, listH = ctx.height - 62 - 26;
            AbyssScrollList<String> list = ctx.add(new AbyssScrollList<String>(ctx.x, listY, ctx.width, listH, 14,
                    (g, dim, x, y, w, h, hovered, isSelected) -> {
                        AbyssSkySpec s = dims.get(dim);
                        if (s != null) {
                            swatch(g, x, y + 2, 10, 9, s.sky());
                        }
                        g.drawString(font, dim, x + 14, y + 3, isSelected ? AbyssTheme.TEXT_BRIGHT : AbyssTheme.TEXT, false);
                    }));
            list.setItems(new ArrayList<>(dims.keySet()));
            list.setSelected(selected);
            list.emptyText(tr("no_dimension_skies"));
            list.onSelect(dim -> {
                selected = dim;
                ctx.rebuild();
            });

            int third = (ctx.width - 8) / 3, by = ctx.y + ctx.height - 20;
            AbyssButton clearDim = ctx.add(new AbyssButton(ctx.x, by, third, tr("clear_dimension"), AbyssButton.Style.DANGER,
                    b -> {
                        send(SkyEditPacket.Action.CLEAR_DIMENSION, null, selected);
                        selected = null;
                    }));
            clearDim.active = selected != null;
            ctx.add(new AbyssButton(ctx.x + third + 4, by, third, tr("clear_self"),
                    b -> send(SkyEditPacket.Action.CLEAR_SELF, null, "")));
            ctx.add(new AbyssButton(ctx.x + 2 * (third + 4), by, third, tr("clear_all"), AbyssButton.Style.DANGER,
                    b -> send(SkyEditPacket.Action.CLEAR_ALL, null, "")));
        }

        @Override
        public void render(GuiGraphics g, TabContext ctx, int mouseX, int mouseY, float partialTick) {
            var font = ctx.font();
            int y = ctx.y;
            g.drawString(font, tr("your_dimension", data.dimension()), ctx.x, y, AbyssTheme.TEXT, false);
            AbyssSkySpec dimSky = data.dimensions().get(data.dimension());
            line(g, ctx, y + 14, tr("dimension_sky"), dimSky);
            line(g, ctx, y + 28, tr("personal_sky"), data.personal());
            AbyssDraw.sectionTitle(g, font, tr("dimension_skies"), ctx.x, y + 50);
        }

        private void line(GuiGraphics g, TabContext ctx, int y, Component label, AbyssSkySpec spec) {
            g.drawString(ctx.font(), label, ctx.x, y, AbyssTheme.TEXT_DIM, false);
            int lx = ctx.x + ctx.font().width(label) + 6;
            if (spec == null) {
                g.drawString(ctx.font(), tr("vanilla"), lx, y, AbyssTheme.TEXT_OFF, false);
            } else {
                swatch(g, lx, y - 1, 10, 9, spec.sky());
                g.drawString(ctx.font(), summary(spec), lx + 14, y, AbyssTheme.TEXT, false);
            }
        }
    }
}
