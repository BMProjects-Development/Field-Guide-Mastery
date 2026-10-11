package org.bmp.fieldguidemastery.progress;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import java.nio.file.*;
import java.util.UUID;
import static org.junit.jupiter.api.Assertions.*;

class ProgressStoreTest {
    @TempDir Path directory;
    @Test void progressSurvivesReloadAndPlayersRemainIndependent() {
        UUID first = UUID.randomUUID(), second = UUID.randomUUID();
        ProgressStore store = new ProgressStore(directory);
        EntryProgress p = new EntryProgress(); p.discovered = true; p.actions = 25; p.researchedAt = 123;
        p.variants.add("temperate");
        store.get(first).entries.put("entity:minecraft/zombie", p);
        store.get(first).imported = true; store.changed(first); store.saveAll();
        ProgressStore reloaded = new ProgressStore(directory);
        var restored = reloaded.get(first).entries.get("entity:minecraft/zombie");
        assertEquals(25, restored.actions); assertEquals(123, restored.researchedAt);
        assertTrue(restored.variants.contains("temperate")); assertTrue(reloaded.get(first).imported);
        assertTrue(reloaded.get(second).entries.isEmpty());
    }
    @Test void corruptedSaveIsNeverOverwritten() throws Exception {
        UUID player = UUID.randomUUID(); Path file = directory.resolve(player + ".json");
        Files.writeString(file, "{invalid json");
        ProgressStore store = new ProgressStore(directory);
        assertFalse(store.writable(player));
        store.get(player).imported = true; store.changed(player); store.saveAll();
        assertEquals("{invalid json", Files.readString(file));
    }
    @Test void earnedCollectorMedalsKeepTheirDateWhenPackGoalsChange() {
        UUID player = UUID.randomUUID();
        String medal = new CollectionMilestones.Milestone(3, 137).id();
        var store = new ProgressStore(directory);
        var p = new EntryProgress(); p.researchedAt = 456; p.discovered = true; p.actions = 137;
        store.get(player).entries.put(medal, p); store.changed(player); store.saveAll();
        var restored = new ProgressStore(directory).get(player).entries.get(medal);
        assertTrue(restored.researched()); assertEquals(456, restored.researchedAt); assertEquals(137, restored.actions);
        assertFalse(CollectionMilestones.generate(80, 7).stream().anyMatch(g -> g.id().equals(medal)));
        assertTrue(CollectionMilestones.generate(200, 7).stream().anyMatch(g -> g.count() == 200));
    }
    @Test void equalGoalsInDifferentCategoriesKeepIndependentOwnership() {
        UUID player = UUID.randomUUID();
        String animals = new CollectionMilestones.Milestone("guide:animals", 2, 10).id();
        String monsters = new CollectionMilestones.Milestone("guide:monsters", 2, 10).id();
        var store = new ProgressStore(directory);
        var p = new EntryProgress(); p.researchedAt = 789; p.discovered = true; p.actions = 10;
        store.get(player).entries.put(animals, p); store.changed(player); store.saveAll();
        var restored = new ProgressStore(directory).get(player);
        assertTrue(restored.entries.get(animals).researched());
        assertEquals(789, restored.entries.get(animals).researchedAt);
        assertFalse(restored.entries.containsKey(monsters));
    }
    @Test void futureSchemaIsProtected() throws Exception {
        UUID player = UUID.randomUUID(); Path file = directory.resolve(player + ".json");
        Files.writeString(file, "{\"schemaVersion\":2,\"entries\":{}}");
        ProgressStore store = new ProgressStore(directory);
        assertFalse(store.writable(player));
    }
}
