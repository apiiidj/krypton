package io.github.apiiidj.krypton.mixin.compat;

import org.slf4j.LoggerFactory;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Meteor Rejects' {@code .kick shutdown} powers off the computer; Krypton disables that part. */
@Pseudo
@Mixin(targets = "anticope.rejects.commands.KickCommand", remap = false)
public abstract class RejectsKickCommandMixin {
    @Inject(method = "shutdown", at = @At("HEAD"), cancellable = true)
    private static void krypton$neverShutDown(CallbackInfo ci) {
        LoggerFactory.getLogger("Krypton").warn(".kick shutdown is disabled in Krypton: it would power off this computer");
        ci.cancel();
    }
}
