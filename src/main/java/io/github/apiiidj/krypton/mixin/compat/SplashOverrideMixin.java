package io.github.apiiidj.krypton.mixin.compat;

import net.minecraft.client.gui.screen.SplashTextRenderer;
import net.minecraft.client.resource.SplashTextResourceSupplier;
import net.minecraft.text.Text;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Random;

/**
 * Replaces the splash text supplier result with Krypton splashes. Runs at
 * RETURN so it deterministically overwrites Meteor's HEAD injection (whose
 * {@code meteorclient.com} texts would otherwise win half the time).
 */
@Mixin(SplashTextResourceSupplier.class)
public abstract class SplashOverrideMixin {
    @Unique
    private static final String[] KRYPTON_SPLASHES = {
        "Krypton!",
        "Krypton on top!",
        "Also try Krypton!",
        "§aKrypton§f powered!"
    };

    @Unique
    private static final Random KRYPTON_RANDOM = new Random();

    @Inject(method = "get", at = @At("RETURN"), cancellable = true)
    private void kryptonSplash(CallbackInfoReturnable<SplashTextRenderer> cir) {
        cir.setReturnValue(new SplashTextRenderer(Text.literal(KRYPTON_SPLASHES[KRYPTON_RANDOM.nextInt(KRYPTON_SPLASHES.length)])));
    }
}
