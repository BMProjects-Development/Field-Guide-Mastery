package org.bmp.fieldguidemastery.progress;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import java.nio.file.*;
import java.util.UUID;
import static org.junit.jupiter.api.Assertions.*;

class ProgressStoreTest {
    @TempDir Path directory;
    @Test void legacyEquipmentIsArchivedWithoutLosingResearchOrOrphanedEntries() throws Exception {
        UUID uuid = UUID.randomUUID(); Path file = directory.resolve(uuid + ".json");
        String old = """
                {"schemaVersion":1,"imported":true,"equippedMedals":["broken"],"title":"old-title",
                 "claimedRewards":{"entity:minecraft/zombie":7},"entries":{
                 "entity:minecraft/zombie":{"discovered":true,"actions":500,"researchedAt":123,"variants":["baby"]},
                 "entity:removedmod/moth":{"discovered":true,"actions":25,"researchedAt":456,"variants":[]},
                 "fieldguidemastery:collection/3/137":{"discovered":true,"actions":137,"researchedAt":789,"variants":[]}}}
                """;
        Files.writeString(file, old);
        var store = new ProgressStore(directory); var p = store.get(uuid);
        assertTrue(store.writable(uuid)); assertEquals(2, p.schemaVersion); assertTrue(p.migrateDiscovery);
        assertEquals(500, p.entries.get("entity:minecraft/zombie").actions);
        assertEquals(123, p.entries.get("entity:minecraft/zombie").researchedAt);
        assertTrue(p.entries.get("entity:minecraft/zombie").variants.contains("baby"));
        assertEquals(456, p.entries.get("entity:removedmod/moth").researchedAt);
        assertEquals(789, p.entries.get("fieldguidemastery:collection/3/137").researchedAt);
        assertEquals(old, Files.readString(directory.resolve(uuid + ".v1.bak")));
        assertTrue(store.save(uuid));
        String migrated = Files.readString(file); assertFalse(migrated.contains("equippedMedals")); assertFalse(migrated.contains("claimedRewards"));
        var reloaded = new ProgressStore(directory).get(uuid);
        assertEquals(3, reloaded.entries.size()); assertTrue(reloaded.migrateDiscovery);
    }
    @Test void rankAndIndependentPlayerStateSurviveUnloadAndReload() {
        var first = UUID.randomUUID(); var second = UUID.randomUUID(); var store = new ProgressStore(directory);
        var p = new EntryProgress(); p.discovered = true; p.actions = 25; p.earnedTier = 5; p.researchedAt = 42;
        p.lastTrophyAt = 123456; p.lastTrophyGameTime = 48000;
        store.get(first).entries.put("entity:pack/moth", p); store.changed(first); store.unload(first);
        var loaded = new ProgressStore(directory).get(first).entries.get("entity:pack/moth");
        assertEquals(25, loaded.actions); assertEquals(5, loaded.earnedTier); assertEquals(42, loaded.researchedAt);
        assertEquals(123456, loaded.lastTrophyAt); assertEquals(48000, loaded.lastTrophyGameTime);
        assertTrue(store.get(second).entries.isEmpty());
    }
    @Test void aFailedLogoutWriteCanRetryAndReleaseThePlayerFromMemory() throws Exception {
        UUID uuid = UUID.randomUUID();
        Path obstruction = Files.createDirectory(directory.resolve(uuid + ".json.tmp"));
        var store = new ProgressStore(directory);
        store.get(uuid).mobKills = 15;
        store.changed(uuid);
        store.unload(uuid);
        assertNotNull(store.loaded(uuid));
        Files.delete(obstruction);
        store.saveAll();
        assertNull(store.loaded(uuid));
        assertEquals(15, new ProgressStore(directory).get(uuid).mobKills);
    }
    @Test void corruptedOrFutureSavesAreNeverOverwritten() throws Exception {
        for (String content : new String[]{"{invalid json", "{\"schemaVersion\":3,\"entries\":{}}", "{\"schemaVersion\":2,\"entries\":{\"x\":{\"actions\":-1}}}"}) {
            UUID uuid = UUID.randomUUID(); var file = directory.resolve(uuid + ".json"); Files.writeString(file, content);
            var store = new ProgressStore(directory); assertFalse(store.writable(uuid)); store.changed(uuid);
            assertFalse(store.save(uuid)); assertEquals(content, Files.readString(file));
        }
    }
    @Test void migrationNeverReplacesTheFirstBackup() throws Exception {
        UUID uuid = UUID.randomUUID(); var file = directory.resolve(uuid + ".json");
        Files.writeString(file, "{\"schemaVersion\":1,\"entries\":{}}");
        Files.writeString(directory.resolve(uuid + ".v1.bak"), "original backup");
        var store = new ProgressStore(directory); assertTrue(store.writable(uuid)); assertTrue(store.save(uuid));
        assertEquals("original backup", Files.readString(directory.resolve(uuid + ".v1.bak")));
    }
    @Test void cumulativeMobKillsSurviveRestartAndOldSavesDefaultToZero() throws Exception {
        UUID uuid = UUID.randomUUID(); var file = directory.resolve(uuid + ".json");
        Files.writeString(file, "{\"schemaVersion\":2,\"entries\":{}}");
        var store = new ProgressStore(directory);
        assertEquals(0, store.get(uuid).mobKills);
        store.get(uuid).mobKills = 25; store.changed(uuid); store.unload(uuid);
        assertEquals(25, new ProgressStore(directory).get(uuid).mobKills);
    }
    @Test void negativeMobKillCountsAreProtectedFromOverwrite() throws Exception {
        UUID uuid = UUID.randomUUID(); var file = directory.resolve(uuid + ".json");
        String invalid = "{\"schemaVersion\":2,\"mobKills\":-1,\"entries\":{}}";
        Files.writeString(file, invalid);
        var store = new ProgressStore(directory); assertFalse(store.writable(uuid));
        store.changed(uuid); assertFalse(store.save(uuid)); assertEquals(invalid, Files.readString(file));
    }
    @Test void medalNotesSurviveRestartWithoutChangingSpeciesProgressAndDefaultEmptyInOldSaves() throws Exception {
        UUID first = UUID.randomUUID(), second = UUID.randomUUID();
        Files.writeString(directory.resolve(first + ".json"), "{\"schemaVersion\":2,\"entries\":{}}");
        var store = new ProgressStore(directory);
        assertTrue(store.get(first).medalNotes.isEmpty());
        String medal = new CollectionMilestones.Milestone("fieldguide:animals", 3, 10).id();
        store.get(first).medalNotes.put(medal, "Трофей III\n" + "я".repeat(1000));
        store.changed(first); store.unload(first);
        var reloaded = new ProgressStore(directory);
        assertEquals("Трофей III\n" + "я".repeat(1000), reloaded.get(first).medalNotes.get(medal));
        assertTrue(reloaded.get(first).entries.isEmpty());
        assertTrue(reloaded.get(second).medalNotes.isEmpty());
        reloaded.get(first).medalNotes.remove(medal); reloaded.changed(first); reloaded.unload(first);
        assertTrue(new ProgressStore(directory).get(first).medalNotes.isEmpty());
    }
    @Test void invalidMedalNotesProtectTheOriginalSave() throws Exception {
        for (String note : new String[]{"null", "{\"entity:minecraft/cow\":\"bad key\"}",
                "{\"fieldguidemastery:collection/1/10\":null}",
                "{\"fieldguidemastery:collection/1/10\":\"" + "x".repeat(1025) + "\"}"}) {
            UUID uuid = UUID.randomUUID(); var file = directory.resolve(uuid + ".json");
            String invalid = "{\"schemaVersion\":2,\"entries\":{},\"medalNotes\":" + note + "}";
            Files.writeString(file, invalid);
            var store = new ProgressStore(directory);
            assertFalse(store.writable(uuid)); store.changed(uuid);
            assertFalse(store.save(uuid)); assertEquals(invalid, Files.readString(file));
        }
    }
    @Test void legacyTrophyDatesRemainUnknownAndInvalidDatesProtectTheSave() throws Exception {
        var uuid = UUID.randomUUID(); var file = directory.resolve(uuid + ".json");
        Files.writeString(file, "{\"schemaVersion\":2,\"entries\":{\"entity:minecraft/cow\":{\"researchedAt\":100,\"earnedTier\":3}}}");
        var legacy = new ProgressStore(directory).get(uuid).entries.get("entity:minecraft/cow");
        assertEquals(100, legacy.researchedAt); assertEquals(0, legacy.lastTrophyAt); assertEquals(0, legacy.lastTrophyGameTime);
        for (String field : new String[]{"lastTrophyAt", "lastTrophyGameTime"}) {
            String invalid = "{\"schemaVersion\":2,\"entries\":{\"entity:minecraft/cow\":{\"" + field + "\":-1}}}";
            Files.writeString(file, invalid);
            var store = new ProgressStore(directory); assertFalse(store.writable(uuid));
            store.changed(uuid); assertFalse(store.save(uuid)); assertEquals(invalid, Files.readString(file));
        }
    }
}
