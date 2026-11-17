package org.bmp.fieldguidemastery.progress;

import java.util.HashSet;
import java.util.Set;

/** Persistent facts only; trophy tiers are derived from the active rules. */
public final class EntryProgress {
    public boolean discovered;
    public long actions;
    public long researchedAt;
    public long lastTrophyAt, lastTrophyGameTime;
    public int earnedTier;
    public Set<String> variants = new HashSet<>();

    public boolean researched() { return researchedAt > 0; }
    /** Complete from validated server progress, including pending research loaded from older saves. */
    public boolean completeResearch(int required, long now) {
        if (!discovered || actions < required || researched()) return false;
        researchedAt = Math.max(1, now);
        return true;
    }
    public void recordAction() { if (discovered && actions < Long.MAX_VALUE) actions++; }
    /** Only a newly earned rank has a new award date; restoring a retained rank does not. */
    public boolean awardTier(int tier, long now, long gameTime) {
        if (tier <= earnedTier) return false;
        earnedTier = tier;
        lastTrophyAt = Math.max(1, now); lastTrophyGameTime = Math.max(0, gameTime);
        return true;
    }
    /** Aliases describe the same species: merge facts without adding duplicate action counts. */
    public void merge(EntryProgress other) {
        discovered |= other.discovered;
        actions = Math.max(actions, other.actions);
        earnedTier = Math.max(earnedTier, other.earnedTier);
        if (other.lastTrophyAt > lastTrophyAt) {
            lastTrophyAt = other.lastTrophyAt; lastTrophyGameTime = other.lastTrophyGameTime;
        }
        if (other.researchedAt > 0) researchedAt = researchedAt == 0 ? other.researchedAt : Math.min(researchedAt, other.researchedAt);
        variants.addAll(other.variants);
    }
    public int tier(int[] thresholds) {
        if (!researched()) return 0;
        int tier = 1;
        for (int threshold : thresholds) if (actions >= threshold) tier++;
        return Math.max(tier, earnedTier);
    }
    public static int[] validateThresholds(Iterable<? extends Integer> values) {
        java.util.ArrayList<Integer> result = new java.util.ArrayList<>();
        int previous = 0;
        for (Integer value : values) {
            if (result.size() >= 4096) throw new IllegalArgumentException("Too many mastery thresholds");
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
