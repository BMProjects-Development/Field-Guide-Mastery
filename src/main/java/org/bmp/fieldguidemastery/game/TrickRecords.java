package org.bmp.fieldguidemastery.game;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.mojang.logging.LogUtils;
import java.nio.file.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

/** World-local personal records. Broken/future files are never overwritten. */
public final class TrickRecords {
    public record Best(int score, int combo, int perfects) {
        public Best { if (score < 0 || combo < 0 || perfects < 0) throw new IllegalArgumentException("Invalid record"); }
    }
    public static final Best EMPTY = new Best(0, 0, 0);
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final class Player {
        Map<TrickRun.Mode, Best> best = new EnumMap<>(TrickRun.Mode.class);
        int cosmetic;
        int learned;
    }
    private static final class Data { int version = 1; Map<UUID, Player> players = new HashMap<>(); }
    private final Path file;
    private Data data = new Data();
    private boolean writable = true, dirty;
    public TrickRecords(Path file) {
        this.file = file;
        if (!Files.exists(file)) return;
        try (var reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
            Data loaded = GSON.fromJson(reader, Data.class);
            if (loaded == null || loaded.version != 1 || loaded.players == null) throw new IllegalArgumentException("Invalid records");
            for (var e : loaded.players.entrySet()) {
                Player p = e.getValue();
                if (e.getKey() == null || p == null || p.best == null || !TrickCosmetics.valid(p.cosmetic) || p.learned < 0 || p.learned > 7)
                    throw new IllegalArgumentException("Invalid player");
                for (var b : p.best.entrySet()) if (b.getKey() == null || b.getValue() == null || b.getValue().score() < 0
                        || b.getValue().combo() < 0 || b.getValue().perfects() < 0) throw new IllegalArgumentException("Invalid best");
                if (!TrickCosmetics.unlocked(p.cosmetic, Arrays.stream(TrickRun.Mode.values()).map(m->p.best.getOrDefault(m,EMPTY)).toList())) throw new IllegalArgumentException("Locked cosmetic");
            }
            data = loaded;
        } catch (Exception e) {
            writable = false;
            LogUtils.getLogger().error("Cannot load {}. Original trick records will not be overwritten.", file, e);
        }
    }
    public boolean writable() { return writable; }
    public Best best(UUID id, TrickRun.Mode mode) { Player p = data.players.get(id); return p == null ? EMPTY : p.best.getOrDefault(mode, EMPTY); }
    public List<Best> bests(UUID id) { return Arrays.stream(TrickRun.Mode.values()).map(m -> best(id, m)).toList(); }
    public int cosmetic(UUID id) { Player p = data.players.get(id); return p == null ? 0 : p.cosmetic; }
    public int learned(UUID id) { Player p = data.players.get(id); return p == null ? 0 : p.learned; }
    public int unlocked(UUID id) { Player p = data.players.get(id); return p == null ? 0 : unlocked(p); }
    public int unlockedCount(UUID id) { return TrickCosmetics.unlockedCount(bests(id)); }
    private static int unlocked(Player p) { return p.best.entrySet().stream().mapToInt(e -> TrickRun.cosmeticLevel(e.getKey(), e.getValue().score())).max().orElse(0); }
    public boolean record(UUID id, TrickRun run) {
        if (!writable || !run.finished()) return false;
        Player p = data.players.computeIfAbsent(id, ignored -> new Player());
        Best old = best(id, run.mode());
        int perfects = run.mode()==TrickRun.Mode.BALANCE
                ? run.score()>old.score()?run.perfects():run.score()==old.score()?Math.max(old.perfects(),run.perfects()):old.perfects()
                : Math.max(old.perfects(),run.perfects());
        p.best.put(run.mode(), new Best(Math.max(old.score(), run.score()), Math.max(old.combo(), run.bestCombo()), perfects));
        if (run.score() > 0) p.learned |= 1 << run.mode().ordinal();
        dirty = true; return run.score() > old.score() || (run.score()==old.score() && run.perfects()>old.perfects());
    }
    public void select(UUID id, int cosmetic) {
        if (!writable || !TrickCosmetics.unlocked(cosmetic, bests(id))) return;
        data.players.computeIfAbsent(id, ignored -> new Player()).cosmetic = cosmetic; dirty = true;
    }
    public boolean save() {
        if (!writable) return false;
        if (!dirty) return true;
        try {
            Files.createDirectories(file.toAbsolutePath().getParent());
            Path tmp = file.resolveSibling(file.getFileName()+".tmp");
            Files.writeString(tmp, GSON.toJson(data), StandardCharsets.UTF_8);
            try { Files.move(tmp, file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING); }
            catch (AtomicMoveNotSupportedException e) { Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING); }
            dirty = false; return true;
        } catch (Exception e) { LogUtils.getLogger().error("Cannot save trick records", e); return false; }
    }
}
