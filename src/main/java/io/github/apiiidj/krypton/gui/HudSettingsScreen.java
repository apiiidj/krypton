package io.github.apiiidj.krypton.gui;

import io.github.apiiidj.krypton.gui.render.Icons;
import meteordevelopment.meteorclient.gui.GuiThemes;
import meteordevelopment.meteorclient.systems.hud.Hud;
import meteordevelopment.meteorclient.systems.hud.screens.HudEditorScreen;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.resource.language.I18n;
import org.lwjgl.glfw.GLFW;

import static meteordevelopment.meteorclient.MeteorClient.mc;

/**
 * Meteor's HUD tab in Krypton's interface: the HUD settings, the element actions, and the
 * elements themselves rendered behind the card. Dragging elements around stays in Meteor's
 * editor, opened with the Edit button.
 */
public final class HudSettingsScreen extends PanelScreen {
    private final Hud hud;
    private boolean armedClear;
    private boolean armedReset;

    public HudSettingsScreen(Screen parent) {
        super(parent, "HUD");
        hud = Hud.get();
        hud.settings.onActivated();
    }

    public static void open() {
        mc.setScreen(new HudSettingsScreen(mc.currentScreen));
    }

    @Override
    protected double dimAlpha() {
        return 0.12;
    }

    @Override
    protected void drawBackdrop(DrawContext context) {
        HudEditorScreen.renderElements(context);
    }

    @Override
    protected boolean usesSearch() {
        return true;
    }

    @Override
    protected double topHeight() {
        return ui.dp(26) + ui.dp(8) + ui.dp(26) + ui.dp(8) + ui.dp(23);
    }

    @Override
    protected void drawTop(double x, double y, double width) {
        drawSearchField(x, y, width);

        double rowY = y + ui.dp(26) + ui.dp(8);
        double cursorX = x;

        chip("hud.edit", cursorX, rowY, ui.dp(26), I18n.translate("krypton.hud.edit"), true,
            () -> mc.setScreen(new HudEditorScreen(GuiThemes.get())));
        cursorX += chipWidth(I18n.translate("krypton.hud.edit")) + ui.dp(8);

        String clear = confirmLabel(armedClear, "krypton.button.clear");
        chip("hud.clear", cursorX, rowY, ui.dp(26), clear, false, () -> {
            if (armedClear) {
                hud.clear();
                armedClear = false;
            } else armedClear = true;
        });
        cursorX += chipWidth(clear) + ui.dp(8);

        String reset = confirmLabel(armedReset, "krypton.hud.reset_defaults");
        chip("hud.resetDefaults", cursorX, rowY, ui.dp(26), reset, false, () -> {
            if (armedReset) {
                hud.resetToDefaultElements();
                armedReset = false;
            } else armedReset = true;
        });

        // Active switch (bound to the plain field, like Meteor's checkbox) and settings reset.
        double activeY = rowY + ui.dp(26) + ui.dp(8);
        boolean hoverActive = ui.region("hud.active", x, activeY, ui.dp(80), ui.dp(23), button -> {
            if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT) hud.active = !hud.active;
        }, null);
        ui.text(ui.regular(11.5), I18n.translate("krypton.hud.active"), x, activeY + ui.dp(11.5), ui.dp(60),
            hoverActive ? ui.scheme.onSurface() : ui.scheme.onSurfaceVariant());
        switchVisual("hud.active.switch", x + ui.dp(52), activeY + ui.dp(3.5), hud.active);

        iconButton("hud.resetSettings", Icons.RESTART, x + width - ui.dp(24), activeY, ui.dp(23), ui.scheme.onSurfaceVariant(),
            I18n.translate("krypton.gui.reset_layout"), hud.settings::reset);
    }

    @Override
    protected double contentHeight() {
        return settings.height(hud.settings, settingFilter());
    }

    @Override
    protected void drawBody(double x, double y, double width) {
        settings.drawGroups(hud.settings, settingFilter(), x, y, width);
    }

    @Override
    protected void onPanelClosed() {
        hud.save();
    }
}
