package org.bmp.fieldguidemastery.progress;

import org.junit.jupiter.api.Test;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;

class EntryProgressTest {
    @Test void aliasesMergeFactsWithoutDoubleCountingActionsOrResettingDates() {
        var canonical = new EntryProgress(); canonical.actions = 25; canonical.researchedAt = 200; canonical.earnedTier = 3;
        var alias = new EntryProgress(); alias.discovered = true; alias.actions = 10; alias.researchedAt = 100; alias.earnedTier = 4;
        canonical.lastTrophyAt = 500; canonical.lastTrophyGameTime = 24000;
        alias.lastTrophyAt = 700; alias.lastTrophyGameTime = 48000;
        alias.variants.add("warm"); canonical.variants.add("cold");
        canonical.merge(alias); canonical.merge(alias);
        assertEquals(25, canonical.actions); assertEquals(100, canonical.researchedAt); assertEquals(4, canonical.earnedTier);
        assertTrue(canonical.discovered); assertEquals(java.util.Set.of("warm", "cold"), canonical.variants);
        assertEquals(700, canonical.lastTrophyAt); assertEquals(48000, canonical.lastTrophyGameTime);
    }
    @Test void trophyDatesChangeOnlyWhenANewRankIsEarned() {
        var progress = new EntryProgress(); progress.discovered = true; progress.researchedAt = 1;
        assertFalse(progress.awardTier(0, 100, 1000)); assertEquals(0, progress.lastTrophyAt);
        assertTrue(progress.awardTier(1, 100, 0));
        assertEquals(100, progress.lastTrophyAt); assertEquals(0, progress.lastTrophyGameTime);
        assertFalse(progress.awardTier(1, 200, 2000)); assertFalse(progress.awardTier(0, 300, 3000));
        assertEquals(100, progress.lastTrophyAt); assertEquals(0, progress.lastTrophyGameTime);
        assertTrue(progress.awardTier(3, 400, 26000));
        assertEquals(3, progress.earnedTier); assertEquals(400, progress.lastTrophyAt); assertEquals(26000, progress.lastTrophyGameTime);
        progress.earnedTier = progress.tier(new int[]{100, 1000});
        assertEquals(400, progress.lastTrophyAt); assertEquals(26000, progress.lastTrophyGameTime);
    }
    @Test void earnedRanksCannotBeLostWhenThresholdsIncrease() {
        var p = new EntryProgress(); p.discovered = true; p.researchedAt = 1; p.actions = 25; p.earnedTier = 3;
        assertEquals(3, p.tier(new int[]{100, 1000}));
        p.actions = 1000; assertEquals(3, p.tier(new int[]{100, 1000}));
    }
    private final int[] thresholds = {10,25,50,100,250,500};
    @Test void practiceRequiresDiscoveryAndIncludesTheFirstThreeKills() {
        EntryProgress p = new EntryProgress();
        p.recordAction(); assertEquals(0, p.actions); assertFalse(p.completeResearch(3, 100));
        p.discovered = true;
        for (int i = 0; i < 2; i++) { p.recordAction(); assertFalse(p.completeResearch(3, 100)); }
        assertEquals(0, p.tier(thresholds));
        p.recordAction(); assertTrue(p.completeResearch(3, 100));
        assertEquals(1, p.tier(thresholds)); assertFalse(p.completeResearch(3, 200)); assertEquals(100, p.researchedAt);
        for (int i = 0; i < 7; i++) p.recordAction();
        assertEquals(10, p.actions); assertEquals(2, p.tier(thresholds));
    }
    @Test void pendingResearchFromOldSavesImmediatelyAwardsTheEarnedTier() {
        EntryProgress p = new EntryProgress(); p.discovered = true; p.actions = 500;
        assertEquals(0, p.tier(thresholds));
        assertTrue(p.completeResearch(3, 100)); assertEquals(7, p.tier(thresholds));
    }
    @Test void boundariesAndImportedResearchDoNotFabricateKills() {
        EntryProgress p = new EntryProgress(); p.researchedAt = 1;
        assertEquals(1, p.tier(thresholds)); assertEquals(0, p.actions);
        for (int i = 0; i < thresholds.length; i++) {
            p.actions = thresholds[i] - 1; assertEquals(i + 1, p.tier(thresholds));
            p.actions++; assertEquals(i + 2, p.tier(thresholds));
        }
        p.actions = Long.MAX_VALUE; p.discovered = true; p.recordAction();
        assertEquals(Long.MAX_VALUE, p.actions);
    }
    @Test void invalidRulesAreRejectedAndBonusesStayCapped() {
        assertThrows(IllegalArgumentException.class, () -> EntryProgress.validateThresholds(List.of(10,10)));
        assertThrows(IllegalArgumentException.class, () -> EntryProgress.validateThresholds(List.of(25,10)));
        assertThrows(IllegalArgumentException.class, () -> EntryProgress.validateThresholds(List.of()));
        assertEquals(0, EntryProgress.bonus(1,7,0.05));
        assertEquals(0.05, EntryProgress.bonus(7,7,0.05), 0.00001);
        assertEquals(0.05, EntryProgress.bonus(100,7,0.05), 0.00001);
    }
}
