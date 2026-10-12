package org.bmp.fieldguidemastery.network;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import java.util.*;

public record CoinState(Phase phase, boolean open, UUID match, UUID opponent, String opponentName,
                        EntryView medal, String ownerName, boolean choiceHeads, boolean resultHeads,
                        long wins, long losses, String notice, int remainingTicks, List<Player> players, List<Player> leaders,long tossSeed) implements CustomPacketPayload {
    public CoinState(Phase phase,boolean open,UUID match,UUID opponent,String opponentName,EntryView medal,String ownerName,boolean choiceHeads,boolean resultHeads,
                     long wins,long losses,String notice,int remainingTicks,List<Player> players,List<Player> leaders) {
        this(phase,open,match,opponent,opponentName,medal,ownerName,choiceHeads,resultHeads,wins,losses,notice,remainingTicks,players,leaders,0);
    }
    public enum Phase { LOBBY, WAITING, INVITED, FLIPPING, RESULT }
    public record Player(UUID id, String name, long wins, long losses) {
        void write(FriendlyByteBuf b) { b.writeUUID(id); b.writeUtf(name,64); b.writeVarLong(wins); b.writeVarLong(losses); }
        static Player read(FriendlyByteBuf b) { return new Player(b.readUUID(),b.readUtf(64),b.readVarLong(),b.readVarLong()); }
    }
    public CoinState {
        if(remainingTicks<0 || remainingTicks>org.bmp.fieldguidemastery.game.CoinToss.MAX_TICKS) throw new IllegalArgumentException("Invalid toss time");
        players = List.copyOf(players); leaders = List.copyOf(leaders);
    }
    public static final Type<CoinState> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath("fieldguidemastery", "coin_state"));
    public static final StreamCodec<FriendlyByteBuf, CoinState> CODEC = StreamCodec.ofMember((p,b) -> {
        b.writeEnum(p.phase()); b.writeBoolean(p.open()); b.writeUUID(p.match()); b.writeUUID(p.opponent()); b.writeUtf(p.opponentName(),64);
        b.writeBoolean(p.medal()!=null); if(p.medal()!=null) p.medal().write(b);
        b.writeUtf(p.ownerName(),64); b.writeBoolean(p.choiceHeads()); b.writeBoolean(p.resultHeads());
        b.writeVarLong(p.wins()); b.writeVarLong(p.losses()); b.writeUtf(p.notice(),128); b.writeVarInt(p.remainingTicks());
        writePlayers(b,p.players(),64); writePlayers(b,p.leaders(),8); b.writeLong(p.tossSeed());
    },b -> new CoinState(b.readEnum(Phase.class),b.readBoolean(),b.readUUID(),b.readUUID(),b.readUtf(64),
            b.readBoolean()?new EntryView(b):null,b.readUtf(64),b.readBoolean(),b.readBoolean(),b.readVarLong(),b.readVarLong(),b.readUtf(128),b.readVarInt(),
            readPlayers(b,64),readPlayers(b,8),b.readLong()));
    private static void writePlayers(FriendlyByteBuf b,List<Player> players,int max) {
        if(players.size()>max) throw new IllegalArgumentException("Oversized coin player list");
        b.writeVarInt(players.size()); players.forEach(p->p.write(b));
    }
    private static List<Player> readPlayers(FriendlyByteBuf b,int max) {
        int size=b.readVarInt(); if(size<0||size>max) throw new IllegalArgumentException("Oversized coin player list");
        List<Player> result=new ArrayList<>(); for(int i=0;i<size;i++) result.add(Player.read(b)); return result;
    }
    @Override public Type<CoinState> type() { return TYPE; }
}
