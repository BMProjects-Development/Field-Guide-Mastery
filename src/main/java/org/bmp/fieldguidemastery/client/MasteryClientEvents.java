package org.bmp.fieldguidemastery.client;

import com.evandev.fieldguide.client.ClientFieldGuideManager;
import com.evandev.fieldguide.client.gui.screens.BookScreen;
import com.evandev.fieldguide.client.gui.screens.FieldGuideEntryScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.KeyMapping;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.client.event.*;
import org.bmp.fieldguidemastery.mixin.client.EntryScreenAccessor;
import org.bmp.fieldguidemastery.network.MasteryAction;
import org.lwjgl.glfw.GLFW;

public final class MasteryClientEvents {
    public static void register(net.neoforged.bus.api.IEventBus modBus) {
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.register(MasteryClientEvents.class);
        modBus.addListener(MasteryClientEvents::keys);
    }
    private static void keys(RegisterKeyMappingsEvent event) { event.register(OPEN); }
    public static final KeyMapping OPEN = new KeyMapping("key.mastery.collection", GLFW.GLFW_KEY_M, "key.categories.fieldguidemastery");
    @SubscribeEvent public static void tick(ClientTickEvent.Post event) {
        while (OPEN.consumeClick()) {
            if (Minecraft.getInstance().player != null) MasteryClient.request(MasteryAction.Action.OPEN, "");
        }
    }
    @SubscribeEvent public static void logout(ClientPlayerNetworkEvent.LoggingOut event) { MasteryClient.clear(); }
    @SubscribeEvent public static void screen(ScreenEvent.Init.Post event) {
        if (!(event.getScreen() instanceof BookScreen)) return;
        String selected = "";
        if (event.getScreen() instanceof FieldGuideEntryScreen screen) {
            var id = ClientFieldGuideManager.getEntryId(((EntryScreenAccessor) screen).mastery$getEntry());
            if (id != null) selected = id.toString();
        }
        String entry = selected;
        var screen = event.getScreen();
        // Field Guide's book is centered at 300 x 200. Keep the tab on-screen at large GUI scales.
        int bookRight = (screen.width - 300) / 2 + 300;
        int bookTop = (screen.height - 200) / 2;
        int x = Math.max(2, Math.min(screen.width - TrophyTabButton.WIDTH - 2, bookRight - 2));
        int y = Math.max(2, Math.min(screen.height - TrophyTabButton.HEIGHT - 2, bookTop + 52));
        event.addListener(new TrophyTabButton(x, y,
                () -> MasteryClient.request(MasteryAction.Action.OPEN, entry)));
        if (screen instanceof FieldGuideEntryScreen page) {
            event.addListener(new GuideMasteryButton((screen.width - 300) / 2, bookTop,
                    ((EntryScreenAccessor) page).mastery$getEntry()));
        }
    }
    @SubscribeEvent public static void render(ScreenEvent.Render.Pre event) {
        for (var child : event.getScreen().children()) if (child instanceof GuideMasteryButton button) button.update();
    }
}
