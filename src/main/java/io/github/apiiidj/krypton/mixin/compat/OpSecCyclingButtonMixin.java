package io.github.apiiidj.krypton.mixin.compat;

import io.github.apiiidj.krypton.compat.OpSecCompat;
import net.minecraft.client.gui.tooltip.Tooltip;
import net.minecraft.client.gui.widget.CyclingButtonWidget;
import net.minecraft.text.Text;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Greys out OpSec's switches that Krypton forces on (see {@link OpSecSettingsMixin}), so the
 * settings screen does not pretend they can be turned off. Matching is by the button's label,
 * which is OpSec's translated option name.
 */
@Mixin(value = CyclingButtonWidget.Builder.class)
public abstract class OpSecCyclingButtonMixin {
    @Inject(method = "build", at = @At("RETURN"))
    @SuppressWarnings({ "rawtypes", "unchecked" })
    private void krypton$lockForcedOptions(int x, int y, int width, int height, Text name,
                                           CyclingButtonWidget.UpdateCallback callback,
                                           CallbackInfoReturnable<CyclingButtonWidget> cir) {
        if (!OpSecCompat.isAvailable()) return;

        CyclingButtonWidget button = cir.getReturnValue();
        if (button != null && OpSecCompat.isForcedOption(name.getString())) {
            button.active = false;
            button.setTooltip(Tooltip.of(Text.translatable("krypton.opsec.locked")));
        }
    }
}
