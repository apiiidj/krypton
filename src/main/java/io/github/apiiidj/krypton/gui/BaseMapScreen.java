package io.github.apiiidj.krypton.gui;

import baritone.api.BaritoneAPI;
import baritone.api.pathing.goals.GoalBlock;
import io.github.apiiidj.krypton.modules.BaseFinder;
import meteordevelopment.meteorclient.gui.GuiThemes;
import meteordevelopment.meteorclient.gui.WidgetScreen;
import meteordevelopment.meteorclient.systems.modules.Category;
import meteordevelopment.meteorclient.systems.modules.Module;
import meteordevelopment.meteorclient.systems.modules.Modules;
import meteordevelopment.meteorclient.utils.player.ChatUtils;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.input.KeyInput;
import net.minecraft.util.math.BlockPos;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import static meteordevelopment.meteorclient.MeteorClient.mc;

/**
 * Top-down map of the sites remembered by {@link BaseFinder}: player in the
 * center, sites as tier-colored dots (yellow camp, orange base, red large
 * base), a distance-sorted list on the side. Clicking a dot or a row
 * pathfinds there with Baritone. Scroll over the map to zoom.
 */
public final class BaseMapScreen extends WidgetScreen {
    private final Ui ui = new Ui();
    private final GuiState state = GuiState.get();

    private double zoom = 1.0;
    private double listScroll;

    // Layout + hit targets, refreshed every frame.
    private double panelX, panelY, panelW, panelH;
    private double mapX, mapY, mapW, mapH;
    private double listX, listY, listW, listH;
    private double closeX, closeY, closeSize;
    private final List<Object[]> dots = new ArrayList<>();      // x, y, radius, Site
    private final List<Object[]> rows = new ArrayList<>();      // x, y, w, h, Site

    public BaseMapScreen(Screen parent) {
        super(GuiThemes.get(), "Base Map");
        this.parent = parent;
    }

    public static void open() {
        mc.setScreen(new BaseMapScreen(mc.currentScreen));
    }

    /** Helper module: toggling it opens this screen and immediately turns itself back off. */
    public static final class Opener extends Module {
        public Opener(Category category) {
            super(category, "base-map", "Opens the Base Finder map of remembered sites.");
        }

        @Override
        public void onActivate() {
            if (mc != null) mc.execute(() -> mc.setScreen(new BaseMapScreen(mc.currentScreen)));
            toggle();
        }
    }

    @Override
    public void initWidgets() {
    }

    private BaseFinder finder() {
        try {
            return Modules.get().get(BaseFinder.class);
        } catch (Throwable ignored) {
            return null;
        }
    }

    private static int tierColor(BaseFinder.Tier tier) {
        return switch (tier) {
            case Camp -> 0xFFFFC857;
            case Base -> 0xFFFF8A3D;
            case Large -> 0xFFFF4D6D;
        };
    }

    private static String tierName(BaseFinder.Tier tier) {
        return switch (tier) {
            case Camp -> "Camp";
            case Base -> "Base";
            case Large -> "Large base";
        };
    }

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

        ui.gfx.end();
    }

    private void drawCard(double screenWidth, double screenHeight) {
        double pad = ui.dp(10);
        double headerH = ui.dp(36);
        double footerH = ui.dp(22);
        double gap = ui.dp(10);
        double listWanted = ui.dp(272);

        panelW = Math.min(ui.dp(940), screenWidth - ui.dp(16));
        panelH = Math.min(ui.dp(580), screenHeight - ui.dp(24));
        panelX = (screenWidth - panelW) / 2;
        panelY = (screenHeight - panelH) / 2;

        ui.gfx.shadow(panelX, panelY + ui.dp(3), panelW, panelH, ui.dp(16), ui.dp(12), 0x66000000);
        ui.gfx.rect(panelX, panelY, panelW, panelH, ui.dp(16), Scheme.withAlpha(ui.scheme.surfaceContainer(), 0.97));
        ui.gfx.outline(panelX, panelY, panelW, panelH, ui.dp(16), Math.max(1, ui.dp(1)), Scheme.withAlpha(ui.scheme.outlineVariant(), 0.6));

        // Header.
        closeSize = ui.dp(22);
        closeX = panelX + panelW - pad - closeSize;
        closeY = panelY + (headerH - closeSize) / 2;
        ui.text(ui.medium(14), "Base Map", panelX + pad, panelY + headerH / 2, panelW - pad * 2 - closeSize - ui.dp(8), ui.scheme.onSurface());
        boolean hoverClose = ui.mouseX >= closeX && ui.mouseX < closeX + closeSize && ui.mouseY >= closeY && ui.mouseY < closeY + closeSize;
        if (hoverClose) ui.gfx.rect(closeX, closeY, closeSize, closeSize, closeSize / 2, Scheme.withAlpha(ui.scheme.onSurface(), 0.1));
        ui.text(ui.regular(13), "✕", closeX, closeY + closeSize / 2, closeSize, hoverClose ? ui.scheme.onSurface() : ui.scheme.onSurfaceVariant());

        // Body split.
        double bodyY = panelY + headerH;
        double bodyH = panelH - headerH - footerH;
        listW = Math.min(listWanted, panelW * 0.38);
        mapX = panelX + pad;
        mapY = bodyY;
        mapW = panelW - pad * 2 - listW - gap;
        mapH = bodyH;
        listX = mapX + mapW + gap;
        listY = bodyY;
        listH = bodyH;

        drawMap();
        drawList();

        ui.text(ui.regular(10.5), "Click a site to pathfind with Baritone · Scroll over the map to zoom · Esc to close",
            panelX + pad, panelY + panelH - footerH / 2, panelW - pad * 2, ui.scheme.onSurfaceVariant());
    }

    private List<BaseFinder.Site> sortedSites(BlockPos playerPos) {
        BaseFinder finder = finder();
        if (finder == null) return List.of();
        List<BaseFinder.Site> sites = new ArrayList<>(finder.getSites());
        sites.sort(Comparator.comparingDouble(s -> s.center().getSquaredDistance(playerPos)));
        return sites;
    }

    private void drawMap() {
        BlockPos playerPos = mc.player != null ? mc.player.getBlockPos() : BlockPos.ORIGIN;
        List<BaseFinder.Site> sites = sortedSites(playerPos);

        ui.gfx.rect(mapX, mapY, mapW, mapH, ui.dp(10), Scheme.withAlpha(ui.scheme.surfaceContainerHighest(), 0.85));
        ui.gfx.outline(mapX, mapY, mapW, mapH, ui.dp(10), Math.max(1, ui.dp(1)), Scheme.withAlpha(ui.scheme.outlineVariant(), 0.5));

        double farthest = 192;
        for (BaseFinder.Site site : sites) {
            BlockPos c = site.center();
            double dx = c.getX() - playerPos.getX();
            double dz = c.getZ() - playerPos.getZ();
            farthest = Math.max(farthest, Math.sqrt(dx * dx + dz * dz));
        }
        double span = Math.clamp(farthest * 1.25 / zoom, 48, 8192);
        double scale = Math.min(mapW, mapH) / 2 / span;
        double cx = mapX + mapW / 2;
        double cy = mapY + mapH / 2;

        // World-aligned grid every 100 blocks.
        int gridColor = Scheme.withAlpha(ui.scheme.outlineVariant(), 0.25);
        long firstX = Math.floorDiv((long) playerPos.getX() - (long) (span * 2), 100L) * 100L;
        for (long gx = firstX; gx < playerPos.getX() + span * 2; gx += 100) {
            double sx = cx + (gx - playerPos.getX()) * scale;
            if (sx < mapX || sx > mapX + mapW) continue;
            ui.gfx.rect(sx, mapY + ui.dp(4), Math.max(1, ui.dp(1)), mapH - ui.dp(8), 0, gridColor);
        }
        long firstZ = Math.floorDiv((long) playerPos.getZ() - (long) (span * 2), 100L) * 100L;
        for (long gz = firstZ; gz < playerPos.getZ() + span * 2; gz += 100) {
            double sy = cy - (gz - playerPos.getZ()) * scale;
            if (sy < mapY || sy > mapY + mapH) continue;
            ui.gfx.rect(mapX + ui.dp(4), sy, mapW - ui.dp(8), Math.max(1, ui.dp(1)), 0, gridColor);
        }

        // North marker (-Z is up).
        ui.text(ui.medium(11), "N", cx, mapY + ui.dp(12), ui.dp(20), ui.scheme.onSurfaceVariant());

        // Sites.
        dots.clear();
        BaseFinder.Site hovered = null;
        double hoverDist = Double.MAX_VALUE;
        for (BaseFinder.Site site : sites) {
            BlockPos c = site.center();
            double sx = cx + (c.getX() - playerPos.getX()) * scale;
            double sy = cy - (c.getZ() - playerPos.getZ()) * scale;
            if (sx < mapX + 2 || sx > mapX + mapW - 2 || sy < mapY + 2 || sy > mapY + mapH - 2) continue;

            double r = Math.clamp(ui.dp(3.5) + site.score / 25.0, ui.dp(3.5), ui.dp(8));
            int col = tierColor(site.tier);
            ui.gfx.circle(sx, sy, r, col);
            ui.gfx.circle(sx, sy, r * 0.45, Scheme.withAlpha(0xFF000000, 0.35));
            dots.add(new Object[]{sx, sy, r, site});

            double md = Math.hypot(ui.mouseX - sx, ui.mouseY - sy);
            if (md < r + ui.dp(4) && md < hoverDist) {
                hoverDist = md;
                hovered = site;
            }
        }
        if (hovered != null) {
            BlockPos c = hovered.center();
            int dist = (int) Math.sqrt(c.getSquaredDistance(playerPos));
            String label = tierName(hovered.tier) + " · " + dist + " m";
            double lw = ui.regular(11).width(label) + ui.dp(12);
            double lx = Math.clamp(ui.mouseX + ui.dp(10), mapX + ui.dp(4), mapX + mapW - lw - ui.dp(4));
            double ly = Math.clamp(ui.mouseY - ui.dp(26), mapY + ui.dp(4), mapY + mapH - ui.dp(22));
            ui.gfx.rect(lx, ly, lw, ui.dp(18), ui.dp(5), Scheme.withAlpha(ui.scheme.surfaceContainerHighest(), 0.95));
            ui.text(ui.regular(11), label, lx + ui.dp(6), ly + ui.dp(9), lw - ui.dp(12), ui.scheme.onSurface());
        }

        // Player marker.
        ui.gfx.circle(cx, cy, ui.dp(5), 0xFFFFFFFF);
        ui.gfx.circle(cx, cy, ui.dp(2.2), ui.scheme.primary());
    }

    private void drawList() {
        BlockPos playerPos = mc.player != null ? mc.player.getBlockPos() : BlockPos.ORIGIN;
        List<BaseFinder.Site> sites = sortedSites(playerPos);

        ui.gfx.rect(listX, listY, listW, listH, ui.dp(10), Scheme.withAlpha(ui.scheme.surfaceContainerHighest(), 0.45));

        rows.clear();
        if (sites.isEmpty()) {
            ui.text(ui.regular(11.5), "No sites remembered yet.",
                listX + ui.dp(10), listY + ui.dp(18), listW - ui.dp(20), ui.scheme.onSurfaceVariant());
            ui.text(ui.regular(11.5), "Enable Base Finder and explore — sites you pass are remembered here.",
                listX + ui.dp(10), listY + ui.dp(34), listW - ui.dp(20), ui.scheme.onSurfaceVariant());
            return;
        }

        double rowH = ui.dp(38);
        double visible = listH - ui.dp(12);
        double contentH = sites.size() * rowH;
        listScroll = Math.clamp(listScroll, 0, Math.max(0, contentH - visible));

        double rowY = listY + ui.dp(6) - listScroll;
        for (BaseFinder.Site site : sites) {
            double top = rowY;
            rowY += rowH;
            if (top + rowH < listY || top > listY + listH) continue;

            boolean hover = ui.mouseX >= listX && ui.mouseX < listX + listW && ui.mouseY >= top && ui.mouseY < top + rowH;
            if (hover) {
                ui.gfx.rect(listX + ui.dp(4), top + ui.dp(2), listW - ui.dp(8), rowH - ui.dp(4), ui.dp(7),
                    Scheme.withAlpha(ui.scheme.surfaceContainerHigh(), 0.9));
            }
            rows.add(new Object[]{listX, top, listW, rowH, site});

            BlockPos c = site.center();
            int dist = (int) Math.sqrt(c.getSquaredDistance(playerPos));
            ui.gfx.circle(listX + ui.dp(11), top + rowH / 2, ui.dp(3.5), tierColor(site.tier));
            ui.text(ui.medium(11.5), tierName(site.tier) + " · " + dist + " m",
                listX + ui.dp(22), top + ui.dp(11.5), listW - ui.dp(30), ui.scheme.onSurface());
            ui.text(ui.regular(10.5), c.getX() + ", " + c.getY() + ", " + c.getZ() + " · score " + site.score,
                listX + ui.dp(22), top + ui.dp(26.5), listW - ui.dp(30), ui.scheme.onSurfaceVariant());
        }
    }

    private void gotoSite(BaseFinder.Site site) {
        try {
            BlockPos c = site.center();
            BaritoneAPI.getProvider().getPrimaryBaritone().getCustomGoalProcess()
                .setGoalAndPath(new GoalBlock(c.getX(), c.getY(), c.getZ()));
            ChatUtils.info("Pathfinding to %s at %d, %d, %d", tierName(site.tier), c.getX(), c.getY(), c.getZ());
        } catch (Throwable ignored) {
        }
        close();
    }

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
        if (click.button() != 0) return true;

        double mx = ui.mouseX, my = ui.mouseY;

        if (mx >= closeX && mx < closeX + closeSize && my >= closeY && my < closeY + closeSize) {
            close();
            return true;
        }

        for (Object[] dot : dots) {
            double dx = (double) dot[0], dy = (double) dot[1], r = (double) dot[2];
            if (Math.hypot(mx - dx, my - dy) <= r + ui.dp(6)) {
                gotoSite((BaseFinder.Site) dot[3]);
                return true;
            }
        }

        for (Object[] row : rows) {
            double rx = (double) row[0], ry = (double) row[1], rw = (double) row[2], rh = (double) row[3];
            if (mx >= rx && mx < rx + rw && my >= ry && my < ry + rh) {
                gotoSite((BaseFinder.Site) row[4]);
                return true;
            }
        }

        if (mx < panelX || mx >= panelX + panelW || my < panelY || my >= panelY + panelH) {
            close();
        }
        return true;
    }

    @Override
    public boolean mouseScrolled(double x, double y, double horizontalAmount, double verticalAmount) {
        if (locked) return false;

        double mx = mouseX(), my = mouseY();
        if (mx >= mapX && mx < mapX + mapW && my >= mapY && my < mapY + mapH) {
            zoom = Math.clamp(zoom * (verticalAmount > 0 ? 1.3 : 1 / 1.3), 0.25, 8.0);
            return true;
        }
        if (mx >= listX && mx < listX + listW && my >= listY && my < listY + listH) {
            listScroll -= verticalAmount * ui.dp(28);
            return true;
        }
        return false;
    }

    @Override
    public boolean keyPressed(KeyInput input) {
        if (input.key() == GLFW.GLFW_KEY_ESCAPE) {
            close();
            return true;
        }
        return super.keyPressed(input);
    }
}
