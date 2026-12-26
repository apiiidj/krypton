package io.github.apiiidj.krypton;

import io.github.apiiidj.krypton.gui.BaseMapScreen;
import io.github.apiiidj.krypton.gui.ClickGui;
import io.github.apiiidj.krypton.modules.ActiveModules;
import io.github.apiiidj.krypton.modules.BaseFinder;
import meteordevelopment.meteorclient.MeteorClient;
import meteordevelopment.meteorclient.addons.MeteorAddon;
import meteordevelopment.meteorclient.events.meteor.KeyEvent;
import meteordevelopment.meteorclient.events.meteor.MouseClickEvent;
import meteordevelopment.meteorclient.systems.modules.Category;
import meteordevelopment.meteorclient.systems.modules.Modules;
import meteordevelopment.meteorclient.utils.Utils;
import meteordevelopment.meteorclient.utils.misc.input.KeyAction;
import meteordevelopment.orbit.EventHandler;

import static meteordevelopment.meteorclient.MeteorClient.mc;

public final class KryptonAddon extends MeteorAddon {
    public static final Category CATEGORY = new Category("Krypton");

    @Override
    public void onRegisterCategories() {
        Modules.registerCategory(CATEGORY);
    }

    @Override
    public void onInitialize() {
        // Orbit needs a lambda factory for the modules subpackage, like Meteor registers for addons.
        try {
            MeteorClient.EVENT_BUS.registerLambdaFactory("io.github.apiiidj.krypton.modules", (lookupInMethod, klass) -> (java.lang.invoke.MethodHandles.Lookup) lookupInMethod.invoke(null, klass, java.lang.invoke.MethodHandles.lookup()));
        } catch (Throwable ignored) {
        }

        MeteorClient.EVENT_BUS.subscribe(this);

        ActiveModules activeModules = new ActiveModules(CATEGORY);
        Modules.get().add(activeModules);
        activeModules.enable();

        Modules.get().add(new BaseFinder(CATEGORY));
        Modules.get().add(new BaseMapScreen.Opener(CATEGORY));
    }

    @Override
    public String getPackage() {
        return "io.github.apiiidj.krypton";
    }

    @EventHandler
    private void onKey(KeyEvent event) {
        if (event.action == KeyAction.Press && KryptonClient.openKey().matchesKey(event.input) && Utils.canOpenGui()) {
            ClickGui.open();
            event.cancel();
        }
    }

    @EventHandler
    private void onMouseClick(MouseClickEvent event) {
        if (event.action == KeyAction.Press && mc.currentScreen == null && KryptonClient.openKey().matchesMouse(event.click)) {
            ClickGui.open();
            event.cancel();
        }
    }
}
