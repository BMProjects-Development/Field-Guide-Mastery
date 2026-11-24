package org.bmp.fieldguidemastery.progress;

import org.junit.jupiter.api.Test;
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
        assertFalse(progress.awardTier(3, 500, 27000));
        assertEquals(400, progress.lastTrophyAt); assertEquals(26000, progress.lastTrophyGameTime);
    }
    @Test void undiscoveredEntriesCannotRecordPracticeAndCountersSaturate() {
        var progress = new EntryProgress();
        progress.recordAction();
        assertEquals(0, progress.actions);
        assertFalse(progress.completeResearch(1, 100));
        progress.discovered = true;
        progress.actions = Long.MAX_VALUE;
        progress.recordAction();
        assertEquals(Long.MAX_VALUE, progress.actions);
        assertTrue(progress.completeResearch(1, 100));
        assertFalse(progress.completeResearch(1, 200));
        assertEquals(100, progress.researchedAt);
    }
}