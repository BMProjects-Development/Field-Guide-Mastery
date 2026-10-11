package org.bmp.fieldguidemastery.network;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import java.util.UUID;

public record TrophyComparePacket(UUID owner, String ownerName, EntryView other, EntryView own) implements CustomPacketPayload {
    public static final Type<TrophyComparePacket> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath("fieldguidemastery", "trophy_compare"));
    public static final StreamCodec<FriendlyByteBuf, TrophyComparePacket> CODEC = StreamCodec.ofMember(
            (p, b) -> { b.writeUUID(p.owner); b.writeUtf(p.ownerName, 64); p.other.write(b);
                b.writeBoolean(p.own != null); if (p.own != null) p.own.write(b); },
            b -> new TrophyComparePacket(b.readUUID(), b.readUtf(64), new EntryView(b), b.readBoolean() ? new EntryView(b) : null));
    @Override public Type<TrophyComparePacket> type() { return TYPE; }
}
