package io.github.apiiidj.krypton.mixin;

import io.github.apiiidj.krypton.gui.KryptonMenuButton;
import io.github.apiiidj.krypton.gui.TitleBranding;
import io.github.apiiidj.krypton.mixin.accessor.ButtonWidgetAccessor;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.Drawable;
import net.minecraft.client.gui.Element;
import net.minecraft.client.gui.Selectable;
import net.minecraft.client.gui.screen.multiplayer.MultiplayerScreen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Restyles the multiplayer server list as Krypton's: retitled, Krypton
 * branding, and every vanilla button swapped for a Material 3 pill with the
 * same geometry, label and action. Join/Edit/Delete active states are synced
 * from the vanilla button fields each frame. Widgets are swapped by editing
 * Screen's child/drawable/selectable lists directly.
 */
@Mixin(MultiplayerScreen.class)
public abstract class MultiplayerScreenMixin {
    @Shadow
    @Mutable
    protected Text title;

    @Shadow
    private List<Element> children;

    @Shadow
    private List<Drawable> drawables;

    @Shadow
    private List<Selectable> selectables;

    @Shadow
    private ButtonWidget buttonJoin;

    @Shadow
    private ButtonWidget buttonEdit;

    @Shadow
    private ButtonWidget buttonDelete;

    @Unique
    private final Map<ButtonWidget, ButtonWidget> krypton$buttons = new HashMap<>();

    @Inject(method = "init", at = @At("TAIL"))
    private void kryptonServers(CallbackInfo ci) {
        title = Text.translatable("krypton.menu.servers");
        krypton$buttons.clear();

        List<ButtonWidget> olds = new ArrayList<>();
        for (Element child : children) {
            if (child instanceof ButtonWidget button) olds.add(button);
        }

        for (ButtonWidget old : olds) {
            children.remove(old);
            drawables.remove(old);
            selectables.remove(old);
            KryptonMenuButton button = new KryptonMenuButton(old.getX(), old.getY(), old.getWidth(), old.getHeight(),
                old.getMessage(), ((ButtonWidgetAccessor) old).krypton$onPress());
            button.active = old.active;
            button.visible = old.visible;
            children.add(button);
            drawables.add(button);
            selectables.add(button);
            krypton$buttons.put(old, button);
        }
    }

    @Inject(method = "render", at = @At("TAIL"))
    private void kryptonSync(DrawContext context, int mouseX, int mouseY, float delta, CallbackInfo ci) {
        sync(buttonJoin);
        sync(buttonEdit);
        sync(buttonDelete);
        TitleBranding.drawMultiplayer();
    }

    @Unique
    private void sync(ButtonWidget vanilla) {
        if (vanilla == null) return;
        ButtonWidget mine = krypton$buttons.get(vanilla);
        if (mine != null) mine.active = vanilla.active;
    }
}
