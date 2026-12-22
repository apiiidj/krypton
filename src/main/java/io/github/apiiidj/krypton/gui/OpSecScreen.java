package io.github.apiiidj.krypton.gui;

import io.github.apiiidj.krypton.compat.OpSecCompat;
import io.github.apiiidj.krypton.gui.render.FontAtlas;
import io.github.apiiidj.krypton.gui.render.Icons;
import meteordevelopment.meteorclient.gui.GuiThemes;
import meteordevelopment.meteorclient.gui.WidgetScreen;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.input.KeyInput;
import net.minecraft.client.resource.language.I18n;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import static meteordevelopment.meteorclient.MeteorClient.mc;

/**
 * OpSec's protections in the Krypton interface.
 *
 * <p>The toggles Krypton forces on (see {@code OpSecSettingsMixin}) are shown locked: the
 * switch reads on, carries a lock, and ignores clicks, because the getter behind it always
 * answers true regardless of what is stored. Everything else edits the live
 * {@code SpoofSettings} and saves immediately, exactly like OpSec's own screen.
 *
 * <p>The Accounts tab is the one part delegated to OpSec's original screen: account sign-in
 * flows are its own affair, and Krypton's redirect mixin honors {@link #allowOriginal} for
 * exactly that jump.
 */
public final class OpSecScreen extends WidgetScreen {
    private enum Tab { PROTECTION, WHITELIST, MISC }

    private interface Row {
    }

    private record Section(String labelKey) implements Row {
    }

    private record Toggle(String key, String labelKey, String getter, String setter, boolean locked) implements Row {
    }

    private record Choice(String labelKey, String getter, String setter, boolean locked) implements Row {
    }

    private record Action(String labelKey, Runnable run) implements Row {
    }

    private record Note(String translationKey) implements Row {
    }

    private record Id(Object owner, String part) {
    }

    /** Set for the single jump back into OpSec's own screen (Accounts); consumed by the redirect mixin. */
    private static volatile boolean allowOriginal;

    public static boolean consumeAllowOriginal() {
        boolean value = allowOriginal;
        allowOriginal = false;
        return value;
    }

    private final Ui ui = new Ui();
    private final GuiState state = GuiState.get();

    private Tab tab = Tab.PROTECTION;
    private double scrollTarget;
    private double scroll;
    private boolean armed;

    public OpSecScreen(Screen parent) {
        super(GuiThemes.get(), "OpSec");
        this.parent = parent;
    }

    public static void open() {
        mc.setScreen(new OpSecScreen(mc.currentScreen));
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
        double panelW = Math.min(ui.dp(480), screenWidth - ui.dp(16));
        double headerH = ui.dp(32);
        double tabsH = ui.dp(26);
        double gap = ui.dp(8);
        double bodyTop = pad + headerH + gap + tabsH + gap;

        List<Row> rows = rowsFor(tab);
        double contentH = 0;
        for (Row row : rows) contentH += rowHeight(row);

        double panelH = Math.min(bodyTop + contentH + ui.dp(4) + pad, screenHeight - ui.dp(24));
        double bodyH = Math.max(0, panelH - bodyTop - pad);

        double x = (screenWidth - panelW) / 2;
        double y = (screenHeight - panelH) / 2;

        double overflow = Math.max(0, contentH - bodyH);
        scrollTarget = Math.clamp(scrollTarget, 0, overflow);
        scroll = Math.clamp(ui.animate("opsec.scroll", scrollTarget), 0, overflow);

        // Registered first: inner regions drawn afterwards take priority over the card.
        ui.region("opsec.card", x, y, panelW, panelH, button -> {
        }, amount -> {
            if (overflow <= 0) return false;
            scrollTarget = Math.clamp(scrollTarget - amount * ui.dp(28) * 1.5, 0, overflow);
            return true;
        }, null);

        ui.gfx.shadow(x, y + ui.dp(3), panelW, panelH, ui.dp(16), ui.dp(12), 0x66000000);
        ui.gfx.rect(x, y, panelW, panelH, ui.dp(16), Scheme.withAlpha(ui.scheme.surfaceContainer(), 0.97));

        drawHeader(x, y, panelW, pad, headerH);
        drawTabs(x, y + pad + headerH + gap, pad);

        double bodyY = y + bodyTop;
        ui.pushClip(x, bodyY, panelW, bodyH);
        double top = bodyY - scroll;
        for (Row row : rows) {
            double height = rowHeight(row);
            if (top + height >= bodyY && top <= bodyY + bodyH) drawRow(row, x + pad, top, panelW - pad * 2);
            top += height;
        }
        ui.popClip();

        if (overflow > 0) {
            double track = bodyH - ui.dp(6);
            double thumb = Math.max(ui.dp(18), track * bodyH / (bodyH + overflow));
            ui.gfx.rect(x + panelW - ui.dp(3.5), bodyY + ui.dp(3) + (track - thumb) * scroll / overflow, ui.dp(2), thumb, ui.dp(1),
                Scheme.withAlpha(ui.scheme.onSurfaceVariant(), 0.45));
        }
    }

    private void drawHeader(double x, double y, double panelW, double pad, double headerH) {
        double centerY = y + pad + headerH / 2;
        ui.icon(Icons.SHIELD, x + pad + ui.dp(8), centerY, 16, ui.scheme.primary());
        ui.text(ui.medium(14), "OpSec", x + pad + ui.dp(20), centerY, panelW - pad * 2 - ui.dp(120), ui.scheme.onSurface());

        // Accounts stay OpSec's own screen; the redirect mixin lets this one jump through.
        FontAtlas font = ui.medium(10.5);
        String accounts = OpSecCompat.label("opsec.tab.accounts");
        double chipW = font.width(accounts) + ui.dp(18);
        double chipH = ui.dp(24);
        double chipX = x + panelW - pad - ui.dp(28) - chipW;
        double chipY = y + pad + (headerH - chipH) / 2;
        boolean hoverAccounts = ui.region("opsec.accounts", chipX, chipY, chipW, chipH, button -> {
            if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
                allowOriginal = true;
                mc.setScreen(OpSecCompat.createConfigScreen(this, 3));
            }
        }, null);
        ui.gfx.rect(chipX, chipY, chipW, chipH, chipH / 2, ui.scheme.secondaryContainer());
        if (hoverAccounts) ui.gfx.rect(chipX, chipY, chipW, chipH, chipH / 2, Scheme.withAlpha(ui.scheme.onSecondaryContainer(), 0.12));
        ui.gfx.text(font, accounts, chipX + (chipW - font.width(accounts)) / 2, chipY + chipH / 2, ui.scheme.onSecondaryContainer());

        double closeSize = ui.dp(24);
        double closeX = x + panelW - pad - closeSize;
        double closeY = y + pad + (headerH - closeSize) / 2;
        boolean hoverClose = ui.region("opsec.close", closeX, closeY, closeSize, closeSize, button -> {
            if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT) close();
        }, null);
        if (hoverClose) ui.gfx.rect(closeX, closeY, closeSize, closeSize, closeSize / 2, Scheme.withAlpha(ui.scheme.onSurface(), 0.1));
        ui.icon(Icons.CLOSE, closeX + closeSize / 2, closeY + closeSize / 2, 15,
            hoverClose ? ui.scheme.onSurface() : ui.scheme.onSurfaceVariant());
    }

    private void drawTabs(double x, double y, double pad) {
        FontAtlas font = ui.medium(11);
        double chipX = x + pad;
        double chipH = ui.dp(26);

        for (Tab candidate : Tab.values()) {
            String label = OpSecCompat.label("opsec.tab." + candidate.name().toLowerCase(Locale.ROOT));
            double chipW = font.width(label) + ui.dp(22);
            boolean selected = tab == candidate;

            boolean hover = ui.region(new Id("tab", candidate.name()), chipX, y, chipW, chipH, button -> {
                if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
                    tab = candidate;
                    scrollTarget = 0;
                }
            }, null);

            if (selected) {
                ui.gfx.rect(chipX, y, chipW, chipH, chipH / 2, ui.scheme.primary());
            } else if (hover) {
                ui.gfx.rect(chipX, y, chipW, chipH, chipH / 2, Scheme.withAlpha(ui.scheme.onSurface(), 0.08));
            }
            ui.gfx.text(font, label, chipX + (chipW - font.width(label)) / 2, y + chipH / 2,
                selected ? ui.scheme.onPrimary() : ui.scheme.onSurfaceVariant());

            chipX += chipW + ui.dp(6);
        }
    }

    // Rows

    private void drawRow(Row row, double x, double y, double width) {
        if (row instanceof Section section) {
            ui.text(ui.medium(10), OpSecCompat.label(section.labelKey()).toUpperCase(Locale.ROOT), x, y + ui.dp(17), width, ui.scheme.primary());
        } else if (row instanceof Toggle toggle) {
            drawToggle(toggle, x, y, width);
        } else if (row instanceof Choice choice) {
            drawChoice(choice, x, y, width);
        } else if (row instanceof Action action) {
            boolean hover = ui.region(new Id("action", action.labelKey()), x, y + ui.dp(2), width, ui.dp(24), button -> {
                if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT) action.run().run();
            }, null);
            ui.gfx.outline(x, y + ui.dp(2), width, ui.dp(24), ui.dp(12), ui.dp(1), ui.scheme.outlineVariant());
            ui.stateLayer(hover, x, y + ui.dp(2), width, ui.dp(24), ui.dp(12), ui.scheme.onSurface());
            FontAtlas font = ui.medium(11);
            ui.gfx.text(font, OpSecCompat.label(action.labelKey()), x + (width - font.width(OpSecCompat.label(action.labelKey()))) / 2, y + ui.dp(14), ui.scheme.onSurface());
        } else if (row instanceof Note note) {
            FontAtlas font = ui.regular(10.5);
            double lineY = y + ui.dp(8);
            for (String line : wrap(font, I18n.translate(note.translationKey()), width - ui.dp(8))) {
                ui.gfx.text(font, line, x, lineY, ui.scheme.onSurfaceVariant());
                lineY += ui.dp(13);
            }
        }
    }

    private void drawToggle(Toggle toggle, double x, double y, double width) {
        Object settings = OpSecCompat.settings();
        boolean on = OpSecCompat.bool(settings, toggle.getter());

        double trackW = ui.dp(28);
        double trackH = ui.dp(16);
        double trackX = x + width - trackW;
        double trackY = y + ui.dp(3.5);
        double anim = ui.animate(new Id(toggle.key(), "switch"), on ? 1 : 0);
        String tooltip = toggle.locked() ? I18n.translate("krypton.opsec.locked") : null;

        boolean hover = ui.region(new Id(toggle.key(), "toggle"), x, y, width, ui.dp(23), button -> {
            if (toggle.locked() || button != GLFW.GLFW_MOUSE_BUTTON_LEFT) return;
            OpSecCompat.setBool(OpSecCompat.settings(), toggle.setter(), !on);
            OpSecCompat.save();
        }, tooltip);

        double labelW = width - trackW - ui.dp(6) - (toggle.locked() ? ui.dp(16) : 0);
        ui.text(ui.regular(11.5), OpSecCompat.label(toggle.labelKey()), x, y + ui.dp(11.5), labelW,
            toggle.locked() ? ui.scheme.onSurfaceVariant() : ui.scheme.onSurface());

        if (toggle.locked()) {
            ui.icon(Icons.LOCK, trackX - ui.dp(10), y + ui.dp(11.5), 12, ui.scheme.onSurfaceVariant());
        }

        ui.gfx.rect(trackX, trackY, trackW, trackH, trackH / 2,
            Scheme.mix(ui.scheme.surfaceContainerHighest(), ui.scheme.primary(), anim));
        if (anim < 1) {
            ui.gfx.outline(trackX, trackY, trackW, trackH, trackH / 2, ui.dp(1.2),
                Scheme.withAlpha(ui.scheme.outline(), 1 - anim));
        }

        double knobX = trackX + trackH / 2 + (trackW - trackH) * anim;
        double knobY = trackY + trackH / 2;
        if (hover && !toggle.locked()) ui.gfx.circle(knobX, knobY, ui.dp(10), Scheme.withAlpha(ui.scheme.onSurface(), 0.12));
        ui.gfx.circle(knobX, knobY, ui.dp(4.2 + 1.8 * anim), Scheme.mix(ui.scheme.outline(), ui.scheme.onPrimary(), anim));
    }

    private void drawChoice(Choice choice, double x, double y, double width) {
        Enum<?> current = OpSecCompat.enumValue(OpSecCompat.settings(), choice.getter());
        String label = current == null ? "" : enumLabel(current);

        FontAtlas font = ui.medium(10.5);
        double chipW = font.width(label) + ui.dp(18);
        if (choice.locked()) chipW += ui.dp(16);
        double chipX = x + width - chipW;
        String tooltip = choice.locked() ? I18n.translate("krypton.opsec.locked") : null;

        boolean hover = ui.region(new Id(choice.labelKey(), "choice"), x, y, width, ui.dp(23), button -> {
            if (choice.locked() || current == null) return;
            if (button != GLFW.GLFW_MOUSE_BUTTON_LEFT && button != GLFW.GLFW_MOUSE_BUTTON_RIGHT) return;

            Enum<?>[] constants = current.getDeclaringClass().getEnumConstants();
            int index = current.ordinal() + (button == GLFW.GLFW_MOUSE_BUTTON_LEFT ? 1 : constants.length - 1);
            OpSecCompat.setEnum(OpSecCompat.settings(), choice.setter(), constants[Math.floorMod(index, constants.length)]);
            OpSecCompat.save();
        }, tooltip);

        ui.text(ui.regular(11.5), OpSecCompat.label(choice.labelKey()), x, y + ui.dp(11.5),
            width - chipW - ui.dp(6), choice.locked() ? ui.scheme.onSurfaceVariant() : ui.scheme.onSurface());

        ui.gfx.rect(chipX, y + ui.dp(2.5), chipW, ui.dp(18), ui.dp(9),
            choice.locked() ? ui.scheme.surfaceContainerHighest() : ui.scheme.secondaryContainer());
        if (hover && !choice.locked()) {
            ui.gfx.rect(chipX, y + ui.dp(2.5), chipW, ui.dp(18), ui.dp(9), Scheme.withAlpha(ui.scheme.onSecondaryContainer(), 0.12));
        }

        double textX = chipX + ui.dp(9);
        if (choice.locked()) {
            ui.icon(Icons.LOCK, chipX + ui.dp(8), y + ui.dp(11.5), 11, ui.scheme.onSurfaceVariant());
            textX += ui.dp(13);
        }
        ui.gfx.text(font, label, textX, y + ui.dp(11.5),
            choice.locked() ? ui.scheme.onSurfaceVariant() : ui.scheme.onSecondaryContainer());
    }

    private double rowHeight(Row row) {
        if (row instanceof Section) return ui.dp(26);
        if (row instanceof Toggle || row instanceof Choice) return ui.dp(23);
        if (row instanceof Action) return ui.dp(28);
        if (row instanceof Note note) return wrap(ui.regular(10.5), I18n.translate(note.translationKey()), ui.dp(440)).size() * ui.dp(13) + ui.dp(10);
        return ui.dp(23);
    }

    private List<Row> rowsFor(Tab tab) {
        List<Row> rows = new ArrayList<>();

        if (OpSecCompat.settings() == null) {
            rows.add(new Note("krypton.opsec.unavailable"));
            return rows;
        }

        switch (tab) {
            case PROTECTION -> {
                rows.add(new Section("opsec.section.clientBrand"));
                rows.add(new Toggle("spoofAsVanilla", "opsec.option.spoofAsVanilla", "isSpoofAsVanilla", "setSpoofAsVanilla", true));

                rows.add(new Section("opsec.section.resourcePack"));
                rows.add(new Toggle("isolatePackCache", "opsec.option.isolatePackCache", "isIsolatePackCache", "setIsolatePackCache", true));
                rows.add(new Toggle("blockLocalPackUrls", "opsec.option.blockLocalPackUrls", "isBlockLocalPackUrls", "setBlockLocalPackUrls", true));
                rows.add(new Choice("opsec.option.packStripMode", "getPackStripMode", "setPackStripMode", false));
                rows.add(new Toggle("stripModShaders", "opsec.option.stripModShaders", "isStripModShaders", "setStripModShaders", true));
                rows.add(new Action("opsec.option.clearCache", OpSecCompat::clearCache));

                rows.add(new Section("opsec.section.keyResolution"));
                rows.add(new Toggle("translationProtection", "opsec.option.keyResolutionSpoofing", "isTranslationProtectionEnabled", "setTranslationProtection", true));
                rows.add(new Toggle("fakeDefaultKeybinds", "opsec.option.fakeDefaultKeybinds", "isFakeDefaultKeybinds", "setFakeDefaultKeybinds", true));
                rows.add(new Toggle("meteorFix", "opsec.option.meteorFix", "isMeteorFix", "setMeteorFix", true));

                rows.add(new Section("opsec.section.privacy"));
                rows.add(new Choice("opsec.option.chatSigning", "getSigningMode", "setSigningMode", false));
                rows.add(new Toggle("disableTelemetry", "opsec.option.disableTelemetry", "isDisableTelemetry", "setDisableTelemetry", true));
            }
            case WHITELIST -> {
                rows.add(new Section("opsec.section.modWhitelist"));
                rows.add(new Choice("opsec.option.whitelistMode", "getWhitelistMode", "setWhitelistMode", true));
                rows.add(new Note("krypton.opsec.whitelist_note"));
            }
            case MISC -> {
                rows.add(new Section("opsec.section.alerts"));
                rows.add(new Toggle("showAlerts", "opsec.option.showAlerts", "isShowAlerts", "setShowAlerts", false));
                rows.add(new Toggle("showToasts", "opsec.option.showToasts", "isShowToasts", "setShowToasts", false));
                rows.add(new Toggle("logDetections", "opsec.option.logDetections", "isLogDetections", "setLogDetections", false));

                rows.add(new Section("opsec.section.debug"));
                rows.add(new Toggle("debugAlerts", "opsec.option.debugAlerts", "isDebugAlerts", "setDebugAlerts", false));
                rows.add(new Toggle("debugCommand", "opsec.option.debugCommand", "isDebugCommand", "setDebugCommand", false));
            }
        }

        return rows;
    }

    private static String enumLabel(Enum<?> value) {
        return switch (value.getDeclaringClass().getSimpleName() + "." + value.name()) {
            case "SigningMode.SIGN" -> "ON";
            case "SigningMode.OFF" -> "OFF";
            case "WhitelistMode.OFF" -> OpSecCompat.label("opsec.whitelist.mode.blockAll");
            case "WhitelistMode.AUTO" -> OpSecCompat.label("opsec.whitelist.mode.auto");
            case "WhitelistMode.CUSTOM" -> OpSecCompat.label("opsec.whitelist.mode.custom");
            case "StripMode.MANUAL" -> OpSecCompat.label("opsec.packstrip.mode.manual");
            case "StripMode.ASK" -> OpSecCompat.label("opsec.packstrip.mode.ask");
            case "StripMode.ALWAYS_ON" -> OpSecCompat.label("opsec.packstrip.mode.alwaysOn");
            default -> value.name();
        };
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

        Ui.Region region = ui.regionAt(ui.mouseX, ui.mouseY);
        if (region != null && region.press() != null) region.press().press(click.button());

        return true;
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

        if (armed && ClickGui.isToggleKey(input)) {
            close();
            return true;
        }
        if (input.key() == GLFW.GLFW_KEY_ESCAPE) close();

        return true;
    }

    @Override
    protected void onClosed() {
        state.save();
    }
}
