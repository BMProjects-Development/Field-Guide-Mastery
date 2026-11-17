package org.bmp.fieldguidemastery.progress;

import org.junit.jupiter.api.Test;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;

class AdvancementMilestonesTest {
    @Test void categoryTabsKeepStableNamespacesAndDoNotDependOnCatalogOrder() {
        assertEquals("fieldguide:animals", AdvancementMilestones.category(List.of("pack:extra", "fieldguide:animals"), false));
        assertEquals("fieldguide:animals", AdvancementMilestones.category(List.of("fieldguide:animals", "pack:extra"), false));
        assertEquals("fieldguide:bosses", AdvancementMilestones.category(List.of("fieldguide:monsters"), true));
        assertEquals("fieldguidemastery:other", AdvancementMilestones.category(List.of(), false));
        assertEquals("categories/fieldguide/plants", AdvancementMilestones.categoryRoot("fieldguide:plants"));
        assertNotEquals(AdvancementMilestones.categoryRoot("first:animals"), AdvancementMilestones.categoryRoot("second:animals"));
    }
    @Test void killGoalsUseCumulativeDeathsAndIncludeEveryCrossedBoundary() {
        assertTrue(AdvancementMilestones.kills(4).isEmpty());
        assertEquals(List.of("root", "kills/5"), AdvancementMilestones.kills(5));
        assertEquals(List.of("root", "kills/5"), AdvancementMilestones.kills(9));
        assertEquals(List.of("root", "kills/5", "kills/10"), AdvancementMilestones.kills(10));
        for (int boundary : AdvancementMilestones.KILLS) {
            assertFalse(AdvancementMilestones.kills(boundary - 1).contains("kills/" + boundary));
            assertTrue(AdvancementMilestones.kills(boundary).contains("kills/" + boundary));
        }
        assertEquals(AdvancementMilestones.KILLS.size() + 1, AdvancementMilestones.kills(Long.MAX_VALUE).size());
    }
    @Test void discoveryDoesNotPrematurelyGrantResearchOrTrophies() {
        assertTrue(AdvancementMilestones.entry("entity:minecraft/zombie", false, false, 0).isEmpty());
        assertEquals(List.of("root", "first_mob", "discoveries/entity/minecraft/zombie"),
                AdvancementMilestones.entry("entity:minecraft/zombie", false, true, 0));
        assertEquals(List.of("root", "discoveries/block/minecraft/wheat"),
                AdvancementMilestones.entry("block:minecraft/wheat", true, true, 0));
    }
    @Test void restoredTrophiesGrantAllEarnedRanksIncludingModdedEntries() {
        var paths = AdvancementMilestones.entry("entity:example/moth", false, true, 3);
        assertTrue(paths.contains("first_trophy"));
        for (int rank = 1; rank <= 3; rank++) assertTrue(paths.contains("trophies/entity/example/moth/" + rank));
        assertFalse(paths.contains("trophies/entity/example/moth/4"));
        assertNotEquals(AdvancementMilestones.trophy("entity:example/moth", 1), AdvancementMilestones.trophy("entity:other/moth", 1));
        assertNotEquals(AdvancementMilestones.discovery("entity:example/moth"), AdvancementMilestones.discovery("block:example/moth"));
    }
    @Test void globalAndCategoryMedalsHaveDistinctStablePaths() {
        var global = new CollectionMilestones.Milestone(2, 10);
        var category = new CollectionMilestones.Milestone("fieldguide:monsters", 2, 10);
        assertEquals("medals/fieldguidemastery/collection/2/10", AdvancementMilestones.collection(global.id()));
        assertNotEquals(AdvancementMilestones.collection(global.id()), AdvancementMilestones.collection(category.id()));
    }
}
