package io.github.apiiidj.krypton.compat;

import com.bawnorton.mixinsquared.api.MixinCanceller;

import java.util.List;

/**
 * OpSec replaces Meteor's sign-editor mixin, which gives the client away to servers. OpSec only
 * cancels it when its config file says so, so this cancels it unconditionally.
 */
public final class KryptonMixinCanceller implements MixinCanceller {
    @Override
    public boolean shouldCancel(List<String> targetClassNames, String mixinClassName) {
        return mixinClassName.equals("meteordevelopment.meteorclient.mixin.AbstractSignEditScreenMixin");
    }
}
