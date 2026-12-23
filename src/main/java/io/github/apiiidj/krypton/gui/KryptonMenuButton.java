package io.github.apiiidj.krypton.gui;

import io.github.apiiidj.krypton.gui.render.Gfx;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.widget.ButtonWidget;

/**
 * A vanilla {@link ButtonWidget} restyled as a Material 3 pill: used for the
 * title screen and server list buttons so the vanilla screens feel like
 * Krypton. Geometry, message, press action and active state stay vanilla;
 * only the rendering changes (driven by {@code PressableButtonMixin}, since
 * {@code renderWidget} is final in 1.21.11). Coordinates are GUI pixels, the
 * {@link Gfx} pass converts to framebuffer pixels.
 */
public final class KryptonMenuButton extends ButtonWidget {
    private static final Gfx GFX = new Gfx();

    private static Scheme scheme;
    private static int schemeSeed = Integer.MIN_VALUE;

    public KryptonMenuButton(int x, int y, int width, int height, net.minecraft.text.Text message, PressAction onPress) {
        super(x, y, width, height, message, onPress, textSupplier -> textSupplier.get().asOrderedText());
    }

    private static Scheme scheme() {
        int seed = GuiState.get().accent().seed();
        if (scheme == null || seed != schemeSeed) {
            scheme = Scheme.dark(seed);
            schemeSeed = seed;
        }
        return scheme;
    }

    @Override
    public void drawIcon(DrawContext context, int mouseX, int mouseY, float delta) {
        // Rendering is fully handled by renderCustom via PressableButtonMixin.
    }

    public void renderCustom(DrawContext context, int mouseX, int mouseY, float delta) {
        MinecraftClient client = MinecraftClient.getInstance();
        double ratio = client.getWindow().getFramebufferWidth() / (double) Math.max(1, client.getWindow().getWidth());

        double x = getX() * ratio;
        double y = getY() * ratio;
        double w = getWidth() * ratio;
        double h = getHeight() * ratio;

        boolean hovered = active && visible
            && mouseX >= getX() && mouseX < getX() + getWidth()
            && mouseY >= getY() && mouseY < getY() + getHeight();

        Scheme s = scheme();
        int fill;
        int textColor;
        if (!active) {
            fill = Scheme.withAlpha(s.surfaceContainerHighest(), 0.55);
            textColor = s.onSurfaceVariant();
        } else if (hovered) {
            fill = s.primaryContainer();
            textColor = s.onPrimaryContainer();
        } else {
            fill = Scheme.withAlpha(s.surfaceContainerHigh(), 0.92);
            textColor = s.onSurface();
        }

        GFX.begin();
        GFX.rect(x, y, w, h, h / 2, fill);
        if (!active) {
            GFX.outline(x, y, w, h, h / 2, Math.max(1, ratio), Scheme.withAlpha(s.outlineVariant(), 0.6));
        }
        GFX.end();

        context.drawCenteredTextWithShadow(client.textRenderer, getMessage(),
            getX() + getWidth() / 2, getY() + (getHeight() - 8) / 2, textColor);
    }
}
