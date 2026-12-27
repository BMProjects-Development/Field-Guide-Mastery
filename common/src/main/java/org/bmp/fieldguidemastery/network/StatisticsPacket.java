package org.bmp.fieldguidemastery.network;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import org.bmp.fieldguidemastery.api.Progress;
import java.util.*;

public record StatisticsPacket(boolean reset, List<Row> rows) implements CustomPacketPayload {
    public record Row(String scope, String name, Progress progress) {}
    public StatisticsPacket { rows = List.copyOf(rows); }
    public static final Type<StatisticsPacket> TYPE = new Type<>(ResourceLocation.parse("fieldguidemastery:statistics"));
    public static final StreamCodec<FriendlyByteBuf, StatisticsPacket> CODEC = StreamCodec.ofMember(StatisticsPacket::write, StatisticsPacket::read);
    private void write(FriendlyByteBuf b) {
        b.writeBoolean(reset);
        b.writeCollection(rows, (buf, row) -> {
            buf.writeUtf(row.scope, 512).writeUtf(row.name, 512);
            buf.writeVarInt(row.progress.known()).writeVarInt(row.progress.total());
            buf.writeCollection(row.progress.thresholds(), FriendlyByteBuf::writeVarInt);
        });
    }
    private static StatisticsPacket read(FriendlyByteBuf b) {
        boolean reset = b.readBoolean();
        return new StatisticsPacket(reset, b.readCollection(FriendlyByteBuf.limitValue(ArrayList::new, 64),
                buf -> new Row(buf.readUtf(512), buf.readUtf(512), new Progress(buf.readVarInt(), buf.readVarInt(),
                        buf.readCollection(FriendlyByteBuf.limitValue(ArrayList::new, 100), FriendlyByteBuf::readVarInt)))));
    }
    @Override public Type<StatisticsPacket> type() { return TYPE; }
}
