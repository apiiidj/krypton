package io.github.apiiidj.krypton.gui;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.resource.language.I18n;

/**
 * Krypton branding drawn over the vanilla title screen, through the
 * {@link DrawContext} so it lands in the deferred GUI pass (immediate-mode
 * draws would be covered by the panorama/widgets).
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

}
