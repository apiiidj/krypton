package io.github.apiiidj.krypton.gui;

import io.github.apiiidj.krypton.gui.render.FontAtlas;
import io.github.apiiidj.krypton.gui.render.Icons;
import meteordevelopment.meteorclient.gui.GuiThemes;
import meteordevelopment.meteorclient.gui.WidgetScreen;
import meteordevelopment.meteorclient.pathing.PathManagers;
import meteordevelopment.meteorclient.settings.Setting;
import meteordevelopment.meteorclient.settings.Settings;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.input.CharInput;
import net.minecraft.client.input.KeyInput;
import net.minecraft.client.resource.language.I18n;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Predicate;

import static meteordevelopment.meteorclient.MeteorClient.mc;

/**
 * Baritone's settings in the Krypton interface, instead of Meteor's tab screen.
 *
 * <p>Meteor already wraps every Baritone setting into a {@link Settings} block
 * ({@code PathManagers.get().getSettings()}); this screen simply draws those with
 * {@link SettingViews} in a single scrolling card.
 */
public final class BaritoneScreen extends WidgetScreen {
    private final Ui ui = new Ui();
    private final SettingViews settings = new SettingViews(ui);
    private final GuiState state = GuiState.get();
    private final Settings baritone;

    private String search = "";
    private double scrollTarget;
    private double scroll;
    private boolean armed;

    public BaritoneScreen(Screen parent) {
        super(GuiThemes.get(), "Baritone");
        this.parent = parent;

        Settings found = null;
        try {
            // Sync Meteor's wrappers with Baritone's current values, like Meteor's own screen does.
            PathManagers.get().getSettings().get().onActivated();
            found = PathManagers.get().getSettings().get();
        } catch (Throwable ignored) {
        }
        baritone = found;
    }

    public static void open() {
        mc.setScreen(new BaritoneScreen(mc.currentScreen));
    }

    @Override
    public void initWidgets() {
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

        drawCard(width, height);
        drawTooltip(width, height);

        ui.gfx.end();
    }

    private void drawCard(double screenWidth, double screenHeight) {
        double pad = ui.dp(10);
        double panelW = Math.min(ui.dp(560), screenWidth - ui.dp(16));
        double headerH = ui.dp(32);
        double searchH = ui.dp(26);
        double gap = ui.dp(8);
        double bodyTop = pad + headerH + gap + searchH + gap;

        double contentH = baritone == null ? ui.dp(30) : settings.height(baritone, filter());
        double panelH = Math.min(bodyTop + contentH + pad, screenHeight - ui.dp(24));
        double bodyH = Math.max(0, panelH - bodyTop - pad);

        double x = (screenWidth - panelW) / 2;
        double y = (screenHeight - panelH) / 2;

        double overflow = Math.max(0, contentH - bodyH);
        scrollTarget = Math.clamp(scrollTarget, 0, overflow);
        scroll = Math.clamp(ui.animate("baritone.scroll", scrollTarget), 0, overflow);

        // Registered first: inner regions drawn afterwards take priority over the card.
        ui.region("baritone.card", x, y, panelW, panelH, button -> {
        }, amount -> {
            if (overflow <= 0) return false;
            scrollTarget = Math.clamp(scrollTarget - amount * ui.dp(28) * 1.5, 0, overflow);
            return true;
        }, null);

        ui.gfx.shadow(x, y + ui.dp(3), panelW, panelH, ui.dp(16), ui.dp(12), 0x66000000);
        ui.gfx.rect(x, y, panelW, panelH, ui.dp(16), Scheme.withAlpha(ui.scheme.surfaceContainer(), 0.97));

        // Header
        ui.text(ui.medium(14), "Baritone", x + pad, y + pad + headerH / 2, panelW - pad * 2 - ui.dp(30), ui.scheme.onSurface());
        double closeSize = ui.dp(24);
        double closeX = x + panelW - pad - closeSize;
        double closeY = y + pad + (headerH - closeSize) / 2;
        boolean hoverClose = ui.region("baritone.close", closeX, closeY, closeSize, closeSize,
            button -> {
                if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT) close();
            }, null);
        if (hoverClose) ui.gfx.rect(closeX, closeY, closeSize, closeSize, closeSize / 2, Scheme.withAlpha(ui.scheme.onSurface(), 0.1));
        ui.icon(Icons.CLOSE, closeX + closeSize / 2, closeY + closeSize / 2, 15,
            hoverClose ? ui.scheme.onSurface() : ui.scheme.onSurfaceVariant());

        // Search field
        double searchY = y + pad + headerH + gap;
        double searchX = x + pad;
        double searchW = panelW - pad * 2;
        ui.gfx.rect(searchX, searchY, searchW, searchH, searchH / 2, ui.scheme.surfaceContainerHighest());
        ui.region("baritone.search", searchX, searchY, searchW, searchH, button -> {
        }, null);
        ui.icon(Icons.SEARCH, searchX + ui.dp(13), searchY + searchH / 2, 13, ui.scheme.onSurfaceVariant());
        if (search.isEmpty()) {
            ui.text(ui.regular(11.5), I18n.translate("krypton.baritone.search"), searchX + ui.dp(24), searchY + searchH / 2,
                searchW - ui.dp(30), ui.scheme.onSurfaceVariant());
        } else {
            ui.text(ui.regular(11.5), search + "_", searchX + ui.dp(24), searchY + searchH / 2,
                searchW - ui.dp(48), ui.scheme.onSurface());
            double clearSize = ui.dp(20);
            double clearX = searchX + searchW - ui.dp(4) - clearSize;
            boolean hoverClear = ui.region("baritone.search.clear", clearX, searchY + (searchH - clearSize) / 2, clearSize, clearSize,
                button -> {
                    if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT) search = "";
                }, null);
            ui.icon(Icons.CLOSE, clearX + clearSize / 2, searchY + searchH / 2, 12,
                hoverClear ? ui.scheme.onSurface() : ui.scheme.onSurfaceVariant());
        }

        // Body
        double bodyY = y + bodyTop;
        ui.pushClip(x, bodyY, panelW, bodyH);
        if (baritone == null) {
            ui.text(ui.regular(11.5), I18n.translate("krypton.baritone.unavailable"), x + pad, bodyY + ui.dp(12),
                panelW - pad * 2, ui.scheme.onSurfaceVariant());
        } else {
            settings.drawGroups(baritone, filter(), x, bodyY - scroll, panelW);
        }
        ui.popClip();

        if (overflow > 0) {
            double track = bodyH - ui.dp(6);
            double thumb = Math.max(ui.dp(18), track * bodyH / (bodyH + overflow));
            ui.gfx.rect(x + panelW - ui.dp(3.5), bodyY + ui.dp(3) + (track - thumb) * scroll / overflow, ui.dp(2), thumb, ui.dp(1),
                Scheme.withAlpha(ui.scheme.onSurfaceVariant(), 0.45));
        }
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

    private Predicate<Setting<?>> filter() {
        if (search.isBlank()) return setting -> true;

        String query = search.toLowerCase(Locale.ROOT);
        return setting -> setting.name.toLowerCase(Locale.ROOT).contains(query)
            || setting.title.toLowerCase(Locale.ROOT).contains(query);
    }

    // Input. Positions come from the cursor itself, which is in window coordinates.

    private double mouseX() {
        return mc.mouse.getX() * mc.getWindow().getFramebufferWidth() / Math.max(1, mc.getWindow().getWidth());
    }

    private double mouseY() {
        return mc.mouse.getY() * mc.getWindow().getFramebufferHeight() / Math.max(1, mc.getWindow().getHeight());
    }

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        if (locked) return false;

        ui.mouseX = mouseX();
        ui.mouseY = mouseY();
        int button = click.button();

        if (settings.captureButton(button)) return true;
        settings.capturing = null;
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

        if (armed && ClickGui.isToggleKey(input)) {
            close();
            return true;
        }

        if (key == GLFW.GLFW_KEY_ESCAPE && !search.isEmpty()) {
            search = "";
            return true;
        }
        if (key == GLFW.GLFW_KEY_BACKSPACE && !search.isEmpty()) {
            search = input.hasCtrlOrCmd() ? "" : search.substring(0, search.length() - 1);
            scrollTarget = 0;
            return true;
        }
        if (input.isPaste()) {
            search += mc.keyboard.getClipboard().replaceAll("[\\r\\n]", " ");
            scrollTarget = 0;
            return true;
        }

        if (key == GLFW.GLFW_KEY_ESCAPE) close();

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
        if (input.key() == GLFW.GLFW_KEY_BACKSPACE) keyPressed(input);
    }

    @Override
    public boolean charTyped(CharInput input) {
        if (locked || settings.capturing != null) return false;

        String typed = input.asString();
        if (settings.edit != null) settings.type(typed);
        else if (input.isValidChar() && !(search.isEmpty() && typed.isBlank()) && search.length() < 48) {
            search += typed;
            scrollTarget = 0;
        }

        return true;
    }

    @Override
    protected void onClosed() {
        settings.finishEdit(true);
        settings.capturing = null;
        ui.drag = null;
        state.save();

        try {
            PathManagers.get().getSettings().save();
        } catch (Throwable ignored) {
        }
    }
}
