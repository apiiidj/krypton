package io.github.apiiidj.krypton.mixin.compat;

import net.minecraft.client.MinecraftClient;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * The window title is always {@code Krypton}, overriding both the vanilla
 * title and Meteor's configurable custom title.
 */
@Mixin(MinecraftClient.class)
public abstract class WindowTitleMixin {
    @Inject(method = "updateWindowTitle", at = @At("TAIL"))
    private void kryptonWindowTitle(CallbackInfo ci) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client != null && client.getWindow() != null) {
            client.getWindow().setTitle("Krypton");
        }
    }
}
