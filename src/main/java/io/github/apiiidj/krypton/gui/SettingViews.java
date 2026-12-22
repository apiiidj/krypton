package io.github.apiiidj.krypton.gui;

import io.github.apiiidj.krypton.gui.render.FontAtlas;
import io.github.apiiidj.krypton.gui.render.Icons;
import meteordevelopment.meteorclient.gui.GuiTheme;
import meteordevelopment.meteorclient.gui.GuiThemes;
import meteordevelopment.meteorclient.gui.screens.settings.*;
import meteordevelopment.meteorclient.settings.*;
import meteordevelopment.meteorclient.systems.modules.Module;
import meteordevelopment.meteorclient.systems.modules.Modules;
import meteordevelopment.meteorclient.utils.misc.Keybind;
import meteordevelopment.meteorclient.utils.render.color.Color;
import meteordevelopment.meteorclient.utils.render.color.SettingColor;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.resource.language.I18n;
import org.lwjgl.glfw.GLFW;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Predicate;

import static meteordevelopment.meteorclient.MeteorClient.mc;

/** The settings block shown under an expanded module, including its text and key capture state. */
final class SettingViews {
    private record Id(Object owner, String part) {}

    /** A single-line text input. {@code live} fires on each change, {@code commit} when done. */
    static final class TextEdit {
        final Object owner;
        final StringBuilder text;
        private final Consumer<String> live;
        private final Consumer<String> commit;

        TextEdit(Object owner, String initial, Consumer<String> live, Consumer<String> commit) {
            this.owner = owner;
            this.text = new StringBuilder(initial);
            this.live = live;
            this.commit = commit;
        }
    }

    private final Ui ui;
    private final Set<Setting<?>> opened = new HashSet<>();
    private final Map<Setting<?>, double[]> hsv = new HashMap<>();

    TextEdit edit;
    KeybindSetting capturing;
    Module binding;

    SettingViews(Ui ui) {
        this.ui = ui;
    }

    // Text input

    void type(String typed) {
        if (edit == null) return;

        for (int i = 0; i < typed.length(); i++) {
            char c = typed.charAt(i);
            if (c >= 0x20 && c != 0x7F) edit.text.append(c);
        }
        if (edit.live != null) edit.live.accept(edit.text.toString());
    }

    void backspace(boolean word) {
        if (edit == null || edit.text.isEmpty()) return;

        if (word) {
            int end = edit.text.length();
            while (end > 0 && edit.text.charAt(end - 1) == ' ') end--;
            while (end > 0 && edit.text.charAt(end - 1) != ' ') end--;
            edit.text.setLength(end);
        } else {
            edit.text.setLength(edit.text.length() - 1);
        }
        if (edit.live != null) edit.live.accept(edit.text.toString());
    }

    void finishEdit(boolean commit) {
        TextEdit current = edit;
        edit = null;
        if (current != null && commit && current.commit != null) current.commit.accept(current.text.toString());
    }

    // Key capture

    /** @return true when the key was consumed by a keybind setting waiting for input */
    boolean captureKey(int key, int modifiers, boolean released) {
        if (capturing == null) return false;

        boolean modifier = key >= GLFW.GLFW_KEY_LEFT_SHIFT && key <= GLFW.GLFW_KEY_RIGHT_SUPER;
        if (modifier != released) return true; // modifiers bind on release so that combinations stay possible

        if (key == GLFW.GLFW_KEY_ESCAPE) capture(Keybind.none());
        else if (key != GLFW.GLFW_KEY_UNKNOWN) capture(Keybind.fromKeys(key, modifier ? 0 : modifiers));
        return true;
    }

    boolean captureButton(int button) {
        if (capturing == null || button == GLFW.GLFW_MOUSE_BUTTON_LEFT || button == GLFW.GLFW_MOUSE_BUTTON_RIGHT) return false;

        capture(Keybind.fromButton(button));
        return true;
    }

    private void capture(Keybind keybind) {
        capturing.get().set(keybind);
        capturing.onChanged();
        capturing = null;
    }

    // Layout

    double height(Module module) {
        double height = ui.dp(6);

        for (SettingGroup group : module.settings) {
            if (!hasVisible(group)) continue;

            if (showHeader(module, group)) {
                height += ui.dp(18);
                if (!group.sectionExpanded) continue;
            }
            for (Setting<?> setting : group) {
                if (setting.isVisible()) height += rowHeight(setting);
            }
        }

        return height + ui.dp(28);
    }

    void draw(Module module, double x, double y, double width) {
        ui.gfx.rect(x, y, width, height(module), ui.dp(10), ui.scheme.surfaceContainerHigh());

        double left = x + ui.dp(8);
        double inner = width - ui.dp(16);
        double top = y + ui.dp(3);

        for (SettingGroup group : module.settings) {
            if (!hasVisible(group)) continue;

            if (showHeader(module, group)) {
                groupHeader(group, left, top, inner);
                top += ui.dp(18);
                if (!group.sectionExpanded) continue;
            }
            for (Setting<?> setting : group) {
                if (!setting.isVisible()) continue;

                row(module, setting, left, top, inner);
                top += rowHeight(setting);
            }
        }

        footer(module, left, top + ui.dp(3), inner);
    }

    // Standalone settings blocks: screens whose settings belong to no module (Baritone).

    private static boolean hasVisible(SettingGroup group, Predicate<Setting<?>> filter) {
        for (Setting<?> setting : group) {
            if (setting.isVisible() && filter.test(setting)) return true;
        }
        return false;
    }

    private static boolean showHeader(Settings settings, Predicate<Setting<?>> filter) {
        int groups = 0;
        for (SettingGroup group : settings) {
            if (hasVisible(group, filter)) groups++;
        }
        return groups > 1;
    }

    /** Height of a standalone block of settings groups. */
    double height(Settings settings, Predicate<Setting<?>> filter) {
        boolean headers = showHeader(settings, filter);
        double height = ui.dp(6);

        for (SettingGroup group : settings) {
            if (!hasVisible(group, filter)) continue;

            if (headers || !group.name.equals("General")) {
                height += ui.dp(18);
                if (!group.sectionExpanded) continue;
            }
            for (Setting<?> setting : group) {
                if (setting.isVisible() && filter.test(setting)) height += rowHeight(setting);
            }
        }

        return height + ui.dp(6);
    }

    /** Draws a standalone block of settings groups; {@code filter} decides what the search shows. */
    void drawGroups(Settings settings, Predicate<Setting<?>> filter, double x, double y, double width) {
        boolean headers = showHeader(settings, filter);
        double left = x + ui.dp(8);
        double inner = width - ui.dp(16);
        double top = y + ui.dp(3);

        for (SettingGroup group : settings) {
            if (!hasVisible(group, filter)) continue;

            if (headers || !group.name.equals("General")) {
                groupHeader(group, left, top, inner);
                top += ui.dp(18);
                if (!group.sectionExpanded) continue;
            }
            for (Setting<?> setting : group) {
                if (!setting.isVisible() || !filter.test(setting)) continue;

                row(null, setting, left, top, inner);
                top += rowHeight(setting);
            }
        }
    }

    private static boolean hasVisible(SettingGroup group) {
        for (Setting<?> setting : group) {
            if (setting.isVisible()) return true;
        }
        return false;
    }

    private static boolean showHeader(Module module, SettingGroup group) {
        return module.settings.sizeGroups() > 1 || !group.name.equals("General");
    }

    private double rowHeight(Setting<?> setting) {
        boolean open = opened.contains(setting);

        if (setting instanceof IntSetting || setting instanceof DoubleSetting) return ui.dp(34);
        if (setting instanceof ColorSetting) return ui.dp(open ? 130 : 22);
        if (setting instanceof EnumSetting<?> || setting instanceof ProvidedStringSetting) {
            return ui.dp(open ? 24 + 17 * options(setting).size() + 4 : 24);
        }
        if (setting instanceof StringSetting) return ui.dp(38);
        return ui.dp(23);
    }

    // Rows

    private void groupHeader(SettingGroup group, double x, double y, double width) {
        boolean hover = ui.region(new Id(group, "group"), x, y, width, ui.dp(18), button -> group.sectionExpanded = !group.sectionExpanded, null);

        ui.text(ui.medium(10), group.name.toUpperCase(java.util.Locale.ROOT), x, y + ui.dp(10), width - ui.dp(14), ui.scheme.primary());
        ui.icon(group.sectionExpanded ? Icons.EXPAND_LESS : Icons.EXPAND_MORE, x + width - ui.dp(6), y + ui.dp(10), 13,
            hover ? ui.scheme.onSurface() : ui.scheme.onSurfaceVariant());
    }

    private void row(Module module, Setting<?> setting, double x, double y, double width) {
        String tooltip = setting.description;
        if (setting.wasChanged()) tooltip += "\n" + I18n.translate("krypton.gui.reset_hint");

        // Registered first so that the controls drawn afterwards take priority over it.
        ui.region(new Id(setting, "row"), x, y, width, rowHeight(setting), button -> {
            if (button == GLFW.GLFW_MOUSE_BUTTON_MIDDLE) setting.reset();
        }, tooltip);

        if (setting instanceof BoolSetting bool) boolRow(bool, x, y, width, tooltip);
        else if (setting instanceof IntSetting integer) intRow(integer, x, y, width);
        else if (setting instanceof DoubleSetting decimal) doubleRow(decimal, x, y, width);
        else if (setting instanceof EnumSetting<?> || setting instanceof ProvidedStringSetting) choiceRow(setting, x, y, width);
        else if (setting instanceof ColorSetting color) colorRow(color, x, y, width);
        else if (setting instanceof KeybindSetting keybind) keybindRow(keybind, x, y, width);
        else if (setting instanceof StringSetting string) stringRow(string, x, y, width);
        else editorRow(module, setting, x, y, width);
    }

    private void label(Setting<?> setting, double x, double centerY, double width) {
        ui.text(ui.regular(11.5), setting.title, x, centerY, width, ui.scheme.onSurface());
    }

    private void boolRow(BoolSetting setting, double x, double y, double width, String tooltip) {
        double trackWidth = ui.dp(28);
        double trackHeight = ui.dp(16);
        double trackX = x + width - trackWidth;
        double trackY = y + ui.dp(3.5);
        double on = ui.animate(new Id(setting, "switch"), setting.get() ? 1 : 0);

        boolean hover = ui.region(new Id(setting, "toggle"), x, y, width, ui.dp(23), button -> {
            if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT) setting.set(!setting.get());
            else if (button == GLFW.GLFW_MOUSE_BUTTON_MIDDLE) setting.reset();
        }, tooltip);

        label(setting, x, y + ui.dp(11.5), width - trackWidth - ui.dp(6));

        ui.gfx.rect(trackX, trackY, trackWidth, trackHeight, trackHeight / 2,
            Scheme.mix(ui.scheme.surfaceContainerHighest(), ui.scheme.primary(), on));
        if (on < 1) {
            ui.gfx.outline(trackX, trackY, trackWidth, trackHeight, trackHeight / 2, ui.dp(1.2),
                Scheme.withAlpha(ui.scheme.outline(), 1 - on));
        }

        double knobX = trackX + trackHeight / 2 + (trackWidth - trackHeight) * on;
        double knobY = trackY + trackHeight / 2;
        if (hover) ui.gfx.circle(knobX, knobY, ui.dp(10), Scheme.withAlpha(setting.get() ? ui.scheme.primary() : ui.scheme.onSurface(), 0.12));
        ui.gfx.circle(knobX, knobY, ui.dp(4.2 + 1.8 * on), Scheme.mix(ui.scheme.outline(), ui.scheme.onPrimary(), on));
    }

    private void intRow(IntSetting setting, double x, double y, double width) {
        numberRow(setting, x, y, width, setting.get(), setting.sliderMin, setting.sliderMax, setting.noSlider,
            String.valueOf(setting.get()), value -> {
                int rounded = (int) Math.round(Math.clamp(value, setting.min, setting.max));
                if (rounded != setting.get()) setting.set(rounded);
            }, false);
    }

    private void doubleRow(DoubleSetting setting, double x, double y, double width) {
        numberRow(setting, x, y, width, setting.get(), setting.sliderMin, setting.sliderMax, setting.noSlider,
            format(setting.get(), setting.decimalPlaces), value -> {
                double rounded = BigDecimal.valueOf(Math.clamp(value, setting.min, setting.max))
                    .setScale(setting.decimalPlaces, RoundingMode.HALF_UP).doubleValue();
                if (rounded != setting.get()) setting.set(rounded);
            }, setting.onSliderRelease);
    }

    static String format(double value, int decimals) {
        return BigDecimal.valueOf(value).setScale(decimals, RoundingMode.HALF_UP).stripTrailingZeros().toPlainString();
    }

    private final Map<Setting<?>, Double> pending = new HashMap<>();

    private void numberRow(Setting<?> setting, double x, double y, double width, double value, double min, double max,
                           boolean noSlider, String shown, Consumer<Double> apply, boolean applyOnRelease) {
        boolean editing = edit != null && edit.owner == setting;
        String valueText = editing ? edit.text + "_" : shown;
        Double preview = pending.get(setting);
        if (preview != null && !editing) valueText = format(preview, 2);

        FontAtlas font = ui.medium(11);
        double valueWidth = Math.max(ui.dp(24), font.width(valueText) + ui.dp(10));
        double valueX = x + width - valueWidth;

        label(setting, x, y + ui.dp(9), width - valueWidth - ui.dp(6));

        boolean hoverValue = ui.region(new Id(setting, "value"), valueX, y + ui.dp(1), valueWidth, ui.dp(16), button -> {
            if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
                finishEdit(true);
                edit = new TextEdit(setting, shown, null, setting::parse);
            }
        }, setting.description);
        if (editing || hoverValue) ui.gfx.rect(valueX, y + ui.dp(1), valueWidth, ui.dp(16), ui.dp(5), ui.scheme.surfaceContainerHighest());
        ui.gfx.text(font, valueText, valueX + (valueWidth - font.width(valueText)) / 2, y + ui.dp(9), ui.scheme.primary());

        if (noSlider || max <= min) return;

        double trackY = y + ui.dp(24);
        double progress = Math.clamp(((preview != null ? preview : value) - min) / (max - min), 0, 1);
        double handleX = x + ui.dp(2) + (width - ui.dp(4)) * progress;
        boolean hover = ui.region(new Id(setting, "slider"), x - ui.dp(2), trackY - ui.dp(8), width + ui.dp(4), ui.dp(16), button -> {
            if (button != GLFW.GLFW_MOUSE_BUTTON_LEFT) {
                if (button == GLFW.GLFW_MOUSE_BUTTON_MIDDLE) setting.reset();
                return;
            }

            finishEdit(true);
            Consumer<Double> follow = mouseX -> {
                double next = min + (max - min) * Math.clamp((mouseX - x - ui.dp(2)) / (width - ui.dp(4)), 0, 1);
                if (applyOnRelease) pending.put(setting, next);
                else apply.accept(next);
            };
            follow.accept(ui.mouseX);

            ui.drag = new Ui.Drag() {
                @Override
                public void move(double mouseX, double mouseY) {
                    follow.accept(mouseX);
                }

                @Override
                public void release() {
                    Double next = pending.remove(setting);
                    if (next != null) apply.accept(next);
                }
            };
        }, setting.description);

        // M3 slider: thick track, with a gap around a bar-shaped handle.
        double gap = ui.dp(4);
        double thickness = ui.dp(5);
        ui.gfx.rect(x, trackY - thickness / 2, handleX - x - gap, thickness, thickness / 2, ui.scheme.primary());
        ui.gfx.rect(handleX + gap, trackY - thickness / 2, x + width - handleX - gap, thickness, thickness / 2, ui.scheme.secondaryContainer());
        ui.gfx.rect(handleX - ui.dp(1.5), trackY - ui.dp(hover ? 7.5 : 6.5), ui.dp(3), ui.dp(hover ? 15 : 13), ui.dp(1.5), ui.scheme.primary());
    }

    private static List<String> options(Setting<?> setting) {
        if (setting instanceof ProvidedStringSetting provided) return List.of(provided.supplier.get());
        return setting.getSuggestions();
    }

    private static void choose(Setting<?> setting, String option) {
        if (setting instanceof ProvidedStringSetting provided) provided.set(option);
        else setting.parse(option);
    }

    private void choiceRow(Setting<?> setting, double x, double y, double width) {
        List<String> options = options(setting);
        String current = String.valueOf(setting.get());
        boolean open = opened.contains(setting);

        FontAtlas font = ui.medium(11);
        double chipWidth = Math.min(width * 0.6, font.width(current) + ui.dp(24));
        double chipX = x + width - chipWidth;

        label(setting, x, y + ui.dp(12), width - chipWidth - ui.dp(6));

        boolean hover = ui.region(new Id(setting, "chip"), chipX, y + ui.dp(3), chipWidth, ui.dp(18), button -> {
            if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
                if (!opened.remove(setting)) opened.add(setting);
            } else if (button == GLFW.GLFW_MOUSE_BUTTON_RIGHT && !options.isEmpty()) {
                choose(setting, options.get((options.indexOf(current) + 1) % options.size()));
            } else if (button == GLFW.GLFW_MOUSE_BUTTON_MIDDLE) {
                setting.reset();
            }
        }, setting.description);

        ui.gfx.rect(chipX, y + ui.dp(3), chipWidth, ui.dp(18), ui.dp(6), ui.scheme.secondaryContainer());
        ui.stateLayer(hover, chipX, y + ui.dp(3), chipWidth, ui.dp(18), ui.dp(6), ui.scheme.onSecondaryContainer());
        ui.text(font, current, chipX + ui.dp(7), y + ui.dp(12), chipWidth - ui.dp(22), ui.scheme.onSecondaryContainer());
        ui.icon(open ? Icons.EXPAND_LESS : Icons.EXPAND_MORE, chipX + chipWidth - ui.dp(9), y + ui.dp(12), 13, ui.scheme.onSecondaryContainer());

        if (!open) return;

        double optionY = y + ui.dp(25);
        for (String option : options) {
            boolean selected = option.equals(current);
            boolean hoverOption = ui.region(new Id(setting, "option:" + option), x, optionY, width, ui.dp(17), button -> {
                choose(setting, option);
                opened.remove(setting);
            }, null);

            ui.stateLayer(hoverOption, x, optionY, width, ui.dp(17), ui.dp(5), ui.scheme.onSurface());
            if (selected) ui.icon(Icons.CHECK, x + ui.dp(7), optionY + ui.dp(8.5), 12, ui.scheme.primary());
            ui.text(ui.regular(11), option, x + ui.dp(17), optionY + ui.dp(8.5), width - ui.dp(19),
                selected ? ui.scheme.primary() : ui.scheme.onSurfaceVariant());
            optionY += ui.dp(17);
        }
    }

    private void colorRow(ColorSetting setting, double x, double y, double width) {
        SettingColor color = setting.get();
        boolean open = opened.contains(setting);
        int argb = (color.a << 24) | (color.r << 16) | (color.g << 8) | color.b;

        label(setting, x, y + ui.dp(11), width - ui.dp(30));

        double swatchX = x + width - ui.dp(22);
        boolean hover = ui.region(new Id(setting, "swatch"), swatchX, y + ui.dp(3), ui.dp(22), ui.dp(16), button -> {
            if (button == GLFW.GLFW_MOUSE_BUTTON_MIDDLE) {
                setting.reset();
                hsv.remove(setting);
            } else if (!opened.remove(setting)) {
                opened.add(setting);
            }
        }, setting.description);

        ui.gfx.rect(swatchX, y + ui.dp(3), ui.dp(22), ui.dp(16), ui.dp(5), 0xFF000000 | argb);
        ui.gfx.outline(swatchX, y + ui.dp(3), ui.dp(22), ui.dp(16), ui.dp(5), ui.dp(1), hover ? ui.scheme.onSurface() : ui.scheme.outlineVariant());

        if (!open) return;

        double[] values = hsv.computeIfAbsent(setting, key -> toHsv(color));
        Runnable apply = () -> {
            Color rgb = Color.fromHsv(values[0], values[1], values[2]);
            color.set(rgb.r, rgb.g, rgb.b, color.a);
            setting.onChanged();
        };

        double squareY = y + ui.dp(25);
        double squareHeight = ui.dp(60);
        area(new Id(setting, "sv"), x, squareY, width, squareHeight, (px, py) -> {
            values[1] = px;
            values[2] = 1 - py;
            apply.run();
        });
        Color pure = Color.fromHsv(values[0], 1, 1);
        int hue = 0xFF000000 | (pure.r << 16) | (pure.g << 8) | pure.b;
        ui.gfx.gradient(x, squareY, width, squareHeight, 0, 0xFFFFFFFF, hue, hue, 0xFFFFFFFF);
        ui.gfx.gradient(x, squareY, width, squareHeight, 0, 0x00000000, 0x00000000, 0xFF000000, 0xFF000000);
        marker(x + width * values[1], squareY + squareHeight * (1 - values[2]));

        double hueY = squareY + squareHeight + ui.dp(5);
        area(new Id(setting, "hue"), x, hueY, width, ui.dp(9), (px, py) -> {
            values[0] = Math.min(px * 360, 359.9);
            apply.run();
        });
        int[] stops = { 0xFFFF0000, 0xFFFFFF00, 0xFF00FF00, 0xFF00FFFF, 0xFF0000FF, 0xFFFF00FF, 0xFFFF0000 };
        for (int i = 0; i < 6; i++) {
            ui.gfx.gradient(x + width * i / 6, hueY, width / 6, ui.dp(9), 0, stops[i], stops[i + 1], stops[i + 1], stops[i]);
        }
        marker(x + width * values[0] / 360, hueY + ui.dp(4.5));

        double alphaY = hueY + ui.dp(14);
        area(new Id(setting, "alpha"), x, alphaY, width, ui.dp(9), (px, py) -> {
            color.set(color.r, color.g, color.b, (int) Math.round(px * 255));
            setting.onChanged();
        });
        ui.gfx.rect(x, alphaY, width, ui.dp(9), 0, ui.scheme.surfaceContainerLow());
        ui.gfx.gradient(x, alphaY, width, ui.dp(9), 0, argb & 0x00FFFFFF, 0xFF000000 | argb, 0xFF000000 | argb, argb & 0x00FFFFFF);
        marker(x + width * color.a / 255.0, alphaY + ui.dp(4.5));

        double chipY = alphaY + ui.dp(13);
        boolean hoverRainbow = ui.region(new Id(setting, "rainbow"), x, chipY, width, ui.dp(15), button -> {
            color.rainbow = !color.rainbow;
            setting.onChanged();
            hsv.remove(setting);
        }, null);
        ui.stateLayer(hoverRainbow, x, chipY, width, ui.dp(15), ui.dp(5), ui.scheme.onSurface());
        if (color.rainbow) ui.icon(Icons.CHECK, x + ui.dp(7), chipY + ui.dp(7.5), 12, ui.scheme.primary());
        ui.text(ui.regular(11), I18n.translate("krypton.gui.rainbow"), x + ui.dp(17), chipY + ui.dp(7.5), width - ui.dp(19),
            color.rainbow ? ui.scheme.primary() : ui.scheme.onSurfaceVariant());
    }

    @FunctionalInterface
    private interface Picker {
        void pick(double x, double y);
    }

    /** A draggable area reporting the pointer position relative to its size, from 0 to 1. */
    private void area(Object id, double x, double y, double width, double height, Picker picker) {
        ui.region(id, x, y, width, height, button -> {
            if (button != GLFW.GLFW_MOUSE_BUTTON_LEFT) return;

            Ui.Drag drag = (mouseX, mouseY) -> picker.pick(Math.clamp((mouseX - x) / width, 0, 1), Math.clamp((mouseY - y) / height, 0, 1));
            drag.move(ui.mouseX, ui.mouseY);
            ui.drag = drag;
        }, null);
    }

    private void marker(double x, double y) {
        ui.gfx.outline(x - ui.dp(4), y - ui.dp(4), ui.dp(8), ui.dp(8), ui.dp(4), ui.dp(1.6), 0xFFFFFFFF);
        ui.gfx.outline(x - ui.dp(5), y - ui.dp(5), ui.dp(10), ui.dp(10), ui.dp(5), ui.dp(1), 0x80000000);
    }

    private static double[] toHsv(Color color) {
        double r = color.r / 255.0;
        double g = color.g / 255.0;
        double b = color.b / 255.0;
        double max = Math.max(r, Math.max(g, b));
        double delta = max - Math.min(r, Math.min(g, b));

        double hue = 0;
        if (delta > 0) {
            if (max == r) hue = 60 * (((g - b) / delta + 6) % 6);
            else if (max == g) hue = 60 * ((b - r) / delta + 2);
            else hue = 60 * ((r - g) / delta + 4);
        }

        return new double[] { hue, max == 0 ? 0 : delta / max, max };
    }

    private void keybindRow(KeybindSetting setting, double x, double y, double width) {
        String value = capturing == setting ? I18n.translate("krypton.gui.press_key") : setting.get().toString();
        chipRow(setting, x, y, width, value, capturing == setting, () -> {
            finishEdit(true);
            capturing = setting;
        });
    }

    private void chipRow(Setting<?> setting, double x, double y, double width, String value, boolean active, Runnable action) {
        FontAtlas font = ui.medium(11);
        double chipWidth = Math.min(width * 0.6, font.width(value) + ui.dp(16));
        double chipX = x + width - chipWidth;

        label(setting, x, y + ui.dp(11.5), width - chipWidth - ui.dp(6));

        boolean hover = ui.region(new Id(setting, "chip"), chipX, y + ui.dp(3), chipWidth, ui.dp(17), button -> {
            if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT) action.run();
            else if (button == GLFW.GLFW_MOUSE_BUTTON_MIDDLE) setting.reset();
        }, setting.description);

        int background = active ? ui.scheme.primary() : ui.scheme.secondaryContainer();
        int content = active ? ui.scheme.onPrimary() : ui.scheme.onSecondaryContainer();
        ui.gfx.rect(chipX, y + ui.dp(3), chipWidth, ui.dp(17), ui.dp(8.5), background);
        ui.stateLayer(hover, chipX, y + ui.dp(3), chipWidth, ui.dp(17), ui.dp(8.5), content);
        ui.text(font, value, chipX + ui.dp(8), y + ui.dp(11.5), chipWidth - ui.dp(14), content);
    }

    private void stringRow(StringSetting setting, double x, double y, double width) {
        boolean editing = edit != null && edit.owner == setting;
        double fieldY = y + ui.dp(17);

        label(setting, x, y + ui.dp(9), width);

        boolean hover = ui.region(new Id(setting, "field"), x, fieldY, width, ui.dp(18), button -> {
            if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
                finishEdit(true);
                edit = new TextEdit(setting, setting.get(), setting::set, null);
            } else if (button == GLFW.GLFW_MOUSE_BUTTON_MIDDLE) {
                setting.reset();
            }
        }, setting.description);

        ui.gfx.rect(x, fieldY, width, ui.dp(18), ui.dp(5), ui.scheme.surfaceContainerHighest());
        ui.stateLayer(hover, x, fieldY, width, ui.dp(18), ui.dp(5), ui.scheme.onSurface());
        if (editing) ui.gfx.rect(x + ui.dp(3), fieldY + ui.dp(16), width - ui.dp(6), ui.dp(1.5), 0, ui.scheme.primary());

        // Keep the end of long values visible, which is where typing happens.
        FontAtlas font = ui.regular(11);
        String text = editing ? edit.text + "_" : setting.get();
        int start = 0;
        while (start < text.length() && font.width(text.substring(start)) > width - ui.dp(12)) start++;
        ui.gfx.text(font, text.substring(start), x + ui.dp(6), fieldY + ui.dp(9), ui.scheme.onSurface());
    }

    private void editorRow(Module module, Setting<?> setting, double x, double y, double width) {
        String value = I18n.translate("krypton.gui.edit");
        if (setting.get() instanceof Collection<?> collection) value += " (" + collection.size() + ")";

        chipRow(setting, x, y, width, value, false, () -> {
            Screen screen = editorFor(module, setting);
            if (screen != null) mc.setScreen(screen);
        });
    }

    /** Meteor's own picker for the setting, or its full module screen for types without one. */
    @SuppressWarnings("unchecked")
    private static Screen editorFor(Module module, Setting<?> setting) {
        GuiTheme theme = GuiThemes.get();

        if (setting instanceof BlockSetting s) return new BlockSettingScreen(theme, s);
        if (setting instanceof BlockListSetting s) return new BlockListSettingScreen(theme, s);
        if (setting instanceof ItemSetting s) return new ItemSettingScreen(theme, s);
        if (setting instanceof ItemListSetting s) return new ItemListSettingScreen(theme, s);
        if (setting instanceof EntityTypeListSetting s) return new EntityTypeListSettingScreen(theme, s);
        if (setting instanceof EnchantmentListSetting s) return new EnchantmentListSettingScreen(theme, s);
        if (setting instanceof ModuleListSetting s) return new ModuleListSettingScreen(theme, s);
        if (setting instanceof PacketListSetting s) return new PacketBoolSettingScreen(theme, s);
        if (setting instanceof ParticleTypeListSetting s) return new ParticleTypeListSettingScreen(theme, s);
        if (setting instanceof SoundEventListSetting s) return new SoundEventListSettingScreen(theme, s);
        if (setting instanceof StatusEffectAmplifierMapSetting s) return new StatusEffectAmplifierMapSettingScreen(theme, s);
        if (setting instanceof StatusEffectListSetting s) return new StatusEffectListSettingScreen(theme, s);
        if (setting instanceof StorageBlockListSetting s) return new StorageBlockListSettingScreen(theme, s);
        if (setting instanceof ScreenHandlerListSetting s) return new ScreenHandlerSettingScreen(theme, s);
        if (setting instanceof PotionSetting s) return new PotionSettingScreen(theme, s);
        if (setting instanceof FontFaceSetting s) return new FontFaceSettingScreen(theme, s);
        if (setting instanceof BlockDataSetting<?> s) return new BlockDataSettingScreen<>(theme, s);
        if (setting instanceof GenericSetting<?> s) return s.createScreen(theme);
        return module != null ? theme.moduleScreen(module) : null;
    }

    // Footer

    private void footer(Module module, double x, double y, double width) {
        boolean waiting = binding == module && Modules.get().isBinding();
        String bind = waiting
            ? I18n.translate("krypton.gui.press_key")
            : I18n.translate("krypton.gui.bind", module.keybind.isSet() ? module.keybind.toString() : I18n.translate("krypton.gui.none"));

        double button = ui.dp(20);
        double chipWidth = width - button * 2 - ui.dp(8);

        boolean hoverBind = ui.region(new Id(module, "bind"), x, y, chipWidth, button, pressed -> {
            if (pressed != GLFW.GLFW_MOUSE_BUTTON_LEFT) return;
            binding = module;
            Modules.get().setModuleToBind(module);
        }, I18n.translate("krypton.gui.bind_hint"));
        ui.gfx.outline(x, y, chipWidth, button, ui.dp(10), ui.dp(1), waiting ? ui.scheme.primary() : ui.scheme.outlineVariant());
        ui.stateLayer(hoverBind, x, y, chipWidth, button, ui.dp(10), ui.scheme.onSurface());
        ui.icon(Icons.KEYBOARD, x + ui.dp(12), y + button / 2, 12, ui.scheme.onSurfaceVariant());
        ui.text(ui.medium(10.5), bind, x + ui.dp(22), y + button / 2, chipWidth - ui.dp(27), ui.scheme.onSurfaceVariant());

        iconButton(new Id(module, "favorite"), Icons.STAR, x + width - button * 2 - ui.dp(4), y, button,
            module.favorite ? ui.scheme.primary() : ui.scheme.outline(),
            I18n.translate("krypton.gui.favorite"), () -> module.favorite = !module.favorite);
        iconButton(new Id(module, "more"), Icons.MORE_HORIZ, x + width - button, y, button, ui.scheme.onSurfaceVariant(),
            I18n.translate("krypton.gui.more"), () -> mc.setScreen(GuiThemes.get().moduleScreen(module)));
    }

    private void iconButton(Object id, int icon, double x, double y, double size, int color, String tooltip, Runnable action) {
        boolean hover = ui.region(id, x, y, size, size, button -> {
            if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT) action.run();
        }, tooltip);
        ui.stateLayer(hover, x, y, size, size, size / 2, ui.scheme.onSurface());
        ui.icon(icon, x + size / 2, y + size / 2, 14, color);
    }
}
