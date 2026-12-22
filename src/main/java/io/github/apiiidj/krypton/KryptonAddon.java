package io.github.apiiidj.krypton;

import io.github.apiiidj.krypton.gui.ClickGui;
import meteordevelopment.meteorclient.MeteorClient;
import meteordevelopment.meteorclient.addons.MeteorAddon;
import meteordevelopment.meteorclient.events.meteor.KeyEvent;
import meteordevelopment.meteorclient.events.meteor.MouseClickEvent;
import meteordevelopment.meteorclient.utils.Utils;
import meteordevelopment.meteorclient.utils.misc.input.KeyAction;
import meteordevelopment.orbit.EventHandler;

import static meteordevelopment.meteorclient.MeteorClient.mc;

public final class KryptonAddon extends MeteorAddon {
    @Override
    public void onInitialize() {
        MeteorClient.EVENT_BUS.subscribe(this);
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
