package org.bmp.fieldguidemastery.client;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import org.bmp.fieldguidemastery.FieldGuideMastery;
import org.bmp.fieldguidemastery.config.MasteryClientConfig;

@Mod(value = FieldGuideMastery.ID, dist = Dist.CLIENT)
public final class MasteryClientSetup {
    public static void send(net.minecraft.network.protocol.common.custom.CustomPacketPayload packet) {
        net.neoforged.neoforge.network.PacketDistributor.sendToServer(packet);
    }

    public MasteryClientSetup(IEventBus modBus, ModContainer container) {
        container.registerConfig(ModConfig.Type.CLIENT, MasteryClientConfig.SPEC);
        MasteryClientEvents.register(modBus);
    }
}
