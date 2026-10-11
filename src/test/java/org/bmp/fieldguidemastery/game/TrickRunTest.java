package org.bmp.fieldguidemastery.game;

import org.junit.jupiter.api.Test;
import java.util.Arrays;
import static org.junit.jupiter.api.Assertions.*;

class TrickRunTest {
    private static TrickRun.Input input(TrickRun r,boolean click,boolean toss) {
        return new TrickRun.Input((int)Math.round(r.medalX()*1000),(int)Math.round(r.medalY()*1000),click,toss);
    }
    static TrickRun caughtRun(byte[] replay, boolean perfect) {
        TrickRun r=new TrickRun(TrickRun.Mode.CATCH);
        while(!r.finished()) {
            var in=input(r,r.airborne() && r.phase()>=(perfect?.75:.3),!r.airborne());
            in.write(replay,r.ticks()); r.step(in);
        }
        return r;
    }
    @Test void fullReplayReproducesTrajectoryScoringAndStreaksExactly() {
        byte[] data=new byte[TrickRun.MAX_REPLAY]; TrickRun local=caughtRun(data,true),server=TrickRun.replay(local.mode(),data);
        assertTrue(local.score()>800); assertTrue(local.perfects()>10); assertEquals(local.successes(),local.bestCombo());
        assertEquals(local.score(),server.score()); assertEquals(local.bestCombo(),server.bestCombo());
        assertEquals(local.perfects(),server.perfects()); assertEquals(local.misses(),server.misses());
        assertEquals(TrickRun.LIMIT,server.ticks());
    }
    @Test void catchingRequiresAimAndTimingAndAMissBreaksTheStreak() {
        TrickRun r=new TrickRun(TrickRun.Mode.CATCH);
        r.step(input(r,false,true));
        r.step(input(r,true,false)); assertEquals(0,r.score()); assertEquals(1,r.misses());
        r.step(input(r,false,true));
        while(r.phase()<.75) r.step(input(r,false,false));
        r.step(input(r,true,false)); assertEquals(1,r.combo()); assertEquals(1,r.perfects());
        r.step(input(r,false,true));
        while(r.phase()<.75) r.step(input(r,false,false));
        r.step(new TrickRun.Input(1000,1000,true,false));
        assertEquals(0,r.combo()); assertEquals(1,r.bestCombo()); assertEquals(2,r.misses());
    }
    @Test void holdingTheMouseOrSpaceDoesNotGenerateRepeatedSuccessfulCatches() {
        TrickRun r=new TrickRun(TrickRun.Mode.CATCH);
        while(!r.finished()) r.step(input(r,true,true));
        assertEquals(0,r.score()); assertEquals(0,r.successes()); assertEquals(1,r.misses());
    }
    @Test void idleBalanceFallsButCountersteeringSurvivesAndImprovesPrecision() {
        TrickRun idle=new TrickRun(TrickRun.Mode.BALANCE);
        while(!idle.finished()) idle.step(new TrickRun.Input(0,0,false,false));
        assertTrue(idle.ticks()<TrickRun.LIMIT);
        TrickRun controlled=new TrickRun(TrickRun.Mode.BALANCE); double previous=controlled.tilt();
        byte[] data=new byte[TrickRun.MAX_REPLAY];
        while(!controlled.finished()) {
            double velocity=(controlled.tilt()-previous)*TrickRun.HZ; previous=controlled.tilt();
            int hand=(int)Math.clamp(Math.round((-controlled.tilt()*3-velocity*1.5)*1000),-1000,1000);
            var in=new TrickRun.Input(hand,0,false,false); in.write(data,controlled.ticks()); controlled.step(in);
        }
        assertEquals(TrickRun.LIMIT,controlled.score()); assertTrue(controlled.perfects()>1500);
        assertEquals(controlled.perfects(),TrickRun.replay(controlled.mode(),data).perfects());
    }
    @Test void spinRequiresAFullTurnAndAReleasedMedal() {
        TrickRun clicks=new TrickRun(TrickRun.Mode.SPIN);
        while(!clicks.finished()) clicks.step(new TrickRun.Input(0,0,clicks.ticks()%2==0,false));
        assertEquals(0,clicks.score());
        TrickRun spin=new TrickRun(TrickRun.Mode.SPIN);
        spin.step(new TrickRun.Input(-900,0,true,false));
        for(int x=-720;x<=900;x+=180) spin.step(new TrickRun.Input(x,0,true,false));
        spin.step(new TrickRun.Input(900,0,false,false));
        while(spin.turns()<1 || Math.abs(StrictMath.IEEEremainder(spin.angle(),180))>10) spin.step(new TrickRun.Input(0,0,false,false));
        spin.step(new TrickRun.Input(0,0,true,false));
        assertTrue(spin.score()>0); assertEquals(1,spin.perfects());
    }
    @Test void malformedIncompleteOverlongOrPostFinishReplaysCannotBecomeRecords() {
        byte[] data=new byte[TrickRun.MAX_REPLAY]; caughtRun(data,true);
        assertThrows(IllegalArgumentException.class,()->TrickRun.replay(TrickRun.Mode.CATCH,new byte[0]));
        assertThrows(IllegalArgumentException.class,()->TrickRun.replay(TrickRun.Mode.CATCH,new byte[6]));
        assertThrows(IllegalArgumentException.class,()->TrickRun.replay(TrickRun.Mode.CATCH,Arrays.copyOf(data,data.length-5)));
        byte[] invalid=data.clone(); invalid[4]=4;
        assertThrows(IllegalArgumentException.class,()->TrickRun.replay(TrickRun.Mode.CATCH,invalid));
        invalid[4]=0; invalid[0]=127;
        assertThrows(IllegalArgumentException.class,()->TrickRun.replay(TrickRun.Mode.CATCH,invalid));
        TrickRun balance=new TrickRun(TrickRun.Mode.BALANCE);
        while(!balance.finished()) balance.step(new TrickRun.Input(1000,0,false,false));
        assertThrows(IllegalStateException.class,()->balance.step(new TrickRun.Input(0,0,false,false)));
        assertThrows(IllegalArgumentException.class,()->new TrickRun.Input(Integer.MIN_VALUE,0,false,false));
    }
}
