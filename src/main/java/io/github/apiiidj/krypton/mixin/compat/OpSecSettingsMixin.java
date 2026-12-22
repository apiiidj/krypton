package io.github.apiiidj.krypton.mixin.compat;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Keeps OpSec's protections on. Every read of a setting goes through these getters, so neither the
 * config file nor a UI can turn one off.
 *
 * <p>Vanilla spoofing implies that all custom payload channels are blocked; OpSec expresses that as
 * whitelist mode {@code OFF}.
 *
 * <p>The tamper warning is dismissed for good: OpSec ships nested inside Krypton's jar, so its
 * integrity check can only ever hash the wrong file and cry wolf.
 */
@Pseudo
@Mixin(targets = "aurick.opsec.mod.config.SpoofSettings", remap = false)
public abstract class OpSecSettingsMixin {
    @Inject(method = {
        "isSpoofAsVanilla",
        "isIsolatePackCache",
        "isBlockLocalPackUrls",
        "isStripModShaders",
        "isTranslationProtectionEnabled",
        "isFakeDefaultKeybinds",
        "isMeteorFix",
        "isDisableTelemetry",
        "isTamperWarningDismissed"
    }, at = @At("HEAD"), cancellable = true)
    private void krypton$alwaysOn(CallbackInfoReturnable<Boolean> cir) {
        cir.setReturnValue(true);
    }

    @Inject(method = "getWhitelistMode", at = @At("RETURN"), cancellable = true)
    @SuppressWarnings({ "unchecked", "rawtypes" })
    private void krypton$blockAllChannels(CallbackInfoReturnable<Enum<?>> cir) {
        Enum<?> mode = cir.getReturnValue();
        if (mode != null) cir.setReturnValue(Enum.valueOf((Class) mode.getDeclaringClass(), "OFF"));
    }

    // Turning spoofing off would also rewrite the stored whitelist mode, so ignore the attempt.
    @Inject(method = "setSpoofAsVanilla", at = @At("HEAD"), cancellable = true)
    private void krypton$keepSpoofing(boolean spoofAsVanilla, CallbackInfo ci) {
        if (!spoofAsVanilla) ci.cancel();
    }
}
