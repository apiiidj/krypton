package io.github.apiiidj.krypton.gui;

import io.github.apiiidj.krypton.gui.render.FontAtlas;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.resource.language.I18n;

/**
 * Krypton branding drawn over the vanilla title and multiplayer screens.
 * The title wordmark goes through the {@link DrawContext} (the deferred GUI
 * pass, which the panorama cannot cover); the multiplayer overlay uses the
 * Krypton {@link Gfx} renderer like the rest of the GUI.
 */
public final class TitleBranding {
    private static final Ui UI = new Ui();

    private TitleBranding() {
    }

    public static void drawTitle(DrawContext context, int guiWidth) {
        MinecraftClient client = MinecraftClient.getInstance();
        int primary = Scheme.dark(GuiState.get().accent().seed()).primary();

        float cx = guiWidth / 2f;
        float cy = 44f;
        float scale = 4f;

        context.getMatrices().pushMatrix();
        context.getMatrices().translate(cx, cy, 0);
        context.getMatrices().scale(scale, scale, 1f);
        context.drawCenteredTextWithShadow(client.textRenderer, "KRYPTON", 0, -4, 0xFFFFFFFF);
        context.getMatrices().popMatrix();

        int wordWidth = client.textRenderer.getWidth("KRYPTON");
        int barWidth = (int) (wordWidth * scale * 0.32);
        int barY = (int) (cy + 26);
        context.fill((int) cx - barWidth / 2, barY, (int) cx + barWidth / 2, barY + 3, primary);
        context.drawCenteredTextWithShadow(client.textRenderer, I18n.translate("krypton.menu.tagline"), (int) cx, barY + 8, 0xFFCFCFCF);
    }

    private static void prepare() {
        MinecraftClient client = MinecraftClient.getInstance();
        double fbHeight = client.getWindow().getFramebufferHeight();
        UI.scale = Math.clamp(fbHeight / 720.0, 1.0, 3.0);
        UI.scheme = Scheme.dark(GuiState.get().accent().seed());
        UI.gfx.begin();
        UI.gfx.alpha = 1;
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
            double titleY = UI.dp(52);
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
