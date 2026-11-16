package com.gugas749.abysscore.client.ui.screens;

import com.gugas749.abysscore.api.gui.dialog.AbyssDialog;
import com.gugas749.abysscore.api.gui.render.AbyssDraw;
import com.gugas749.abysscore.api.gui.screen.AbyssTab;
import com.gugas749.abysscore.api.gui.screen.TabContext;
import com.gugas749.abysscore.api.gui.theme.AbyssTheme;
import com.gugas749.abysscore.api.gui.widget.AbyssButton;
import com.gugas749.abysscore.api.gui.widget.AbyssSlider;
import com.gugas749.abysscore.api.gui.widget.AbyssToggle;
import com.gugas749.abysscore.api.network.AbyssPacketContext;
import com.gugas749.abysscore.api.weather.AbyssWeatherSettings;
import com.gugas749.abysscore.network.AbyssNetwork;
import com.gugas749.abysscore.network.weather.WeatherEditPacket;
import com.gugas749.abysscore.network.weather.WeatherPanelPacket;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

import java.util.Locale;

/**
 * The weather settings as a tab: the weather now, the rules (rain, thunderstorms, lightning, weather cycle) and
 * the visuals (clouds, rain/snow), plus a button to the sky panel. Used by the AbyssCore menu and WeatherPanelScreen.
 */
public class WeatherTab implements AbyssTab {

    private static final String[] TYPES = {"clear", "rain", "thunder"};

    private static WeatherPanelPacket data =
            new WeatherPanelPacket(false, AbyssWeatherSettings.DEFAULT, true, 0, 0);
    private static long receivedAt = Util.getMillis();
    /** The tab that is showing (to rebuild it when the server answers). */
    private static TabContext active;
    /** Duration for the "weather now" buttons, minutes; 0 = random like vanilla. */
    private static int minutes = 10;

    private boolean requested;
    private AbyssWeatherSettings shown;
    private boolean shownCycle;
    private int ticks;

    // -- Packet ---------------------------------------------------------------

    public static void handle(WeatherPanelPacket packet, AbyssPacketContext ctx) {
        ctx.enqueueWork(() -> {
            data = packet;
            receivedAt = Util.getMillis();
            Minecraft mc = Minecraft.getInstance();
            if (packet.open()) {
                mc.setScreen(new WeatherPanelScreen());
            } else if (active != null && mc.screen == active.screen()) {
                active.rebuild();
            }
        });
    }

    private static void send(WeatherEditPacket.Action action, int arg) {
        AbyssNetwork.sendToServer(WeatherEditPacket.of(action, arg));
    }

    private static void sendSettings(AbyssWeatherSettings s) {
        data = new WeatherPanelPacket(false, s, data.cycle(), data.current(), data.remainingTicks());   // show it at once
        AbyssNetwork.sendToServer(new WeatherEditPacket(WeatherEditPacket.Action.SET_SETTINGS, s, 0));
    }

    private static Component tr(String key, Object... args) {
        return Component.translatable("gui.abysscore.weather." + key, args);
    }

    // -- Tab ------------------------------------------------------------------

    @Override public Component title() { return Component.literal("☁ ").append(tr("tab")); }

    @Override
    public void init(TabContext ctx) {
        active = ctx;
        if (!requested) {
            requested = true;
            send(WeatherEditPacket.Action.REFRESH, 0);
        }
        AbyssWeatherSettings s = data.settings();
        shown = s;
        shownCycle = data.cycle();
        int x = ctx.x, y = ctx.y, w = ctx.width;
        int third = (w - 8) / 3, half = (w - 4) / 2;

        // The weather now
        WeatherEditPacket.Action[] actions = {WeatherEditPacket.Action.SET_CLEAR, WeatherEditPacket.Action.SET_RAIN,
                WeatherEditPacket.Action.SET_THUNDER};
        for (int i = 0; i < 3; i++) {
            WeatherEditPacket.Action a = actions[i];
            ctx.add(new AbyssButton(x + i * (third + 4), y + 12, third, tr("set." + TYPES[i]),
                    b -> send(a, minutes * 1200)));
        }
        ctx.add(new AbyssSlider(x, y + 36, half, minutes / 60.0,
                v -> (int) Math.round(v * 60) == 0 ? tr("duration_random") : tr("duration", (int) Math.round(v * 60)),
                v -> minutes = (int) Math.round(v * 60)));
        ctx.add(new AbyssToggle(x + half + 4, y + 36, tr("cycle"), data.cycle(),
                on -> send(WeatherEditPacket.Action.SET_CYCLE, on ? 1 : 0)));

        // Rules
        ctx.add(new AbyssToggle(x, y + 76, tr("rain"), s.rain(), on -> sendSettings(data.settings().withRain(on))));
        ctx.add(new AbyssToggle(x + half + 4, y + 76, tr("thunder"), s.thunder(), on -> sendSettings(data.settings().withThunder(on))));
        ctx.add(new AbyssToggle(x, y + 98, tr("lightning"), s.lightning(), on -> sendSettings(data.settings().withLightning(on))));

        // Visuals (every player)
        ctx.add(new AbyssToggle(x, y + 138, tr("clouds"), s.clouds(), on -> sendSettings(data.settings().withClouds(on))));
        ctx.add(new AbyssToggle(x + half + 4, y + 138, tr("precipitation"), s.precipitation(),
                on -> sendSettings(data.settings().withPrecipitation(on))));

        // Bottom: the sky panel, reset
        int by = y + ctx.height - AbyssButton.HEIGHT;
        ctx.add(new AbyssButton(x, by, half, tr("sky_colours"), b -> SkyPanelScreen.openFrom(ctx.screen())));
        ctx.add(new AbyssButton(x + half + 4, by, half, tr("reset"), AbyssButton.Style.DANGER, b -> ctx.open(
                AbyssDialog.confirmDanger(ctx.screen(), tr("reset_title"), tr("reset_message"),
                        () -> send(WeatherEditPacket.Action.RESET, 0)))));
    }

    @Override
    public void tick(TabContext ctx) {
        // Keep the "now" line current (and pick up changes made elsewhere, e.g. /weather)
        if (++ticks % 40 == 0) send(WeatherEditPacket.Action.REFRESH, 0);
        if (!data.settings().equals(shown) || data.cycle() != shownCycle) ctx.rebuild();
    }

    @Override
    public void render(GuiGraphics g, TabContext ctx, int mouseX, int mouseY, float partialTick) {
        var font = ctx.font();
        AbyssDraw.sectionTitle(g, font, tr("section.now"), ctx.x, ctx.y);
        Component now = tr("now", tr("type." + TYPES[Math.min(2, Math.max(0, data.current()))]));
        int left = data.remainingTicks() - (int) ((Util.getMillis() - receivedAt) / 50);
        if (data.cycle() && left > 0) now = now.copy().append(" ").append(tr("left", time(left)));
        else if (!data.cycle()) now = now.copy().append(" ").append(tr("frozen"));
        g.drawString(font, now, ctx.x + ctx.width - font.width(now), ctx.y, AbyssTheme.TEXT, false);

        AbyssDraw.sectionTitle(g, font, tr("section.rules"), ctx.x, ctx.y + 64);
        AbyssDraw.sectionTitle(g, font, tr("section.visuals"), ctx.x, ctx.y + 126);
        Component hint = tr("visuals_hint");
        g.drawString(font, hint, ctx.x + ctx.width - font.width(hint), ctx.y + 126, AbyssTheme.TEXT_DIM, false);
    }

    private static String time(int ticks) {
        int s = ticks / 20;
        return s >= 3600 ? String.format(Locale.ROOT, "%d:%02d:%02d", s / 3600, s / 60 % 60, s % 60)
                : String.format(Locale.ROOT, "%d:%02d", s / 60, s % 60);
    }
}
