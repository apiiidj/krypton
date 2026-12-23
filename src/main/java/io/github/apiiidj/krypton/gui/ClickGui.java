package io.github.apiiidj.krypton.gui;

import io.github.apiiidj.krypton.KryptonClient;
import io.github.apiiidj.krypton.compat.OpSecCompat;
import io.github.apiiidj.krypton.gui.render.FontAtlas;
import io.github.apiiidj.krypton.gui.render.Icons;
import meteordevelopment.meteorclient.gui.GuiThemes;
import meteordevelopment.meteorclient.gui.WidgetScreen;
import meteordevelopment.meteorclient.gui.tabs.Tab;
import meteordevelopment.meteorclient.gui.tabs.TabScreen;
import meteordevelopment.meteorclient.gui.tabs.Tabs;
import meteordevelopment.meteorclient.gui.tabs.builtin.ModulesTab;
import meteordevelopment.meteorclient.systems.modules.Category;
import meteordevelopment.meteorclient.systems.modules.Module;
import meteordevelopment.meteorclient.systems.modules.Modules;
import meteordevelopment.meteorclient.utils.misc.input.KeyBinds;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.input.CharInput;
import net.minecraft.client.input.KeyInput;
import net.minecraft.client.resource.language.I18n;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.function.Predicate;

import static meteordevelopment.meteorclient.MeteorClient.mc;

/** Krypton's module menu: one floating card per category, a search field and a navigation bar. */
public final class ClickGui extends WidgetScreen {
    private static final double PANEL_WIDTH = 134;
    private static final double GAP = 8;
    private static final double TOP = 48;
    private static final double BOTTOM = 52;

    /** Kept between openings. */
    private static final Set<Module> EXPANDED = Collections.newSetFromMap(new IdentityHashMap<>());

    private final Ui ui = new Ui();
    private final SettingViews settings = new SettingViews(ui);
    private final List<CategoryPanel> panels = new ArrayList<>();
    private final GuiState state = GuiState.get();

    private String search = "";
    private boolean armed;
    private Module pendingBind;

    private ClickGui() {
        super(GuiThemes.get(), "Krypton");

        // Return to where the player came from instead of stacking menus on top of each other.
        while (parent instanceof TabScreen || parent instanceof ClickGui) {
            parent = ((WidgetScreen) parent).parent;
        }
    }

    public static void open() {
        mc.setScreen(new ClickGui());
    }

    public static boolean isToggleKey(KeyInput input) {
        return KeyBinds.OPEN_GUI.matchesKey(input) || KryptonClient.openKey().matchesKey(input);
    }

    @Override
    public void initWidgets() {
        panels.clear();

        List<Module> favorites = Modules.get().getAll().stream().filter(module -> module.favorite).toList();
        if (!favorites.isEmpty()) panels.add(new CategoryPanel(null));

        for (Category category : Modules.loopCategories()) {
            if (!Modules.get().getGroup(category).isEmpty()) panels.add(new CategoryPanel(category));
        }
    }

    // Rendering

    @Override
    protected void onRenderBefore(DrawContext context, float delta) {
        armed = true;

        double width = mc.getWindow().getFramebufferWidth();
        double height = mc.getWindow().getFramebufferHeight();

        ui.scheme = Scheme.dark(state.accent().seed());
        ui.scale = Math.clamp(height / 720.0, 1.0, 3.0) * Math.clamp(state.zoom, 0.6, 1.6);
        ui.mouseX = mouseX();
        ui.mouseY = mouseY();

        ui.gfx.begin();
        ui.gfx.alpha = animProgress;
        ui.beginFrame();

        ui.gfx.rect(0, 0, width, height, 0, Scheme.withAlpha(0xFF000000, mc.world != null ? 0.38 : 0.52));
        ui.gfx.flush();

        drawPanels(width, height, (1 - animProgress) * ui.dp(10));
        drawSearch(width);
        drawNavigation(width, height);
        drawTooltip(width, height);

        ui.gfx.end();
    }

    private double mouseX() {
        return mc.mouse.getX() * mc.getWindow().getFramebufferWidth() / Math.max(1, mc.getWindow().getWidth());
    }

    private double mouseY() {
        return mc.mouse.getY() * mc.getWindow().getFramebufferHeight() / Math.max(1, mc.getWindow().getHeight());
    }

    private Predicate<Module> filter() {
        if (search.isBlank()) return module -> true;

        // Matching ignores case, spaces and punctuation, so "base finder" finds RTPBaseFinder
        // and "aura kill" finds Kill Aura: the compact query must appear, or every word of it must.
        String compact = normalize(search);
        List<String> words = new ArrayList<>();
        for (String word : search.toLowerCase(Locale.ROOT).split("[^a-z0-9]+")) {
            if (!word.isEmpty()) words.add(word);
        }

        return module -> {
            String title = normalize(module.title);
            String name = normalize(module.name);
            if (title.contains(compact) || name.contains(compact)) return true;

            for (String alias : module.aliases) {
                if (normalize(alias).contains(compact)) return true;
            }

            String haystack = title + " " + name;
            boolean allWords = !words.isEmpty();
            for (String word : words) {
                if (!haystack.contains(word)) {
                    allWords = false;
                    break;
                }
            }
            if (allWords) return true;

            return compact.length() > 3 && normalize(module.description).contains(compact);
        };
    }

    private static String normalize(String text) {
        return text.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]", "");
    }

    private void drawPanels(double width, double height, double slide) {
        double panelWidth = ui.dp(PANEL_WIDTH);
        Predicate<Module> filter = filter();

        layout(width, height);

        for (CategoryPanel panel : List.copyOf(panels)) {
            GuiState.PanelState saved = state.panel(panel.key);
            List<Module> modules = panel.modules(filter);
            if (modules.isEmpty() && !search.isBlank()) continue;

            panel.x = Math.round(Math.clamp(saved.x * ui.scale, 0, Math.max(0, width - panelWidth)));
            panel.y = Math.round(Math.clamp(saved.y * ui.scale, 0, Math.max(0, height - ui.dp(40))) + slide);

            double maxHeight = Math.max(ui.dp(110), height - panel.y - ui.dp(BOTTOM));
            if (saved.limit > 0) maxHeight = Math.min(maxHeight, ui.dp(saved.limit));

            panel.draw(ui, settings, EXPANDED, modules, panelWidth, maxHeight,
                () -> startDrag(panel, saved),
                () -> saved.collapsed = !saved.collapsed,
                saved.collapsed && search.isBlank(),
                module -> pendingBind = module);
            ui.gfx.flush();
        }
    }

    /** Places panels that have no saved position yet: rows of columns that fit the window. */
    private void layout(double width, double height) {
        double panelWidth = ui.dp(PANEL_WIDTH);
        double gap = ui.dp(GAP);

        List<CategoryPanel> unplaced = panels.stream().filter(panel -> !state.panel(panel.key).placed).toList();
        if (unplaced.isEmpty()) return;

        int columns = Math.max(1, (int) ((width - gap) / (panelWidth + gap)));
        columns = Math.min(columns, unplaced.size());
        int rows = (unplaced.size() + columns - 1) / columns;

        double top = ui.dp(TOP);
        double rowHeight = (height - top - ui.dp(BOTTOM) - gap * (rows - 1)) / rows;
        double left = Math.max(gap, (width - columns * panelWidth - (columns - 1) * gap) / 2);

        for (int i = 0; i < unplaced.size(); i++) {
            GuiState.PanelState saved = state.panel(unplaced.get(i).key);
            saved.x = (left + (i % columns) * (panelWidth + gap)) / ui.scale;
            saved.y = (top + (i / columns) * (rowHeight + gap)) / ui.scale;
            saved.limit = rows > 1 ? rowHeight / ui.scale : 0;
            saved.placed = true;
        }
    }

    private void startDrag(CategoryPanel panel, GuiState.PanelState saved) {
        panels.remove(panel);
        panels.add(panel);

        double offsetX = ui.mouseX - panel.x;
        double offsetY = ui.mouseY - panel.y;
        double startX = ui.mouseX;
        double startY = ui.mouseY;

        ui.drag = (x, y) -> {
            // A plain click must not turn the default height limit off.
            if (Math.abs(x - startX) + Math.abs(y - startY) < ui.dp(3) && saved.limit > 0) return;

            saved.x = (x - offsetX) / ui.scale;
            saved.y = (y - offsetY) / ui.scale;
            saved.limit = 0;
        };
    }

    private void drawSearch(double screenWidth) {
        double width = ui.dp(230);
        double height = ui.dp(30);
        double x = Math.round((screenWidth - width) / 2);
        double y = ui.dp(9);

        ui.gfx.shadow(x, y + ui.dp(3), width, height, height / 2, ui.dp(10), 0x66000000);
        ui.gfx.rect(x, y, width, height, height / 2, ui.scheme.surfaceContainerHigh());
        ui.region("search", x, y, width, height, button -> {
            if (button == GLFW.GLFW_MOUSE_BUTTON_RIGHT) search = "";
        }, null);

        ui.icon(Icons.SEARCH, x + ui.dp(16), y + height / 2, 15, ui.scheme.onSurfaceVariant());

        FontAtlas font = ui.regular(12.5);
        if (search.isEmpty()) {
            ui.text(font, I18n.translate("krypton.gui.search"), x + ui.dp(30), y + height / 2, width - ui.dp(40), ui.scheme.onSurfaceVariant());
        } else {
            float textWidth = ui.text(font, search, x + ui.dp(30), y + height / 2, width - ui.dp(62), ui.scheme.onSurface());
            if (settings.edit == null) ui.gfx.rect(x + ui.dp(31) + textWidth, y + ui.dp(8), ui.dp(1.2), height - ui.dp(16), 0, ui.scheme.primary());

            boolean hover = ui.region("search.clear", x + width - ui.dp(27), y + ui.dp(5), ui.dp(20), ui.dp(20), button -> search = "", null);
            ui.stateLayer(hover, x + width - ui.dp(27), y + ui.dp(5), ui.dp(20), ui.dp(20), ui.dp(10), ui.scheme.onSurface());
            ui.icon(Icons.CLOSE, x + width - ui.dp(17), y + height / 2, 13, ui.scheme.onSurfaceVariant());
        }
        ui.gfx.flush();
    }

    private record NavItem(String id, String label, int icon, Runnable action) {}

    private List<NavItem> navigation() {
        List<NavItem> items = new ArrayList<>();

        for (Tab tab : Tabs.get()) {
            if (tab instanceof ModulesTab) continue;

            int icon = switch (tab.name) {
                case "Baritone" -> Icons.MAP;
                case "Config" -> Icons.SETTINGS;
                case "GUI" -> Icons.TUNE;
                case "HUD" -> Icons.DASHBOARD;
                case "Friends" -> Icons.GROUP;
                case "Macros" -> Icons.TERMINAL;
                case "Profiles" -> Icons.FOLDER;
                default -> Icons.EXTENSION;
            };
            items.add(new NavItem("tab:" + tab.name, tab.name, icon, () -> tab.openScreen(GuiThemes.get())));
        }

        if (OpSecCompat.isAvailable()) {
            items.add(new NavItem("opsec", "OpSec", Icons.SHIELD, OpSecScreen::open));
        }

        items.add(new NavItem("accent", I18n.translate("krypton.gui.accent." + state.accent().key()), Icons.PALETTE,
            () -> state.accent = Math.floorMod(state.accent + 1, Scheme.ACCENTS.length)));
        items.add(new NavItem("layout", I18n.translate("krypton.gui.reset_layout"), Icons.RESTART, () -> {
            state.panels.clear();
            state.zoom = 1;
        }));

        return items;
    }

    private void drawNavigation(double screenWidth, double screenHeight) {
        List<NavItem> items = navigation();

        double itemWidth = Math.min(ui.dp(46), (screenWidth - ui.dp(20)) / items.size());
        double width = itemWidth * items.size() + ui.dp(12);
        double height = ui.dp(40);
        double x = Math.round((screenWidth - width) / 2);
        double y = screenHeight - height - ui.dp(7);

        ui.gfx.shadow(x, y + ui.dp(3), width, height, ui.dp(20), ui.dp(10), 0x66000000);
        ui.gfx.rect(x, y, width, height, ui.dp(20), ui.scheme.surfaceContainerHigh());
        ui.region("nav", x, y, width, height, button -> {
        }, null);

        double itemX = x + ui.dp(6);
        for (NavItem item : items) {
            boolean hover = ui.region("nav:" + item.id(), itemX, y, itemWidth, height, button -> {
                if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT) item.action().run();
            }, null);

            double pill = Math.min(ui.dp(34), itemWidth);
            double pillX = itemX + (itemWidth - pill) / 2;
            if (hover) ui.gfx.rect(pillX, y + ui.dp(5), pill, ui.dp(19), ui.dp(9.5), ui.scheme.secondaryContainer());
            ui.icon(item.icon(), itemX + itemWidth / 2, y + ui.dp(14.5), 14, hover ? ui.scheme.onSecondaryContainer() : ui.scheme.onSurfaceVariant());

            FontAtlas font = ui.medium(9);
            String label = Ui.fit(font, item.label(), itemWidth - ui.dp(2));
            ui.gfx.text(font, label, itemX + (itemWidth - font.width(label)) / 2, y + ui.dp(31.5),
                hover ? ui.scheme.onSurface() : ui.scheme.onSurfaceVariant());

            itemX += itemWidth;
        }
        ui.gfx.flush();
    }

    private void drawTooltip(double screenWidth, double screenHeight) {
        String tooltip = ui.pendingTooltip();
        if (tooltip == null || tooltip.isBlank()) return;

        FontAtlas font = ui.regular(10.5);
        List<String> lines = wrap(font, tooltip, ui.dp(190));

        double lineHeight = ui.dp(13);
        double textWidth = 0;
        for (String line : lines) textWidth = Math.max(textWidth, font.width(line));

        double width = textWidth + ui.dp(16);
        double height = lines.size() * lineHeight + ui.dp(8);
        double x = ui.mouseX + ui.dp(12);
        double y = ui.mouseY + ui.dp(12);
        if (x + width > screenWidth - ui.dp(4)) x = ui.mouseX - width - ui.dp(8);
        if (y + height > screenHeight - ui.dp(4)) y = ui.mouseY - height - ui.dp(8);
        x = Math.max(ui.dp(4), x);
        y = Math.max(ui.dp(4), y);

        ui.gfx.shadow(x, y + ui.dp(2), width, height, ui.dp(7), ui.dp(8), 0x55000000);
        ui.gfx.rect(x, y, width, height, ui.dp(7), ui.scheme.inverseSurface());

        double lineY = y + ui.dp(4) + lineHeight / 2;
        for (String line : lines) {
            ui.gfx.text(font, line, x + ui.dp(8), lineY, ui.scheme.inverseOnSurface());
            lineY += lineHeight;
        }
    }

    private static List<String> wrap(FontAtlas font, String text, double maxWidth) {
        List<String> lines = new ArrayList<>();

        for (String paragraph : text.split("\n")) {
            StringBuilder line = new StringBuilder();
            for (String word : paragraph.split(" ")) {
                if (!line.isEmpty() && font.width(line + " " + word) > maxWidth) {
                    lines.add(line.toString());
                    line.setLength(0);
                }
                if (!line.isEmpty()) line.append(' ');
                line.append(word);
            }
            lines.add(line.toString());
        }

        return lines;
    }

    // Input. Positions come from the cursor itself, which is in window coordinates.

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        if (locked) return false;

        ui.mouseX = mouseX();
        ui.mouseY = mouseY();
        int button = click.button();

        if (settings.captureButton(button)) return true;
        settings.capturing = null;

        // While a module bind is pending, mouse buttons are Meteor's to interpret.
        if (Modules.get().isBinding()) return true;

        // Any click commits the text being edited; clicking a field again simply reopens it.
        settings.finishEdit(true);

        Ui.Region region = ui.regionAt(ui.mouseX, ui.mouseY);
        if (region != null && region.press() != null) region.press().press(button);

        return true;
    }

    @Override
    public boolean mouseReleased(Click click) {
        if (ui.drag != null) {
            ui.drag.release();
            ui.drag = null;
        }

        if (pendingBind != null && click.button() == GLFW.GLFW_MOUSE_BUTTON_MIDDLE) {
            settings.binding = pendingBind;
            Modules.get().setModuleToBind(pendingBind);
            EXPANDED.add(pendingBind);
            pendingBind = null;
        }

        return true;
    }

    @Override
    public void mouseMoved(double x, double y) {
        ui.mouseX = mouseX();
        ui.mouseY = mouseY();
        if (ui.drag != null) ui.drag.move(ui.mouseX, ui.mouseY);
    }

    @Override
    public boolean mouseScrolled(double x, double y, double horizontalAmount, double verticalAmount) {
        if (locked) return false;

        if (mc.isCtrlPressed()) {
            state.zoom = Math.clamp(state.zoom + Math.signum(verticalAmount) * 0.1, 0.6, 1.6);
            return true;
        }

        ui.scroll(mouseX(), mouseY(), verticalAmount);
        return true;
    }

    @Override
    public boolean keyPressed(KeyInput input) {
        if (locked) return false;

        // Meteor binds on key release, so presses must not close or edit anything meanwhile.
        if (Modules.get().isBinding()) return true;

        int key = input.key();
        if (settings.captureKey(key, input.modifiers(), false)) return true;

        if (settings.edit != null) {
            if (key == GLFW.GLFW_KEY_ESCAPE) settings.finishEdit(false);
            else if (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER) settings.finishEdit(true);
            else if (key == GLFW.GLFW_KEY_BACKSPACE) settings.backspace(input.hasCtrlOrCmd());
            else if (input.isPaste()) settings.type(mc.keyboard.getClipboard());
            else if (input.isCopy()) mc.keyboard.setClipboard(settings.edit.text.toString());
            return true;
        }

        if (armed && isToggleKey(input)) {
            close();
            return true;
        }

        if (key == GLFW.GLFW_KEY_ESCAPE && !search.isEmpty()) {
            search = "";
            return true;
        }
        if (key == GLFW.GLFW_KEY_BACKSPACE && !search.isEmpty()) {
            search = input.hasCtrlOrCmd() ? "" : search.substring(0, search.length() - 1);
            return true;
        }
        if (input.isPaste()) {
            search += mc.keyboard.getClipboard().replaceAll("[\\r\\n]", " ");
            return true;
        }

        if (key == GLFW.GLFW_KEY_ESCAPE) {
            close();
            return true;
        }

        return true;
    }

    @Override
    public boolean keyReleased(KeyInput input) {
        if (locked) return false;

        settings.captureKey(input.key(), input.modifiers(), true);
        return true;
    }

    @Override
    public void keyRepeated(KeyInput input) {
        if (input.key() == GLFW.GLFW_KEY_BACKSPACE && !Modules.get().isBinding()) keyPressed(input);
    }

    @Override
    public boolean charTyped(CharInput input) {
        if (locked || Modules.get().isBinding() || settings.capturing != null) return false;

        String typed = input.asString();
        if (settings.edit != null) settings.type(typed);
        else if (input.isValidChar() && !(search.isEmpty() && typed.isBlank()) && search.length() < 48) search += typed;

        return true;
    }

    @Override
    protected void onClosed() {
        settings.finishEdit(true);
        settings.capturing = null;
        ui.drag = null;
        pendingBind = null;
        state.save();
    }

    // Automated test support

    /** Framebuffer position of a module row, or null when it is not on screen. */
    public double[] moduleRowCenter(Module module) {
        return ui.centerOf(new CategoryPanel.RowId(module.category.name, module.name));
    }

    /** Framebuffer position of a bottom-bar item, or null when it is not on screen. */
    public double[] navItemCenter(String id) {
        return ui.centerOf("nav:" + id);
    }

    /** Framebuffer position of the search field's clear button, or null while it is hidden. */
    public double[] searchClearCenter() {
        return ui.centerOf("search.clear");
    }

    public String searchQuery() {
        return search;
    }

    public boolean isExpanded(Module module) {
        return EXPANDED.contains(module);
    }
}
