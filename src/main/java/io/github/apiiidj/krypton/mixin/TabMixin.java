package io.github.apiiidj.krypton.mixin;

import io.github.apiiidj.krypton.gui.BaritoneScreen;
import io.github.apiiidj.krypton.gui.ClickGui;
import io.github.apiiidj.krypton.gui.ConfigSettingsScreen;
import io.github.apiiidj.krypton.gui.FriendsScreen;
import io.github.apiiidj.krypton.gui.GuiSettingsScreen;
import io.github.apiiidj.krypton.gui.HudSettingsScreen;
import io.github.apiiidj.krypton.gui.MacrosScreen;
import io.github.apiiidj.krypton.gui.ProfilesScreen;
import meteordevelopment.meteorclient.gui.GuiTheme;
import meteordevelopment.meteorclient.gui.tabs.Tab;
import meteordevelopment.meteorclient.gui.tabs.builtin.ConfigTab;
import meteordevelopment.meteorclient.gui.tabs.builtin.FriendsTab;
import meteordevelopment.meteorclient.gui.tabs.builtin.GuiTab;
import meteordevelopment.meteorclient.gui.tabs.builtin.HudTab;
import meteordevelopment.meteorclient.gui.tabs.builtin.MacrosTab;
import meteordevelopment.meteorclient.gui.tabs.builtin.ModulesTab;
import meteordevelopment.meteorclient.gui.tabs.builtin.PathManagerTab;
import meteordevelopment.meteorclient.gui.tabs.builtin.ProfilesTab;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Every way of opening Meteor's module list (keys, tab bar) opens the Krypton menu instead,
 * and the other builtin tabs (Baritone, Config, GUI, HUD, Friends, Macros, Profiles) open
 * Krypton's reskins rather than Meteor's tab screens.
 */
@Mixin(value = Tab.class, remap = false)
public abstract class TabMixin {
    @Inject(method = "openScreen", at = @At("HEAD"), cancellable = true)
    private void krypton$openClickGui(GuiTheme theme, CallbackInfo ci) {
        if ((Object) this instanceof ModulesTab) {
            ClickGui.open();
        } else if ((Object) this instanceof PathManagerTab) {
            BaritoneScreen.open();
        } else if ((Object) this instanceof ConfigTab) {
            ConfigSettingsScreen.open();
        } else if ((Object) this instanceof GuiTab) {
            GuiSettingsScreen.open();
        } else if ((Object) this instanceof HudTab) {
            HudSettingsScreen.open();
        } else if ((Object) this instanceof FriendsTab) {
            FriendsScreen.open();
        } else if ((Object) this instanceof MacrosTab) {
            MacrosScreen.open();
        } else if ((Object) this instanceof ProfilesTab) {
            ProfilesScreen.open();
        } else {
            return;
        }
        ci.cancel();
    }
}
