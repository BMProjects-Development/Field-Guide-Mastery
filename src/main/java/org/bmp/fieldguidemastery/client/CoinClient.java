package org.bmp.fieldguidemastery.client;

import net.minecraft.client.Minecraft;
import net.neoforged.neoforge.network.PacketDistributor;
import org.bmp.fieldguidemastery.network.*;
import java.util.UUID;

public final class CoinClient {
    private static CoinState state;
    public static CoinState state() { return state; }
    public static void accept(CoinState packet) {
        Minecraft mc=Minecraft.getInstance();
        if(mc.player==null) return;
        state=packet;
        if(packet.open() && !(mc.screen instanceof CoinGameScreen)) {
            var session=mc.screen instanceof TrophyInspectScreen inspect?inspect.coinSession():new CoinSession();
            mc.setScreen(new CoinGameScreen(mc.screen,session,true));
        }
        if(mc.screen instanceof CoinGameScreen screen) screen.update(packet);
    }
    public static void send(CoinAction.Action action,UUID target,String medal,boolean heads) {
        if(Minecraft.getInstance().getConnection()==null || Minecraft.getInstance().player==null) return;
        PacketDistributor.sendToServer(new CoinAction(action,target,medal,heads));
    }
    public static void refresh() { send(CoinAction.Action.REFRESH,CoinAction.NONE,"",true); }
    public static void clear() { state=null; }
    private CoinClient() {}
}
