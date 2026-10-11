package org.bmp.fieldguidemastery.client;

import net.minecraft.client.Minecraft;
import net.neoforged.neoforge.network.PacketDistributor;
import org.bmp.fieldguidemastery.network.*;

public final class TrickClient {
    public static void accept(TrickState packet) {
        Minecraft mc=Minecraft.getInstance();
        if(mc.player==null) return;
        if(packet.open() && packet.medal()!=null) mc.setScreen(new TrickScreen(mc.screen,packet.medal(),packet.screen()));
        if(mc.screen instanceof TrickScreen screen) screen.update(packet);
        else if(mc.screen instanceof TrickCompanionScreen page) page.accept(packet);
    }
    public static void send(TrickAction packet) {
        var mc=Minecraft.getInstance();
        if(mc.player!=null && mc.getConnection()!=null) PacketDistributor.sendToServer(packet);
    }
    private TrickClient() {}
}
