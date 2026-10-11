package org.bmp.fieldguidemastery.game;

import org.junit.jupiter.api.Test;
import java.util.UUID;
import static org.junit.jupiter.api.Assertions.*;

class CoinMatchesTest {
    private final UUID host=UUID.randomUUID(),guest=UUID.randomUUID(),third=UUID.randomUUID();
    @Test void invitationLocksBothPlayersAndRejectsSelfAndOutsiders() {
        var games=new CoinMatches();
        assertNull(games.invite(host,host,"zombie",true,0));
        var m=games.invite(host,guest,"zombie",true,0);
        assertEquals(m,games.current(host)); assertEquals(m,games.current(guest));
        assertNull(games.invite(third,guest,"plant",false,0));
        assertNull(games.accept(host,m.id(),1,true)); assertNull(games.accept(third,m.id(),1,true));
        assertNull(games.accept(guest,UUID.randomUUID(),1,true));
        assertTrue(m.choice(host)); assertFalse(m.choice(guest));
    }
    @Test void acceptedTossIsCommittedAndCanOnlyScoreOnce() {
        var games=new CoinMatches(); var m=games.invite(host,guest,"zombie",false,0);
        var active=games.accept(guest,m.id(),1,true);
        assertEquals(guest,active.winner());
        assertNull(games.accept(guest,m.id(),2,false));
        assertNull(games.cancel(host,m.id())); assertNull(games.cancel(guest,m.id()));
        assertTrue(games.landed(CoinMatches.FLIGHT_TICKS).isEmpty());
        assertEquals(java.util.List.of(active),games.landed(CoinMatches.FLIGHT_TICKS+1));
        assertTrue(games.landed(CoinMatches.FLIGHT_TICKS+1).isEmpty()); assertNull(games.current(host)); assertNull(games.current(guest));
        assertNotNull(games.invite(host,guest,"plant",true,CoinMatches.FLIGHT_TICKS+2));
    }
    @Test void staleInvitationsCannotBeAcceptedOrCancelNewGames() {
        var games=new CoinMatches(); var old=games.invite(host,guest,"zombie",true,0);
        assertTrue(games.expired(599).isEmpty()); assertNull(games.accept(guest,old.id(),600,true));
        assertEquals(1,games.expired(600).size());
        var next=games.invite(host,guest,"plant",false,601);
        assertNull(games.cancel(host,old.id())); assertEquals(next,games.current(host));
        assertEquals(next,games.cancel(guest,next.id())); assertNull(games.current(host));
    }
    @Test void shutdownSettlesAcceptedGamesButNotUnacceptedInvites() {
        var games=new CoinMatches(); var m=games.invite(host,guest,"zombie",true,10);
        games.accept(guest,m.id(),11,true);
        assertEquals(1,games.landed(Long.MAX_VALUE).size());
        games.invite(host,third,"plant",true,12);
        assertTrue(games.landed(Long.MAX_VALUE).isEmpty());
    }
}
