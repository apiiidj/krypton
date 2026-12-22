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

    /** Opens OpSec's own screen on the given tab (used for the Accounts tab, which Krypton delegates). */
    public static Screen createConfigScreen(Screen parent, int tab) {
        try {
            return (Screen) Class.forName("aurick.opsec.mod.config.OpsecConfigScreen")
                .getConstructor(Screen.class, int.class)
                .newInstance(parent, tab);
        } catch (ReflectiveOperationException e) {
            LoggerFactory.getLogger("Krypton").error("Could not open the OpSec settings", e);
            return parent;
        }
    }

    // Reflective access to OpSec's settings object (SpoofSettings), for Krypton's own OpSec screen.

    private static volatile Object settings;

    /** The live {@code SpoofSettings} instance, or null when OpSec is not there. */
    public static Object settings() {
        Object current = settings;
        if (current != null) return current;

        try {
            Object config = Class.forName("aurick.opsec.mod.config.OpsecConfig")
                .getMethod("getInstance")
                .invoke(null);
            current = config.getClass().getMethod("getSettings").invoke(config);
            settings = current;
        } catch (ReflectiveOperationException e) {
            LoggerFactory.getLogger("Krypton").warn("Could not reach the OpSec settings", e);
        }
        return current;
    }

    private static Object call(Object target, String method) {
        if (target == null) return null;

        try {
            return target.getClass().getMethod(method).invoke(target);
        } catch (ReflectiveOperationException e) {
            LoggerFactory.getLogger("Krypton").warn("OpSec call {} failed", method, e);
            return null;
        }
    }

    private static void call(Object target, String method, Object argument) {
        if (target == null || argument == null) return;

        try {
            // OpSec's setters take primitive booleans, so Boolean.class would never match.
            Class<?> type = argument instanceof Boolean ? boolean.class : argument.getClass();
            target.getClass().getMethod(method, type).invoke(target, argument);
        } catch (ReflectiveOperationException e) {
            LoggerFactory.getLogger("Krypton").warn("OpSec call {} failed", method, e);
        }
    }

    public static boolean bool(Object settings, String getter) {
        Object value = call(settings, getter);
        return value instanceof Boolean bool && bool;
    }

    public static void setBool(Object settings, String setter, boolean value) {
        call(settings, setter, value);
    }

    public static Enum<?> enumValue(Object settings, String getter) {
        Object value = call(settings, getter);
        return value instanceof Enum<?> enumValue ? enumValue : null;
    }

    public static void setEnum(Object settings, String setter, Enum<?> value) {
        if (value != null) call(settings, setter, value);
    }

    /** Persists the OpSec settings, the way OpSec's own screen does after every change. */
    public static void save() {
        try {
            Object config = Class.forName("aurick.opsec.mod.config.OpsecConfig")
                .getMethod("getInstance")
                .invoke(null);
            config.getClass().getMethod("save").invoke(config);
        } catch (ReflectiveOperationException e) {
            LoggerFactory.getLogger("Krypton").warn("Could not save the OpSec settings", e);
        }
    }

    /** Flushes OpSec's resource pack caches (the "Clear cache" button of its screen). */
    public static void clearCache() {
        try {
            Class.forName("aurick.opsec.mod.protection.ResourcePackGuard")
                .getMethod("clearAllCaches")
                .invoke(null);
        } catch (ReflectiveOperationException e) {
            LoggerFactory.getLogger("Krypton").warn("Could not clear the OpSec pack cache", e);
        }
    }

    /** OpSec's own localized label for a translation key, falling back to the key itself. */
    public static String label(String key) {
        try {
            Object value = Class.forName("aurick.opsec.mod.lang.OpsecLang")
                .getMethod("tr", String.class, Object[].class)
                .invoke(null, key, new Object[0]);
            // OpSec's strings carry legacy § formatting for its vanilla widgets; Krypton's
            // font renderer would print the codes literally, so strip them here.
            return value != null ? value.toString().replaceAll("§.", "") : key;
        } catch (ReflectiveOperationException e) {
            return key;
        }
    }
}
