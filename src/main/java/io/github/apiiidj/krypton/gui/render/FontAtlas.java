package io.github.apiiidj.krypton.gui.render;

import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.textures.TextureFormat;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import meteordevelopment.meteorclient.renderer.MeshBuilder;
import meteordevelopment.meteorclient.renderer.Texture;
import meteordevelopment.meteorclient.utils.render.color.Color;
import org.lwjgl.BufferUtils;
import org.lwjgl.stb.STBTTFontinfo;
import org.lwjgl.stb.STBTTPackContext;
import org.lwjgl.stb.STBTTPackRange;
import org.lwjgl.stb.STBTTPackedchar;
import org.lwjgl.stb.STBTruetype;
import org.lwjgl.system.MemoryStack;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.ByteBuffer;
import java.nio.IntBuffer;
import java.util.HashMap;
import java.util.Map;
import java.util.stream.IntStream;

/** One font face rasterised at one pixel size, packed into a single-channel texture. */
public final class FontAtlas {
    public enum Face {
        REGULAR("Roboto-Regular", textCodepoints()),
        MEDIUM("Roboto-Medium", textCodepoints()),
        ICONS("MaterialSymbols-Filled", Icons.ALL);

        private final String file;
        private final int[] codepoints;

        Face(String file, int[] codepoints) {
            this.file = file;
            this.codepoints = codepoints;
        }
    }

    private record Key(Face face, int size) {}

    private record Glyph(float x0, float y0, float x1, float y1, float u0, float v0, float u1, float v1, float advance) {}

    private static final Map<Key, FontAtlas> CACHE = new HashMap<>();
    private static final Map<Face, ByteBuffer> FILES = new HashMap<>();

    public final Face face;
    public final int size;
    final Texture texture;
    private final Int2ObjectOpenHashMap<Glyph> glyphs = new Int2ObjectOpenHashMap<>();

    /** @param size the em size in framebuffer pixels */
    public static FontAtlas get(Face face, int size) {
        return CACHE.computeIfAbsent(new Key(face, Math.max(6, size)), key -> new FontAtlas(key.face(), key.size()));
    }

    private FontAtlas(Face face, int size) {
        this.face = face;
        this.size = size;

        ByteBuffer file = FILES.computeIfAbsent(face, FontAtlas::read);
        int[] codepoints = face.codepoints;

        int side = 256;
        while (true) {
            ByteBuffer bitmap = BufferUtils.createByteBuffer(side * side);
            STBTTPackedchar.Buffer chars = STBTTPackedchar.create(codepoints.length);
            IntBuffer requested = BufferUtils.createIntBuffer(codepoints.length).put(codepoints).flip();

            STBTTPackContext context = STBTTPackContext.create();
            STBTruetype.stbtt_PackBegin(context, bitmap, side, side, 0, 1);

            // A negative size asks stb to map the em square, not the line height, to that many pixels.
            STBTTPackRange.Buffer range = STBTTPackRange.create(1);
            range.put(STBTTPackRange.create().set(-size, 0, requested, codepoints.length, chars, (byte) 2, (byte) 2));
            range.flip();

            boolean packed = STBTruetype.stbtt_PackFontRanges(context, file, 0, range);
            STBTruetype.stbtt_PackEnd(context);

            if (!packed && side < 4096) {
                side *= 2;
                continue;
            }

            texture = new Texture(side, side, TextureFormat.RED8, FilterMode.LINEAR, FilterMode.LINEAR);
            texture.upload(bitmap);

            float pixel = 1f / side;
            for (int i = 0; i < codepoints.length; i++) {
                STBTTPackedchar c = chars.get(i);
                glyphs.put(codepoints[i], new Glyph(c.xoff(), c.yoff(), c.xoff2(), c.yoff2(),
                    c.x0() * pixel, c.y0() * pixel, c.x1() * pixel, c.y1() * pixel, c.xadvance()));
            }
            return;
        }
    }

    private static ByteBuffer read(Face face) {
        String path = "/assets/krypton/fonts/" + face.file + ".ttf";

        try (InputStream in = FontAtlas.class.getResourceAsStream(path)) {
            if (in == null) throw new IllegalStateException("Missing font " + path);

            byte[] bytes = in.readAllBytes();
            ByteBuffer buffer = BufferUtils.createByteBuffer(bytes.length).put(bytes).flip();

            // Validates the file early; stb would otherwise fail silently while packing.
            try (MemoryStack stack = MemoryStack.stackPush()) {
                if (!STBTruetype.stbtt_InitFont(STBTTFontinfo.malloc(stack), buffer)) {
                    throw new IllegalStateException("Unreadable font " + path);
                }
            }

            return buffer;
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static int[] textCodepoints() {
        return IntStream.concat(
            IntStream.concat(IntStream.rangeClosed(0x20, 0x7E), IntStream.rangeClosed(0xA0, 0x17F)),
            IntStream.of(0x2013, 0x2014, 0x2018, 0x2019, 0x201A, 0x201C, 0x201D, 0x201E, 0x2022, 0x2026,
                0x2039, 0x203A, 0x20AC, 0x2190, 0x2191, 0x2192, 0x2193, 0x221E)
        ).toArray();
    }

    private Glyph glyph(int codepoint) {
        Glyph glyph = glyphs.get(codepoint);
        if (glyph == null) glyph = glyphs.get('?');
        return glyph;
    }

    public float width(String text) {
        float width = 0;
        for (int i = 0; i < text.length(); i++) {
            Glyph glyph = glyph(text.charAt(i));
            if (glyph != null) width += glyph.advance();
        }
        return width;
    }

    /** Appends the quads for {@code text}, with {@code baseline} given in framebuffer pixels. */
    void build(MeshBuilder mesh, String text, double x, double baseline, Color color) {
        double pen = Math.round(x);
        double y = Math.round(baseline);

        for (int i = 0; i < text.length(); i++) {
            Glyph g = glyph(text.charAt(i));
            if (g == null) continue;

            mesh.ensureQuadCapacity();
            mesh.quad(
                mesh.vec2(pen + g.x0(), y + g.y0()).vec2(g.u0(), g.v0()).color(color).next(),
                mesh.vec2(pen + g.x0(), y + g.y1()).vec2(g.u0(), g.v1()).color(color).next(),
                mesh.vec2(pen + g.x1(), y + g.y1()).vec2(g.u1(), g.v1()).color(color).next(),
                mesh.vec2(pen + g.x1(), y + g.y0()).vec2(g.u1(), g.v0()).color(color).next()
            );

            pen += g.advance();
        }
    }
}
