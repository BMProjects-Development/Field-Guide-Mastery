package org.bmp.fieldguidemastery.network;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** An earned edge, never sent by login, imports, profile views or catalog synchronization. */
public record TrophyEarnedPacket(EntryView entry, boolean firstUnlock) implements CustomPacketPayload {
    public static final Type<TrophyEarnedPacket> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath("fieldguidemastery", "trophy_earned"));
    public static final StreamCodec<FriendlyByteBuf, TrophyEarnedPacket> CODEC = StreamCodec.ofMember(
            (p, b) -> { p.entry.write(b); b.writeBoolean(p.firstUnlock); },
            b -> new TrophyEarnedPacket(new EntryView(b), b.readBoolean()));
    @Override public Type<TrophyEarnedPacket> type() { return TYPE; }
}
