package org.bmp.fieldguidemastery.progress;

import org.junit.jupiter.api.Test;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

class CollectionMilestonesTest {
    private EntryProgress earned(long actions) {
        var p = new EntryProgress(); p.discovered = true; p.researchedAt = 123; p.actions = actions; return p;
    }
    @Test void goalsFitSmallEmptyAndLargePacksWithoutDuplicates() {
        assertEquals(List.of(), CollectionMilestones.thresholds(0));
        assertEquals(List.of(4), CollectionMilestones.thresholds(4));
        assertEquals(List.of(10, 25, 50), CollectionMilestones.thresholds(50));
        assertEquals(List.of(10, 25, 50, 100, 137), CollectionMilestones.thresholds(137));
        var large = CollectionMilestones.thresholds(Integer.MAX_VALUE);
        assertEquals(Integer.MAX_VALUE, large.getLast());
        assertEquals(new TreeSet<>(large).size(), large.size());
        var goals = CollectionMilestones.generate(137, 7);
        assertEquals(35, goals.size());
        assertEquals(35, goals.stream().map(CollectionMilestones.Milestone::id).distinct().count());
        for (var goal : goals) {
            assertTrue(goal.count() <= 137 && goal.tier() <= 7);
            assertEquals(goal, CollectionMilestones.parse(goal.id()));
        }
    }
    @Test void canonicalIdentityRejectsMalformedOrUnrelatedEntries() {
        for (String id : List.of("entity:minecraft/cow", "fieldguidemastery:collection/root", "fieldguidemastery:collection/0/10",
                "fieldguidemastery:collection/1/-1", "fieldguidemastery:collection/01/10", "fieldguidemastery:collection/1/10/extra"))
            assertNull(CollectionMilestones.parse(id));
        assertNull(CollectionMilestones.parse(null));
    }
    @Test void upgradesCountTowardLowerRanksButMedalsStaleEntriesAndUnresearchedEntriesDoNot() {
        String medal = new CollectionMilestones.Milestone(1, 10).id();
        var unresearched = new EntryProgress(); unresearched.discovered = true; unresearched.actions = 100;
        Map<String, EntryProgress> progress = Map.of("cow", earned(0), "zombie", earned(10), "flower", earned(100),
                "scanned", unresearched, "removed", earned(100), medal, earned(100));
        assertArrayEquals(new int[]{0, 3, 2, 1, 1}, CollectionMilestones.count(
                List.of("cow", "cow", "zombie", "flower", "scanned", "unknown", medal), progress, new int[]{10, 25, 50}));
        assertArrayEquals(new int[]{0, 1, 1, 1, 1}, CollectionMilestones.count(List.of("flower"), progress, new int[]{10, 25, 50}));
    }
}
