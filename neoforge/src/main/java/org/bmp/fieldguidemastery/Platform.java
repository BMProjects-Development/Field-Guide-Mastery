package org.bmp.fieldguidemastery;

import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.network.PacketDistributor;

public final class Platform {
    public static boolean fake(ServerPlayer player) { return player instanceof FakePlayer; }
    public static boolean supports(ServerPlayer player, CustomPacketPayload.Type<?> type) {
        return player.connection != null && player.connection.hasChannel(type);
    }
    public static void send(ServerPlayer player, CustomPacketPayload packet) {
        PacketDistributor.sendToPlayer(player, packet);
    }
    public static String modName(String id) {
        return ModList.get().getModContainerById(id).map(m -> m.getModInfo().getDisplayName()).orElse(id);
    }
    public static boolean loaded(String id) { return ModList.get().isLoaded(id); }
    private Platform() {}
}
