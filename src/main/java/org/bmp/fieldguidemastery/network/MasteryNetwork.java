package org.bmp.fieldguidemastery.network;

import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import org.bmp.fieldguidemastery.client.MasteryClient;
import org.bmp.fieldguidemastery.server.MasteryServer;
public final class MasteryNetwork {
    public static void register(RegisterPayloadHandlersEvent event) {
        var registrar = event.registrar("1");
        registrar.playToClient(MasterySnapshot.TYPE, MasterySnapshot.CODEC,
                (packet, context) -> MasteryClient.accept(packet));
        registrar.playToServer(MasteryAction.TYPE, MasteryAction.CODEC, (packet, context) -> {
            if (context.player() instanceof ServerPlayer player) MasteryServer.action(player, packet);
        });
    }
    private MasteryNetwork() {}
}
