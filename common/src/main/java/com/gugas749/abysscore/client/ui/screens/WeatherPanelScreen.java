package com.gugas749.abysscore.client.ui.screens;

import com.gugas749.abysscore.api.gui.screen.AbyssPanelScreen;
import com.gugas749.abysscore.api.gui.screen.AbyssTab;
import com.gugas749.abysscore.api.permission.AbyssPermissionLevel;
import net.minecraft.network.chat.Component;

import java.util.List;

/** Standalone weather panel (/abysscore weather panel, ADMIN): the same tab as in the AbyssCore menu. */
public class WeatherPanelScreen extends AbyssPanelScreen {

    public WeatherPanelScreen() {
        super(Component.translatable("gui.abysscore.weather.title"));
    }

    @Override
    protected void addTabs(List<AbyssTab> tabs) {
        tabs.add(new WeatherTab());
    }

    @Override protected int panelWidth()  { return 300; }
    @Override protected int panelHeight() { return 238; }
    @Override protected AbyssPermissionLevel requiredLevel() { return AbyssPermissionLevel.ADMIN; }
}
