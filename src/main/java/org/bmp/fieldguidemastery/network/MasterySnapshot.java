package org.bmp.fieldguidemastery.network;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import java.util.*;

public record MasterySnapshot(UUID owner, String ownerName, boolean reset, boolean open,
                              String selected, String activeResearch, int remainingTicks, int totalTicks,
                              List<EntryView> entries) implements CustomPacketPayload {
    public static final Type<MasterySnapshot> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath("fieldguidemastery", "snapshot"));
    public static final StreamCodec<FriendlyByteBuf, MasterySnapshot> CODEC = StreamCodec.ofMember(MasterySnapshot::write, MasterySnapshot::read);
    private static MasterySnapshot read(FriendlyByteBuf b) {
        UUID owner = b.readUUID(); String name = b.readUtf(64);
        boolean reset = b.readBoolean(), open = b.readBoolean();
        String selected = b.readUtf(256), active = b.readUtf(256);
        int remaining = b.readVarInt(), total = b.readVarInt(), size = b.readVarInt();
        if (size < 0 || size > 64) throw new IllegalArgumentException("Invalid mastery page size");
        List<EntryView> entries = new ArrayList<>(size);
        for (int i = 0; i < size; i++) entries.add(new EntryView(b));
        return new MasterySnapshot(owner, name, reset, open, selected, active, remaining, total, List.copyOf(entries));
    }
    private void write(FriendlyByteBuf b) {
        b.writeUUID(owner); b.writeUtf(ownerName, 64); b.writeBoolean(reset); b.writeBoolean(open);
        b.writeUtf(selected, 256); b.writeUtf(activeResearch, 256);
        b.writeVarInt(remainingTicks); b.writeVarInt(totalTicks); b.writeVarInt(entries.size());
        entries.forEach(e -> e.write(b));
    }
    @Override public Type<MasterySnapshot> type() { return TYPE; }
}
