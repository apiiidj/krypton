package io.github.apiiidj.krypton.gui;

import io.github.apiiidj.krypton.gui.render.Icons;
import meteordevelopment.meteorclient.systems.macros.Macro;
import meteordevelopment.meteorclient.systems.macros.Macros;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.resource.language.I18n;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static meteordevelopment.meteorclient.MeteorClient.mc;

/** Meteor's macros list in Krypton's interface; creating and editing a macro uses the same settings. */
public final class MacrosScreen extends PanelScreen {
    private final Set<Macro> armedDeletes = new HashSet<>();

    public MacrosScreen(Screen parent) {
        super(parent, "Macros");
    }

    public static void open() {
        mc.setScreen(new MacrosScreen(mc.currentScreen));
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
        chip("macros.create", x, y, ui.dp(26), I18n.translate("krypton.button.create"), true,
            () -> mc.setScreen(new MacroEditScreen(this, new Macro(), true)));
    }

    private List<Macro> macros() {
        List<Macro> macros = new ArrayList<>();
        for (Macro macro : Macros.get()) macros.add(macro);
        return macros;
    }

    @Override
    protected double contentHeight() {
        List<Macro> macros = macros();
        return macros.isEmpty() ? ui.dp(28) : macros.size() * ui.dp(32);
    }

    @Override
    protected void drawBody(double x, double y, double width) {
        List<Macro> macros = macros();

        if (macros.isEmpty()) {
            ui.text(ui.regular(11.5), I18n.translate("krypton.macros.empty"), x + ui.dp(2), y + ui.dp(14), width, ui.scheme.onSurfaceVariant());
            return;
        }

        double top = y;
        for (Macro macro : macros) {
            double rowH = ui.dp(32);
            boolean hover = ui.region("macros:" + macro.name.get(), x, top, width, rowH, button -> {
            }, null);
            if (hover) ui.gfx.rect(x, top, width, rowH, ui.dp(8), Scheme.withAlpha(ui.scheme.onSurface(), 0.07));

            boolean armed = armedDeletes.contains(macro);
            String edit = I18n.translate("krypton.button.edit");
            double editW = chipWidth(edit);
            double deleteSize = ui.dp(24);
            double editX = x + width - deleteSize - ui.dp(6) - editW;

            ui.text(ui.medium(12), macro.name.get() + " (" + macro.keybind.get() + ")",
                x + ui.dp(10), top + rowH / 2, editX - x - ui.dp(16), ui.scheme.onSurface());

            chip("macros.edit:" + macro.name.get(), editX, top + (rowH - ui.dp(24)) / 2, ui.dp(24), editW, edit, false,
                () -> mc.setScreen(new MacroEditScreen(this, macro, false)));
            iconButton("macros.remove:" + macro.name.get(), Icons.REMOVE,
                x + width - deleteSize, top + (rowH - deleteSize) / 2, deleteSize,
                armed ? ui.scheme.primary() : ui.scheme.onSurfaceVariant(),
                confirmLabel(armed, "krypton.button.delete"),
                () -> {
                    if (armed) {
                        Macros.get().remove(macro);
                        armedDeletes.remove(macro);
                    } else armedDeletes.add(macro);
                });

            top += rowH;
        }
    }
}
