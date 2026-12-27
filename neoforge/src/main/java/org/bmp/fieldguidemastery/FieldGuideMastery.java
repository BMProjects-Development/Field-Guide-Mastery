package org.bmp.fieldguidemastery;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.event.config.ModConfigEvent;
import net.neoforged.neoforge.common.NeoForge;
import org.bmp.fieldguidemastery.config.MasteryConfig;
import org.bmp.fieldguidemastery.network.MasteryNetwork;
import org.bmp.fieldguidemastery.server.MasteryEvents;
import org.bmp.fieldguidemastery.server.MasteryServer;

@Mod(FieldGuideMastery.ID)
public final class FieldGuideMastery {
    public static final String ID = "fieldguidemastery";

    public FieldGuideMastery(IEventBus modBus, ModContainer container) {
        modBus.addListener((net.neoforged.neoforge.registries.RegisterEvent event) ->
                event.register(net.minecraft.core.registries.Registries.TRIGGER_TYPE,
                        net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(ID, "stage"),
                        () -> org.bmp.fieldguidemastery.server.StageTrigger.INSTANCE));
        container.registerConfig(ModConfig.Type.SERVER, MasteryConfig.SPEC);
        modBus.addListener(MasteryNetwork::register);
        modBus.addListener(this::reloadConfig);
        NeoForge.EVENT_BUS.register(MasteryEvents.class);
    }

    private void reloadConfig(ModConfigEvent.Reloading event) {
        if (event.getConfig().getSpec() == MasteryConfig.SPEC) MasteryServer.reload();
    }
}
