package org.bmp.fieldguidemastery.network;

import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import org.bmp.fieldguidemastery.client.MasteryClient;
import org.bmp.fieldguidemastery.server.MasteryServer;
public final class MasteryNetwork {
    public static void register(RegisterPayloadHandlersEvent event) {
        var registrar = event.registrar("5");
        registrar.playToClient(CoinState.TYPE,CoinState.CODEC,
                (packet,context) -> org.bmp.fieldguidemastery.client.CoinClient.accept(packet));
        registrar.playToServer(CoinAction.TYPE,CoinAction.CODEC,(packet,context) -> {
            if(context.player() instanceof ServerPlayer player) org.bmp.fieldguidemastery.server.CoinServer.action(player,packet);
        });
        registrar.playToClient(TrophyEarnedPacket.TYPE, TrophyEarnedPacket.CODEC,
                (packet, context) -> org.bmp.fieldguidemastery.client.TrophyCelebration.accept(packet));
        registrar.playToClient(MasteryCatalog.TYPE, MasteryCatalog.CODEC,
                (packet, context) -> MasteryClient.acceptCatalog(packet));
        registrar.playToClient(MasterySnapshot.TYPE, MasterySnapshot.CODEC,
                (packet, context) -> MasteryClient.accept(packet));
        registrar.playToClient(TrophyChatPacket.TYPE, TrophyChatPacket.CODEC,
                (packet, context) -> org.bmp.fieldguidemastery.client.TrophyChat.accept(packet));
        registrar.playToClient(TrophyComparePacket.TYPE, TrophyComparePacket.CODEC,
                (packet, context) -> org.bmp.fieldguidemastery.client.TrophyComparisonScreen.open(packet));
        registrar.playToServer(MasteryAction.TYPE, MasteryAction.CODEC, (packet, context) -> {
            if (context.player() instanceof ServerPlayer player) MasteryServer.action(player, packet);
        });
    }
    private MasteryNetwork() {}
}
