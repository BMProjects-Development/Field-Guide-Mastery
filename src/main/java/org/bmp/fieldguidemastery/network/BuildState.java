package org.bmp.fieldguidemastery.network;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import org.bmp.fieldguidemastery.progress.BuildRules;
import java.util.*;

public record BuildState(boolean open, List<String> equipped, String entry, int claimed, String title,
                         String prefix, int combatTicks, String notice) implements CustomPacketPayload {
    public BuildState {
        equipped = List.copyOf(equipped);
        if (equipped.size() != BuildRules.SLOTS || claimed < 0 || combatTicks < 0 || combatTicks > 300)
            throw new IllegalArgumentException("Invalid build state");
    }
    public static final Type<BuildState> TYPE = new Type<>(ResourceLocation.parse("fieldguidemastery:build_state"));
    public static final StreamCodec<FriendlyByteBuf, BuildState> CODEC = StreamCodec.ofMember((p, b) -> {
        b.writeBoolean(p.open); for (String id : p.equipped) b.writeUtf(id, 256);
        b.writeUtf(p.entry, 256); b.writeVarInt(p.claimed); b.writeUtf(p.title, 272); b.writeUtf(p.prefix, 272);
        b.writeVarInt(p.combatTicks); b.writeUtf(p.notice, 128);
    }, b -> {
        boolean open = b.readBoolean(); List<String> equipped = new ArrayList<>();
        for (int i = 0; i < BuildRules.SLOTS; i++) equipped.add(b.readUtf(256));
        return new BuildState(open, equipped, b.readUtf(256), b.readVarInt(), b.readUtf(272), b.readUtf(272), b.readVarInt(), b.readUtf(128));
    });
    @Override public Type<BuildState> type() { return TYPE; }
}
