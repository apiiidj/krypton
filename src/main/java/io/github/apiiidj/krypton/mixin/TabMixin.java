package io.github.apiiidj.krypton.mixin;

import io.github.apiiidj.krypton.gui.ClickGui;
import meteordevelopment.meteorclient.gui.GuiTheme;
import meteordevelopment.meteorclient.gui.tabs.Tab;
import meteordevelopment.meteorclient.gui.tabs.builtin.ModulesTab;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Every way of opening Meteor's module list (keys, tab bar) opens the Krypton menu instead. */
@Mixin(value = Tab.class, remap = false)
public abstract class TabMixin {
    @Inject(method = "openScreen", at = @At("HEAD"), cancellable = true)
    private void krypton$openClickGui(GuiTheme theme, CallbackInfo ci) {
        if ((Object) this instanceof ModulesTab) {
            ClickGui.open();
            ci.cancel();
        }
    }
}
