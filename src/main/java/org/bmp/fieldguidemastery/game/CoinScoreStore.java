package org.bmp.fieldguidemastery.game;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.mojang.logging.LogUtils;
import java.nio.file.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

/** One world-owned scoreboard, independent of trophy progress and client sessions. */
public final class CoinScoreStore {
    public record Score(String name, long wins, long losses) {}
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final class Data { int version = 1; Map<UUID, Score> scores = new HashMap<>(); }
    private final Path file;
    private Data data = new Data();
    private boolean writable = true, dirty;
    public CoinScoreStore(Path file) {
        this.file = file;
        if (!Files.exists(file)) return;
        try (var reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
            Data loaded = GSON.fromJson(reader, Data.class);
            if (loaded == null || loaded.version != 1 || loaded.scores == null) throw new IllegalArgumentException("Invalid scoreboard");
            for (var e : loaded.scores.entrySet()) if (e.getKey() == null || e.getValue() == null
                    || e.getValue().name() == null || e.getValue().wins() < 0 || e.getValue().losses() < 0)
                throw new IllegalArgumentException("Invalid score");
            data = loaded;
        } catch (Exception e) {
            writable = false;
            LogUtils.getLogger().error("Cannot load {}. Original scoreboard will not be overwritten.", file, e);
        }
    }
    public boolean writable() { return writable; }
    public Score get(UUID id) { return data.scores.getOrDefault(id, new Score("", 0, 0)); }
    public Map<UUID, Score> scores() { return Map.copyOf(data.scores); }
    public void record(UUID winner, String winnerName, UUID loser, String loserName) {
        if (!writable || winner.equals(loser)) return;
        Score w = get(winner), l = get(loser);
        data.scores.put(winner, new Score(winnerName, increment(w.wins()), w.losses()));
        data.scores.put(loser, new Score(loserName, l.wins(), increment(l.losses()))); dirty = true;
    }
    private static long increment(long value) { return value == Long.MAX_VALUE ? value : value + 1; }
    public boolean save() {
        if (!writable) return false;
        if (!dirty) return true;
        try {
            Files.createDirectories(file.getParent());
            Path tmp = file.resolveSibling(file.getFileName() + ".tmp");
            Files.writeString(tmp, GSON.toJson(data), StandardCharsets.UTF_8);
            try { Files.move(tmp, file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING); }
            catch (AtomicMoveNotSupportedException e) { Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING); }
            dirty = false; return true;
        } catch (Exception e) { LogUtils.getLogger().error("Cannot save coin scoreboard", e); return false; }
    }
}
