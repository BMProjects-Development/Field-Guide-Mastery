package org.bmp.fieldguidemastery.game;

import org.junit.jupiter.api.Test;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

class CoinTossTest {
    @Test void seedKeepsFlightAndRareOutcomeIdenticalForBothPlayersAndWithinTheServerDeadline() {
        Set<Integer> durations=new HashSet<>(); Set<Float> heights=new HashSet<>(); Set<Double> spins=new HashSet<>();
        for(long seed=1;seed<=1000;seed++) {
            var profile=CoinToss.profile(seed); assertEquals(profile,CoinToss.profile(seed));
            assertTrue(profile.ticks()<=CoinToss.MAX_TICKS && profile.ticks()/20d>=profile.duration());
            assertTrue(profile.height()>=.12f && profile.height()<=1.35f);
            durations.add(profile.ticks()); heights.add(profile.height()); spins.add(profile.spin());
        }
        assertTrue(durations.size()>10); assertTrue(heights.size()>100); assertTrue(spins.size()>100);
        assertEquals(CoinToss.Outcome.FUMBLE,CoinToss.profile(1968).outcome());
        assertEquals(CoinToss.Outcome.EDGE,CoinToss.profile(4212).outcome());
    }
    @Test void rareMultiplayerRoundsAreCommittedDrawsAndEndExactlyOnce() {
        for(long seed:new long[]{1968,4212}) {
            var matches=new CoinMatches(); UUID host=UUID.randomUUID(),guest=UUID.randomUUID();
            var pending=matches.invite(host,guest,"medal",true,1);
            var match=matches.accept(guest,pending.id(),2,true,seed);
            assertNull(match.winner()); assertEquals(seed,match.tossSeed()); assertNull(matches.cancel(host,match.id()));
            assertTrue(matches.landed(match.lands()-1).isEmpty()); assertEquals(List.of(match),matches.landed(match.lands()));
            assertTrue(matches.landed(match.lands()).isEmpty()); assertNull(matches.current(host)); assertNull(matches.current(guest));
        }
    }
}
