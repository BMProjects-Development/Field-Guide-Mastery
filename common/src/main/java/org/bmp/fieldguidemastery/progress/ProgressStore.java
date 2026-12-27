package org.bmp.fieldguidemastery.progress;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParser;
import com.mojang.logging.LogUtils;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;

public final class ProgressStore {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private final Path directory;
    private final Map<UUID, PlayerProgress> loaded = new HashMap<>();
    private final Set<UUID> dirty = new HashSet<>();
    private final Set<UUID> readOnly = new HashSet<>();
    private final Set<UUID> pendingUnload = new HashSet<>();

    public ProgressStore(Path directory) { this.directory = directory; }
    public PlayerProgress get(UUID uuid) {
        pendingUnload.remove(uuid);
        return loaded.computeIfAbsent(uuid, this::load);
    }
    public PlayerProgress loaded(UUID uuid) { return loaded.get(uuid); }
    public void changed(UUID uuid) { dirty.add(uuid); }
    private PlayerProgress load(UUID uuid) {
        Path path = directory.resolve(uuid + ".json");
        if (Files.notExists(path)) return new PlayerProgress();
        try (var reader = Files.newBufferedReader(path, StandardCharsets.UTF_8)) {
            var json = JsonParser.parseReader(reader).getAsJsonObject();
            int version = json.has("schemaVersion") ? Integer.parseInt(json.get("schemaVersion").toString()) : 1;
            PlayerProgress data = GSON.fromJson(json, PlayerProgress.class);
            if (data == null || version < 1 || version > 2 || data.entries == null || data.stages == null || data.medalNotes == null || data.mobKills < 0)
                throw new IOException("Unsupported or invalid mastery save");
            for (var note : data.medalNotes.entrySet())
                if (CollectionMilestones.parse(note.getKey()) == null || note.getValue() == null || note.getValue().length() > 1024)
                    throw new IOException("Invalid medal note " + note.getKey());
            for (var entry : data.entries.entrySet()) {
                EntryProgress p = entry.getValue();
                if (p == null || p.actions < 0 || p.researchedAt < 0 || p.lastTrophyAt < 0 || p.lastTrophyGameTime < 0 || p.earnedTier < 0 || p.variants == null)
                    throw new IOException("Invalid entry " + entry.getKey());
            }
            if (version == 1) {
                Path backup = directory.resolve(uuid + ".v1.bak");
                if (!Files.exists(backup)) Files.copy(path, backup);
                data.schemaVersion = 2;
                data.migrateDiscovery = true;
                dirty.add(uuid);
            }
            return data;
        } catch (Exception e) {
            readOnly.add(uuid);
            LogUtils.getLogger().error("Cannot load {}. Original file will not be overwritten.", path, e);
            return new PlayerProgress();
        }
    }
    public boolean writable(UUID uuid) { get(uuid); return !readOnly.contains(uuid); }
    public boolean save(UUID uuid) {
        if (readOnly.contains(uuid)) return false;
        if (!dirty.contains(uuid)) return true;
        try {
            Files.createDirectories(directory);
            Path destination = directory.resolve(uuid + ".json");
            Path temporary = directory.resolve(uuid + ".json.tmp");
            Files.writeString(temporary, GSON.toJson(loaded.get(uuid)), StandardCharsets.UTF_8);
            try { Files.move(temporary, destination, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING); }
            catch (AtomicMoveNotSupportedException e) { Files.move(temporary, destination, StandardCopyOption.REPLACE_EXISTING); }
            dirty.remove(uuid);
            return true;
        } catch (IOException e) { LogUtils.getLogger().error("Cannot save mastery for {}", uuid, e); return false; }
    }
    public void saveAll() {
        for (UUID uuid : List.copyOf(dirty)) {
            if (save(uuid) && pendingUnload.remove(uuid)) loaded.remove(uuid);
        }
    }
    public void unload(UUID uuid) {
        if (dirty.contains(uuid) && !save(uuid)) {
            pendingUnload.add(uuid);
            return;
        }
        loaded.remove(uuid);
        readOnly.remove(uuid);
    }
}
