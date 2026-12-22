package io.github.apiiidj.krypton.mixin.compat;

import io.github.apiiidj.krypton.gui.OpSecScreen;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Every road into OpSec's own settings screen (its multiplayer-screen button, account flows)
 * lands on Krypton's reskin instead. The one exception is the Accounts tab, which Krypton
 * deliberately delegates to the original screen (see {@link OpSecScreen}).
 */
@Pseudo
@Mixin(targets = "aurick.opsec.mod.config.OpsecConfigScreen")
public abstract class OpSecScreenRedirectMixin {
    @Shadow
    private Screen parent;

    @Inject(method = "init", at = @At("HEAD"), cancellable = true)
    private void krypton$redirect(CallbackInfo ci) {
        if (OpSecScreen.consumeAllowOriginal()) return;

        ci.cancel();
        MinecraftClient.getInstance().setScreen(new OpSecScreen(parent));
    }
}
