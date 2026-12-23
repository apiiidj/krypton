package io.github.apiiidj.krypton.mixin.compat;

import meteordevelopment.meteorclient.utils.player.ChatUtils;
import net.minecraft.util.Formatting;
import net.minecraft.text.Style;
import net.minecraft.text.Text;
import net.minecraft.text.TextColor;
import net.minecraft.util.Pair;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.List;
import java.util.function.Supplier;

/**
 * Chat feedback in Krypton says {@code [Krypton]} instead of {@code [Meteor]}.
 *
 * <p>{@link ChatUtils#getPrefix()} is replicated with the Krypton prefix as the
 * default: packages that registered a custom prefix keep it, everything else
 * (Meteor itself and addons without one) reports as Krypton.
 */
@Mixin(ChatUtils.class)
public abstract class ChatPrefixMixin {
    @Shadow
    private static List<Pair<String, Supplier<Text>>> customPrefixes;

    @Shadow
    private static String forcedPrefixClassName;

    @Unique
    private static Text krypton$prefix() {
        return Text.empty()
            .setStyle(Style.EMPTY.withFormatting(Formatting.GRAY))
            .append("[")
            .append(Text.literal("Krypton").setStyle(Style.EMPTY.withColor(TextColor.fromRgb(0x47BE79))))
            .append("] ");
    }

    @Inject(method = "getPrefix", at = @At("HEAD"), cancellable = true)
    private static void kryptonPrefix(CallbackInfoReturnable<Text> cir) {
        if (customPrefixes.isEmpty()) {
            forcedPrefixClassName = null;
            cir.setReturnValue(krypton$prefix());
            return;
        }

        boolean foundChatUtils = false;
        String className = null;

        if (forcedPrefixClassName != null) {
            className = forcedPrefixClassName;
            forcedPrefixClassName = null;
        } else {
            for (StackTraceElement element : Thread.currentThread().getStackTrace()) {
                if (foundChatUtils) {
                    if (!element.getClassName().equals(ChatUtils.class.getName())) {
                        className = element.getClassName();
                        break;
                    }
                } else if (element.getClassName().equals(ChatUtils.class.getName())) {
                    foundChatUtils = true;
                }
            }
        }

        if (className == null) {
            cir.setReturnValue(krypton$prefix());
            return;
        }

        for (Pair<String, Supplier<Text>> pair : customPrefixes) {
            if (className.startsWith(pair.getLeft())) {
                Text prefix = pair.getRight().get();
                cir.setReturnValue(prefix != null ? prefix : krypton$prefix());
                return;
            }
        }

        cir.setReturnValue(krypton$prefix());
    }

    @Inject(method = "getMeteorPrefix", at = @At("HEAD"), cancellable = true)
    private static void kryptonMeteorPrefix(CallbackInfoReturnable<Text> cir) {
        cir.setReturnValue(krypton$prefix());
    }
}
