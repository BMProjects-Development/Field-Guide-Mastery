package org.bmp.fieldguidemastery

import net.neoforged.fml.ModContainer
import net.neoforged.fml.common.Mod
import net.neoforged.fml.config.ModConfig
import org.bmp.fieldguidemastery.config.MasteryConfig
import org.bmp.fieldguidemastery.config.MasteryClientConfig
import org.bmp.fieldguidemastery.network.MasteryNetwork
import org.bmp.fieldguidemastery.item.MasteryItems
import org.bmp.fieldguidemastery.server.MasteryEvents
import org.bmp.fieldguidemastery.server.MasteryServer
import net.neoforged.fml.event.config.ModConfigEvent
import org.bmp.fieldguidemastery.client.MasteryClientEvents
import net.neoforged.neoforge.common.NeoForge
import thedarkcolour.kotlinforforge.neoforge.forge.MOD_BUS
import thedarkcolour.kotlinforforge.neoforge.forge.runForDist

@Mod(Fieldguidemastery.ID)
class Fieldguidemastery(container: ModContainer) {
    init {
        MasteryItems.register(MOD_BUS)
        container.registerConfig(ModConfig.Type.SERVER, MasteryConfig.SPEC)
        container.registerConfig(ModConfig.Type.CLIENT, MasteryClientConfig.SPEC)
        MOD_BUS.addListener(MasteryNetwork::register)
        MOD_BUS.addListener { event: ModConfigEvent.Reloading ->
            if (event.config.spec === MasteryConfig.SPEC) MasteryServer.reload()
        }
        NeoForge.EVENT_BUS.register(MasteryEvents::class.java)
        runForDist(clientTarget = { MasteryClientEvents.register(MOD_BUS) }, serverTarget = {})
    }
    companion object { const val ID = "fieldguidemastery" }
}
