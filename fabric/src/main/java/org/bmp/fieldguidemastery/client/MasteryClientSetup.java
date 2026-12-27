package org.bmp.fieldguidemastery.client;

import com.evandev.fieldguide.client.gui.screens.BookScreen;
import fuzs.forgeconfigapiport.fabric.api.neoforge.v4.NeoForgeConfigRegistry;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.*;
import net.fabricmc.fabric.api.client.screen.v1.*;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.fml.config.ModConfig;
import org.bmp.fieldguidemastery.*;
import org.bmp.fieldguidemastery.config.MasteryClientConfig;
import org.bmp.fieldguidemastery.network.*;

public final class MasteryClientSetup implements ClientModInitializer {
    @Override public void onInitializeClient() {
        NeoForgeConfigRegistry.INSTANCE.register(FieldGuideMastery.ID, ModConfig.Type.CLIENT, MasteryClientConfig.SPEC);
        Platform.clientBonus = MasteryClient::harvestBonus;
        KeyBindingHelper.registerKeyBinding(GuideControls.OPEN);
        ClientTickEvents.END_CLIENT_TICK.register(client -> GuideControls.tick());
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> MasteryClient.clear());
        ScreenEvents.AFTER_INIT.register((client, screen, width, height) -> {
            if (screen instanceof BookScreen book) Screens.getButtons(book).add(GuideControls.create(book));
            if (screen instanceof BookScreen || screen instanceof JournalScreen)
                ScreenKeyboardEvents.allowKeyPress(screen).register((s, key, scan, mods) -> !GuideControls.key(s, key, scan));
        });
        ClientPlayNetworking.registerGlobalReceiver(StatisticsPacket.TYPE, (p, ctx) -> MasteryClient.acceptStats(p));
        ClientPlayNetworking.registerGlobalReceiver(MasteryCatalog.TYPE, (p, ctx) -> MasteryClient.acceptCatalog(p));
        ClientPlayNetworking.registerGlobalReceiver(MasterySnapshot.TYPE, (p, ctx) -> MasteryClient.accept(p));
        ClientPlayNetworking.registerGlobalReceiver(TrophyEarnedPacket.TYPE, (p, ctx) -> MasteryNotifications.earned(p));
        ClientPlayNetworking.registerGlobalReceiver(MedalNotes.TYPE, (p, ctx) -> MasteryClient.acceptMedalNotes(p));
    }
    public static void send(CustomPacketPayload packet) { ClientPlayNetworking.send(packet); }
}
