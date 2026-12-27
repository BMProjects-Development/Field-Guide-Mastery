package org.bmp.fieldguidemastery.network;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** Only collection medals need Mastery storage; species notes remain owned by Field Guide. */
public record MedalNotes(String entry, String text, boolean save) implements CustomPacketPayload {
    public static final Type<MedalNotes> TYPE = new Type<>(ResourceLocation.parse("fieldguidemastery:medal_notes"));
    public static final StreamCodec<FriendlyByteBuf, MedalNotes> CODEC = StreamCodec.ofMember(
            (p, b) -> { b.writeUtf(p.entry(), 256); b.writeUtf(p.text(), 1024); b.writeBoolean(p.save()); },
            b -> new MedalNotes(b.readUtf(256), b.readUtf(1024), b.readBoolean()));
    @Override public Type<MedalNotes> type() { return TYPE; }
}
