package org.bmp.fieldguidemastery.progress;

import java.util.HashSet;
import java.util.Set;

/** Persistent facts only; trophy tiers are derived from the active rules. */
public final class EntryProgress {
    public boolean discovered;
    public long actions;
    public long researchedAt;
    public Set<String> variants = new HashSet<>();

    public boolean researched() { return researchedAt > 0; }
    public boolean ready(int required) { return discovered && actions >= required && !researched(); }
    public void recordAction() { if (discovered && actions < Long.MAX_VALUE) actions++; }
    public int tier(int[] thresholds) {
        if (!researched()) return 0;
        int tier = 1;
        for (int threshold : thresholds) if (actions >= threshold) tier++;
        return tier;
    }
    public static int[] validateThresholds(Iterable<? extends Integer> values) {
        java.util.ArrayList<Integer> result = new java.util.ArrayList<>();
        int previous = 0;
        for (Integer value : values) {
            if (value == null || value <= previous) throw new IllegalArgumentException("Thresholds must increase");
            result.add(value);
            previous = value;
        }
        if (result.isEmpty()) throw new IllegalArgumentException("At least one threshold is required");
        return result.stream().mapToInt(Integer::intValue).toArray();
    }
    public static double bonus(int tier, int maxTier, double cap) {
        if (tier <= 1 || maxTier <= 1) return 0;
        return Math.max(0, cap) * Math.min(1, (double) (tier - 1) / (maxTier - 1));
    }
}
