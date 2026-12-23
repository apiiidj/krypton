package io.github.apiiidj.krypton.gui;

import io.github.apiiidj.krypton.gui.render.FontAtlas;
import io.github.apiiidj.krypton.gui.render.Icons;
import meteordevelopment.meteorclient.systems.modules.Category;
import meteordevelopment.meteorclient.systems.modules.Module;
import meteordevelopment.meteorclient.systems.modules.Modules;
import net.minecraft.client.resource.language.I18n;
import org.lwjgl.glfw.GLFW;

import java.util.List;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Predicate;

/** One floating card listing the modules of a category (or the favourites when there is none). */
final class CategoryPanel {
    static final String FAVORITES = "*favorites";

    /** Test and input ids. */
    record RowId(String panel, String module) {}

    record HeaderId(String panel) {}

    private record Id(String panel, String part) {}

    final String key;
    private final Category category;

    double x;
    double y;
    double height;
    private double scroll;
    private double scrollTarget;

    CategoryPanel(Category category) {
        this.category = category;
        this.key = category == null ? FAVORITES : category.name;
    }

    boolean isFavorites() {
        return category == null;
    }

    List<Module> modules(Predicate<Module> filter) {
        if (category == null) {
            return Modules.get().getAll().stream().filter(module -> module.favorite && filter.test(module))
                .sorted().toList();
        }
        return Modules.get().getGroup(category).stream().filter(filter).toList();
    }

    private String title() {
        return category == null ? I18n.translate("krypton.gui.favorites") : category.name.strip();
    }

    private int icon() {
        if (category == null) return Icons.STAR;

        return switch (category.name.strip()) {
            case "Combat" -> Icons.SWORDS;
            case "Player" -> Icons.PERSON;
            case "Movement" -> Icons.DIRECTIONS_RUN;
            case "Render", "Glazed ESP" -> Icons.VISIBILITY;
            case "World" -> Icons.PUBLIC;
            case "Misc" -> Icons.TUNE;
            case "Glazed" -> Icons.DIAMOND;
            case "Glazed PVP" -> Icons.MARTIAL_ARTS;
            case "Rejects" -> Icons.CONSTRUCTION;
            case "Meteorist" -> Icons.AUTO_AWESOME;
            case "MeteoristDev" -> Icons.CODE;
            case "Integrations" -> Icons.WIDGETS;
            case "Nerv Printer" -> Icons.MAP;
            default -> Icons.EXTENSION;
        };
    }

    void draw(Ui ui, SettingViews settings, Set<Module> expanded, List<Module> modules, double width, double maxHeight,
              Runnable beginDrag, Runnable toggleCollapsed, boolean collapsed, Consumer<Module> bindOnRelease) {
        double header = ui.dp(34);
        double padding = ui.dp(5);
        double rowHeight = ui.dp(23);

        double content = 0;
        for (Module module : modules) {
            content += rowHeight;
            if (expanded.contains(module)) content += settings.height(module) + ui.dp(3);
        }
        double body = collapsed ? 0 : Math.max(0, Math.min(content + padding, maxHeight - header));
        height = header + body;

        double radius = ui.dp(14);
        ui.gfx.shadow(x, y + ui.dp(3), width, height, radius, ui.dp(12), 0x66000000);
        ui.gfx.rect(x, y, width, height, radius, Scheme.withAlpha(ui.scheme.surfaceContainer(), 0.97));

        // The card itself swallows clicks and takes the wheel.
        double overflow = Math.max(0, content + padding - body);
        ui.region(new Id(key, "card"), x, y, width, height, button -> {
        }, amount -> {
            if (overflow <= 0) return false;
            scrollTarget = Math.clamp(scrollTarget - amount * rowHeight * 1.5, 0, overflow);
            return true;
        }, null);

        boolean hoverHeader = ui.region(new HeaderId(key), x, y, width, header, button -> {
            if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT) beginDrag.run();
            else if (button == GLFW.GLFW_MOUSE_BUTTON_RIGHT) toggleCollapsed.run();
        }, null);

        ui.icon(icon(), x + ui.dp(16), y + header / 2, 15, ui.scheme.primary());
        ui.text(ui.medium(13), title(), x + ui.dp(29), y + header / 2, width - ui.dp(70), ui.scheme.onSurface());

        FontAtlas small = ui.regular(10);
        String count = String.valueOf(modules.size());
        ui.gfx.text(small, count, x + width - ui.dp(27) - small.width(count), y + header / 2, ui.scheme.onSurfaceVariant());

        boolean hoverChevron = ui.region(new Id(key, "collapse"), x + width - ui.dp(24), y + ui.dp(7), ui.dp(20), ui.dp(20), button -> {
            if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT) toggleCollapsed.run();
        }, null);
        ui.icon(collapsed ? Icons.EXPAND_MORE : Icons.EXPAND_LESS, x + width - ui.dp(14), y + header / 2, 16,
            hoverChevron || hoverHeader ? ui.scheme.onSurface() : ui.scheme.onSurfaceVariant());

        if (body <= 0) return;

        scrollTarget = Math.clamp(scrollTarget, 0, overflow);
        scroll = Math.clamp(ui.animate(new Id(key, "scroll"), scrollTarget), 0, overflow);

        ui.pushClip(x, y + header, width, body - ui.dp(2));

        double top = y + header - Math.round(scroll);
        for (Module module : modules) {
            boolean open = expanded.contains(module);
            double blockHeight = rowHeight + (open ? settings.height(module) + ui.dp(3) : 0);

            if (top + blockHeight >= y + header && top <= y + height) {
                row(ui, module, x + padding, top, width - padding * 2, open, expanded, bindOnRelease);
                if (open) settings.draw(module, x + padding, top + rowHeight, width - padding * 2);
            }
            top += blockHeight;
        }

        ui.popClip();

        if (overflow > 0) {
            double track = body - ui.dp(10);
            double thumb = Math.max(ui.dp(18), track * body / (body + overflow));
            ui.gfx.rect(x + width - ui.dp(3.5), y + header + ui.dp(3) + (track - thumb) * scroll / overflow, ui.dp(2), thumb, ui.dp(1),
                Scheme.withAlpha(ui.scheme.onSurfaceVariant(), 0.45));
        }
    }

    private void row(Ui ui, Module module, double left, double top, double width, boolean open, Set<Module> expanded,
                     Consumer<Module> bindOnRelease) {
        double height = ui.dp(21);
        double radius = ui.dp(8);
        double y = top + ui.dp(1);

        boolean hover = ui.region(new RowId(key, module.name), left, top, width, ui.dp(23), button -> {
            if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT) module.toggle();
            else if (button == GLFW.GLFW_MOUSE_BUTTON_RIGHT) toggle(expanded, module);
            else if (button == GLFW.GLFW_MOUSE_BUTTON_MIDDLE) bindOnRelease.accept(module);
        }, module.description);

        double active = ui.animate(new Id(key, "active:" + module.name), module.isActive() ? 1 : 0);
        if (active > 0) ui.gfx.rect(left, y, width, height, radius, Scheme.withAlpha(ui.scheme.primaryContainer(), active));

        int color = Scheme.mix(ui.scheme.onSurfaceVariant(), ui.scheme.onPrimaryContainer(), active);
        ui.stateLayer(hover, left, y, width, height, radius, color);

        boolean showChevron = hover || open;
        double right = left + width - ui.dp(5);
        if (showChevron) right -= ui.dp(13);

        if (module.keybind.isSet()) {
            FontAtlas font = ui.medium(9);
            String bind = Ui.fit(font, module.keybind.toString(), width * 0.3);
            double chip = font.width(bind) + ui.dp(8);
            right -= chip;
            ui.gfx.rect(right, y + ui.dp(4), chip, height - ui.dp(8), ui.dp(4), Scheme.withAlpha(color, 0.13));
            ui.gfx.text(font, bind, right + ui.dp(4), y + height / 2, color);
            right -= ui.dp(3);
        }

        ui.text(module.isActive() ? ui.medium(12) : ui.regular(12), module.title, left + ui.dp(8), y + height / 2,
            right - left - ui.dp(10), color);

        // The expand strip is generously sized and always registered (the icon itself only
        // shows on hover or when open): a thin, hover-only target is miserable to click.
        double chevronW = ui.dp(28);
        ui.region(new RowId(key, module.name + "#expand"), left + width - chevronW, top, chevronW, ui.dp(23),
            button -> toggle(expanded, module), null);
        if (showChevron) {
            ui.icon(open ? Icons.EXPAND_LESS : Icons.CHEVRON_RIGHT, left + width - ui.dp(9), y + height / 2, 13, color);
        }
    }

    private static void toggle(Set<Module> expanded, Module module) {
        if (!expanded.remove(module)) expanded.add(module);
    }
}
