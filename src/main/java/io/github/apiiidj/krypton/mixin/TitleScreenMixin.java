package io.github.apiiidj.krypton.mixin;

import io.github.apiiidj.krypton.gui.KryptonMenuButton;
import io.github.apiiidj.krypton.gui.TitleBranding;
import io.github.apiiidj.krypton.mixin.accessor.ScreenAccessor;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.Element;
import net.minecraft.client.gui.LogoDrawer;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.SplashTextRenderer;
import net.minecraft.client.gui.screen.TitleScreen;
import net.minecraft.client.gui.screen.multiplayer.MultiplayerScreen;
import net.minecraft.client.gui.screen.option.OptionsScreen;
import net.minecraft.client.gui.screen.world.SelectWorldScreen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.ArrayList;
import java.util.List;

/**
 * Turns the vanilla title screen into Krypton's: no Minecraft logo, no splash
 * text, Krypton wordmark and Material 3 menu buttons over the panorama.
 * Widgets are swapped through {@link ScreenAccessor} lists.
 */
@Mixin(TitleScreen.class)
public abstract class TitleScreenMixin {
    @Shadow
    @Mutable
    private SplashTextRenderer splashText;

    @Shadow
    @Mutable
    private LogoDrawer logoDrawer;

    @Inject(method = "init", at = @At("TAIL"))
    private void kryptonTitleScreen(CallbackInfo ci) {
        splashText = new SplashTextRenderer(Text.empty());
        logoDrawer = new LogoDrawer(true) {
            @Override
            public void draw(DrawContext context, int screenWidth, float alpha) {
            }

            @Override
            public void draw(DrawContext context, int screenWidth, float alpha, int y) {
            }
        };

        MinecraftClient client = MinecraftClient.getInstance();
        Screen self = (Screen) (Object) this;
        ScreenAccessor screen = (ScreenAccessor) this;

        List<Element> toRemove = new ArrayList<>();
        for (Element child : screen.krypton$children()) {
            if (child instanceof ButtonWidget) toRemove.add(child);
        }
        for (Element child : toRemove) {
            screen.krypton$children().remove(child);
            screen.krypton$drawables().remove(child);
            screen.krypton$selectables().remove(child);
        }

        int buttonWidth = 200;
        int buttonHeight = 20;
        int x = (screen.krypton$width() - buttonWidth) / 2;
        int y = screen.krypton$height() / 4 + 48;

        addButton(screen, new KryptonMenuButton(x, y, buttonWidth, buttonHeight,
            Text.translatable("menu.singleplayer"), button -> client.setScreen(new SelectWorldScreen(self))));
        addButton(screen, new KryptonMenuButton(x, y + 24, buttonWidth, buttonHeight,
            Text.translatable("menu.multiplayer"), button -> client.setScreen(new MultiplayerScreen(self))));
        addButton(screen, new KryptonMenuButton(x, y + 48, buttonWidth, buttonHeight,
            Text.translatable("menu.options"), button -> client.setScreen(new OptionsScreen(self, client.options))));
        addButton(screen, new KryptonMenuButton(x, y + 72, buttonWidth, buttonHeight,
            Text.translatable("menu.quit"), button -> client.scheduleStop()));
    }

    private void addButton(ScreenAccessor screen, KryptonMenuButton button) {
        screen.krypton$children().add(button);
        screen.krypton$drawables().add(button);
        screen.krypton$selectables().add(button);
    }

    @Inject(method = "render", at = @At("TAIL"))
    private void kryptonBranding(DrawContext context, int mouseX, int mouseY, float delta, CallbackInfo ci) {
        TitleBranding.drawTitle(context, ((ScreenAccessor) (Object) this).krypton$width());
    }
}
