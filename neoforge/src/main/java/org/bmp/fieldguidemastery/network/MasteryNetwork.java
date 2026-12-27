package org.bmp.fieldguidemastery.network;

import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import org.bmp.fieldguidemastery.client.MasteryClient;
import org.bmp.fieldguidemastery.client.MasteryNotifications;
import org.bmp.fieldguidemastery.server.MasteryServer;

public final class MasteryNetwork {
    public static void register(RegisterPayloadHandlersEvent event) {
        var registrar = event.registrar("19");
        registrar.playToClient(StatisticsPacket.TYPE, StatisticsPacket.CODEC,
                (packet, context) -> MasteryClient.acceptStats(packet));
        registrar.playBidirectional(MedalNotes.TYPE, MedalNotes.CODEC, (packet, context) -> {
            if (context.flow() == net.minecraft.network.protocol.PacketFlow.SERVERBOUND && context.player() instanceof ServerPlayer player)
                MasteryServer.medalNotes(player, packet);
            else MasteryClient.acceptMedalNotes(packet);
        });
        registrar.playToClient(TrophyEarnedPacket.TYPE, TrophyEarnedPacket.CODEC,
                (packet, context) -> MasteryNotifications.earned(packet));
        registrar.playToClient(MasteryCatalog.TYPE, MasteryCatalog.CODEC,
                (packet, context) -> MasteryClient.acceptCatalog(packet));
        registrar.playToClient(MasterySnapshot.TYPE, MasterySnapshot.CODEC,
                (packet, context) -> MasteryClient.accept(packet));
        registrar.playToServer(MasteryAction.TYPE, MasteryAction.CODEC, (packet, context) -> {
            if (context.player() instanceof ServerPlayer player) MasteryServer.action(player, packet);
        });
    }
    private MasteryNetwork() {}
}
