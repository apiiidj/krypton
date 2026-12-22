package io.github.apiiidj.krypton.mixin.compat;

import meteordevelopment.meteorclient.systems.modules.Module;
import meteordevelopment.meteorclient.systems.modules.Modules;
import net.minecraft.client.gui.DrawContext;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Glazed's built-in menu background is a giant "Glazed" wordmark filling the title screen.
 * Krypton refuses to draw that one image; the vanilla panorama shows instead.
 *
 * <p>Backgrounds the user imports themselves, and the "Vanilla" choice, are unaffected.
 */
@Pseudo
@Mixin(targets = "com.nnpg.glazed.modules.main.BackgroundSwitcher")
public abstract class GlazedBackgroundMixin {
    @Inject(method = "draw", at = @At("HEAD"), cancellable = true)
    private static void krypton$hideWordmark(DrawContext graphics, int width, int height, CallbackInfoReturnable<Boolean> cir) {
        try {
            Modules modules = Modules.get();
            if (modules == null) return;

            for (Module module : modules.getAll()) {
                if (!"background-switcher".equals(module.name)) continue;

                Object setting = module.getClass().getField("background").get(module);
                Object value = setting.getClass().getMethod("get").invoke(setting);
                if ("Glazed Default".equals(value)) cir.setReturnValue(false);
                return;
            }
        } catch (ReflectiveOperationException | RuntimeException ignored) {
            // Glazed changed under us: leave its background alone rather than break the menu.
        }
    }
}
