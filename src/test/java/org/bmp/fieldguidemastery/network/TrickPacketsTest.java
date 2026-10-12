package org.bmp.fieldguidemastery.network;

import io.netty.buffer.Unpooled;
import net.minecraft.network.FriendlyByteBuf;
import org.bmp.fieldguidemastery.game.*;
import org.junit.jupiter.api.Test;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

class TrickPacketsTest {
    @Test void completeReplayAndSessionIdentitySurviveTransport() {
        byte[] replay=new byte[TrickRun.MAX_REPLAY]; new Random(42).nextBytes(replay);
        var original=new TrickAction(TrickAction.Action.FINISH,UUID.randomUUID(),UUID.randomUUID(),"entity:minecraft/zombie",TrickRun.Mode.CATCH,3,replay);
        var b=new FriendlyByteBuf(Unpooled.buffer());
        try {
            TrickAction.CODEC.encode(b,original); assertTrue(b.readableBytes()<32767);
            var decoded=TrickAction.CODEC.decode(b);
            assertEquals(original.action(),decoded.action()); assertEquals(original.screen(),decoded.screen());
            assertEquals(original.target(),decoded.target()); assertEquals(original.mode(),decoded.mode()); assertArrayEquals(replay,decoded.replay());
            assertEquals(0,b.readableBytes());
        } finally { b.release(); }
    }
    @Test void resultsKeepPersonalRecordsCosmeticsAndChallengeTargets() {
        var medal=new EntryView("entity:minecraft/zombie","entity:minecraft/zombie","entity.minecraft.zombie",false,500,1,7,3,0,.05,.04);
        for(var phase:TrickState.Phase.values()) {
            var original=new TrickState(phase,false,UUID.randomUUID(),UUID.randomUUID(),TrickRun.Mode.SPIN,medal,
                    List.of(new TrickRecords.Best(1200,0,300),new TrickRecords.Best(500,8,4),TrickRecords.EMPTY),2,2,3,
                    new TrickRecords.Best(450,7,3),true,"mastery.tricks.new_best",List.of(new TrickState.Player(UUID.randomUUID(),"Друг")),UUID.randomUUID(),"Соперник",350);
            var b=new FriendlyByteBuf(Unpooled.buffer());
            try { TrickState.CODEC.encode(b,original); assertEquals(original,TrickState.CODEC.decode(b)); assertEquals(0,b.readableBytes()); }
            finally { b.release(); }
        }
    }
    @Test void oversizedReplayIsRejectedBeforeAllocation() {
        var b=new FriendlyByteBuf(Unpooled.buffer());
        try {
            b.writeEnum(TrickAction.Action.FINISH); b.writeUUID(UUID.randomUUID()); b.writeUUID(UUID.randomUUID()); b.writeUtf("");
            b.writeEnum(TrickRun.Mode.CATCH); b.writeVarInt(0); b.writeVarInt(TrickRun.MAX_REPLAY+1);
            assertThrows(io.netty.handler.codec.DecoderException.class,()->TrickAction.CODEC.decode(b));
        } finally { b.release(); }
    }
    @Test void alternativeCosmeticsRoundTripAndLockedOrInvalidChoicesAreRejected() {
        for(int effect=0;effect<TrickCosmetics.COUNT;effect++) {
            int score=TrickCosmetics.required(effect,TrickRun.Mode.BALANCE);
            var state=new TrickState(TrickState.Phase.LOBBY,false,UUID.randomUUID(),CoinAction.NONE,TrickRun.Mode.CATCH,null,
                    List.of(new TrickRecords.Best(score,0,0),TrickRecords.EMPTY,TrickRecords.EMPTY),effect,TrickRun.cosmeticLevel(TrickRun.Mode.BALANCE,score),0,
                    null,false,"",List.of(),CoinAction.NONE,"",0);
            var b=new FriendlyByteBuf(Unpooled.buffer());
            try { TrickState.CODEC.encode(b,state); assertEquals(state,TrickState.CODEC.decode(b)); }
            finally { b.release(); }
        }
        for(int[] choice:new int[][]{{4,0},{5,1},{7,2},{8,3},{-1,3},{0,-1},{0,4}})
            assertThrows(IllegalArgumentException.class,()->new TrickState(TrickState.Phase.LOBBY,false,CoinAction.NONE,CoinAction.NONE,
                    TrickRun.Mode.CATCH,null,List.of(TrickRecords.EMPTY,TrickRecords.EMPTY,TrickRecords.EMPTY),choice[0],choice[1],0,
                    null,false,"",List.of(),CoinAction.NONE,"",0));
    }
}
