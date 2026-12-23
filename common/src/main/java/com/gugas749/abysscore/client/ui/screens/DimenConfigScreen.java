package com.gugas749.abysscore.client.ui.screens;

import com.gugas749.abysscore.api.gui.dialog.AbyssDialog;
import com.gugas749.abysscore.api.gui.render.AbyssDraw;
import com.gugas749.abysscore.api.gui.screen.AbyssPanelScreen;
import com.gugas749.abysscore.api.gui.screen.AbyssTab;
import com.gugas749.abysscore.api.gui.screen.TabContext;
import com.gugas749.abysscore.api.gui.theme.AbyssTheme;
import com.gugas749.abysscore.api.gui.widget.AbyssButton;
import com.gugas749.abysscore.api.gui.widget.AbyssScrollList;
import com.gugas749.abysscore.api.gui.widget.AbyssTextField;
import com.gugas749.abysscore.api.gui.widget.AbyssToggle;
import com.gugas749.abysscore.api.network.AbyssPacketContext;
import com.gugas749.abysscore.api.permission.AbyssPermissionLevel;
import com.gugas749.abysscore.client.ui.AbyssCoreMenuScreen;
import com.gugas749.abysscore.features.dimen.ACDimensionData;
import com.gugas749.abysscore.network.AbyssNetwork;
import com.gugas749.abysscore.network.dimen.DimenConfigPacket;
import com.gugas749.abysscore.network.dimen.DimenEditPacket;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import javax.annotation.Nullable;
import java.util.List;
import java.util.Locale;

public class DimenConfigScreen extends AbyssPanelScreen {
    private static final List<String> DIFFICULTIES =
            List.of(ACDimensionData.WORLD_DIFFICULTY, "peaceful", "easy", "normal", "hard");
    private static final int GAP = 4;
    private static final int ROW_H = 13;

    /** The open config screen; it can be behind one of its dialogs */
    @Nullable private static DimenConfigScreen active;

    private DimenConfigPacket data;
    @Nullable private TabContext context;
    private String nameInput;
    @Nullable private String selectedRule;



    private DimenConfigScreen(DimenConfigPacket data, @Nullable Screen parent) {
        super(tr("title", data.name()), parent);
        this.data = data;
        this.nameInput = data.displayName();
    }

    public static void handle(DimenConfigPacket packet, AbyssPacketContext ctx) {
        ctx.enqueueWork(() -> {
            Minecraft mc = Minecraft.getInstance();
            boolean same = !packet.open() && active != null && active.data.name().equals(packet.name());
            DimenConfigScreen screen = same ? active : null;
            Screen menu = screen != null ? screen.parent : mc.screen;
            if (menu instanceof AbyssCoreMenuScreen core) {
                core.updateDimension(packet);
            }
            if (packet.deleted()) {
                if (screen != null) {
                    mc.setScreen(screen.parent);
                }
            } else if (screen != null) {
                screen.update(packet);
            } else if (packet.open()) {
                mc.setScreen(new DimenConfigScreen(packet, menu instanceof AbyssCoreMenuScreen ? menu : null));
            }
        });
    }

    private void update(DimenConfigPacket packet) {
        if (!packet.displayName().equals(data.displayName())) {
            nameInput = packet.displayName();
        }
        data = packet;
        if (context != null) {
            context.rebuild();
        }
    }

    private static Component tr(String key, Object... args) {
        return Component.translatable("gui.abysscore.dimen_config." + key, args);
    }

    private void send(DimenEditPacket.Action action, String key, String value) {
        AbyssNetwork.sendToServer(new DimenEditPacket(action, data.name(), key, value));
    }

    private void send(DimenEditPacket.Action action) {
        send(action, "", "");
    }

    @Override
    protected AbyssPermissionLevel requiredLevel() {
        return AbyssPermissionLevel.ADMIN;
    }

    @Override
    protected int panelWidth() {
        return 380;
    }

    @Override
    protected int panelHeight() {
        return 230;
    }

    @Override
    protected void init() {
        active = this;
        super.init();
    }

    /** A dialog on top calls init again right after this, which sets it back */
    @Override
    public void removed() {
        active = null;
        super.removed();
    }

    @Override
    protected void addTabs(List<AbyssTab> tabs) {
        tabs.add(new GeneralTab());
        tabs.add(new RulesTab());
        tabs.add(new ProtectionTab());
    }



    // General: info, name, difficulty, spawn, load / unload, delete

    private class GeneralTab implements AbyssTab {
        @Override
        public Component title() {
            return tr("tab.general");
        }

        @Override
        public void init(TabContext ctx) {
            context = ctx;
            int half = (ctx.width - GAP) / 2;

            var field = ctx.add(new AbyssTextField(ctx.x, ctx.y + 54, ctx.width - 64, tr("name")));
            field.setMaxLength(64);
            field.setValue(nameInput);
            AbyssButton rename = ctx.add(new AbyssButton(ctx.x + ctx.width - 60, ctx.y + 54, 60, tr("rename"),
                    b -> send(DimenEditPacket.Action.SET_NAME, "", nameInput)));
            rename.active = canRename();
            field.setResponder(v -> {
                nameInput = v;
                rename.active = canRename();
            });

            ctx.add(new AbyssButton(ctx.x, ctx.y + 80, ctx.width, tr("difficulty", difficultyName()), b -> {
                int next = (DIFFICULTIES.indexOf(data.difficulty()) + 1) % DIFFICULTIES.size();
                send(DimenEditPacket.Action.SET_DIFFICULTY, "", DIFFICULTIES.get(next));
            }));

            AbyssButton here = ctx.add(new AbyssButton(ctx.x, ctx.y + 118, half, tr("spawn_here"),
                    b -> send(DimenEditPacket.Action.SPAWN_HERE)));
            here.active = isInside();
            AbyssButton clear = ctx.add(new AbyssButton(ctx.x + half + GAP, ctx.y + 118, half, tr("spawn_clear"),
                    b -> send(DimenEditPacket.Action.CLEAR_SPAWN)));
            clear.active = data.customSpawn();

            int by = ctx.y + ctx.height - AbyssButton.HEIGHT;
            ctx.add(new AbyssButton(ctx.x, by, half, tr(data.loaded() ? "unload" : "load"), b -> toggleLoaded(ctx)));
            ctx.add(new AbyssButton(ctx.x + half + GAP, by, half, tr("delete"), AbyssButton.Style.DANGER, b ->
                    ctx.open(AbyssDialog.confirmDanger(DimenConfigScreen.this, tr("delete_title", data.name()),
                            tr("delete_message", data.displayName(), data.players().size()),
                            () -> send(DimenEditPacket.Action.DELETE)))));
        }

        private boolean canRename() {
            return !nameInput.isBlank() && !nameInput.trim().equals(data.displayName());
        }

        private boolean isInside() {
            var level = Minecraft.getInstance().level;
            return level != null && level.dimension().location().toString().equals("abysscore:" + data.name());
        }

        private Component difficultyName() {
            if (data.difficulty().equals(ACDimensionData.WORLD_DIFFICULTY)) {
                return tr("same_as_world");
            }
            return Component.translatable("options.difficulty." + data.difficulty());
        }

        private void toggleLoaded(TabContext ctx) {
            if (!data.loaded()) {
                send(DimenEditPacket.Action.LOAD);
            } else if (data.players().isEmpty()) {
                send(DimenEditPacket.Action.UNLOAD);
            } else {
                ctx.open(AbyssDialog.confirm(DimenConfigScreen.this, tr("unload"),
                        tr("unload_message", data.players().size()), () -> send(DimenEditPacket.Action.UNLOAD)));
            }
        }

        @Override
        public void render(GuiGraphics g, TabContext ctx, int mouseX, int mouseY, float partialTick) {
            Font font = ctx.font();
            Component state = tr(data.loaded() ? "state.loaded" : "state.unloaded");
            g.drawString(font, state, ctx.x, ctx.y, data.loaded() ? AbyssTheme.ACCENT : AbyssTheme.DANGER_TEXT, false);

            Component type = tr("type", tr("style." + data.style().toLowerCase(Locale.ROOT)));
            g.drawString(font, type, ctx.x, ctx.y + 12, AbyssTheme.TEXT, false);

            Component players = data.players().isEmpty() ? tr("no_players")
                    : tr("players", data.players().size(), String.join(", ", data.players()));
            g.drawString(font, AbyssDraw.trimmed(font, players, ctx.width), ctx.x, ctx.y + 24, AbyssTheme.TEXT, false);

            g.drawString(font, tr("name"), ctx.x, ctx.y + 43, AbyssTheme.TEXT_DIM, false);
            var pos = data.spawn();
            Component spawn = data.customSpawn() ? tr("spawn", pos.getX(), pos.getY(), pos.getZ()) : tr("spawn_world");
            g.drawString(font, spawn, ctx.x, ctx.y + 106, AbyssTheme.TEXT_DIM, false);
        }
    }



    // Gamerules

    private class RulesTab implements AbyssTab {
        @Nullable private AbyssScrollList<DimenConfigPacket.Rule> list;

        @Override
        public Component title() {
            return tr("tab.rules");
        }

        @Override
        public void init(TabContext ctx) {
            context = ctx;
            Font font = ctx.font();
            int listH = ctx.height - AbyssButton.HEIGHT - 6;
            if (list == null || list.getWidth() != ctx.width || list.getX() != ctx.x || list.getY() != ctx.y) {
                list = new AbyssScrollList<>(ctx.x, ctx.y, ctx.width, listH, ROW_H, (g, rule, x, y, w, h, hover, sel) -> {
                    int color = rule.own() ? AbyssTheme.TEXT_BRIGHT : AbyssTheme.TEXT_DIM;
                    g.drawString(font, rule.id(), x, y + 3, color, false);
                    g.drawString(font, rule.value(), x + w - 4 - font.width(rule.value()), y + 3,
                            rule.own() ? AbyssTheme.ACCENT : AbyssTheme.TEXT_DIM, false);
                });
                list.onSelect(rule -> {
                    selectedRule = rule.id();
                    ctx.rebuild();
                });
            }
            // The same widget is kept, so an answer from the server doesn't scroll the list back up
            ctx.add(list);
            list.setItems(data.rules());
            var current = data.rules().stream().filter(r -> r.id().equals(selectedRule)).findFirst().orElse(null);
            list.setSelected(current);

            int half = (ctx.width - GAP) / 2;
            int by = ctx.y + ctx.height - AbyssButton.HEIGHT;
            AbyssButton change = ctx.add(new AbyssButton(ctx.x, by, half, tr("rule_change"), b -> change(ctx, current)));
            change.active = current != null;
            AbyssButton reset = ctx.add(new AbyssButton(ctx.x + half + GAP, by, half, tr("same_as_world"),
                    b -> send(DimenEditPacket.Action.CLEAR_RULE, current.id(), "")));
            reset.active = current != null && current.own();
        }

        private void change(TabContext ctx, DimenConfigPacket.Rule rule) {
            if (rule.bool()) {
                send(DimenEditPacket.Action.SET_RULE, rule.id(), String.valueOf(!Boolean.parseBoolean(rule.value())));
                return;
            }
            ctx.open(AbyssDialog.input(DimenConfigScreen.this, Component.literal(rule.id()), tr("rule_number"), rule.value(),
                    s -> s.matches("-?\\d{1,9}"), s -> send(DimenEditPacket.Action.SET_RULE, rule.id(), s)));
        }
    }



    // Access and protection

    private class ProtectionTab implements AbyssTab {
        @Override
        public Component title() {
            return tr("tab.protection");
        }

        @Override
        public void init(TabContext ctx) {
            context = ctx;
            int half = (ctx.width - GAP) / 2;
            ctx.add(new AbyssButton(ctx.x, ctx.y, ctx.width,
                    tr("access", tr("access." + data.access().name().toLowerCase(Locale.ROOT))), b -> {
                AbyssPermissionLevel[] levels = AbyssPermissionLevel.values();
                send(DimenEditPacket.Action.SET_ACCESS, "", levels[(data.access().ordinal() + 1) % levels.length].name());
            }));

            int i = 0;
            for (String tag : ACDimensionData.TAGS) {
                ctx.add(new AbyssToggle(ctx.x + i % 2 * (half + GAP), ctx.y + 54 + i / 2 * 22, tr("tag." + tag),
                        data.tags().contains(tag),
                        on -> send(DimenEditPacket.Action.SET_TAG, tag, String.valueOf(on))));
                i++;
            }
            ctx.add(new AbyssToggle(ctx.x, ctx.y + 132, tr("mobs.hostile"), data.spawnMobs(),
                    on -> send(DimenEditPacket.Action.SET_MOBS, "hostile", String.valueOf(on))));
            ctx.add(new AbyssToggle(ctx.x + half + GAP, ctx.y + 132, tr("mobs.passive"), data.spawnAnimals(),
                    on -> send(DimenEditPacket.Action.SET_MOBS, "passive", String.valueOf(on))));
        }

        @Override
        public void render(GuiGraphics g, TabContext ctx, int mouseX, int mouseY, float partialTick) {
            g.drawString(ctx.font(), tr("access_hint"), ctx.x, ctx.y + 25, AbyssTheme.TEXT_DIM, false);
            g.drawString(ctx.font(), tr("staff_exempt"), ctx.x, ctx.y + 42, AbyssTheme.TEXT_DIM, false);
        }
    }
}
