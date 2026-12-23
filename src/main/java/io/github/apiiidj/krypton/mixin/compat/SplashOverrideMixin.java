package io.github.apiiidj.krypton.mixin.compat;

import meteordevelopment.meteorclient.mixin.SplashTextResourceSupplierMixin;
import net.minecraft.client.gui.screen.SplashTextRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Stops Meteor's title-screen splash override (the {@code meteorclient.com}
 * texts). The supplier then falls back to vanilla behaviour, and Krypton's
 * title screen replaces the splash text entirely anyway.
 */
@Mixin(SplashTextResourceSupplierMixin.class)
public abstract class SplashOverrideMixin {
    @Inject(method = "onApply", at = @At("HEAD"), cancellable = true)
    private void noMeteorSplashes(CallbackInfoReturnable<SplashTextRenderer> cir) {
        cir.cancel();
    }
}
