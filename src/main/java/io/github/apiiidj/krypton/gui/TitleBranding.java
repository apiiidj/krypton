package io.github.apiiidj.krypton.gui;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.resource.language.I18n;

/**
 * Krypton branding drawn over the vanilla title and multiplayer screens,
 * through the {@link DrawContext} so it lands in the deferred GUI pass
 * (immediate-mode draws would be covered by the panorama/widgets).
 */
public final class TitleBranding {
    private TitleBranding() {
    }

    public static void drawTitle(DrawContext context, int guiWidth) {
        MinecraftClient client = MinecraftClient.getInstance();
        int primary = Scheme.dark(GuiState.get().accent().seed()).primary();

        float cx = guiWidth / 2f;
        float cy = 44f;
        float scale = 4f;

        context.getMatrices().pushMatrix();
        context.getMatrices().translate(cx, cy);
        context.getMatrices().scale(scale, scale);
        context.drawCenteredTextWithShadow(client.textRenderer, "KRYPTON", 0, -4, 0xFFFFFFFF);
        context.getMatrices().popMatrix();

        int wordWidth = client.textRenderer.getWidth("KRYPTON");
        int barWidth = (int) (wordWidth * scale * 0.32);
        int barY = (int) (cy + 26);
        context.fill((int) cx - barWidth / 2, barY, (int) cx + barWidth / 2, barY + 3, primary);
        context.drawCenteredTextWithShadow(client.textRenderer, I18n.translate("krypton.menu.tagline"), (int) cx, barY + 8, 0xFFCFCFCF);
    }

    public static void drawMultiplayer(DrawContext context, int guiWidth, int brandY) {
        MinecraftClient client = MinecraftClient.getInstance();
        int primary = Scheme.dark(GuiState.get().accent().seed()).primary();

        // Our title again below the vanilla one: Glazed's tabs sit on top of
        // the vanilla title area, so this lower copy stays readable either way.
        context.drawCenteredTextWithShadow(client.textRenderer, I18n.translate("krypton.menu.servers"), guiWidth / 2, 44, 0xFFFFFFFF);

        // Brand strip just above the bottom button rows.
        String word = "KRYPTON";
        String suffix = "· Minecraft 1.21.11";
        int total = 5 + 5 + client.textRenderer.getWidth(word) + 4 + client.textRenderer.getWidth(suffix);
        int x = guiWidth / 2 - total / 2;

        context.fill(x, brandY - 2, x + 5, brandY + 3, primary);
        context.drawTextWithShadow(client.textRenderer, word, x + 10, brandY - 4, 0xFFFFFFFF);
        context.drawTextWithShadow(client.textRenderer, suffix, x + 14 + client.textRenderer.getWidth(word), brandY - 4, 0xB3FFFFFF);
    }
}
