package org.bmp.fieldguidemastery.progress;

import org.junit.jupiter.api.Test;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

class CollectionMilestonesTest {
    @Test void goalsFitSmallEmptyAndLargePacksWithoutDuplicates() {
        assertEquals(List.of(), CollectionMilestones.thresholds(0));
        assertEquals(List.of(4), CollectionMilestones.thresholds(4));
        assertEquals(List.of(10, 25, 50), CollectionMilestones.thresholds(50));
        assertEquals(List.of(10, 25, 50, 100, 137), CollectionMilestones.thresholds(137));
        var large = CollectionMilestones.thresholds(Integer.MAX_VALUE);
        assertEquals(Integer.MAX_VALUE, large.getLast());
        assertEquals(new TreeSet<>(large).size(), large.size());
        var ids = java.util.stream.IntStream.range(0, 137).mapToObj(Integer::toString).toList();
        var goals = CollectionMilestones.generate(Map.of("", ids), 7, id -> 7);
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
        Map<String, Integer> progress = Map.of("cow", 1, "zombie", 2, "flower", 4, "scanned", 0, "removed", 4, medal, 4);
        assertArrayEquals(new int[]{0, 3, 2, 1, 1}, CollectionMilestones.count(
                List.of("cow", "cow", "zombie", "flower", "scanned", "unknown", medal), 4, id -> progress.getOrDefault(id, 0)));
        assertArrayEquals(new int[]{0, 1, 1, 1, 1}, CollectionMilestones.count(List.of("flower"), 4, progress::get));
    }
    @Test void categoryGoalsUseTheirOwnObtainableContentAndStableNamespacedIdentity() {
        var groups = CollectionMilestones.group(Map.of("cow", List.of("guide:animals", "guide:animals", "pack:life/passive"),
                "sheep", List.of("guide:animals"), "zombie", List.of("guide:monsters"),
                new CollectionMilestones.Milestone(1, 10).id(), List.of("guide:animals")));
        assertEquals(3, groups.get("").size()); assertEquals(2, groups.get("guide:animals").size());
        assertEquals(List.of("zombie"), groups.get("guide:monsters"));
        var goals = CollectionMilestones.generate(groups, 3, id -> 3);
        assertEquals(12, goals.size());
        assertTrue(goals.contains(new CollectionMilestones.Milestone("guide:animals", 1, 2)));
        assertTrue(goals.contains(new CollectionMilestones.Milestone("pack:life/passive", 3, 1)));
        for (var goal : goals) assertEquals(goal, CollectionMilestones.parse(goal.id()));
        assertEquals("fieldguidemastery:collection/1/10", new CollectionMilestones.Milestone(1, 10).id());
        assertEquals(12, goals.stream().map(CollectionMilestones.Milestone::id).distinct().count());
    }
    @Test void categoryCountsOverlapWithoutDuplicatingTheGlobalCollectionOrCountingOtherSpecies() {
        var groups = CollectionMilestones.group(Map.of("cow", List.of("guide:animals", "pack:life/passive"),
                "sheep", List.of("guide:animals"), "zombie", List.of("guide:monsters")));
        var progress = Map.of("cow", 3, "sheep", 1, "zombie", 2, "removed", 3);
        var counts = CollectionMilestones.countByScope(groups, 3, progress::get);
        assertEquals(List.of(0,3,2,1), counts.get(""));
        assertEquals(List.of(0,2,1,1), counts.get("guide:animals"));
        assertEquals(List.of(0,1,1,0), counts.get("guide:monsters"));
        assertEquals(counts, CollectionMilestones.countByScope(groups, 3, progress::get));
    }
    @Test void higherCollectionTargetsOnlyCountEntriesWithThatRank() {
        var groups = CollectionMilestones.group(Map.of("cow", List.of("guide:animals"), "sheep", List.of("guide:animals")));
        var goals = CollectionMilestones.generate(groups, 3, id -> id.equals("cow") ? 1 : 3);
        assertTrue(goals.contains(new CollectionMilestones.Milestone("guide:animals", 1, 2)));
        assertTrue(goals.contains(new CollectionMilestones.Milestone("guide:animals", 3, 1)));
        assertFalse(goals.contains(new CollectionMilestones.Milestone("guide:animals", 3, 2)));
    }
    @Test void collectionGoalsKeepTheirIdentityIndependentlyOfRequiredTrophyRank() {
        var ten = new CollectionMilestones.Milestone("guide:animals",1,10);
        var fifty = new CollectionMilestones.Milestone("guide:animals",1,50);
        var tenHighRank = new CollectionMilestones.Milestone("guide:animals",7,10);
        assertTrue(ten.grade() < fifty.grade());
        assertNotEquals(ten.id(), tenHighRank.id());
        assertNotEquals(ten.id(), new CollectionMilestones.Milestone("guide:monsters",1,10).id());
    }
}
