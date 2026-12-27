package org.bmp.fieldguidemastery.client;

import com.evandev.fieldguide.client.gui.screens.BookScreen;
import net.minecraft.client.Minecraft;
import net.neoforged.bus.api.*;
import net.neoforged.neoforge.client.event.*;

public final class MasteryClientEvents {
    public static void register(IEventBus modBus) {
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.register(MasteryClientEvents.class);
        modBus.addListener(MasteryClientEvents::keys);
    }
    private static void keys(RegisterKeyMappingsEvent e) { e.register(GuideControls.OPEN); }
    @SubscribeEvent public static void tick(ClientTickEvent.Post e) { GuideControls.tick(); }
    @SubscribeEvent public static void logout(ClientPlayerNetworkEvent.LoggingOut e) { MasteryClient.clear(); }
    @SubscribeEvent public static void breakSpeed(net.neoforged.neoforge.event.entity.player.PlayerEvent.BreakSpeed e) {
        if (e.getEntity() == Minecraft.getInstance().player) e.setNewSpeed((float) (e.getNewSpeed() * (1 + MasteryClient.harvestBonus(e.getState().getBlock()))));
    }
    @SubscribeEvent public static void key(ScreenEvent.KeyPressed.Pre e) {
        if (GuideControls.key(e.getScreen(), e.getKeyCode(), e.getScanCode())) e.setCanceled(true);
    }
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void screen(ScreenEvent.Init.Post e) {
        if (e.getScreen() instanceof BookScreen screen) e.addListener(GuideControls.create(screen));
    }
    private MasteryClientEvents() {}
}
