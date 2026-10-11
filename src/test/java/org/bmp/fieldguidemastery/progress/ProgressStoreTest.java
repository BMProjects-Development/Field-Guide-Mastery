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
    @Test void futureSchemaIsProtected() throws Exception {
        UUID player = UUID.randomUUID(); Path file = directory.resolve(player + ".json");
        Files.writeString(file, "{\"schemaVersion\":2,\"entries\":{}}");
        ProgressStore store = new ProgressStore(directory);
        assertFalse(store.writable(player));
    }
}
