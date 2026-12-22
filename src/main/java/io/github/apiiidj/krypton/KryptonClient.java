package io.github.apiiidj.krypton;

import io.github.apiiidj.krypton.test.ScreenshotTest;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.util.Identifier;
import org.lwjgl.glfw.GLFW;

public final class KryptonClient implements ClientModInitializer {
    private static KeyBinding openKey;

    /** Listed under Options > Controls, next to Meteor's own "Open GUI" key. */
    public static KeyBinding openKey() {
        return openKey;
    }

    @Override
    public void onInitializeClient() {
        KeyBinding.Category category = KeyBinding.Category.create(Identifier.of("krypton", "krypton"));
        openKey = KeyBindingHelper.registerKeyBinding(
            new KeyBinding("key.krypton.open-gui", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_RIGHT_CONTROL, category));

        if (Boolean.getBoolean("krypton.screenshots")) ScreenshotTest.install();
    }
}
