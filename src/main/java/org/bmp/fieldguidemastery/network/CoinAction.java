package org.bmp.fieldguidemastery.network;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import java.util.UUID;

public record CoinAction(Action action, UUID target, String medal, boolean heads) implements CustomPacketPayload {
    public enum Action { OPEN, REFRESH, INVITE, ACCEPT, CANCEL }
    public static final UUID NONE = new UUID(0, 0);
    public static final Type<CoinAction> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath("fieldguidemastery", "coin_action"));
    public static final StreamCodec<FriendlyByteBuf, CoinAction> CODEC = StreamCodec.ofMember(
            (p,b) -> { b.writeEnum(p.action()); b.writeUUID(p.target()); b.writeUtf(p.medal(),256); b.writeBoolean(p.heads()); },
            b -> new CoinAction(b.readEnum(Action.class), b.readUUID(), b.readUtf(256), b.readBoolean()));
    @Override public Type<CoinAction> type() { return TYPE; }
}
