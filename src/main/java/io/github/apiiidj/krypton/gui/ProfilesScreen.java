package io.github.apiiidj.krypton.gui;

import io.github.apiiidj.krypton.gui.render.Icons;
import meteordevelopment.meteorclient.MeteorClient;
import meteordevelopment.meteorclient.systems.profiles.Profile;
import meteordevelopment.meteorclient.systems.profiles.Profiles;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.resource.language.I18n;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtElement;
import net.minecraft.nbt.NbtIo;
import org.lwjgl.BufferUtils;
import org.lwjgl.PointerBuffer;
import org.lwjgl.system.MemoryUtil;
import org.lwjgl.util.tinyfd.TinyFileDialogs;

import java.io.DataOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static meteordevelopment.meteorclient.MeteorClient.mc;

/** Meteor's profiles in Krypton's interface: save, load, edit, export, import, delete. */
public final class ProfilesScreen extends PanelScreen {
    private static final PointerBuffer FILTERS = createFilters();

    private final Set<Profile> armedSaves = new HashSet<>();
    private final Set<Profile> armedDeletes = new HashSet<>();

    public ProfilesScreen(Screen parent) {
        super(parent, "Profiles");
    }

    public static void open() {
        mc.setScreen(new ProfilesScreen(mc.currentScreen));
    }

    private static PointerBuffer createFilters() {
        PointerBuffer filters = BufferUtils.createPointerBuffer(1);
        ByteBuffer nbtFilter = MemoryUtil.memASCII("*.nbt");
        filters.put(nbtFilter);
        filters.rewind();
        return filters;
    }

    /** Shared with the export screen. */
    static PointerBuffer filters() {
        return FILTERS;
    }

    @Override
    protected double topHeight() {
        return ui.dp(26);
    }

    @Override
    protected void drawTop(double x, double y, double width) {
        double cursorX = x;
        chip("profiles.create", cursorX, y, ui.dp(26), I18n.translate("krypton.button.create"), true,
            () -> mc.setScreen(new ProfileEditScreen(this, new Profile(), true)));
        cursorX += chipWidth(I18n.translate("krypton.button.create")) + ui.dp(8);
        chip("profiles.import", cursorX, y, ui.dp(26), I18n.translate("krypton.button.import"), false, this::importProfile);
    }

    private void importProfile() {
        try {
            String file = TinyFileDialogs.tinyfd_openFileDialog("Select profile to import", null, FILTERS, null, false);
            if (file == null) return;

            File profileFile = new File(file);
            NbtCompound nbt = NbtIo.read(profileFile.toPath());

            Profile profile = new Profile();
            if (!profile.name.set(nbt.getString("name", profileFile.getName()))) return;

            File profileFolder = profile.getSafeFile();
            if (profileFolder == null) return;
            profileFolder.mkdirs();

            nbt.remove("name");
            for (Map.Entry<String, NbtElement> entry : nbt.entrySet()) {
                String filename = entry.getKey();
                if (!filename.endsWith(".nbt")) continue;
                if (filename.contains("/") || filename.contains("\\") || new File(filename).isAbsolute()) continue;

                switch (filename) {
                    case "hud.nbt" -> profile.hud.set(true);
                    case "macros.nbt" -> profile.macros.set(true);
                    case "modules.nbt" -> profile.modules.set(true);
                    default -> profile.waypoints.set(true);
                }

                File target = new File(profileFolder, filename).getCanonicalFile();
                if (!target.toPath().startsWith(profileFolder.toPath())) continue;
                NbtIo.write(entry.getValue(), new DataOutputStream(new FileOutputStream(target)));
            }

            Profiles.get().getAll().add(profile);
            Profiles.get().save();
        } catch (IOException e) {
            MeteorClient.LOG.error("Error importing profile", e);
        }
    }

    private List<Profile> profiles() {
        List<Profile> profiles = new ArrayList<>();
        for (Profile profile : Profiles.get()) profiles.add(profile);
        return profiles;
    }

    @Override
    protected double contentHeight() {
        List<Profile> profiles = profiles();
        return profiles.isEmpty() ? ui.dp(28) : profiles.size() * ui.dp(36);
    }

    @Override
    protected void drawBody(double x, double y, double width) {
        List<Profile> profiles = profiles();

        if (profiles.isEmpty()) {
            ui.text(ui.regular(11.5), I18n.translate("krypton.profiles.empty"), x + ui.dp(2), y + ui.dp(14), width, ui.scheme.onSurfaceVariant());
            return;
        }

        double top = y;
        for (Profile profile : profiles) {
            double rowH = ui.dp(36);
            boolean hover = ui.region("profiles:" + profile.name.get(), x, top, width, rowH, button -> {
            }, null);
            if (hover) ui.gfx.rect(x, top, width, rowH, ui.dp(8), Scheme.withAlpha(ui.scheme.onSurface(), 0.07));

            boolean saveArmed = armedSaves.contains(profile);
            boolean deleteArmed = armedDeletes.contains(profile);
            String save = confirmLabel(saveArmed, "krypton.button.save");
            String load = I18n.translate("krypton.button.load");
            String export = I18n.translate("krypton.button.export");
            String edit = I18n.translate("krypton.button.edit");

            double cursorX = x + width;
            double deleteSize = ui.dp(24);
            cursorX -= deleteSize;
            iconButton("profiles.remove:" + profile.name.get(), Icons.REMOVE,
                cursorX, top + (rowH - deleteSize) / 2, deleteSize,
                deleteArmed ? ui.scheme.primary() : ui.scheme.onSurfaceVariant(),
                confirmLabel(deleteArmed, "krypton.button.delete"),
                () -> {
                    if (deleteArmed) {
                        Profiles.get().remove(profile);
                        armedDeletes.remove(profile);
                    } else armedDeletes.add(profile);
                });
            cursorX -= ui.dp(6);

            cursorX -= chipWidth(edit);
            chip("profiles.edit:" + profile.name.get(), cursorX, top + (rowH - ui.dp(24)) / 2, ui.dp(24), edit, false,
                () -> mc.setScreen(new ProfileEditScreen(this, profile, false)));
            cursorX -= ui.dp(6);

            cursorX -= chipWidth(export);
            chip("profiles.export:" + profile.name.get(), cursorX, top + (rowH - ui.dp(24)) / 2, ui.dp(24), export, false,
                () -> mc.setScreen(new ProfileExportScreen(this, profile)));
            cursorX -= ui.dp(6);

            cursorX -= chipWidth(load);
            chip("profiles.load:" + profile.name.get(), cursorX, top + (rowH - ui.dp(24)) / 2, ui.dp(24), load, false, profile::load);
            cursorX -= ui.dp(6);

            cursorX -= chipWidth(save);
            chip("profiles.save:" + profile.name.get(), cursorX, top + (rowH - ui.dp(24)) / 2, ui.dp(24), save, false, () -> {
                if (saveArmed) {
                    profile.save();
                    armedSaves.remove(profile);
                } else armedSaves.add(profile);
            });

            ui.text(ui.medium(12), profile.name.get(), x + ui.dp(10), top + rowH / 2,
                cursorX - x - ui.dp(16), ui.scheme.onSurface());

            top += rowH;
        }
    }
}
