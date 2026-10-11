package org.bmp.fieldguidemastery.progress;

import org.bmp.fieldguidemastery.network.*;
import org.junit.jupiter.api.Test;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

class CollectionStatsTest {
    private TrophyDefinition def(String id, String... categories) { return new TrophyDefinition(id, id, id, false, List.of(categories)); }
    private EntryView progress(String id, int tier) { return new EntryView(id, id, id, false, 0, tier > 0 ? 1 : 0, tier, 3, 0, 0, 0); }
    @Test void overlappingCategoriesCountEachTrophyOnceAndIncludeUndiscoveredEntries() {
        var a = def("a", "mobs", "animals"); var b = def("b", "plants");
        assertEquals(new CollectionStats(2, 1, 0, 3, 14),
                CollectionStats.of(List.of(a, a, b), Map.of("a", progress("a", 3)), 7));
    }
    @Test void RemovedEntriesDoNotInflateCompletionAndMaxTierIsCappedAfterRuleChanges() {
        assertEquals(new CollectionStats(2, 1, 1, 4, 8), CollectionStats.of(List.of(def("a"), def("b")),
                Map.of("a", progress("a", 7), "b", progress("b", 0), "removed", progress("removed", 7)), 4));
    }
    @Test void EmptyCollectionsHaveNoArtificialCompletion() {
        assertEquals(new CollectionStats(0, 0, 0, 0, 0), CollectionStats.of(List.of(), Map.of(), 7));
    }
    @Test void collectorMedalsAreSingleGoalsRegardlessOfTheirRank() {
        String medal = new CollectionMilestones.Milestone(4, 25).id();
        String locked = new CollectionMilestones.Milestone(7, 25).id();
        assertEquals(new CollectionStats(3, 2, 1, 4, 9), CollectionStats.of(List.of(def("cow"), def(medal), def(locked)),
                Map.of("cow", progress("cow", 3), medal, progress(medal, 4)), 7));
    }
}
