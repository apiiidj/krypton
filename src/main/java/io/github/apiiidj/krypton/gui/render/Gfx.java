package io.github.apiiidj.krypton.gui.render;

import com.mojang.blaze3d.systems.RenderSystem;
import meteordevelopment.meteorclient.mixininterface.IGpuDevice;
import meteordevelopment.meteorclient.renderer.MeshBuilder;
import meteordevelopment.meteorclient.renderer.MeshRenderer;
import meteordevelopment.meteorclient.renderer.MeteorRenderPipelines;
import meteordevelopment.meteorclient.utils.render.color.Color;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.Map;

import static meteordevelopment.meteorclient.MeteorClient.mc;

/**
 * A small batched 2D renderer working in framebuffer pixels.
 *
 * <p>Within one batch all shapes are drawn before all text, so call {@link #flush()} before drawing
 * something that has to cover earlier text. Changing the clip rectangle flushes automatically.
 */
public final class Gfx {
    private record Clip(double x, double y, double width, double height) {}

    private final MeshBuilder shapes = new MeshBuilder(RoundedPipeline.PIPELINE);
    private final Map<FontAtlas, MeshBuilder> texts = new LinkedHashMap<>();
    private final Map<FontAtlas, MeshBuilder> pool = new LinkedHashMap<>();
    private final Deque<Clip> clips = new ArrayDeque<>();
    private final Color scratch = new Color();

    /** Multiplies the opacity of everything drawn afterwards. */
    public double alpha = 1;

    public void begin() {
        alpha = 1;
        clips.clear();
        texts.clear();
        shapes.begin();
    }

    public void end() {
        flush();
        shapes.end();
    }

    // Shapes

    public void rect(double x, double y, double width, double height, double radius, int argb) {
        quad(x, y, width, height, radius, 0, 0, argb, argb, argb, argb);
    }

    /** A rectangle with one colour per corner: top left, top right, bottom right, bottom left. */
    public void gradient(double x, double y, double width, double height, double radius, int topLeft, int topRight, int bottomRight, int bottomLeft) {
        quad(x, y, width, height, radius, 0, 0, topLeft, topRight, bottomRight, bottomLeft);
    }

    public void outline(double x, double y, double width, double height, double radius, double thickness, int argb) {
        quad(x, y, width, height, radius, -thickness, 0, argb, argb, argb, argb);
    }

    public void shadow(double x, double y, double width, double height, double radius, double blur, int argb) {
        quad(x, y, width, height, radius, blur, blur, argb, argb, argb, argb);
    }

    public void circle(double centerX, double centerY, double radius, int argb) {
        rect(centerX - radius, centerY - radius, radius * 2, radius * 2, radius, argb);
    }

    private void quad(double x, double y, double width, double height, double radius, double effect, double grow,
                      int topLeft, int topRight, int bottomRight, int bottomLeft) {
        if (width <= 0 || height <= 0) return;

        double halfWidth = width / 2;
        double halfHeight = height / 2;
        double centerX = x + halfWidth;
        double centerY = y + halfHeight;
        double extentX = halfWidth + grow + 1;
        double extentY = halfHeight + grow + 1;

        shapes.ensureQuadCapacity();
        shapes.quad(
            vertex(centerX, centerY, -extentX, -extentY, halfWidth, halfHeight, radius, effect, topLeft),
            vertex(centerX, centerY, -extentX, extentY, halfWidth, halfHeight, radius, effect, bottomLeft),
            vertex(centerX, centerY, extentX, extentY, halfWidth, halfHeight, radius, effect, bottomRight),
            vertex(centerX, centerY, extentX, -extentY, halfWidth, halfHeight, radius, effect, topRight)
        );
    }

    private int vertex(double centerX, double centerY, double localX, double localY, double halfWidth, double halfHeight,
                       double radius, double effect, int argb) {
        return shapes.vec2(centerX + localX, centerY + localY)
            .vec2(localX, localY)
            .vec2(halfWidth, halfHeight)
            .vec2(radius, effect)
            .color(color(argb))
            .next();
    }

    // Text

    /** Draws left-aligned text whose capital letters are centred on {@code centerY}. */
    public float text(FontAtlas font, String text, double x, double centerY, int argb) {
        if (text.isEmpty()) return 0;

        font.build(mesh(font), text, x, centerY + font.size * 0.355, color(argb));
        return font.width(text);
    }

    /** Draws an icon glyph centred on the given point. */
    public void icon(int codepoint, double centerX, double centerY, int size, int argb) {
        FontAtlas font = FontAtlas.get(FontAtlas.Face.ICONS, size);
        String glyph = String.valueOf((char) codepoint);

        font.build(mesh(font), glyph, centerX - font.width(glyph) / 2, centerY + font.size / 2.0, color(argb));
    }

    private MeshBuilder mesh(FontAtlas font) {
        MeshBuilder mesh = texts.get(font);

        if (mesh == null) {
            mesh = pool.computeIfAbsent(font, key -> new MeshBuilder(MeteorRenderPipelines.UI_TEXT));
            mesh.begin();
            texts.put(font, mesh);
        }

        return mesh;
    }

    private Color color(int argb) {
        int a = (int) Math.round(((argb >>> 24) & 0xFF) * Math.clamp(alpha, 0, 1));
        scratch.set((argb >> 16) & 0xFF, (argb >> 8) & 0xFF, argb & 0xFF, a);
        return scratch;
    }

    // Clipping

    public void pushClip(double x, double y, double width, double height) {
        flush();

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

    public void popClip() {
        flush();
        clips.pop();
    }

    // Submission

    public void flush() {
        Clip clip = clips.peek();
        boolean visible = clip == null || (clip.width() >= 1 && clip.height() >= 1);
        IGpuDevice device = (IGpuDevice) RenderSystem.getDevice();

        if (clip != null && visible) {
            int framebufferHeight = mc.getWindow().getFramebufferHeight();
            device.meteor$pushScissor(
                (int) Math.floor(clip.x()),
                (int) Math.floor(framebufferHeight - clip.y() - clip.height()),
                (int) Math.ceil(clip.width()),
                (int) Math.ceil(clip.height())
            );
        }

        shapes.end();
        if (visible) {
            MeshRenderer.begin()
                .attachments(mc.getFramebuffer())
                .pipeline(RoundedPipeline.PIPELINE)
                .mesh(shapes)
                .end();
        }

        for (Map.Entry<FontAtlas, MeshBuilder> entry : texts.entrySet()) {
            entry.getValue().end();
            if (!visible) continue;

            MeshRenderer.begin()
                .attachments(mc.getFramebuffer())
                .pipeline(MeteorRenderPipelines.UI_TEXT)
                .mesh(entry.getValue())
                .sampler("u_Texture", entry.getKey().texture.getGlTextureView(), entry.getKey().texture.getSampler())
                .end();
        }
        texts.clear();

        if (clip != null && visible) device.meteor$popScissor();

        shapes.begin();
    }
}
