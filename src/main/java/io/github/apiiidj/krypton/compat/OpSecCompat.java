package io.github.apiiidj.krypton.compat;

import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.gui.screen.Screen;
import org.slf4j.LoggerFactory;

import java.lang.reflect.Method;

/** Access to OpSec without compiling against it. */
public final class OpSecCompat {
    private OpSecCompat() {
    }

    /** Translation keys of the switches that Krypton forces on. */
    private static final String[] FORCED_OPTIONS = {
        "spoofAsVanilla", "isolatePackCache", "blockLocalPackUrls", "stripModShaders",
        "keyResolutionSpoofing", "fakeDefaultKeybinds", "meteorFix", "disableTelemetry"
    };

    public static boolean isAvailable() {
        return FabricLoader.getInstance().isModLoaded("opsec");
    }

    /** Whether a button label of the OpSec screen belongs to a forced setting. */
    public static boolean isForcedOption(String label) {
        try {
            Method translate = Class.forName("aurick.opsec.mod.lang.OpsecLang").getMethod("tr", String.class, Object[].class);

            for (String option : FORCED_OPTIONS) {
                if (label.equals(translate.invoke(null, "opsec.option." + option, new Object[0]))) return true;
            }
        } catch (ReflectiveOperationException e) {
            LoggerFactory.getLogger("Krypton").warn("Could not read OpSec's labels", e);
        }

        return false;
    }

    public static Screen createConfigScreen(Screen parent) {
        try {
            return (Screen) Class.forName("aurick.opsec.mod.config.OpsecConfigScreen")
                .getConstructor(Screen.class)
                .newInstance(parent);
        } catch (ReflectiveOperationException e) {
            LoggerFactory.getLogger("Krypton").error("Could not open the OpSec settings", e);
            return parent;
        }
    }
}
