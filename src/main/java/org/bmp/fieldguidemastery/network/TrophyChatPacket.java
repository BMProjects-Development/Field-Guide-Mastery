package org.bmp.fieldguidemastery.network;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import java.util.UUID;

public record TrophyChatPacket(UUID postId, UUID owner, String ownerName, EntryView entry) implements CustomPacketPayload {
    public static final Type<TrophyChatPacket> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath("fieldguidemastery", "trophy_chat"));
    public static final StreamCodec<FriendlyByteBuf, TrophyChatPacket> CODEC = StreamCodec.ofMember(
            (p, b) -> { b.writeUUID(p.postId); b.writeUUID(p.owner); b.writeUtf(p.ownerName, 64); p.entry.write(b); },
            b -> new TrophyChatPacket(b.readUUID(), b.readUUID(), b.readUtf(64), new EntryView(b)));
    @Override public Type<TrophyChatPacket> type() { return TYPE; }
}
