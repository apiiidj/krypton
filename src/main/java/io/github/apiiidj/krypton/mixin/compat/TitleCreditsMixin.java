package io.github.apiiidj.krypton.mixin.compat;

import meteordevelopment.meteorclient.utils.player.TitleScreenCredits;
import net.minecraft.client.gui.DrawContext;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * No credits line on the title screen.
 *
 * <p>Meteor draws one line per addon in the top-right corner (and checks every addon's
 * repository for updates over the network). Cancelling the render removes the credits
 * text entirely and also keeps the update checks from running. Clicks stay disabled.
 */
@Pseudo
@Mixin(TitleScreenCredits.class)
public abstract class TitleCreditsMixin {
    @Inject(method = "render", at = @At("HEAD"), cancellable = true)
    private static void krypton$render(DrawContext context, CallbackInfo ci) {
        ci.cancel();
    }

    @Inject(method = "onClicked", at = @At("HEAD"), cancellable = true)
    private static void krypton$noClicks(double mouseX, double mouseY, CallbackInfoReturnable<Boolean> cir) {
        cir.setReturnValue(false);
    }
}
