package io.github.apiiidj.krypton.gui;

import meteordevelopment.meteorclient.MeteorClient;
import meteordevelopment.meteorclient.settings.Setting;
import meteordevelopment.meteorclient.systems.profiles.Profile;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.resource.language.I18n;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtIo;
import org.lwjgl.glfw.GLFW;
import org.lwjgl.util.tinyfd.TinyFileDialogs;

import java.io.DataOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.nio.file.Path;
import java.util.List;

/** Choosing which parts of a profile to export to a file, then picking the file. */
public final class ProfileExportScreen extends PanelScreen {
    private final Profile profile;
    private final List<Setting<Boolean>> parts;

    public ProfileExportScreen(Screen parent, Profile profile) {
        super(parent, I18n.translate("krypton.button.export"));
        this.profile = profile;
        parts = List.of(
            profile.settings.get("hud", Boolean.class),
            profile.settings.get("macros", Boolean.class),
            profile.settings.get("modules", Boolean.class),
            profile.settings.get("waypoints", Boolean.class)
        );
    }

    @Override
    protected double panelWidth() {
        return 420;
    }

    @Override
    protected double topHeight() {
        return ui.dp(26);
    }

    @Override
    protected void drawTop(double x, double y, double width) {
        chip("profile.export", x, y, ui.dp(26), I18n.translate("krypton.button.export"), true, this::exportProfile);
    }

    @Override
    protected double contentHeight() {
        return parts.size() * ui.dp(23) + ui.dp(8);
    }

    @Override
    protected void drawBody(double x, double y, double width) {
        double top = y;
        for (Setting<Boolean> part : parts) {
            double rowH = ui.dp(23);
            boolean hover = ui.region("profile.part:" + part.name, x, top, width, rowH, button -> {
                if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT) part.set(!part.get());
            }, part.description);

            ui.text(ui.regular(11.5), part.title, x + ui.dp(2), top + rowH / 2, width - ui.dp(40),
                hover ? ui.scheme.onSurface() : ui.scheme.onSurfaceVariant());
            switchVisual("profile.part.switch:" + part.name, x + width - ui.dp(28), top + ui.dp(3.5), part.get());

            top += rowH;
        }
    }

    private void exportProfile() {
        String path = TinyFileDialogs.tinyfd_saveFileDialog("Save profile", profile.name.get(), ProfilesScreen.filters(), null);
        if (path == null) return;

        Path destination = Path.of(path.endsWith(".nbt") ? path : path + ".nbt");
        NbtCompound nbt = new NbtCompound();
        nbt.putString("name", profile.name.get());

        try {
            for (File file : profile.getFile().listFiles()) {
                if (file.getName().equals("hud.nbt") && parts.get(0).get()
                    || file.getName().equals("macros.nbt") && parts.get(1).get()
                    || file.getName().equals("modules.nbt") && parts.get(2).get()
                    || file.getName().endsWith(".nbt") && parts.get(3).get()) {
                    nbt.put(file.getName(), NbtIo.read(file.toPath()));
                }
            }
            NbtIo.write(nbt, new DataOutputStream(new FileOutputStream(destination.toFile())));
        } catch (Exception e) {
            MeteorClient.LOG.error("Error serialising profile {} to a file", profile.name.get(), e);
        }

        close();
    }
}
