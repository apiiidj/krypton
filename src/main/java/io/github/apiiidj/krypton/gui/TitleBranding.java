package io.github.apiiidj.krypton.gui;

import io.github.apiiidj.krypton.gui.render.FontAtlas;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.resource.language.I18n;
import org.slf4j.LoggerFactory;

/**
 * Krypton branding drawn over the vanilla title and multiplayer screens.
 * All coordinates are framebuffer pixels, like the rest of the GUI.
 */
public final class TitleBranding {
    private static final Ui UI = new Ui();

    private TitleBranding() {
    }

    private static void prepare() {
        MinecraftClient client = MinecraftClient.getInstance();
        double fbHeight = client.getWindow().getFramebufferHeight();
        UI.scale = Math.clamp(fbHeight / 720.0, 1.0, 3.0);
        UI.scheme = Scheme.dark(GuiState.get().accent().seed());
        UI.gfx.begin();
        UI.gfx.alpha = 1;
    }

    // TEMP-DIAG: draw the wordmark at several sizes to find where glyph packing breaks.
    public static void drawTitle() {
        MinecraftClient client = MinecraftClient.getInstance();
        double fbWidth = client.getWindow().getFramebufferWidth();
        double fbHeight = client.getWindow().getFramebufferHeight();

        prepare();

        double[] sizes = {13, 20, 28, 40};
        double y = fbHeight * 0.08;
        for (double size : sizes) {
            FontAtlas font = UI.medium(size);
            String word = "KRYPTON";
            float width = font.width(word);
            LoggerFactory.getLogger("Krypton").info("DIAG wordmark size={} atlas={} width={}", size, font.size, width);
            UI.gfx.text(font, word, fbWidth / 2 - width / 2, y, 0xFFFFFFFF);
            y += fbHeight * 0.05;
        }

        UI.gfx.end();
    }

    public static void drawMultiplayer(boolean glazedTabs, double brandY) {
        MinecraftClient client = MinecraftClient.getInstance();
        double fbWidth = client.getWindow().getFramebufferWidth();

        prepare();
        Scheme scheme = UI.scheme;

        // Glazed draws its own tabs over the vanilla title area; repeat our
        // title below them so "Krypton Servers" stays readable.
        if (glazedTabs) {
            FontAtlas title = UI.medium(12.5);
            String text = I18n.translate("krypton.menu.servers");
            float width = title.width(text);
            double titleY = UI.dp(40);
            UI.gfx.text(title, text, fbWidth / 2 - width / 2 + 1, titleY + 1, 0x80000000);
            UI.gfx.text(title, text, fbWidth / 2 - width / 2, titleY, 0xFFFFFFFF);
        }

        // Brand strip just above the bottom button rows.
        FontAtlas name = UI.medium(11);
        FontAtlas version = UI.regular(11);
        String word = "KRYPTON";
        String suffix = "· Minecraft 1.21.11";
        double total = UI.dp(6) + UI.dp(6) + name.width(word) + UI.dp(6) + version.width(suffix);
        double x = fbWidth / 2 - total / 2;
        double centerY = brandY;

        UI.gfx.circle(x + UI.dp(3), centerY, UI.dp(3), scheme.primary());
        UI.gfx.text(name, word, x + UI.dp(10), centerY, 0xB3FFFFFF);
        UI.gfx.text(version, suffix, x + UI.dp(10) + name.width(word) + UI.dp(4), centerY, 0x80FFFFFF);

        UI.gfx.end();
    }
}
