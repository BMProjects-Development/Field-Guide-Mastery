package org.bmp.fieldguidemastery.progress;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class MasteryProfileTest {
    private static final MasteryProfile ORDINARY = new MasteryProfile(3, List.of(3, 8, 18), List.of(0.0, .02, .05),
            List.of(0.0, .01, .04), List.of(0.0, 0.0, 0.0));

    @Test
    void passiveAndHostileEntriesUseTheSameRankBoundaries() {
        var progress = new EntryProgress();
        progress.discovered = true;
        for (int actions = 1; actions <= 18; actions++) {
            progress.recordAction();
            progress.completeResearch(ORDINARY.research(), 100);
            int expected = actions < 3 ? 0 : actions < 8 ? 1 : actions < 18 ? 2 : 3;
            assertEquals(expected, ORDINARY.tier(progress));
        }
        assertEquals(0, ORDINARY.next(3));
        assertEquals(.05, ORDINARY.bonus(ORDINARY.attack(), 3));
    }

    @Test
    void bossesCanFinishResearchBeforeTheFirstRank() {
        var boss = new MasteryProfile(1, List.of(3, 5, 8), ORDINARY.attack(), ORDINARY.defence(), ORDINARY.mining());
        var progress = new EntryProgress();
        progress.discovered = true;
        progress.actions = 1;
        assertTrue(progress.completeResearch(boss.research(), 100));
        assertEquals(0, boss.tier(progress));
        assertEquals(3, boss.next(0));
        progress.actions = 3;
        assertEquals(1, boss.tier(progress));
    }

    @Test
    void reducingActiveRanksDoesNotErasePreviouslyEarnedRanks() {
        var progress = new EntryProgress();
        progress.researchedAt = 100;
        progress.earnedTier = 7;
        progress.actions = 12;
        assertEquals(3, ORDINARY.tier(progress));
        assertEquals(7, progress.earnedTier);
        assertEquals(0, ORDINARY.next(3));
    }

    @Test
    void invalidProfilesCannotReachTheServerOrClient() {
        assertThrows(IllegalArgumentException.class, () -> new MasteryProfile(4, ORDINARY.requirements(), ORDINARY.attack(),
                ORDINARY.defence(), ORDINARY.mining()));
        assertThrows(IllegalArgumentException.class, () -> new MasteryProfile(3, List.of(3, 2, 5), ORDINARY.attack(),
                ORDINARY.defence(), ORDINARY.mining()));
        assertThrows(IllegalArgumentException.class, () -> new MasteryProfile(3, ORDINARY.requirements(), List.of(0.0, Double.NaN, 0.0),
                ORDINARY.defence(), ORDINARY.mining()));
    }
}
