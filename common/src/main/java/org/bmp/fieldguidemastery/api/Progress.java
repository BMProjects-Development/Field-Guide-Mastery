package org.bmp.fieldguidemastery.api;

import java.util.List;

/** Counts of distinct canonical Field Guide entries. Empty scopes never complete. */
public record Progress(int known, int total, List<Integer> thresholds) {
    public static final Progress EMPTY = new Progress(0, 0, List.of());
    public Progress {
        if (known < 0 || total < known) throw new IllegalArgumentException("Invalid counts");
        thresholds = thresholds.stream().filter(n -> n > 0 && n <= 100).distinct().sorted().toList();
    }
    public int remaining() { return total - known; }
    public double fraction() { return total == 0 ? 0 : (double) known / total; }
    public boolean reached(int percent) {
        return total > 0 && percent > 0 && percent <= 100 && known * 100L >= total * (long) percent;
    }
    public int current() { return thresholds.stream().filter(this::reached).reduce(0, (a, b) -> b); }
    public int next() { return thresholds.stream().filter(n -> !reached(n)).findFirst().orElse(0); }
}
