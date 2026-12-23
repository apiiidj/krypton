package io.github.apiiidj.krypton.gui;

import io.github.apiiidj.krypton.gui.render.FontAtlas;
import io.github.apiiidj.krypton.gui.render.Gfx;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.DoublePredicate;

/**
 * Per-screen drawing context: theme, scale, pointer and the clickable regions of the current frame.
 *
 * <p>The interface is rebuilt every frame. Widgets register a region while they draw, and input is
 * resolved against the regions of the last frame, so what is visible is exactly what is clickable.
 */
public final class Ui {
    @FunctionalInterface
    interface Press {
        void press(int button);
    }

    interface Drag {
        void move(double x, double y);

        default void release() {
        }
    }

    record Region(Object id, double x, double y, double width, double height, Press press, DoublePredicate scroll, String tooltip) {
        boolean contains(double px, double py) {
            return px >= x && py >= y && px < x + width && py < y + height;
        }
    }

    private record Clip(double x, double y, double width, double height) {}

    public final Gfx gfx = new Gfx();
    public Scheme scheme = Scheme.dark(Scheme.ACCENTS[0].seed());

    /** Framebuffer pixels per density-independent unit. */
    public double scale = 1;
    double mouseX;
    double mouseY;
    Drag drag;

    private final List<Region> regions = new ArrayList<>();
    private final List<Region> previous = new ArrayList<>();
    private final Deque<Clip> clips = new ArrayDeque<>();
    private final Map<Object, Double> animations = new HashMap<>();

    private Object hovered;
    private long hoveredSince;
    private double frameSeconds;
    private long lastFrame;

    void beginFrame() {
        long now = System.nanoTime();
        frameSeconds = lastFrame == 0 ? 0 : Math.min(0.1, (now - lastFrame) / 1e9);
        lastFrame = now;

        previous.clear();
        previous.addAll(regions);
        regions.clear();
        clips.clear();

        Region top = drag != null ? null : regionAt(previous, mouseX, mouseY);
        Object id = top != null ? top.id() : null;
        if (!Objects.equals(id, hovered)) {
            hovered = id;
            hoveredSince = now;
        }
    }

    double frameSeconds() {
        return frameSeconds;
    }

    public double dp(double units) {
        return units * scale;
    }

    public FontAtlas regular(double size) {
        return FontAtlas.get(FontAtlas.Face.REGULAR, (int) Math.round(dp(size)));
    }

    public FontAtlas medium(double size) {
        return FontAtlas.get(FontAtlas.Face.MEDIUM, (int) Math.round(dp(size)));
    }

    void icon(int codepoint, double centerX, double centerY, double size, int argb) {
        gfx.icon(codepoint, centerX, centerY, (int) Math.round(dp(size)), argb);
    }

    /** Draws text, shortening it with an ellipsis when it is wider than {@code maxWidth}. */
    float text(FontAtlas font, String text, double x, double centerY, double maxWidth, int argb) {
        return gfx.text(font, fit(font, text, maxWidth), x, centerY, argb);
    }

    static String fit(FontAtlas font, String text, double maxWidth) {
        if (font.width(text) <= maxWidth) return text;

        int length = text.length();
        while (length > 0 && font.width(text.substring(0, length) + "\u2026") > maxWidth) length--;
        return text.substring(0, length).stripTrailing() + "\u2026";
    }

    // Clipping: rendering and hit testing share the same rectangle.

    void pushClip(double x, double y, double width, double height) {
        gfx.pushClip(x, y, width, height);

        Clip parent = clips.peek();
        if (parent != null) {
            double right = Math.min(x + width, parent.x() + parent.width());
            double bottom = Math.min(y + height, parent.y() + parent.height());
            x = Math.max(x, parent.x());
            y = Math.max(y, parent.y());
            width = right - x;
            height = bottom - y;
        }
        clips.push(new Clip(x, y, Math.max(0, width), Math.max(0, height)));
    }

    void popClip() {
        clips.pop();
        gfx.popClip();
    }

    // Regions

    /** Registers a region and returns whether the pointer is over it (and nothing covers it). */
    boolean region(Object id, double x, double y, double width, double height, Press press, DoublePredicate scroll, String tooltip) {
        Clip clip = clips.peek();
        if (clip != null) {
            double right = Math.min(x + width, clip.x() + clip.width());
            double bottom = Math.min(y + height, clip.y() + clip.height());
            x = Math.max(x, clip.x());
            y = Math.max(y, clip.y());
            width = right - x;
            height = bottom - y;
        }

        if (width > 0 && height > 0) regions.add(new Region(id, x, y, width, height, press, scroll, tooltip));
        return Objects.equals(id, hovered);
    }

    boolean region(Object id, double x, double y, double width, double height, Press press, String tooltip) {
        return region(id, x, y, width, height, press, null, tooltip);
    }

    /** The topmost region under the point, from the last frame. */
    Region regionAt(double x, double y) {
        return regionAt(regions, x, y);
    }

    private static Region regionAt(List<Region> list, double x, double y) {
        for (int i = list.size() - 1; i >= 0; i--) {
            if (list.get(i).contains(x, y)) return list.get(i);
        }
        return null;
    }

    boolean scroll(double x, double y, double amount) {
        for (int i = regions.size() - 1; i >= 0; i--) {
            Region region = regions.get(i);
            if (region.scroll() != null && region.contains(x, y) && region.scroll().test(amount)) return true;
        }
        return false;
    }

    /** Screen-space centre of a region, used by the automated client test. */
    double[] centerOf(Object id) {
        for (int i = regions.size() - 1; i >= 0; i--) {
            Region region = regions.get(i);
            if (region.id().equals(id)) return new double[] { region.x() + region.width() / 2, region.y() + region.height() / 2 };
        }
        return null;
    }

    /** The tooltip to show, once the pointer has rested on a region for a moment. */
    String pendingTooltip() {
        if (hovered == null || drag != null || System.nanoTime() - hoveredSince < 450_000_000L) return null;

        for (int i = regions.size() - 1; i >= 0; i--) {
            Region region = regions.get(i);
            if (region.id().equals(hovered)) return region.tooltip();
        }
        return null;
    }

    /** Eases a per-id value towards {@code target}. A value seen for the first time starts there. */
    double animate(Object id, double target) {
        Double current = animations.get(id);
        double value = current == null ? target : current + (target - current) * (1 - Math.exp(-frameSeconds * 16));
        if (Math.abs(value - target) < 0.002) value = target;
        animations.put(id, value);
        return value;
    }

    /** Draws the M3 state layer of an interactive surface. */
    void stateLayer(boolean hover, double x, double y, double width, double height, double radius, int contentColor) {
        if (hover) gfx.rect(x, y, width, height, radius, Scheme.withAlpha(contentColor, 0.08));
    }
}
