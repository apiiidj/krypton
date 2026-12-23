package io.github.apiiidj.krypton.modules;

import io.github.apiiidj.krypton.gui.GuiState;
import io.github.apiiidj.krypton.gui.Scheme;
import io.github.apiiidj.krypton.gui.Ui;
import io.github.apiiidj.krypton.gui.render.FontAtlas;
import meteordevelopment.meteorclient.events.render.Render2DEvent;
import meteordevelopment.meteorclient.settings.BoolSetting;
import meteordevelopment.meteorclient.settings.Setting;
import meteordevelopment.meteorclient.settings.SettingGroup;
import meteordevelopment.meteorclient.systems.modules.Category;
import meteordevelopment.meteorclient.systems.modules.Module;
import meteordevelopment.meteorclient.systems.modules.Modules;
import meteordevelopment.orbit.EventHandler;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import static meteordevelopment.meteorclient.MeteorClient.mc;

/**
 * Always-on HUD list of the currently active modules, in the Krypton
 * interface style. Enabled by default; like every Meteor module its state
 * is remembered between sessions.
 */
public final class ActiveModules extends Module {
    private final SettingGroup sgGeneral = settings.getDefaultGroup();

    private final Setting<Boolean> background = sgGeneral.add(new BoolSetting.Builder()
        .name("background")
        .description("Draw a panel behind the list.")
        .defaultValue(true)
        .build());

    private final Setting<Boolean> infoStrings = sgGeneral.add(new BoolSetting.Builder()
        .name("info-strings")
        .description("Show module info strings next to their names.")
        .defaultValue(true)
        .build());

    private final Ui ui = new Ui();
    private static int renderCalls;

    public ActiveModules(Category category) {
        super(category, "active-modules", "Always-on list of the currently active modules.");
    }

    @EventHandler
    private void onRender(Render2DEvent event) {
        if (mc.world == null || mc.player == null) return;

        List<Module> active = new ArrayList<>();
        for (Module module : Modules.get().getAll()) {
            if (module.isActive() && module != this) active.add(module);
        }
        // TEMP-DIAG: prove the event handler fires.
        if (++renderCalls % 600 == 1) {
            org.slf4j.LoggerFactory.getLogger("Krypton").info("DIAG ActiveModules render #{} active={}", renderCalls, active.size());
        }
        if (active.isEmpty()) return;
        active.sort(Comparator.comparing(module -> module.title));

        double fbWidth = mc.getWindow().getFramebufferWidth();
        double fbHeight = mc.getWindow().getFramebufferHeight();

        ui.scale = Math.clamp(fbHeight / 720.0, 1.0, 3.0) * Math.clamp(GuiState.get().zoom, 0.6, 1.6);
        ui.scheme = Scheme.dark(GuiState.get().accent().seed());
        Scheme scheme = ui.scheme;

        FontAtlas headerFont = ui.medium(11.5);
        FontAtlas countFont = ui.medium(10.5);
        FontAtlas rowFont = ui.regular(11.5);
        FontAtlas infoFont = ui.regular(10.5);

        boolean showInfo = infoStrings.get();
        String count = String.valueOf(active.size());

        double pad = ui.dp(9);
        double dotSpace = ui.dp(11);
        double rowHeight = ui.dp(16);
        double headerHeight = ui.dp(18);

        double maxRowWidth = 0;
        for (Module module : active) {
            double rowWidth = rowFont.width(module.title);
            if (showInfo && module.getInfoString() != null) {
                rowWidth += ui.dp(10) + infoFont.width(module.getInfoString());
            }
            maxRowWidth = Math.max(maxRowWidth, rowWidth);
        }

        double contentWidth = Math.max(headerFont.width("Active Modules") + ui.dp(8) + countFont.width(count), maxRowWidth + dotSpace);
        double width = contentWidth + pad * 2;

        double available = fbHeight - ui.dp(16);
        int maxRows = Math.max(1, (int) ((available - headerHeight - pad * 2) / rowHeight));
        int shown = Math.min(active.size(), maxRows);
        int extra = active.size() - shown;
        int totalRows = shown + (extra > 0 ? 1 : 0);
        double height = pad * 2 + headerHeight + totalRows * rowHeight;

        double x = fbWidth - width - ui.dp(8);
        double y = ui.dp(8);

        ui.gfx.begin();
        ui.gfx.alpha = 1;

        if (background.get()) {
            ui.gfx.shadow(x, y + ui.dp(2), width, height, ui.dp(10), ui.dp(10), 0x55000000);
            ui.gfx.rect(x, y, width, height, ui.dp(10), Scheme.withAlpha(scheme.surfaceContainer(), 0.88));
            ui.gfx.outline(x, y, width, height, ui.dp(10), 1, Scheme.withAlpha(scheme.outlineVariant(), 0.5));
        }

        // Header and count chip.
        double headerY = y + pad + headerHeight / 2;
        ui.gfx.text(headerFont, "Active Modules", x + pad, headerY, scheme.onSurface());

        double chipTextWidth = countFont.width(count);
        double chipWidth = chipTextWidth + ui.dp(12);
        double chipHeight = ui.dp(15);
        double chipX = x + width - pad - chipWidth;
        double chipY = headerY - chipHeight / 2;
        ui.gfx.rect(chipX, chipY, chipWidth, chipHeight, chipHeight / 2, scheme.secondaryContainer());
        ui.gfx.text(countFont, count, chipX + (chipWidth - chipTextWidth) / 2, headerY, scheme.onSecondaryContainer());

        // Rows.
        double rowY = y + pad + headerHeight;
        for (int i = 0; i < shown; i++) {
            Module module = active.get(i);
            double centerY = rowY + i * rowHeight + rowHeight / 2;

            ui.gfx.circle(x + pad + ui.dp(3), centerY, ui.dp(2.5), scheme.primary());

            double textX = x + pad + dotSpace;
            ui.gfx.text(rowFont, module.title, textX, centerY, scheme.onSurface());

            if (showInfo && module.getInfoString() != null) {
                String info = module.getInfoString();
                ui.gfx.text(infoFont, info, x + width - pad - infoFont.width(info), centerY, scheme.onSurfaceVariant());
            }
        }

        if (extra > 0) {
            double centerY = rowY + shown * rowHeight + rowHeight / 2;
            ui.gfx.circle(x + pad + ui.dp(3), centerY, ui.dp(2.5), scheme.onSurfaceVariant());
            ui.gfx.text(rowFont, "+" + extra + " more", x + pad + dotSpace, centerY, scheme.onSurfaceVariant());
        }

        ui.gfx.end();
    }
}
