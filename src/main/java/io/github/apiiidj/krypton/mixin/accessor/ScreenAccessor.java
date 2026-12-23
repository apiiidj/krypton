package io.github.apiiidj.krypton.mixin.accessor;

import net.minecraft.client.gui.Drawable;
import net.minecraft.client.gui.Element;
import net.minecraft.client.gui.Selectable;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import java.util.List;

/** Access to Screen's widget lists and geometry, used to restyle vanilla screens. */
@Mixin(Screen.class)
public interface ScreenAccessor {
    @Accessor("children")
    List<Element> krypton$children();

    @Accessor("drawables")
    List<Drawable> krypton$drawables();

    @Accessor("selectables")
    List<Selectable> krypton$selectables();

    @Accessor("width")
    int krypton$width();

    @Accessor("height")
    int krypton$height();

    @Accessor("title")
    Text krypton$title();

    @Accessor("title")
    void krypton$setTitle(Text title);
}
