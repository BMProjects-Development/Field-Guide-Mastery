package org.bmp.fieldguidemastery;

import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.fabric.api.entity.FakePlayer;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;

public final class Platform {
    public static boolean fake(ServerPlayer player) { return player instanceof FakePlayer; }
    public static boolean supports(ServerPlayer player, CustomPacketPayload.Type<?> type) {
        return player.connection != null && ServerPlayNetworking.canSend(player, type);
    }
    public static void send(ServerPlayer player, CustomPacketPayload packet) {
        ServerPlayNetworking.send(player, packet);
    }
    public static String modName(String id) {
        return FabricLoader.getInstance().getModContainer(id).map(m -> m.getMetadata().getName()).orElse(id);
    }
    public static boolean loaded(String id) { return FabricLoader.getInstance().isModLoaded(id); }
    public static java.util.function.ToDoubleFunction<Object> clientBonus = block -> 0;
    private Platform() {}
}
