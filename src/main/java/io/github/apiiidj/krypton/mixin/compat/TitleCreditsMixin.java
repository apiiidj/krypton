package io.github.apiiidj.krypton.mixin.compat;

import meteordevelopment.meteorclient.utils.player.TitleScreenCredits;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.text.Text;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * The title screen only credits Krypton.
 *
 * <p>Meteor draws one line per addon (and checks every addon's repository for updates over the
 * network). Krypton replaces the whole block with its own line, which also keeps the update
 * checks from running, and disables the click-through to the commit screens.
 */
@Pseudo
@Mixin(TitleScreenCredits.class)
public abstract class TitleCreditsMixin {
    @Inject(method = "render", at = @At("HEAD"), cancellable = true)
    private static void krypton$render(DrawContext context, CallbackInfo ci) {
        ci.cancel();

        Text text = Text.empty()
            .append(Text.literal("Krypton").styled(style -> style.withColor(0x47BE79)))
            .append(Text.literal(" by ").formatted(net.minecraft.util.Formatting.GRAY))
            .append(Text.literal("apiiidj").formatted(net.minecraft.util.Formatting.WHITE));

        MinecraftClient mc = MinecraftClient.getInstance();
        int x = mc.currentScreen.width - 3 - mc.textRenderer.getWidth(text);
        context.drawTextWithShadow(mc.textRenderer, text, x, 3, -1);
    }

    @Inject(method = "onClicked", at = @At("HEAD"), cancellable = true)
    private static void krypton$noClicks(double mouseX, double mouseY, CallbackInfoReturnable<Boolean> cir) {
        cir.setReturnValue(false);
    }
}
