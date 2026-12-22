package io.github.apiiidj.krypton.gui;

import meteordevelopment.meteorclient.settings.Settings;
import meteordevelopment.meteorclient.systems.config.Config;
import net.minecraft.client.gui.screen.Screen;

import static meteordevelopment.meteorclient.MeteorClient.mc;

/** Meteor's general settings (Config tab), drawn with Krypton's setting views. */
public final class ConfigSettingsScreen extends PanelScreen {
    private final Settings configSettings;

    public ConfigSettingsScreen(Screen parent) {
        super(parent, "Config");
        configSettings = Config.get().settings;
        configSettings.onActivated();
    }

    public static void open() {
        mc.setScreen(new ConfigSettingsScreen(mc.currentScreen));
    }

    @Override
    protected boolean usesSearch() {
        return true;
    }

    @Override
    protected double topHeight() {
        return ui.dp(26);
    }

    @Override
    protected void drawTop(double x, double y, double width) {
        drawSearchField(x, y, width);
    }

    @Override
    protected double contentHeight() {
        return settings.height(configSettings, settingFilter());
    }

    @Override
    protected void drawBody(double x, double y, double width) {
        settings.drawGroups(configSettings, settingFilter(), x, y, width);
    }

    @Override
    protected void onPanelClosed() {
        // Meteor asks before leaving a blank or conflicting prefix; a blank one would lock
        // the player out of chat entirely, so it is simply restored.
        if (Config.get().prefix.get().isBlank()) Config.get().prefix.set(".");
        Config.get().save();
    }
}
