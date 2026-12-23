package io.github.apiiidj.krypton.gui;

import baritone.api.BaritoneAPI;
import baritone.api.IBaritone;
import baritone.api.pathing.goals.GoalBlock;
import baritone.api.utils.BlockOptionalMetaLookup;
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
import net.minecraft.entity.player.PlayerEntity;
import org.lwjgl.glfw.GLFW;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Predicate;

import static meteordevelopment.meteorclient.MeteorClient.mc;

/**
 * Baritone in the Krypton interface: a programmable control panel on top
 * (mine, go to, farm, follow, explore, autobuild from a schematic file, stop,
 * with a live status line) and Meteor's Baritone settings below, drawn with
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

    // Control panel state
    private String focusField;
    private String mineBlocks = "diamond_ore";
    private String mineQty = "0";
    private String gotoText = "";
    private String buildFile = "";
    private String flash;
    private boolean flashError;
    private long flashUntil;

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
        double controlsH = ui.dp(172);
        double bodyTop = pad + headerH + gap + searchH + gap + controlsH + gap;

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

        // Control panel (fixed between the search field and the settings)
        drawControls(x, y + pad + headerH + gap + searchH + gap, panelW);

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

    // Control panel

    private void drawControls(double x, double y, double panelW) {
        double pad = ui.dp(10);
        double contentX = x + pad;
        double contentW = panelW - pad * 2;

        double labelY = y + ui.dp(8);
        ui.text(ui.medium(12), I18n.translate("krypton.baritone.control"), contentX, labelY, ui.dp(120), ui.scheme.onSurface());
        drawStatus(contentX, labelY, contentW);

        double fieldH = ui.dp(24);
        double labelW = ui.dp(44);

        double mineY = y + ui.dp(22);
        ui.text(ui.regular(11), I18n.translate("krypton.baritone.mine"), contentX, mineY + fieldH / 2, labelW, ui.scheme.onSurfaceVariant());
        double qtyW = ui.dp(52);
        drawField("mineBlocks", mineBlocks, I18n.translate("krypton.baritone.mine_ph"),
            contentX + labelW, mineY, contentW - labelW - qtyW - ui.dp(6), fieldH);
        drawField("mineQty", mineQty, "0", contentX + contentW - qtyW, mineY, qtyW, fieldH);

        double gotoY = mineY + ui.dp(30);
        ui.text(ui.regular(11), I18n.translate("krypton.baritone.goto"), contentX, gotoY + fieldH / 2, labelW, ui.scheme.onSurfaceVariant());
        drawField("goto", gotoText, I18n.translate("krypton.baritone.goto_ph"),
            contentX + labelW, gotoY, contentW - labelW, fieldH);

        double buildY = gotoY + ui.dp(30);
        ui.text(ui.regular(11), I18n.translate("krypton.baritone.build"), contentX, buildY + fieldH / 2, labelW, ui.scheme.onSurfaceVariant());
        drawField("buildFile", buildFile, I18n.translate("krypton.baritone.build_ph"),
            contentX + labelW, buildY, contentW - labelW, fieldH);

        double btnH = ui.dp(26);
        double btnGap = ui.dp(6);
        double btn1Y = buildY + ui.dp(32);
        double btn2Y = btn1Y + btnH + btnGap;
        double colW = (contentW - btnGap * 3) / 4;

        actionButton("act.mine", I18n.translate("krypton.baritone.mine"), contentX, btn1Y, colW, btnH, false, this::actionMine);
        actionButton("act.goto", I18n.translate("krypton.baritone.goto"), contentX + (colW + btnGap), btn1Y, colW, btnH, false, this::actionGoto);
        actionButton("act.farm", I18n.translate("krypton.baritone.farm"), contentX + (colW + btnGap) * 2, btn1Y, colW, btnH, false, this::actionFarm);
        actionButton("act.follow", I18n.translate("krypton.baritone.follow"), contentX + (colW + btnGap) * 3, btn1Y, colW, btnH, false, this::actionFollow);
        actionButton("act.explore", I18n.translate("krypton.baritone.explore"), contentX, btn2Y, colW, btnH, false, this::actionExplore);
        actionButton("act.build", I18n.translate("krypton.baritone.build"), contentX + (colW + btnGap), btn2Y, colW, btnH, false, this::actionBuild);
        actionButton("act.stop", I18n.translate("krypton.baritone.stop"), contentX + (colW + btnGap) * 2, btn2Y, colW * 2 + btnGap, btnH, true, this::actionStop);
    }

    private void drawField(String id, String value, String placeholder, double x, double y, double w, double h) {
        boolean focused = id.equals(focusField);
        boolean hovered = ui.region("baritone.field." + id, x, y, w, h, button -> {
            if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT) focusField = id;
        }, null);

        ui.gfx.rect(x, y, w, h, ui.dp(7), ui.scheme.surfaceContainerHighest());
        if (focused) {
            ui.gfx.outline(x, y, w, h, ui.dp(7), Math.max(1, ui.dp(1.2)), ui.scheme.primary());
        } else if (hovered) {
            ui.gfx.outline(x, y, w, h, ui.dp(7), Math.max(1, ui.dp(1)), Scheme.withAlpha(ui.scheme.outlineVariant(), 0.7));
        }

        String shown = value.isEmpty() ? placeholder : value + (focused ? "_" : "");
        int color = value.isEmpty() ? ui.scheme.onSurfaceVariant() : ui.scheme.onSurface();
        ui.text(ui.regular(11), shown, x + ui.dp(8), y + h / 2, w - ui.dp(12), color);
    }

    private void actionButton(String id, String label, double x, double y, double w, double h, boolean danger, Runnable action) {
        boolean hovered = ui.region("baritone." + id, x, y, w, h, button -> {
            if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT) action.run();
        }, null);

        int fill = danger
            ? Scheme.withAlpha(ui.scheme.error(), hovered ? 0.32 : 0.18)
            : hovered ? ui.scheme.primaryContainer() : ui.scheme.surfaceContainerHighest();
        int color = danger ? ui.scheme.error() : hovered ? ui.scheme.onPrimaryContainer() : ui.scheme.onSurface();

        ui.gfx.rect(x, y, w, h, h / 2, fill);
        FontAtlas font = ui.medium(11);
        ui.text(font, label, x + (w - font.width(label)) / 2, y + h / 2, w, color);
    }

    private void drawStatus(double contentX, double centerY, double contentW) {
        String text;
        int color;
        if (flash != null && System.currentTimeMillis() < flashUntil) {
            text = flash;
            color = flashError ? ui.scheme.error() : ui.scheme.primary();
        } else {
            text = statusText();
            color = ui.scheme.onSurfaceVariant();
        }

        FontAtlas font = ui.regular(11);
        text = Ui.fit(font, text, Math.max(ui.dp(60), contentW - ui.dp(120)));
        double textWidth = font.width(text);
        double textX = contentX + contentW - textWidth;
        ui.gfx.circle(textX - ui.dp(8), centerY, ui.dp(2.5), color);
        ui.text(font, text, textX, centerY, textWidth + ui.dp(2), color);
    }

    private String statusText() {
        IBaritone baritoneApi = baritoneApi();
        if (baritoneApi == null) return I18n.translate("krypton.baritone.idle");

        List<String> active = new ArrayList<>();
        try {
            if (baritoneApi.getMineProcess().isActive()) active.add(I18n.translate("krypton.baritone.mine"));
            if (baritoneApi.getBuilderProcess().isActive()) active.add(I18n.translate("krypton.baritone.build"));
            if (baritoneApi.getFarmProcess().isActive()) active.add(I18n.translate("krypton.baritone.farm"));
            if (baritoneApi.getFollowProcess().isActive()) active.add(I18n.translate("krypton.baritone.follow"));
            if (baritoneApi.getExploreProcess().isActive()) active.add(I18n.translate("krypton.baritone.explore"));
            if (baritoneApi.getCustomGoalProcess().isActive()) active.add(I18n.translate("krypton.baritone.goto"));
            if (baritoneApi.getGetToBlockProcess().isActive()) active.add(I18n.translate("krypton.baritone.goto"));
            if (baritoneApi.getElytraProcess().isActive()) active.add(I18n.translate("krypton.baritone.elytra"));
        } catch (Throwable ignored) {
        }

        if (active.isEmpty()) return I18n.translate("krypton.baritone.idle");

        StringBuilder status = new StringBuilder(String.join(" • ", active));
        try {
            Object goal = baritoneApi.getPathingBehavior().getGoal();
            if (goal != null) status.append(" → ").append(goal);
        } catch (Throwable ignored) {
        }
        return status.toString();
    }

    // Actions

    private IBaritone baritoneApi() {
        try {
            return BaritoneAPI.getProvider().getPrimaryBaritone();
        } catch (Throwable ignored) {
            return null;
        }
    }

    private boolean requireWorld(IBaritone api) {
        if (api == null || mc.player == null || mc.world == null) {
            setFlash(I18n.translate("krypton.baritone.no_world"), true);
            return false;
        }
        return true;
    }

    private void setFlash(String text, boolean error) {
        flash = text;
        flashError = error;
        flashUntil = System.currentTimeMillis() + 4000;
    }

    private void actionMine() {
        IBaritone api = baritoneApi();
        if (!requireWorld(api)) return;
        try {
            List<String> names = new ArrayList<>();
            for (String part : mineBlocks.split("[,\\s]+")) {
                if (!part.isBlank()) names.add(part.trim());
            }
            if (names.isEmpty()) {
                setFlash(I18n.translate("krypton.baritone.mine_empty"), true);
                return;
            }
            int quantity = 0;
            try {
                quantity = Math.max(0, Integer.parseInt(mineQty.trim()));
            } catch (NumberFormatException ignored) {
            }
            api.getMineProcess().mineByName(quantity, names.toArray(new String[0]));
            setFlash(String.format(I18n.translate("krypton.baritone.mining"), String.join(", ", names)), false);
        } catch (Throwable throwable) {
            setFlash(String.valueOf(throwable.getMessage()), true);
        }
    }

    private void actionGoto() {
        IBaritone api = baritoneApi();
        if (!requireWorld(api)) return;
        try {
            String text = gotoText.trim();
            if (text.isEmpty()) {
                setFlash(I18n.translate("krypton.baritone.goto_ph"), true);
                return;
            }
            String[] parts = text.split("\\s+");
            boolean coords = false;
            int xCoord = 0, yCoord = 0, zCoord = 0;
            if (parts.length == 3) {
                try {
                    xCoord = Integer.parseInt(parts[0]);
                    yCoord = Integer.parseInt(parts[1]);
                    zCoord = Integer.parseInt(parts[2]);
                    coords = true;
                } catch (NumberFormatException ignored) {
                }
            }
            if (coords) {
                api.getCustomGoalProcess().setGoalAndPath(new GoalBlock(xCoord, yCoord, zCoord));
            } else {
                api.getGetToBlockProcess().getToBlock(new BlockOptionalMetaLookup(text));
            }
            setFlash(String.format(I18n.translate("krypton.baritone.going"), text), false);
        } catch (Throwable throwable) {
            setFlash(String.valueOf(throwable.getMessage()), true);
        }
    }

    private void actionFarm() {
        IBaritone api = baritoneApi();
        if (!requireWorld(api)) return;
        try {
            api.getFarmProcess().farm();
            setFlash(String.format(I18n.translate("krypton.baritone.started"), I18n.translate("krypton.baritone.farm")), false);
        } catch (Throwable throwable) {
            setFlash(String.valueOf(throwable.getMessage()), true);
        }
    }

    private void actionFollow() {
        IBaritone api = baritoneApi();
        if (!requireWorld(api)) return;
        try {
            api.getFollowProcess().follow(entity -> entity instanceof PlayerEntity player && player != mc.player);
            setFlash(String.format(I18n.translate("krypton.baritone.started"), I18n.translate("krypton.baritone.follow")), false);
        } catch (Throwable throwable) {
            setFlash(String.valueOf(throwable.getMessage()), true);
        }
    }

    private void actionExplore() {
        IBaritone api = baritoneApi();
        if (!requireWorld(api)) return;
        try {
            api.getExploreProcess().explore(mc.player.getBlockX(), mc.player.getBlockZ());
            setFlash(String.format(I18n.translate("krypton.baritone.started"), I18n.translate("krypton.baritone.explore")), false);
        } catch (Throwable throwable) {
            setFlash(String.valueOf(throwable.getMessage()), true);
        }
    }

    private void actionBuild() {
        IBaritone api = baritoneApi();
        if (!requireWorld(api)) return;
        try {
            File file = new File(buildFile.trim());
            if (buildFile.isBlank() || !file.isFile()) {
                setFlash(I18n.translate("krypton.baritone.bad_file"), true);
                return;
            }
            boolean started = api.getBuilderProcess().build(file.getName(), file, mc.player.getBlockPos());
            if (started) {
                setFlash(String.format(I18n.translate("krypton.baritone.building"), file.getName()), false);
            } else {
                setFlash(I18n.translate("krypton.baritone.bad_file"), true);
            }
        } catch (Throwable throwable) {
            setFlash(String.valueOf(throwable.getMessage()), true);
        }
    }

    private void actionStop() {
        IBaritone api = baritoneApi();
        if (!requireWorld(api)) return;
        try {
            api.getPathingBehavior().forceCancel();
            setFlash(I18n.translate("krypton.baritone.stopped"), false);
        } catch (Throwable throwable) {
            setFlash(String.valueOf(throwable.getMessage()), true);
        }
    }

    private String fieldValue(String id) {
        return switch (id) {
            case "mineBlocks" -> mineBlocks;
            case "mineQty" -> mineQty;
            case "goto" -> gotoText;
            case "buildFile" -> buildFile;
            default -> "";
        };
    }

    private void setFieldValue(String id, String value) {
        switch (id) {
            case "mineBlocks" -> mineBlocks = value;
            case "mineQty" -> mineQty = value;
            case "goto" -> gotoText = value;
            case "buildFile" -> buildFile = value;
            default -> {
            }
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
        if (!(region != null && region.id() instanceof String id && id.startsWith("baritone.field."))) {
            focusField = null;
        }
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

        if (focusField != null) {
            if (key == GLFW.GLFW_KEY_ESCAPE) {
                focusField = null;
            } else if (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER) {
                switch (focusField) {
                    case "mineBlocks", "mineQty" -> actionMine();
                    case "goto" -> actionGoto();
                    case "buildFile" -> actionBuild();
                    default -> {
                    }
                }
            } else if (key == GLFW.GLFW_KEY_BACKSPACE) {
                String value = fieldValue(focusField);
                if (!value.isEmpty()) {
                    setFieldValue(focusField, input.hasCtrlOrCmd() ? "" : value.substring(0, value.length() - 1));
                }
            } else if (input.isPaste()) {
                setFieldValue(focusField, fieldValue(focusField) + mc.keyboard.getClipboard().replaceAll("[\\r\\n]", " "));
            }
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
        if (settings.edit != null) {
            settings.type(typed);
        } else if (focusField != null) {
            if (input.isValidChar()) {
                String value = fieldValue(focusField) + typed;
                if (value.length() <= 128) setFieldValue(focusField, value);
            }
        } else if (input.isValidChar() && !(search.isEmpty() && typed.isBlank()) && search.length() < 48) {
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
