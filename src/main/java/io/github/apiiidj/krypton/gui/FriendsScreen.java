package io.github.apiiidj.krypton.gui;

import meteordevelopment.meteorclient.systems.friends.Friend;
import meteordevelopment.meteorclient.systems.friends.Friends;
import meteordevelopment.meteorclient.utils.network.MeteorExecutor;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.input.CharInput;
import net.minecraft.client.input.KeyInput;
import net.minecraft.client.resource.language.I18n;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import static meteordevelopment.meteorclient.MeteorClient.mc;

/** Meteor's friends list in Krypton's interface: type to filter, Enter (or the button) to add. */
public final class FriendsScreen extends PanelScreen {
    private String input = "";

    public FriendsScreen(Screen parent) {
        super(parent, "Friends");
    }

    public static void open() {
        mc.setScreen(new FriendsScreen(mc.currentScreen));
    }

    @Override
    protected double panelWidth() {
        return 460;
    }

    @Override
    protected double topHeight() {
        return ui.dp(26);
    }

    @Override
    protected void drawTop(double x, double y, double width) {
        String add = I18n.translate("krypton.button.add");
        double addW = chipWidth(add);
        textField("friends.input", x, y, width - addW - ui.dp(8), input, I18n.translate("krypton.friends.placeholder"), true, () -> {
        });
        chip("friends.add", x + width - addW, y, ui.dp(26), addW, add, true, this::addFriend);
    }

    @Override
    protected boolean onTextKey(KeyInput keyInput) {
        int key = keyInput.key();
        if (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER) {
            addFriend();
            return true;
        }
        if (key == GLFW.GLFW_KEY_BACKSPACE) {
            if (!input.isEmpty()) input = input.substring(0, input.length() - 1);
            return true;
        }
        if (keyInput.isPaste()) {
            input += mc.keyboard.getClipboard().replaceAll("[\\s\\r\\n]", "");
            return true;
        }
        return false;
    }

    @Override
    protected boolean onTextChar(CharInput inputChar) {
        String typed = inputChar.asString();
        if (!inputChar.isValidChar() || typed.contains(" ") || input.length() >= 32) return false;
        input += typed;
        return true;
    }

    private void addFriend() {
        String name = input.trim();
        if (name.isEmpty()) return;

        Friend friend = new Friend(name);
        if (Friends.get().add(friend)) {
            input = "";
            MeteorExecutor.execute(() -> {
                friend.updateInfo();
                mc.execute(() -> {
                });
            });
        }
    }

    private List<Friend> filteredFriends() {
        List<Friend> friends = new ArrayList<>();
        String query = input.toLowerCase(Locale.ROOT);
        for (Friend friend : Friends.get()) {
            if (query.isEmpty() || friend.getName().toLowerCase(Locale.ROOT).contains(query)) friends.add(friend);
        }
        return friends;
    }

    @Override
    protected double contentHeight() {
        List<Friend> friends = filteredFriends();
        return friends.isEmpty() ? ui.dp(28) : friends.size() * ui.dp(30);
    }

    @Override
    protected void drawBody(double x, double y, double width) {
        List<Friend> friends = filteredFriends();

        if (friends.isEmpty()) {
            ui.text(ui.regular(11.5), I18n.translate("krypton.friends.empty"), x + ui.dp(2), y + ui.dp(14), width, ui.scheme.onSurfaceVariant());
            return;
        }

        double top = y;
        for (Friend friend : friends) {
            double rowH = ui.dp(30);
            boolean hover = ui.region("friends:" + friend.getName(), x, top, width, rowH, button -> {
            }, null);
            if (hover) ui.gfx.rect(x, top, width, rowH, ui.dp(8), Scheme.withAlpha(ui.scheme.onSurface(), 0.07));

            ui.text(ui.medium(12), friend.getName(), x + ui.dp(10), top + rowH / 2, width - ui.dp(48), ui.scheme.onSurface());
            iconButton("friends.remove:" + friend.getName(), io.github.apiiidj.krypton.gui.render.Icons.REMOVE,
                x + width - ui.dp(28), top + (rowH - ui.dp(24)) / 2, ui.dp(24), ui.scheme.onSurfaceVariant(),
                I18n.translate("krypton.button.delete"), () -> Friends.get().remove(friend));

            top += rowH;
        }
    }
}
