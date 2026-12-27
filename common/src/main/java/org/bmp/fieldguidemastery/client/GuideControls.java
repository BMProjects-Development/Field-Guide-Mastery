package org.bmp.fieldguidemastery.client;

import com.evandev.fieldguide.client.ClientFieldGuideManager;
import com.evandev.fieldguide.client.gui.screens.BookScreen;
import com.evandev.fieldguide.client.gui.widget.*;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.*;
import net.minecraft.client.gui.screens.Screen;
import org.bmp.fieldguidemastery.config.MasteryClientConfig;
import org.bmp.fieldguidemastery.mixin.client.EntryScreenAccessor;
import org.bmp.fieldguidemastery.network.MasteryAction;
import org.lwjgl.glfw.GLFW;
import java.util.ArrayList;

public final class GuideControls {
    static final KeyMapping OPEN = new KeyMapping("key.mastery.collection", GLFW.GLFW_KEY_M, "key.categories.fieldguidemastery");

    static void tick() {
        MasteryNotifications.tick();
        var mc = Minecraft.getInstance();
        while (OPEN.consumeClick()) if (mc.player != null && mc.screen == null)
            MasteryClient.request(MasteryAction.Action.OPEN, "");
    }

    static boolean key(Screen screen, int key, int scan) {
        if (!(screen instanceof BookScreen || screen instanceof JournalScreen)) return false;
        var focused = screen.getFocused();
        if (focused instanceof EditBox || focused instanceof BookTextFieldWidget || focused instanceof BookTextAreaWidget) return false;
        if (!MasteryClient.enabled() || !OPEN.matches(key, scan)) return false;
        if (screen instanceof JournalScreen) screen.onClose();
        else MasteryClient.request(MasteryAction.Action.OPEN, "");
        return true;
    }

    static TrophyTabButton create(BookScreen screen) {
        var id = screen instanceof EntryScreenAccessor entry ? ClientFieldGuideManager.getEntryId(entry.mastery$getEntry()) : null;
        var button = new TrophyTabButton(0, 0, () -> MasteryClient.request(MasteryAction.Action.OPEN, id == null ? "" : id.toString()));
        layout(screen, button);
        return button;
    }

    static void updateBookmark() {
        if (Minecraft.getInstance().screen instanceof BookScreen screen) {
            for (var widget : screen.children()) if (widget instanceof TrophyTabButton button) layout(screen, button);
        }
    }

    private static void layout(BookScreen screen, TrophyTabButton button) {
        var occupied = new ArrayList<BookmarkLayout.Rect>();
        for (var child : screen.children()) {
            if (child instanceof AbstractWidget w && w != button && w.visible)
                occupied.add(new BookmarkLayout.Rect(w.getX() - 1, w.getY() - 1, w.getWidth() + 2, w.getHeight() + 2));
        }
        var slot = BookmarkLayout.find(screen.width, screen.height, MasteryClientConfig.BOOKMARK_OFFSET.get(), occupied);
        button.visible = slot != null && MasteryClient.enabled();
        if (slot != null) button.setPosition(slot.x(), slot.y());
    }
    private GuideControls() {}
}
