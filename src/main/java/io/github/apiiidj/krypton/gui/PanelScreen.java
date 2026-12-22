package io.github.apiiidj.krypton.gui;

import io.github.apiiidj.krypton.gui.render.FontAtlas;
import io.github.apiiidj.krypton.gui.render.Icons;
import meteordevelopment.meteorclient.gui.GuiThemes;
import meteordevelopment.meteorclient.gui.WidgetScreen;
import meteordevelopment.meteorclient.settings.Setting;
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
 * Shared frame for Krypton's single-card screens (the reskins of Meteor's tab screens):
 * dimmed backdrop, floating Material 3 card with a title bar and close button, an optional
 * fixed top area (search field, action row), and a scrolling body.
 *
 * <p>Subclasses provide the content. Text entry comes in two flavours: {@link #usesSearch()}
 * screens (typing filters settings, like the Baritone screen), and screens with their own
 * fields, which implement {@link #onTextKey}/{@link #onTextChar}.
 */
public abstract class PanelScreen extends WidgetScreen {
    protected final Ui ui = new Ui();
    protected final SettingViews settings = new SettingViews(ui);
    protected final GuiState state = GuiState.get();

    /** Live filter text for {@link #usesSearch()} screens. */
    protected String search = "";

    private double scrollTarget;
    private double scroll;
    private boolean armed;

    protected PanelScreen(Screen parent, String title) {
        super(GuiThemes.get(), title);
        this.parent = parent;
    }

    /** Drawn behind the card, above the dimmed world (the HUD screen draws the HUD elements). */
    protected void drawBackdrop(DrawContext context) {
    }

    /** Opacity of the backdrop dim while in a world. */
    protected double dimAlpha() {
        return 0.38;
    }

    /** Height of the fixed area between the title bar and the scrolling body (search, actions). */
    protected double topHeight() {
        return 0;
    }

    protected void drawTop(double x, double y, double width) {
    }

    protected abstract double contentHeight();

    protected abstract void drawBody(double x, double y, double width);

    /** Panel width in dp; subclasses with short content can narrow themselves. */
    protected double panelWidth() {
        return 560;
    }

    /** True when typing goes to the search filter (settings screens). */
    protected boolean usesSearch() {
        return false;
    }

    /** Handles a key for the screen's own text fields; return true when consumed. */
    protected boolean onTextKey(KeyInput input) {
        return false;
    }

    /** Handles a character for the screen's own text fields; return true when consumed. */
    protected boolean onTextChar(CharInput input) {
        return false;
    }

    protected void onPanelClosed() {
    }

    // Rendering

    @Override
    public void initWidgets() {
    }

    @Override
    protected final void onRenderBefore(DrawContext context, float delta) {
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

        ui.gfx.rect(0, 0, width, height, 0, Scheme.withAlpha(0xFF000000, mc.world != null ? dimAlpha() : 0.52));
        ui.gfx.flush();

        drawBackdrop(context);
        drawCard(width, height);
        drawTooltip(width, height);

        ui.gfx.end();
    }

    private void drawCard(double screenWidth, double screenHeight) {
        double pad = ui.dp(10);
        double panelW = Math.min(ui.dp(panelWidth()), screenWidth - ui.dp(16));
        double headerH = ui.dp(32);
        double gap = ui.dp(8);
        double topH = topHeight();
        double bodyTop = pad + headerH + gap + (topH > 0 ? topH + gap : 0);

        double contentH = contentHeight();
        double panelH = Math.min(bodyTop + contentH + ui.dp(4) + pad, screenHeight - ui.dp(24));
        double bodyH = Math.max(0, panelH - bodyTop - pad);

        double x = (screenWidth - panelW) / 2;
        double y = (screenHeight - panelH) / 2;

        double overflow = Math.max(0, contentH - bodyH);
        scrollTarget = Math.clamp(scrollTarget, 0, overflow);
        scroll = Math.clamp(ui.animate(getClass().getSimpleName() + ".scroll", scrollTarget), 0, overflow);

        // Registered first: inner regions drawn afterwards take priority over the card.
        ui.region(getClass().getSimpleName() + ".card", x, y, panelW, panelH, button -> {
        }, amount -> {
            if (overflow <= 0) return false;
            scrollTarget = Math.clamp(scrollTarget - amount * ui.dp(28) * 1.5, 0, overflow);
            return true;
        }, null);

        ui.gfx.shadow(x, y + ui.dp(3), panelW, panelH, ui.dp(16), ui.dp(12), 0x66000000);
        ui.gfx.rect(x, y, panelW, panelH, ui.dp(16), Scheme.withAlpha(ui.scheme.surfaceContainer(), 0.97));

        drawHeader(x, y, panelW, pad, headerH);

        if (topH > 0) drawTop(x + pad, y + pad + headerH + gap, panelW - pad * 2);

        double bodyY = y + bodyTop;
        ui.pushClip(x, bodyY, panelW, bodyH);
        drawBody(x, bodyY - scroll, panelW);
        ui.popClip();

        if (overflow > 0) {
            double track = bodyH - ui.dp(6);
            double thumb = Math.max(ui.dp(18), track * bodyH / (bodyH + overflow));
            ui.gfx.rect(x + panelW - ui.dp(3.5), bodyY + ui.dp(3) + (track - thumb) * scroll / overflow, ui.dp(2), thumb, ui.dp(1),
                Scheme.withAlpha(ui.scheme.onSurfaceVariant(), 0.45));
        }
    }

    private void drawHeader(double x, double y, double panelW, double pad, double headerH) {
        ui.text(ui.medium(14), title.getString(), x + pad, y + pad + headerH / 2, panelW - pad * 2 - ui.dp(30), ui.scheme.onSurface());

        double closeSize = ui.dp(24);
        double closeX = x + panelW - pad - closeSize;
        double closeY = y + pad + (headerH - closeSize) / 2;
        boolean hoverClose = ui.region(getClass().getSimpleName() + ".close", closeX, closeY, closeSize, closeSize, button -> {
            if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT) close();
        }, null);
        if (hoverClose) ui.gfx.rect(closeX, closeY, closeSize, closeSize, closeSize / 2, Scheme.withAlpha(ui.scheme.onSurface(), 0.1));
        ui.icon(Icons.CLOSE, closeX + closeSize / 2, closeY + closeSize / 2, 15,
            hoverClose ? ui.scheme.onSurface() : ui.scheme.onSurfaceVariant());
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

    protected static List<String> wrap(FontAtlas font, String text, double maxWidth) {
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

    // Building blocks for subclasses

    protected Predicate<Setting<?>> settingFilter() {
        if (search.isBlank()) return setting -> true;

        String query = search.toLowerCase(Locale.ROOT);
        return setting -> setting.name.toLowerCase(Locale.ROOT).contains(query)
            || setting.title.toLowerCase(Locale.ROOT).contains(query);
    }

    /** The pill search field of {@link #usesSearch()} screens; height is {@code dp(26)}. */
    protected void drawSearchField(double x, double y, double width) {
        double height = ui.dp(26);
        ui.gfx.rect(x, y, width, height, height / 2, ui.scheme.surfaceContainerHighest());
        ui.region(getClass().getSimpleName() + ".search", x, y, width, height, button -> {
        }, null);
        ui.icon(Icons.SEARCH, x + ui.dp(13), y + height / 2, 13, ui.scheme.onSurfaceVariant());

        if (search.isEmpty()) {
            ui.text(ui.regular(11.5), I18n.translate("krypton.baritone.search"), x + ui.dp(24), y + height / 2,
                width - ui.dp(30), ui.scheme.onSurfaceVariant());
        } else {
            ui.text(ui.regular(11.5), search + "_", x + ui.dp(24), y + height / 2,
                width - ui.dp(48), ui.scheme.onSurface());

            double clearSize = ui.dp(20);
            double clearX = x + width - ui.dp(4) - clearSize;
            boolean hoverClear = ui.region(getClass().getSimpleName() + ".search.clear", clearX, y + (height - clearSize) / 2, clearSize, clearSize,
                button -> {
                    if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT) search = "";
                }, null);
            ui.icon(Icons.CLOSE, clearX + clearSize / 2, y + height / 2, 12,
                hoverClear ? ui.scheme.onSurface() : ui.scheme.onSurfaceVariant());
        }
    }

    /** A pill text field of height {@code dp(26)}; clicking it runs {@code onPress} (usually: focus). */
    protected void textField(String id, double x, double y, double width, String value, String placeholder, boolean focused, Runnable onPress) {
        double height = ui.dp(26);
        boolean hover = ui.region(id, x, y, width, height, button -> {
            if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT) onPress.run();
        }, null);

        ui.gfx.rect(x, y, width, height, height / 2, ui.scheme.surfaceContainerHighest());
        if (hover) ui.gfx.rect(x, y, width, height, height / 2, Scheme.withAlpha(ui.scheme.onSurface(), 0.06));
        if (focused) ui.gfx.rect(x + ui.dp(3), y + height - ui.dp(1.5), width - ui.dp(6), ui.dp(1.5), 0, ui.scheme.primary());

        String shown = value.isEmpty() ? placeholder : focused ? value + "_" : value;
        ui.text(ui.regular(11.5), shown, x + ui.dp(13), y + height / 2, width - ui.dp(20),
            value.isEmpty() ? ui.scheme.onSurfaceVariant() : ui.scheme.onSurface());
    }

    protected double chipWidth(String label) {
        return ui.medium(10.5).width(label) + ui.dp(20);
    }

    /** A pill button of the given height; {@code filled} uses the primary colour. */
    protected boolean chip(String id, double x, double y, double height, double width, String label, boolean filled, Runnable onPress) {
        boolean hover = ui.region(id, x, y, width, height, button -> {
            if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT) onPress.run();
        }, null);

        ui.gfx.rect(x, y, width, height, height / 2, filled ? ui.scheme.primary() : ui.scheme.surfaceContainerHighest());
        if (hover) {
            ui.gfx.rect(x, y, width, height, height / 2,
                Scheme.withAlpha(filled ? ui.scheme.onPrimary() : ui.scheme.onSurface(), 0.12));
        }

        FontAtlas font = ui.medium(10.5);
        ui.gfx.text(font, label, x + (width - font.width(label)) / 2, y + height / 2,
            filled ? ui.scheme.onPrimary() : ui.scheme.onSurface());
        return hover;
    }

    protected boolean chip(String id, double x, double y, double height, String label, boolean filled, Runnable onPress) {
        return chip(id, x, y, height, chipWidth(label), height, label, filled, onPress);
    }

    protected boolean iconButton(Object id, int icon, double x, double y, double size, int color, String tooltip, Runnable action) {
        boolean hover = ui.region(id, x, y, size, size, button -> {
            if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT) action.run();
        }, tooltip);
        ui.stateLayer(hover, x, y, size, size, size / 2, ui.scheme.onSurface());
        ui.icon(icon, x + size / 2, y + size / 2, 14, color);
        return hover;
    }

    /** Switch track and knob at the given top-left corner; callers register the row's region. */
    protected void switchVisual(Object id, double x, double y, boolean on) {
        double trackW = ui.dp(28);
        double trackH = ui.dp(16);
        double anim = ui.animate(id, on ? 1 : 0);

        ui.gfx.rect(x, y, trackW, trackH, trackH / 2,
            Scheme.mix(ui.scheme.surfaceContainerHighest(), ui.scheme.primary(), anim));
        if (anim < 1) {
            ui.gfx.outline(x, y, trackW, trackH, trackH / 2, ui.dp(1.2),
                Scheme.withAlpha(ui.scheme.outline(), 1 - anim));
        }
        ui.gfx.circle(x + trackH / 2 + (trackW - trackH) * anim, y + trackH / 2, ui.dp(4.2 + 1.8 * anim),
            Scheme.mix(ui.scheme.outline(), ui.scheme.onPrimary(), anim));
    }

    /** A two-click confirmation label: the decision first, {@code confirm} from the second click on. */
    protected String confirmLabel(boolean armed, String labelKey) {
        return I18n.translate(armed ? "krypton.button.confirm" : labelKey);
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
    public final boolean keyPressed(KeyInput input) {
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

        if (usesSearch()) {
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
        }

        if (onTextKey(input)) return true;

        if (armed && ClickGui.isToggleKey(input)) {
            close();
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
    public final boolean charTyped(CharInput input) {
        if (locked || settings.capturing != null) return false;

        String typed = input.asString();
        if (settings.edit != null) {
            settings.type(typed);
            return true;
        }
        if (usesSearch()) {
            if (input.isValidChar() && !(search.isEmpty() && typed.isBlank()) && search.length() < 48) search += typed;
            return true;
        }
        return onTextChar(input);
    }

    @Override
    protected final void onClosed() {
        settings.finishEdit(true);
        settings.capturing = null;
        ui.drag = null;
        state.save();
        onPanelClosed();
    }
}
