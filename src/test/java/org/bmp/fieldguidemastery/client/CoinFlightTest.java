package org.bmp.fieldguidemastery.client;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class CoinFlightTest {
    @Test void bothSidesLandFlatAndScoreOnlyOnce() {
        for(boolean heads:new boolean[]{false,true}) {
            var session=new CoinSession(); session.toss(heads);
            session.advance(.35);
            assertTrue(session.flight.active()); assertTrue(session.flight.lift()>.5f);
            assertEquals(0,session.wins+session.losses);
            for(int i=0;i<120;i++) session.advance(1d/60);
            assertFalse(session.flight.active()); assertEquals(heads,session.flight.heads());
            assertEquals(1,session.flight.squash(),.0001); assertEquals(0,session.flight.lift());
            assertEquals(1,session.wins+session.losses);
            session.advance(10); assertEquals(1,session.wins+session.losses);
        }
    }
    @Test void delayedServerResultNeverRevealsOrFinishesEarly() {
        var flight=new CoinFlight(); flight.start(); flight.advance(10);
        assertTrue(flight.active()); assertFalse(flight.takeLanding());
        assertTrue(flight.squash()<.03f,"Waiting for the server must not reveal an arbitrary face");
        flight.result(false); flight.advance(.29); assertTrue(flight.active());
        flight.advance(.02); assertFalse(flight.active()); assertFalse(flight.heads());
        assertTrue(flight.takeLanding()); assertFalse(flight.takeLanding());
    }
    @Test void sessionsAreIndependentAndDuplicateClicksCannotChangeTheResult() {
        var first=new CoinSession(); first.toss(true); first.toss(false); first.advance(2);
        assertEquals(1,first.wins); assertEquals(1,first.streak);
        first.toss(false); first.advance(2); assertEquals(1,first.losses); assertEquals(0,first.streak);
        var nextInspection=new CoinSession(); assertEquals(0,nextInspection.wins+nextInspection.losses);
    }
}
