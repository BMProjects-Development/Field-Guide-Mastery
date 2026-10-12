package org.bmp.fieldguidemastery.network;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import org.bmp.fieldguidemastery.game.*;
import java.util.*;

public record TrickState(Phase phase, boolean open, UUID screen, UUID run, TrickRun.Mode mode, EntryView medal,
                         List<TrickRecords.Best> bests, int cosmetic, int unlocked, int learned,
                         TrickRecords.Best result, boolean newBest, String notice, List<Player> players,
                         UUID challenge, String challenger, int targetScore) implements CustomPacketPayload {
    public enum Phase { LOBBY, READY, RESULT }
    public record Player(UUID id, String name) {}
    public TrickState {
        bests = List.copyOf(bests); players = List.copyOf(players);
        if (bests.size()!=3 || players.size()>64 || unlocked<0 || unlocked>3 || !TrickCosmetics.unlocked(cosmetic,bests) || learned<0 || learned>7 || targetScore<0)
            throw new IllegalArgumentException("Invalid trick state");
    }
    private static void best(FriendlyByteBuf b, TrickRecords.Best v) { b.writeVarInt(v.score()); b.writeVarInt(v.combo()); b.writeVarInt(v.perfects()); }
    private static TrickRecords.Best best(FriendlyByteBuf b) { return new TrickRecords.Best(b.readVarInt(),b.readVarInt(),b.readVarInt()); }
    public static final Type<TrickState> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath("fieldguidemastery", "trick_state"));
    public static final StreamCodec<FriendlyByteBuf, TrickState> CODEC = StreamCodec.ofMember((p,b) -> {
        b.writeEnum(p.phase()); b.writeBoolean(p.open()); b.writeUUID(p.screen()); b.writeUUID(p.run()); b.writeEnum(p.mode());
        b.writeBoolean(p.medal()!=null); if(p.medal()!=null) p.medal().write(b);
        p.bests().forEach(v->best(b,v)); b.writeVarInt(p.cosmetic()); b.writeVarInt(p.unlocked()); b.writeVarInt(p.learned());
        b.writeBoolean(p.result()!=null); if(p.result()!=null) best(b,p.result());
        b.writeBoolean(p.newBest()); b.writeUtf(p.notice(),128); b.writeVarInt(p.players().size());
        for(var v:p.players()) { b.writeUUID(v.id()); b.writeUtf(v.name(),64); }
        b.writeUUID(p.challenge()); b.writeUtf(p.challenger(),64); b.writeVarInt(p.targetScore());
    }, b -> {
        Phase phase=b.readEnum(Phase.class); boolean open=b.readBoolean(); UUID screen=b.readUUID(),run=b.readUUID();
        TrickRun.Mode mode=b.readEnum(TrickRun.Mode.class); EntryView medal=b.readBoolean()?new EntryView(b):null;
        List<TrickRecords.Best> bests=List.of(best(b),best(b),best(b));
        int cosmetic=b.readVarInt(),unlocked=b.readVarInt(),learned=b.readVarInt();
        TrickRecords.Best result=b.readBoolean()?best(b):null; boolean newBest=b.readBoolean(); String notice=b.readUtf(128);
        int size=b.readVarInt(); if(size<0||size>64) throw new IllegalArgumentException("Oversized player list");
        List<Player> players=new ArrayList<>(); for(int i=0;i<size;i++) players.add(new Player(b.readUUID(),b.readUtf(64)));
        return new TrickState(phase,open,screen,run,mode,medal,bests,cosmetic,unlocked,learned,result,newBest,notice,players,
                b.readUUID(),b.readUtf(64),b.readVarInt());
    });
    @Override public Type<TrickState> type() { return TYPE; }
}
