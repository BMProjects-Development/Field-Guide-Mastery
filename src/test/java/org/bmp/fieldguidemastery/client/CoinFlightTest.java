package org.bmp.fieldguidemastery.client;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class CoinFlightTest {
    @Test void seededFlightsRemainFrameIndependentAndLandOnTheirCommittedFace() {
        for(long seed:new long[]{1,42,99,-507,Long.MIN_VALUE}) for(boolean heads:new boolean[]{false,true}) {
            var a=new CoinFlight(); var b=new CoinFlight(); a.start(seed); b.start(seed); a.result(heads); b.result(heads);
            a.advance(.7); for(int i=0;i<70;i++) b.advance(.01);
            assertEquals(a.yaw(),b.yaw(),.02); assertEquals(a.lift(),b.lift(),.001);
            a.catchUp(a.ticks()/20d); b.advance(5);
            assertFalse(a.active()); assertFalse(b.active()); assertEquals(a.yaw(),b.yaw(),.001);
            assertEquals(heads?1:-1,Math.cos(Math.toRadians(a.yaw())),.0001);
        }
    }
    @Test void rareResultsHaveDistinctPosesAndNeverAlterWinsLossesOrStreaks() {
        var session=new CoinSession(); session.toss(true); session.advance(3);
        for(long seed:new long[]{1968,4212}) {
            session.toss(false,seed); session.advance(5); assertTrue(session.played);
            assertEquals(1,session.wins); assertEquals(0,session.losses); assertEquals(1,session.streak);
            assertFalse(session.flight.takeLanding()); session.advance(5); assertEquals(1,session.wins);
        }
        assertEquals(CoinFlight.FLOOR_PITCH-90,session.flight.pitch()); assertTrue(session.flight.lift()>.2);
        session.toss(false); session.advance(3); assertEquals(1,session.losses); assertEquals(0,session.streak);
    }
    @Test void bothSidesLandFlatAndScoreOnlyOnce() {
        for(boolean heads:new boolean[]{false,true}) {
            var session=new CoinSession(); session.toss(heads);
            session.advance(.35);
            assertTrue(session.flight.active()); assertTrue(session.flight.lift()>.5f);
            assertEquals(0,session.wins+session.losses);
            for(int i=0;i<160;i++) session.advance(1d/60);
            assertFalse(session.flight.active()); assertEquals(heads,session.flight.heads());
            assertEquals(heads?1:-1,Math.cos(Math.toRadians(session.flight.yaw())),.0001);
            assertEquals(CoinFlight.FLOOR_PITCH,session.flight.pitch()); assertEquals(0,session.flight.roll());
            assertEquals(0,session.flight.lift());
            assertEquals(1,session.wins+session.losses);
            session.advance(10); assertEquals(1,session.wins+session.losses);
        }
    }
    @Test void delayedServerResultNeverRevealsOrFinishesEarly() {
        var flight=new CoinFlight(); flight.start(); flight.advance(10);
        assertTrue(flight.active()); assertFalse(flight.takeLanding());
        assertTrue(flight.lift()>.3f,"A delayed server must keep the medal above the floor");
        float before=flight.yaw(); flight.advance(.1); assertTrue(flight.yaw()>before,"The medal keeps spinning while waiting");
        flight.result(false); flight.advance(.69); assertTrue(flight.active());
        flight.advance(.02); assertFalse(flight.active()); assertFalse(flight.heads());
        assertTrue(flight.takeLanding()); assertFalse(flight.takeLanding());
    }
    @Test void sessionsAreIndependentAndDuplicateClicksCannotChangeTheResult() {
        var first=new CoinSession(); first.toss(true); first.toss(false); first.advance(3);
        assertEquals(1,first.wins); assertEquals(1,first.streak);
        first.toss(false); first.advance(3); assertEquals(1,first.losses); assertEquals(0,first.streak);
        var nextInspection=new CoinSession(); assertEquals(0,nextInspection.wins+nextInspection.losses);
    }
    @Test void impactPrecedesResultAndTheBounceSettlesOntoTheFloor() {
        var session=new CoinSession(); session.toss(true);
        session.advance(1.96);
        assertTrue(session.flight.takeImpact()); assertFalse(session.flight.takeImpact());
        assertTrue(session.flight.settling());
        assertTrue(session.flight.active()); assertEquals(0,session.wins+session.losses);
        session.advance(.07); assertTrue(session.flight.lift()>0,"The medal bounces after first contact");
        session.advance(.3); assertFalse(session.flight.active()); assertEquals(0,session.flight.lift());
        assertEquals(1,session.wins);
    }
    @Test void motionIsFrameIndependentAndLateResultCannotChangeTheCommittedSide() {
        var a=new CoinFlight(); var b=new CoinFlight(); a.start(); b.start(); a.result(false); b.result(false);
        a.advance(1.8); for(int i=0;i<180;i++) b.advance(.01);
        assertEquals(a.yaw(),b.yaw(),.01); assertEquals(a.pitch(),b.pitch(),.01); assertEquals(a.lift(),b.lift(),.001);
        a.result(true); a.advance(2); assertFalse(a.heads()); assertEquals(-1,Math.cos(Math.toRadians(a.yaw())),.0001);
    }
    @Test void reopeningAStartedRoundCatchesUpWithoutRewindingOrChangingItsSide() {
        assertTrue(org.bmp.fieldguidemastery.game.CoinMatches.FLIGHT_TICKS/20d>=CoinFlight.DURATION,"The server announces the result after the animation lands");
        var flight=new CoinFlight(); flight.start(); flight.result(false); flight.catchUp(1.8);
        float yaw=flight.yaw(); flight.catchUp(.2); assertEquals(yaw,flight.yaw());
        flight.catchUp(2.4); assertFalse(flight.active()); assertFalse(flight.heads());
        assertTrue(flight.takeLanding()); assertFalse(flight.takeLanding());
    }
}
