package io.github.apiiidj.krypton.test;

import io.github.apiiidj.krypton.gui.BaseMapScreen;
import io.github.apiiidj.krypton.gui.ClickGui;
import io.github.apiiidj.krypton.modules.BaseFinder;
import meteordevelopment.meteorclient.gui.tabs.Tab;
import meteordevelopment.meteorclient.gui.tabs.Tabs;
import meteordevelopment.meteorclient.gui.tabs.builtin.PathManagerTab;
import meteordevelopment.meteorclient.systems.modules.Module;
import meteordevelopment.meteorclient.systems.modules.Modules;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.TitleScreen;
import net.minecraft.client.gui.screen.multiplayer.MultiplayerScreen;
import io.github.apiiidj.krypton.mixin.accessor.ButtonWidgetAccessor;
import io.github.apiiidj.krypton.mixin.accessor.ScreenAccessor;
import net.minecraft.client.gui.Element;
import net.minecraft.client.gui.ParentElement;
import net.minecraft.client.gui.screen.world.CreateWorldScreen;
import net.minecraft.client.gui.screen.world.SelectWorldScreen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.resource.language.I18n;
import java.util.ArrayDeque;
import net.minecraft.text.Text;
import net.minecraft.client.input.CharInput;
import net.minecraft.client.util.ScreenshotRecorder;
import net.minecraft.client.util.Window;
import org.lwjgl.glfw.GLFW;
import org.slf4j.LoggerFactory;

import java.io.File;
import java.lang.reflect.Constructor;
import java.util.ArrayList;
import java.util.List;

/**
 * Scripted GUI tour used by CI (-Dkrypton.screenshots=true): opens the menu, expands a module,
 * types a search and saves a screenshot of each state, then stops the game.
 */
public final class ScreenshotTest {
    private static final int MAX_TICK = 20 * 600;
    private static final List<Runnable> QUEUE = new ArrayList<>();

    private static int tick;
    private static boolean done;
    private static boolean hudShot;
    private static boolean guiOpened;
    private static boolean worldStarted;
    private static int hudReadyTicks;
    private static ClickGui clickGui;

    private ScreenshotTest() {
    }

    public static void install() {
        ClientTickEvents.END_CLIENT_TICK.register(ScreenshotTest::onTick);
    }

    private static void onTick(MinecraftClient client) {
        if (done) return;
        tick++;

        try {
            if (!worldStarted && client.player == null) {
                tryStartWorld(client);
            }

            if (!hudShot && client.player != null && client.world != null) {
                // Dismiss any auto-opened screen (e.g. Minecraft's narrator onboarding)
                // so the plain HUD is visible, then wait for terrain loading to finish
                // before capturing the plain HUD (Active Modules list).
                if (client.currentScreen != null && !(client.currentScreen instanceof ClickGui)) {
                    client.setScreen(null);
                }
                if (client.currentScreen == null && ++hudReadyTicks >= 30) {
                    hudShot = true;
                    screenshot(client, "00-hud");
                    // Restart the tour clock now that a world is loaded.
                    tick = 0;
                }
            }

            if (!hudShot) {
                // Tour schedule starts only after world boot + HUD capture (tick resets there).
            } else if (tick >= 10 && !guiOpened) {
                guiOpened = true;
                // Smoke test: Base Finder scans the fresh world in the background.
                Modules.get().getAll().stream()
                    .filter(m -> m instanceof BaseFinder)
                    .forEach(m -> m.enable());
                ClickGui.open();
                if (client.currentScreen instanceof ClickGui gui) clickGui = gui;
                at(35, () -> screenshot(client, "01-overview"));
            } else if (tick == 45) {
                // Search first: Kill Aura sits below the fold of its (long) category panel.
                type(client, "kill");
                at(20, () -> {
                    Module killAura = findKillAura();
                    if (killAura == null) {
                        LoggerFactory.getLogger("Krypton").warn("Kill Aura module not found, skipping expansion shot");
                    } else if (client.currentScreen instanceof ClickGui gui) {
                        double[] center = gui.moduleRowCenter(killAura);
                        if (center == null) {
                            LoggerFactory.getLogger("Krypton").warn("Kill Aura row is not on screen, skipping expansion shot");
                        } else {
                            moveCursor(client, center[0], center[1]);
                            at(3, () -> click(client, center[0], center[1], GLFW.GLFW_MOUSE_BUTTON_RIGHT));
                        }
                    }
                });
                at(55, () -> screenshot(client, "02-expanded"));
            } else if (tick == 115) {
                if (client.currentScreen instanceof ClickGui gui) {
                    double[] clear = gui.searchClearCenter();
                    if (clear != null) {
                        moveCursor(client, clear[0], clear[1]);
                        click(client, clear[0], clear[1], GLFW.GLFW_MOUSE_BUTTON_LEFT);
                    }
                }
                at(10, () -> type(client, "elytra"));
                at(40, () -> screenshot(client, "03-search"));
            } else if (tick == 175) {
                // Clear the elytra search, prove loose search matching on "base finder",
                // then tour the reskinned Baritone and OpSec screens.
                clearSearch(client);
                at(10, () -> type(client, "base finder"));
                at(35, () -> screenshot(client, "11-search2"));
                at(40, () -> clearSearch(client));
                at(45, () -> clickNav(client, baritoneNavId()));
                at(75, () -> screenshot(client, "04-baritone"));
                at(80, () -> {
                    if (clickGui != null) client.setScreen(clickGui);
                });
                at(85, () -> clickNav(client, "opsec"));
                at(115, () -> screenshot(client, "05-opsec"));
            } else if (tick == 295) {
                if (clickGui != null) client.setScreen(clickGui);
            } else if (tick == 310) {
                clickNav(client, tabNavId("Friends"));
                at(35, () -> screenshot(client, "06-friends"));
            } else if (tick == 355) {
                if (clickGui != null) client.setScreen(clickGui);
                at(10, () -> clickNav(client, tabNavId("Config")));
                at(45, () -> screenshot(client, "07-config"));
            } else if (tick == 410) {
                if (clickGui != null) client.setScreen(clickGui);
                at(10, () -> clickNav(client, tabNavId("HUD")));
                at(45, () -> screenshot(client, "08-hud"));
            } else if (tick == 465) {
                if (clickGui != null) client.setScreen(clickGui);
                at(10, () -> clickNav(client, tabNavId("Macros")));
                at(45, () -> screenshot(client, "09-macros"));
            } else if (tick == 520) {
                if (clickGui != null) client.setScreen(clickGui);
                at(10, () -> clickNav(client, tabNavId("Profiles")));
                at(45, () -> screenshot(client, "10-profiles"));
            } else if (tick == 575) {
                client.setScreen(new TitleScreen(true));
                at(30, () -> screenshot(client, "12-title"));
                at(35, () -> client.setScreen(new Screen(Text.empty()) {
                }));
                at(38, () -> {
                    if (client.currentScreen != null) client.currentScreen.close();
                });
                at(60, () -> screenshot(client, "13-hud"));
                at(65, () -> client.setScreen(new MultiplayerScreen(null)));
                at(105, () -> screenshot(client, "14-servers"));
                at(120, () -> client.setScreen(new BaseMapScreen(client.currentScreen)));
                at(145, () -> screenshot(client, "15-basemap"));
                at(160, () -> finish(client));
            }

            if (!QUEUE.isEmpty()) {
                List<Runnable> steps = new ArrayList<>(QUEUE);
                QUEUE.clear();
                for (Runnable step : steps) {
                    try {
                        step.run();
                    } catch (Throwable t) {
                        LoggerFactory.getLogger("Krypton").error("Screenshot step failed, continuing", t);
                    }
                }
            }
        } catch (Throwable t) {
            LoggerFactory.getLogger("Krypton").error("Screenshot test failed, stopping", t);
            finish(client);
        }

        if (tick > MAX_TICK) finish(client);
    }

    /**
     * Boots a singleplayer world through the vanilla create-world flow so the
     * in-world HUD (Active Modules list) actually renders for the proof shot.
     * Retried every tick until the create-new-world button has been pressed.
     */
    private static void tryStartWorld(MinecraftClient client) {
        try {
            Screen screen = client.currentScreen;
            if (screen instanceof TitleScreen title) {
                LoggerFactory.getLogger("Krypton").info("Screenshot tour: opening world select");
                client.setScreen(new SelectWorldScreen(title));
            } else if (screen instanceof SelectWorldScreen) {
                if (pressButton(screen, "selectWorld.create")) {
                    LoggerFactory.getLogger("Krypton").info("Screenshot tour: opening create world");
                }
            } else if (screen instanceof CreateWorldScreen) {
                if (pressButton(screen, "createWorld.create", "selectWorld.create")) {
                    LoggerFactory.getLogger("Krypton").info("Screenshot tour: creating world");
                    worldStarted = true;
                }
            } else if (screen != null && screen.getClass().getSimpleName().contains("Onboarding")) {
                // First-launch narrator/accessibility onboarding replaces the title
                // screen; skip straight to the title so the flow can proceed.
                client.setScreen(new TitleScreen(true));
            }
        } catch (Throwable t) {
            LoggerFactory.getLogger("Krypton").warn("World boot step failed, retrying", t);
        }
    }

    private static boolean pressButton(Screen screen, String... keys) {
        ButtonWidget button = findButton(screen, keys);
        if (button == null) return false;
        ((ButtonWidgetAccessor) button).krypton$onPress().onPress(button);
        return true;
    }

    private static ButtonWidget findButton(Screen screen, String... keys) {
        ArrayDeque<Element> queue = new ArrayDeque<>(((ScreenAccessor) screen).krypton$children());
        while (!queue.isEmpty()) {
            Element element = queue.removeFirst();
            if (element instanceof ButtonWidget button) {
                String text = button.getMessage().getString();
                for (String key : keys) {
                    if (I18n.translate(key).equals(text)) return button;
                }
                if ("Create New World".equals(text)) return button;
            }
            if (element instanceof ParentElement parent) {
                queue.addAll(parent.children());
            }
        }
        return null;
    }

    /** Runs a step after the given number of ticks (counted from the next call). */
    private static int scheduledAt = -1;

    private static void at(int delayTicks, Runnable step) {
        QUEUE.add(new Delayed(tick + delayTicks, step));
    }

    private static final class Delayed implements Runnable {
        private final int atTick;
        private final Runnable step;

        private Delayed(int atTick, Runnable step) {
            this.atTick = atTick;
            this.step = step;
        }

        @Override
        public void run() {
            if (tick >= atTick) step.run();
            else QUEUE.add(this);
        }
    }

    private static void finish(MinecraftClient client) {
        if (done) return;
        done = true;
        client.stop();
    }

    private static void clearSearch(MinecraftClient client) {
        if (client.currentScreen instanceof ClickGui gui) {
            double[] clear = gui.searchClearCenter();
            if (clear != null) {
                moveCursor(client, clear[0], clear[1]);
                click(client, clear[0], clear[1], GLFW.GLFW_MOUSE_BUTTON_LEFT);
            }
        }
    }

    private static void clickNav(MinecraftClient client, String id) {
        if (id == null || !(client.currentScreen instanceof ClickGui gui)) return;

        double[] center = gui.navItemCenter(id);
        if (center == null) {
            LoggerFactory.getLogger("Krypton").warn("Nav item {} is not on screen, skipping", id);
            return;
        }
        click(client, center[0], center[1], GLFW.GLFW_MOUSE_BUTTON_LEFT);
    }

    private static String baritoneNavId() {
        for (Tab tab : Tabs.get()) {
            if (tab instanceof PathManagerTab) return "tab:" + tab.name;
        }
        return null;
    }

    private static String tabNavId(String name) {
        for (Tab tab : Tabs.get()) {
            if (tab.name.equals(name)) return "tab:" + tab.name;
        }
        return null;
    }

    private static Module findKillAura() {
        Module module = Modules.get().get("kill-aura");
        if (module != null) return module;

        for (Module candidate : Modules.get().getAll()) {
            if (candidate.title.toLowerCase().contains("kill")) return candidate;
        }
        return null;
    }

    private static void screenshot(MinecraftClient client, String name) {
        File dir = new File("screenshots");
        dir.mkdirs();
        ScreenshotRecorder.saveScreenshot(dir, name, client.getFramebuffer(), 1, message -> {
        });
        LoggerFactory.getLogger("Krypton").info("Saved screenshot {} in {}", name, dir.getAbsolutePath());
    }

    /** Moves the real cursor; the GUI reads the cursor position, not the click coordinates. */
    private static void moveCursor(MinecraftClient client, double framebufferX, double framebufferY) {
        Window window = client.getWindow();
        double windowX = framebufferX * window.getWidth() / (double) window.getFramebufferWidth();
        double windowY = framebufferY * window.getHeight() / (double) window.getFramebufferHeight();
        GLFW.glfwSetCursorPos(window.getHandle(), windowX, windowY);
        setMousePosition(client, windowX, windowY);
        if (client.currentScreen != null) client.currentScreen.mouseMoved(windowX, windowY);
    }

    /** GLFW warps are not always picked up under a virtual display, so set the fields directly. */
    private static void setMousePosition(MinecraftClient client, double windowX, double windowY) {
        try {
            var mouse = client.mouse.getClass();
            var x = mouse.getDeclaredField("x");
            x.setAccessible(true);
            x.setDouble(client.mouse, windowX);
            var y = mouse.getDeclaredField("y");
            y.setAccessible(true);
            y.setDouble(client.mouse, windowY);
        } catch (ReflectiveOperationException e) {
            LoggerFactory.getLogger("Krypton").warn("Could not set the test mouse position", e);
        }
    }

    private static void click(MinecraftClient client, double framebufferX, double framebufferY, int button) {
        if (client.currentScreen == null) return;

        // The GUI reads the polled cursor fields, which GLFW may have reset since moveCursor.
        moveCursor(client, framebufferX, framebufferY);
        Click click = newClick(framebufferX, framebufferY, button);
        client.currentScreen.mouseClicked(click, false);
        client.currentScreen.mouseReleased(click);
    }

    private static void type(MinecraftClient client, String text) {
        if (client.currentScreen == null) return;

        for (char c : text.toCharArray()) {
            client.currentScreen.charTyped(newCharInput(c, 0));
        }
    }

    // Click and CharInput are records whose canonical constructors are not part of the mappings.

    private static Click newClick(double x, double y, int button) {
        try {
            var components = Click.class.getRecordComponents();
            Class<?>[] types = new Class<?>[components.length];
            Object[] args = new Object[components.length];
            int doubles = 0;

            for (int i = 0; i < components.length; i++) {
                types[i] = components[i].getType();
                args[i] = switch (types[i].getName()) {
                    case "double" -> doubles++ == 0 ? x : y;
                    case "float" -> doubles++ == 0 ? (float) x : (float) y;
                    case "int" -> button;
                    case "long" -> 0L;
                    case "net.minecraft.client.input.MouseInput" -> newMouseInput(button);
                    default -> null;
                };
            }

            Constructor<Click> ctor = Click.class.getDeclaredConstructor(types);
            ctor.setAccessible(true);
            return ctor.newInstance(args);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("Could not build a Click", e);
        }
    }

    private static Object newMouseInput(int button) throws ReflectiveOperationException {
        Class<?> mouseInput = Class.forName("net.minecraft.client.input.MouseInput");
        var components = mouseInput.getRecordComponents();

        if (components != null) {
            Class<?>[] types = new Class<?>[components.length];
            Object[] args = new Object[components.length];
            for (int i = 0; i < components.length; i++) {
                types[i] = components[i].getType();
                args[i] = i == 0 ? button : 0;
            }
            Constructor<?> ctor = mouseInput.getDeclaredConstructor(types);
            ctor.setAccessible(true);
            return ctor.newInstance(args);
        }

        for (Constructor<?> ctor : mouseInput.getDeclaredConstructors()) {
            if (ctor.getParameterCount() > 0 && ctor.getParameterTypes()[0] == int.class) {
                Object[] args = new Object[ctor.getParameterCount()];
                args[0] = button;
                for (int i = 1; i < args.length; i++) args[i] = 0;
                ctor.setAccessible(true);
                return ctor.newInstance(args);
            }
        }
        throw new IllegalStateException("No usable MouseInput constructor");
    }

    private static CharInput newCharInput(int codepoint, int modifiers) {
        try {
            var components = CharInput.class.getRecordComponents();
            Class<?>[] types = new Class<?>[components.length];
            Object[] args = new Object[components.length];

            for (int i = 0; i < components.length; i++) {
                types[i] = components[i].getType();
                args[i] = switch (types[i].getName()) {
                    case "int" -> i == 0 ? codepoint : modifiers;
                    default -> null;
                };
            }

            Constructor<CharInput> ctor = CharInput.class.getDeclaredConstructor(types);
            ctor.setAccessible(true);
            return ctor.newInstance(args);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("Could not build a CharInput", e);
        }
    }
}
