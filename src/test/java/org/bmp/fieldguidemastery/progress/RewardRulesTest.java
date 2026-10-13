package org.bmp.fieldguidemastery.progress;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class RewardRulesTest {
    @Test void existingTrophiesCanClaimEveryEarlierRankExactlyOnce() {
        int claimed = 0;
        for (int rank = 1; rank <= 7; rank++) {
            int next = RewardRules.next(7, claimed, false);
            assertEquals(rank, next); claimed = next;
        }
        assertEquals(0, RewardRules.next(7, claimed, false));
        assertEquals(0, RewardRules.next(2, claimed, false));
    }
    @Test void collectorMedalGrantsOnlyItsOwnRank() {
        assertEquals(5, RewardRules.next(5, 0, true));
        assertEquals(0, RewardRules.next(5, 5, true));
    }
    @Test void earlyRanksGiveMaterialsAndLateRanksGiveOnlyCosmetics() {
        for (int rank = 1; rank <= 4; rank++) {
            var reward = RewardRules.reward(rank, 7, false, false, false);
            assertTrue(reward.experience() > 0); assertTrue(reward.count() > 0);
            assertEquals(RewardRules.Cosmetic.NONE, reward.cosmetic());
        }
        assertEquals(RewardRules.Cosmetic.TITLE, RewardRules.reward(5, 7, false, false, false).cosmetic());
        assertEquals(RewardRules.Cosmetic.PREFIX, RewardRules.reward(6, 7, false, false, false).cosmetic());
        var legend = RewardRules.reward(7, 7, false, true, false);
        assertEquals(RewardRules.Cosmetic.LEGEND, legend.cosmetic()); assertEquals(0, legend.count()); assertEquals(0, legend.experience());
    }
    @Test void customRankCountsRemainValidAndInvalidRanksAreRejected() {
        assertEquals(RewardRules.Cosmetic.TITLE, RewardRules.reward(2, 3, true, false, false).cosmetic());
        assertEquals("minecraft:bone_meal", RewardRules.reward(1, 7, true, false, false).item());
        assertEquals("minecraft:emerald", RewardRules.reward(1, 7, false, true, false).item());
        assertThrows(IllegalArgumentException.class, () -> RewardRules.reward(8, 7, false, false, false));
        assertThrows(IllegalArgumentException.class, () -> RewardRules.reward(0, 7, false, false, false));
    }
}
