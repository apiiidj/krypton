package io.github.apiiidj.krypton.gui;

import meteordevelopment.meteorclient.systems.macros.Macro;
import meteordevelopment.meteorclient.systems.macros.Macros;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.resource.language.I18n;

/** Creating or editing a macro: Meteor's own macro settings, drawn with Krypton's setting views. */
public final class MacroEditScreen extends PanelScreen {
    private final Macro macro;
    private final boolean isNew;

    public MacroEditScreen(Screen parent, Macro macro, boolean isNew) {
        super(parent, I18n.translate(isNew ? "krypton.macros.new" : "krypton.macros.edit"));
        this.macro = macro;
        this.isNew = isNew;
        macro.settings.onActivated();
    }

    @Override
    protected double panelWidth() {
        return 520;
    }

    @Override
    protected double topHeight() {
        return ui.dp(26);
    }

    @Override
    protected void drawTop(double x, double y, double width) {
        chip("macro.save", x, y, ui.dp(26), I18n.translate(isNew ? "krypton.button.create" : "krypton.button.save"), true, this::saveMacro);
    }

    @Override
    protected double contentHeight() {
        return settings.height(macro.settings, setting -> true);
    }

    @Override
    protected void drawBody(double x, double y, double width) {
        settings.drawGroups(macro.settings, setting -> true, x, y, width);
    }

    private void saveMacro() {
        // The same validation as Meteor's macro editor.
        if (macro.name.get().isBlank() || macro.messages.get().isEmpty()) return;

        if (isNew) {
            for (Macro existing : Macros.get()) {
                if (macro.equals(existing)) return;
            }
            Macros.get().add(macro);
        } else {
            Macros.get().save();
        }

        close();
    }
}
