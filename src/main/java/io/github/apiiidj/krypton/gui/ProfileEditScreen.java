package io.github.apiiidj.krypton.gui;

import meteordevelopment.meteorclient.systems.profiles.Profile;
import meteordevelopment.meteorclient.systems.profiles.Profiles;
import meteordevelopment.meteorclient.utils.Utils;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.resource.language.I18n;

import java.util.ArrayList;
import java.util.List;

/** Creating or editing a profile: Meteor's own profile settings, drawn with Krypton's setting views. */
public final class ProfileEditScreen extends PanelScreen {
    private final Profile profile;
    private final boolean isNew;

    public ProfileEditScreen(Screen parent, Profile profile, boolean isNew) {
        super(parent, I18n.translate(isNew ? "krypton.profiles.new" : "krypton.profiles.edit"));
        this.profile = profile;
        this.isNew = isNew;
        profile.settings.onActivated();
    }

    @Override
    protected double topHeight() {
        return ui.dp(26);
    }

    @Override
    protected void drawTop(double x, double y, double width) {
        chip("profile.save", x, y, ui.dp(26), I18n.translate(isNew ? "krypton.button.create" : "krypton.button.save"), true, this::saveProfile);
    }

    @Override
    protected double contentHeight() {
        return settings.height(profile.settings, setting -> true);
    }

    @Override
    protected void drawBody(double x, double y, double width) {
        settings.drawGroups(profile.settings, setting -> true, x, y, width);
    }

    private void saveProfile() {
        // The same validation as Meteor's profile editor.
        if (profile.getSafeFile() == null) return;

        if (isNew) {
            for (Profile existing : Profiles.get()) {
                if (profile.equals(existing)) return;
            }
        }

        List<String> valid = new ArrayList<>();
        for (String address : profile.loadOnJoin.get()) {
            if (Utils.resolveAddress(address)) valid.add(address);
        }
        profile.loadOnJoin.set(valid);

        if (isNew) Profiles.get().add(profile);
        else Profiles.get().save();

        close();
    }
}
