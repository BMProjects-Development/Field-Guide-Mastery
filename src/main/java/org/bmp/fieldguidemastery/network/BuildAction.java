package org.bmp.fieldguidemastery.network;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public record BuildAction(Action action, String entry, int value) implements CustomPacketPayload {
    public enum Action { OPEN, SELECT, EQUIP, REMOVE, CLAIM, COSMETIC, CLEAR_TITLE, CLEAR_PREFIX, SWAP }
    public static final Type<BuildAction> TYPE = new Type<>(ResourceLocation.parse("fieldguidemastery:build_action"));
    public static final StreamCodec<FriendlyByteBuf, BuildAction> CODEC = StreamCodec.ofMember(
            (p, b) -> { b.writeEnum(p.action); b.writeUtf(p.entry, 256); b.writeVarInt(p.value); },
            b -> new BuildAction(b.readEnum(Action.class), b.readUtf(256), b.readVarInt()));
    @Override public Type<BuildAction> type() { return TYPE; }
}
