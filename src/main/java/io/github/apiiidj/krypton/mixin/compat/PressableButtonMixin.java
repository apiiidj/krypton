package io.github.apiiidj.krypton.mixin.compat;

import io.github.apiiidj.krypton.gui.KryptonMenuButton;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.widget.PressableWidget;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * {@code renderWidget} is final on {@link PressableWidget} in 1.21.11, so
 * Krypton menu buttons are rendered by cancelling it here — for those
 * instances only; every other button renders exactly as vanilla.
 */
@Mixin(PressableWidget.class)
public abstract class PressableButtonMixin {
    @Inject(method = "renderWidget", at = @At("HEAD"), cancellable = true)
    private void kryptonButton(DrawContext context, int mouseX, int mouseY, float delta, CallbackInfo ci) {
        if ((Object) this instanceof KryptonMenuButton button) {
            button.renderCustom(context, mouseX, mouseY, delta);
            ci.cancel();
        }
    }
}
