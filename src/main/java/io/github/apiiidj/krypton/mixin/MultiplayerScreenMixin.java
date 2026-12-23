package io.github.apiiidj.krypton.mixin;

import io.github.apiiidj.krypton.gui.KryptonMenuButton;
import io.github.apiiidj.krypton.gui.TitleBranding;
import io.github.apiiidj.krypton.mixin.accessor.ButtonWidgetAccessor;
import io.github.apiiidj.krypton.mixin.accessor.ScreenAccessor;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.Element;
import net.minecraft.client.gui.screen.multiplayer.MultiplayerScreen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Restyles the multiplayer server list as Krypton's: retitled, Krypton
 * branding, and every vanilla button swapped for a Material 3 pill with the
 * same geometry, label and action. Join/Edit/Delete active states are synced
 * from the vanilla button fields each frame. Widgets are swapped through
 * {@link ScreenAccessor} lists.
 */
@Mixin(MultiplayerScreen.class)
public abstract class MultiplayerScreenMixin {
    @Shadow
    private ButtonWidget buttonJoin;

    @Shadow
    private ButtonWidget buttonEdit;

    @Shadow
    private ButtonWidget buttonDelete;

    @Unique
    private final Map<ButtonWidget, ButtonWidget> krypton$buttons = new HashMap<>();

    // Screen.title is final, so the title text is swapped on its way into the super constructor.
    @ModifyArg(method = "<init>", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/screen/Screen;<init>(Lnet/minecraft/text/Text;)V"), index = 0)
    private static Text kryptonTitle(Text original) {
        return Text.translatable("krypton.menu.servers");
    }

    @Inject(method = "init", at = @At("TAIL"))
    private void kryptonServers(CallbackInfo ci) {
        ScreenAccessor screen = (ScreenAccessor) this;
        krypton$buttons.clear();

        List<ButtonWidget> olds = new ArrayList<>();
        for (Element child : screen.krypton$children()) {
            if (child instanceof ButtonWidget button) olds.add(button);
        }

        for (ButtonWidget old : olds) {
            screen.krypton$children().remove(old);
            screen.krypton$drawables().remove(old);
            screen.krypton$selectables().remove(old);
            KryptonMenuButton button = new KryptonMenuButton(old.getX(), old.getY(), old.getWidth(), old.getHeight(),
                old.getMessage(), ((ButtonWidgetAccessor) old).krypton$onPress());
            button.active = old.active;
            button.visible = old.visible;
            screen.krypton$children().add(button);
            screen.krypton$drawables().add(button);
            screen.krypton$selectables().add(button);
            krypton$buttons.put(old, button);
        }
    }

    @Inject(method = "render", at = @At("TAIL"))
    private void kryptonSync(DrawContext context, int mouseX, int mouseY, float delta, CallbackInfo ci) {
        sync(buttonJoin);
        sync(buttonEdit);
        sync(buttonDelete);

        ScreenAccessor screen = (ScreenAccessor) (Object) this;
        boolean glazedTabs = false;
        for (Element child : screen.krypton$children()) {
            if (child.getClass().getName().toLowerCase().contains("glazed")) {
                glazedTabs = true;
                break;
            }
        }

        net.minecraft.client.MinecraftClient client = net.minecraft.client.MinecraftClient.getInstance();
        double ratio = client.getWindow().getFramebufferWidth() / (double) Math.max(1, client.getWindow().getWidth());
        double topButtonY = Double.MAX_VALUE;
        for (ButtonWidget button : krypton$buttons.values()) {
            topButtonY = Math.min(topButtonY, button.getY());
        }
        double brandY = topButtonY == Double.MAX_VALUE
            ? (screen.krypton$height() - 92) * ratio
            : (topButtonY - 16) * ratio;
        TitleBranding.drawMultiplayer(glazedTabs, brandY);
    }

    @Unique
    private void sync(ButtonWidget vanilla) {
        if (vanilla == null) return;
        ButtonWidget mine = krypton$buttons.get(vanilla);
        if (mine != null) mine.active = vanilla.active;
    }
}
