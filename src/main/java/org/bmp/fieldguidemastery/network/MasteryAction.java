package org.bmp.fieldguidemastery.network;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
public record MasteryAction(Action action, String entry) implements CustomPacketPayload {
    public enum Action { OPEN, RESEARCH, SHARE, CANCEL, PRIVACY, TELL, BOAST, COMPARE }
    public static final Type<MasteryAction> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath("fieldguidemastery", "action"));
    public static final StreamCodec<FriendlyByteBuf, MasteryAction> CODEC = StreamCodec.ofMember(
            (p, b) -> { b.writeEnum(p.action()); b.writeUtf(p.entry(), 256); },
            b -> new MasteryAction(b.readEnum(Action.class), b.readUtf(256)));
    @Override public Type<MasteryAction> type() { return TYPE; }
}
