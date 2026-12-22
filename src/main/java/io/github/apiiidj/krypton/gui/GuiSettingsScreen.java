package io.github.apiiidj.krypton.gui;

import meteordevelopment.meteorclient.gui.GuiTheme;
import meteordevelopment.meteorclient.gui.GuiThemes;
import meteordevelopment.meteorclient.utils.misc.NbtUtils;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.resource.language.I18n;

import static meteordevelopment.meteorclient.MeteorClient.mc;

/** Meteor's GUI tab (theme picker, layout/colour resets, theme settings) in Krypton's interface. */
public final class GuiSettingsScreen extends PanelScreen {
    private final GuiTheme theme;

    public GuiSettingsScreen(Screen parent) {
        super(parent, "GUI");
        theme = GuiThemes.get();
        theme.settings.onActivated();
    }

    public static void open() {
        mc.setScreen(new GuiSettingsScreen(mc.currentScreen));
    }

    @Override
    protected boolean usesSearch() {
        return true;
    }

    @Override
    protected double topHeight() {
        return ui.dp(26) + ui.dp(8) + ui.dp(26);
    }

    @Override
    protected void drawTop(double x, double y, double width) {
        drawSearchField(x, y, width);

        double rowY = y + ui.dp(26) + ui.dp(8);
        double cursorX = x;

        String themeLabel = I18n.translate("krypton.theme.label");
        ui.text(ui.regular(11.5), themeLabel, cursorX, rowY + ui.dp(13), ui.dp(80), ui.scheme.onSurface());
        cursorX += ui.regular(11.5).width(themeLabel) + ui.dp(8);

        String[] names = GuiThemes.getNames();
        chip("gui.theme", cursorX, rowY, ui.dp(26), theme.name, false, () -> {
            int index = 0;
            for (int i = 0; i < names.length; i++) if (names[i].equals(theme.name)) index = i;
            GuiThemes.select(names[(index + 1) % names.length]);
            mc.setScreen(new GuiSettingsScreen(parent));
        });
        cursorX += chipWidth(theme.name) + ui.dp(8);

        chip("gui.resetLayout", cursorX, rowY, ui.dp(26), I18n.translate("krypton.gui.reset_layout_full"), false, theme::clearWindowConfigs);
        cursorX += chipWidth(I18n.translate("krypton.gui.reset_layout_full")) + ui.dp(8);
        chip("gui.resetColors", cursorX, rowY, ui.dp(26), I18n.translate("krypton.gui.reset_colors"), false, () -> {
            theme.settings.reset();
            mc.setScreen(new GuiSettingsScreen(parent));
        });

        double pasteW = chipWidth(I18n.translate("krypton.button.paste"));
        double copyW = chipWidth(I18n.translate("krypton.button.copy"));
        chip("gui.paste", x + width - pasteW, rowY, ui.dp(26), pasteW, I18n.translate("krypton.button.paste"), false,
            () -> NbtUtils.fromClipboard(theme));
        chip("gui.copy", x + width - pasteW - ui.dp(6) - copyW, rowY, ui.dp(26), copyW, I18n.translate("krypton.button.copy"), false,
            () -> NbtUtils.toClipboard(theme));
    }

    @Override
    protected double contentHeight() {
        return settings.height(theme.settings, settingFilter());
    }

    @Override
    protected void drawBody(double x, double y, double width) {
        settings.drawGroups(theme.settings, settingFilter(), x, y, width);
    }
}
