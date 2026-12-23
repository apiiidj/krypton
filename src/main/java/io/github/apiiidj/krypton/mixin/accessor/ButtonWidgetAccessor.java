package io.github.apiiidj.krypton.mixin.accessor;

import net.minecraft.client.gui.widget.ButtonWidget;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Exposes a vanilla button's press action so its widget can be restyled. */
@Mixin(ButtonWidget.class)
public interface ButtonWidgetAccessor {
    @Accessor("onPress")
    ButtonWidget.PressAction krypton$onPress();
}
