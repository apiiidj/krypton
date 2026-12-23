package io.github.apiiidj.krypton.gui;

import io.github.apiiidj.krypton.gui.render.FontAtlas;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.resource.language.I18n;

/**
 * Krypton branding drawn over the vanilla title and multiplayer screens:
 * the wordmark on the title screen, a small brand chip on the server list.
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

    public static void drawTitle() {
        MinecraftClient client = MinecraftClient.getInstance();
        double fbWidth = client.getWindow().getFramebufferWidth();
        double fbHeight = client.getWindow().getFramebufferHeight();

        prepare();
        Scheme scheme = UI.scheme;

        // Wordmark, centred near the top where the vanilla logo used to be.
        FontAtlas big = UI.medium(fbHeight * 0.062);
        String word = "KRYPTON";
        float wordWidth = big.width(word);
        double centerX = fbWidth / 2;
        double wordY = fbHeight * 0.145;

        UI.gfx.text(big, word, centerX - wordWidth / 2 + 2, wordY + 2, 0x80000000);
        UI.gfx.text(big, word, centerX - wordWidth / 2, wordY, 0xFFFFFFFF);

        // Accent bar under the wordmark.
        double barWidth = wordWidth * 0.32;
        double barY = wordY + fbHeight * 0.062;
        UI.gfx.rect(centerX - barWidth / 2, barY, barWidth, Math.max(2, UI.dp(3)), UI.dp(1.5), scheme.primary());

        // Subtitle.
        FontAtlas small = UI.regular(fbHeight * 0.016);
        String subtitle = I18n.translate("krypton.menu.tagline");
        float subtitleWidth = small.width(subtitle);
        double subtitleY = barY + UI.dp(18);
        UI.gfx.text(small, subtitle, centerX - subtitleWidth / 2 + 1, subtitleY + 1, 0x80000000);
        UI.gfx.text(small, subtitle, centerX - subtitleWidth / 2, subtitleY, 0xE6FFFFFF);

        // Footer, bottom left.
        double footerY = fbHeight - UI.dp(16);
        double footerX = UI.dp(12);
        UI.gfx.circle(footerX + UI.dp(3), footerY, UI.dp(3), scheme.primary());
        FontAtlas footerName = UI.medium(11.5);
        FontAtlas footerVersion = UI.regular(11.5);
        String version = "Minecraft 1.21.11";
        UI.gfx.text(footerName, "Krypton", footerX + UI.dp(10), footerY + 1, 0x80000000);
        UI.gfx.text(footerName, "Krypton", footerX + UI.dp(10), footerY, 0xFFFFFFFF);
        double versionX = footerX + UI.dp(10) + footerName.width("Krypton") + UI.dp(6);
        UI.gfx.text(footerVersion, "·", versionX, footerY + 1, 0x80000000);
        UI.gfx.text(footerVersion, "·", versionX, footerY, 0xB3FFFFFF);
        versionX += footerVersion.width("·") + UI.dp(6);
        UI.gfx.text(footerVersion, version, versionX, footerY + 1, 0x80000000);
        UI.gfx.text(footerVersion, version, versionX, footerY, 0xB3FFFFFF);

        UI.gfx.end();
    }

    public static void drawMultiplayer() {
        prepare();
        Scheme scheme = UI.scheme;

        double x = UI.dp(12);
        double y = UI.dp(13);

        UI.gfx.circle(x + UI.dp(3), y + UI.dp(7), UI.dp(3), scheme.primary());

        FontAtlas name = UI.medium(13);
        FontAtlas version = UI.regular(9.5);
        UI.gfx.text(name, "KRYPTON", x + UI.dp(11), y + UI.dp(7), 0x80000000);
        UI.gfx.text(name, "KRYPTON", x + UI.dp(11), y + UI.dp(6), 0xFFFFFFFF);
        UI.gfx.text(version, "Minecraft 1.21.11", x + UI.dp(11), y + UI.dp(19), 0xB3FFFFFF);

        UI.gfx.end();
    }
}
