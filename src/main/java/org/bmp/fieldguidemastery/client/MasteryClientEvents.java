package org.bmp.fieldguidemastery.client;

import com.evandev.fieldguide.client.ClientFieldGuideManager;
import com.evandev.fieldguide.client.gui.screens.BookScreen;
import com.evandev.fieldguide.client.gui.screens.FieldGuideEntryScreen;
import com.evandev.fieldguide.client.gui.screens.FieldGuideCategoryScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.KeyMapping;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.client.event.*;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.minecraft.world.InteractionResult;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import org.bmp.fieldguidemastery.item.MasteryItems;
import org.bmp.fieldguidemastery.mixin.client.EntryScreenAccessor;
import org.bmp.fieldguidemastery.network.MasteryAction;
import org.lwjgl.glfw.GLFW;

public final class MasteryClientEvents {
    public static final KeyMapping OPEN = new KeyMapping("key.mastery.collection", GLFW.GLFW_KEY_M, "key.categories.fieldguidemastery");
    public static void register(net.neoforged.bus.api.IEventBus modBus) {
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.register(MasteryClientEvents.class); modBus.addListener(MasteryClientEvents::keys);
    }
    private static void keys(RegisterKeyMappingsEvent e) { e.register(OPEN); }
    @SubscribeEvent public static void useGuide(PlayerInteractEvent.RightClickItem e) {
        var mc = Minecraft.getInstance();
        if (e.getEntity() != mc.player || !e.getItemStack().is(MasteryItems.FIELD_GUIDE.get())) return;
        if (mc.screen == null) {
            mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.BOOK_PAGE_TURN, 1.0F));
            mc.setScreen(new FieldGuideCategoryScreen());
        }
        e.setCancellationResult(InteractionResult.SUCCESS);
        e.setCanceled(true);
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
        var screen = e.getScreen(); if (!(screen instanceof BookScreen || screen instanceof MasteryScreen)) return;
        var focused = screen.getFocused();
        if (focused instanceof net.minecraft.client.gui.components.EditBox
                || focused instanceof com.evandev.fieldguide.client.gui.widget.BookTextFieldWidget
                || focused instanceof com.evandev.fieldguide.client.gui.widget.BookTextAreaWidget) return;
        if (OPEN.matches(e.getKeyCode(), e.getScanCode())) {
            if (screen instanceof MasteryScreen) screen.onClose(); else MasteryClient.request(MasteryAction.Action.OPEN, "");
            e.setCanceled(true);
        }
    }
    @SubscribeEvent public static void screen(ScreenEvent.Init.Post e) {
        if (!(e.getScreen() instanceof BookScreen screen)) return;
        String selected = "";
        if (screen instanceof FieldGuideEntryScreen entry) {
            var id = ClientFieldGuideManager.getEntryId(((EntryScreenAccessor) entry).mastery$getEntry());
            if (id != null) selected = id.toString();
            e.addListener(new GuideMasteryButton((screen.width - 300) / 2, (screen.height - 200) / 2, ((EntryScreenAccessor) entry).mastery$getEntry()));
        }
        String id = selected;
        int x = Math.max(0, Math.min(screen.width - 24, (screen.width + 300) / 2 - 3));
        int y = Math.max(0, Math.min(screen.height - 24, (screen.height - 200) / 2 + 52));
        e.addListener(new TrophyTabButton(x, y, () -> MasteryClient.request(MasteryAction.Action.OPEN, id)));
    }
    @SubscribeEvent public static void before(ScreenEvent.Render.Pre e) {
        for (var child : e.getScreen().children()) if (child instanceof GuideMasteryButton button) button.update();
    }
    @SubscribeEvent public static void render(ScreenEvent.Render.Post e) { MasteryNotifications.render(e.getGuiGraphics()); }
    @SubscribeEvent public static void hud(RenderGuiEvent.Post e) {
        if (Minecraft.getInstance().screen == null) MasteryNotifications.render(e.getGuiGraphics());
    }
    private MasteryClientEvents() {}
}
