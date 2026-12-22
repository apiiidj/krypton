package io.github.apiiidj.krypton.gui;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParseException;
import net.fabricmc.loader.api.FabricLoader;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;

/** Panel positions and appearance, kept in {@code config/krypton/gui.json}. */
public final class GuiState {
    public static final class PanelState {
        /** Position in density-independent units, so it survives resolution changes. */
        public double x;
        public double y;
        public boolean placed;
        public boolean collapsed;
        /** Height limit of the default layout, in the same units; 0 for none. */
        public double limit;
    }

    private static final Logger LOG = LoggerFactory.getLogger("Krypton");
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static GuiState instance;

    public int accent;
    public double zoom = 1;
    public Map<String, PanelState> panels = new HashMap<>();

    public static GuiState get() {
        if (instance == null) instance = load();
        return instance;
    }

    public PanelState panel(String name) {
        return panels.computeIfAbsent(name, key -> new PanelState());
    }

    public Scheme.Accent accent() {
        return Scheme.ACCENTS[Math.floorMod(accent, Scheme.ACCENTS.length)];
    }

    public void save() {
        try {
            Files.createDirectories(file().getParent());
            Files.writeString(file(), GSON.toJson(this), StandardCharsets.UTF_8);
        } catch (IOException e) {
            LOG.warn("Could not save the GUI layout", e);
        }
    }

    private static Path file() {
        return FabricLoader.getInstance().getConfigDir().resolve("krypton").resolve("gui.json");
    }

    private static GuiState load() {
        if (Files.isRegularFile(file())) {
            try {
                GuiState state = GSON.fromJson(Files.readString(file(), StandardCharsets.UTF_8), GuiState.class);
                if (state != null) {
                    if (state.panels == null) state.panels = new HashMap<>();
                    return state;
                }
            } catch (IOException | JsonParseException e) {
                LOG.warn("Could not read the GUI layout, using the default one", e);
            }
        }

        return new GuiState();
    }
}
