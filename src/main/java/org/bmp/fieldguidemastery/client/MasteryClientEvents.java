package org.bmp.fieldguidemastery.client;

import com.evandev.fieldguide.client.ClientFieldGuideManager;
import com.evandev.fieldguide.client.gui.screens.BookScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.KeyMapping;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.client.event.*;
import org.bmp.fieldguidemastery.mixin.client.EntryScreenAccessor;
import org.bmp.fieldguidemastery.network.MasteryAction;
import org.lwjgl.glfw.GLFW;

public final class MasteryClientEvents {
    public static final KeyMapping OPEN = new KeyMapping("key.mastery.collection", GLFW.GLFW_KEY_M, "key.categories.fieldguidemastery");
    public static void register(net.neoforged.bus.api.IEventBus modBus) {
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.register(MasteryClientEvents.class); modBus.addListener(MasteryClientEvents::keys);
    }
    private static void keys(RegisterKeyMappingsEvent e) { e.register(OPEN); }
    static void updateBookmark() {
        if (Minecraft.getInstance().screen instanceof BookScreen screen) {
            for (var widget : screen.children()) {
                if (widget instanceof TrophyTabButton button) button.visible = MasteryClient.enabled();
            }
        }
    }
    @SubscribeEvent public static void tick(ClientTickEvent.Post e) {
        MasteryNotifications.tick();
        while (OPEN.consumeClick()) if (Minecraft.getInstance().player != null && Minecraft.getInstance().screen == null)
            MasteryClient.request(MasteryAction.Action.OPEN, "");
    }
    @SubscribeEvent public static void logout(ClientPlayerNetworkEvent.LoggingOut e) { MasteryClient.clear(); }
    @SubscribeEvent public static void breakSpeed(net.neoforged.neoforge.event.entity.player.PlayerEvent.BreakSpeed e) {
        if (e.getEntity() == Minecraft.getInstance().player) e.setNewSpeed((float) (e.getNewSpeed() * (1 + MasteryClient.harvestBonus(e.getState().getBlock()))));
    }
    @SubscribeEvent public static void key(ScreenEvent.KeyPressed.Pre e) {
        var screen = e.getScreen(); if (!(screen instanceof BookScreen || screen instanceof JournalScreen)) return;
        var focused = screen.getFocused();
        if (focused instanceof net.minecraft.client.gui.components.EditBox
                || focused instanceof com.evandev.fieldguide.client.gui.widget.BookTextFieldWidget
                || focused instanceof com.evandev.fieldguide.client.gui.widget.BookTextAreaWidget) return;
        if (MasteryClient.enabled() && OPEN.matches(e.getKeyCode(), e.getScanCode())) {
            if (screen instanceof JournalScreen) screen.onClose(); else MasteryClient.request(MasteryAction.Action.OPEN, "");
            e.setCanceled(true);
        }
    }
    @SubscribeEvent public static void screen(ScreenEvent.Init.Post e) {
        if (!(e.getScreen() instanceof BookScreen screen)) return;
        String selected = "";
        if (screen instanceof EntryScreenAccessor entry) {
            var id = ClientFieldGuideManager.getEntryId(entry.mastery$getEntry());
            if (id != null) selected = id.toString();
        }
        String id = selected;
        int x = Math.max(0, Math.min(screen.width - 24, (screen.width + 300) / 2 - 3));
        int y = Math.max(0, Math.min(screen.height - 24, (screen.height - 200) / 2 + 65));
        var button = new TrophyTabButton(x, y, () -> MasteryClient.request(MasteryAction.Action.OPEN, id));
        button.visible = MasteryClient.enabled();
        e.addListener(button);
    }
    private MasteryClientEvents() {}
}
