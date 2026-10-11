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
    @Test void categoryGoalsUseTheirOwnObtainableContentAndStableNamespacedIdentity() {
        var groups = CollectionMilestones.group(Map.of("cow", List.of("guide:animals", "guide:animals", "pack:life/passive"),
                "sheep", List.of("guide:animals"), "zombie", List.of("guide:monsters"),
                new CollectionMilestones.Milestone(1, 10).id(), List.of("guide:animals")));
        assertEquals(3, groups.get("").size()); assertEquals(2, groups.get("guide:animals").size());
        assertEquals(List.of("zombie"), groups.get("guide:monsters"));
        var goals = CollectionMilestones.generate(groups, 3);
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
        var progress = Map.of("cow", earned(25), "sheep", earned(0), "zombie", earned(10), "removed", earned(100));
        var counts = CollectionMilestones.countByScope(groups, progress, new int[]{10,25});
        assertEquals(List.of(0,3,2,1), counts.get(""));
        assertEquals(List.of(0,2,1,1), counts.get("guide:animals"));
        assertEquals(List.of(0,1,1,0), counts.get("guide:monsters"));
        assertEquals(counts, CollectionMilestones.countByScope(groups, progress, new int[]{10,25}), "Cache equality must compare counters, not array identities");
    }
    @Test void medalAppearanceVariesByCountAndCategoryIndependentlyOfRequiredTrophyRank() {
        var ten = new CollectionMilestones.Milestone("guide:animals",1,10);
        var fifty = new CollectionMilestones.Milestone("guide:animals",1,50);
        var tenHighRank = new CollectionMilestones.Milestone("guide:animals",7,10);
        assertNotEquals(ten.metalColor(), fifty.metalColor()); assertTrue(ten.grade() < fifty.grade());
        assertEquals(ten.metalColor(), tenHighRank.metalColor());
        assertEquals(ten.enamelColor(), tenHighRank.enamelColor());
        assertNotEquals(ten.enamelColor(), new CollectionMilestones.Milestone("guide:monsters",1,10).enamelColor());
    }
}
