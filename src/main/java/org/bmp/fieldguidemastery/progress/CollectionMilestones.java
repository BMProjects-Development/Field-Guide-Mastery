package org.bmp.fieldguidemastery.progress;

import java.util.*;

/** Pack-sized, non-recursive collection goals. Higher ranks also satisfy lower-rank goals. */
public final class CollectionMilestones {
    public static final String CATEGORY = "fieldguidemastery:collection_medals";
    private static final String PREFIX = "fieldguidemastery:collection/";
    public record Milestone(int tier, int count) {
        public Milestone {
            if (tier < 1 || count < 1) throw new IllegalArgumentException("Positive collection goal required");
        }
        public String id() { return PREFIX + tier + "/" + count; }
    }
    public static Milestone parse(String id) {
        if (id == null || !id.startsWith(PREFIX)) return null;
        String[] parts = id.substring(PREFIX.length()).split("/", -1);
        if (parts.length != 2) return null;
        try {
            var result = new Milestone(Integer.parseInt(parts[0]), Integer.parseInt(parts[1]));
            return result.id().equals(id) ? result : null;
        } catch (IllegalArgumentException e) { return null; }
    }
    public static List<Integer> thresholds(int total) {
        if (total <= 0) return List.of();
        SortedSet<Integer> goals = new TreeSet<>();
        // 10, 25, 50, 100, 250, 500, ... plus the exact size of the installed catalog.
        for (long scale = 1; scale <= total; scale *= 10) {
            for (int base : new int[]{10, 25, 50}) {
                long goal = base * scale;
                if (goal <= total) goals.add((int) goal);
            }
        }
        goals.add(total);
        return List.copyOf(goals);
    }
    public static List<Milestone> generate(int total, int tiers) {
        var counts = thresholds(total);
        List<Milestone> result = new ArrayList<>();
        for (int tier = 1; tier <= tiers; tier++) for (int count : counts) result.add(new Milestone(tier, count));
        return List.copyOf(result);
    }
    public static int[] count(Collection<String> catalog, Map<String, EntryProgress> progress, int[] thresholds) {
        int tiers = thresholds.length + 1;
        int[] counts = new int[tiers + 1];
        for (String id : new HashSet<>(catalog)) {
            if (parse(id) != null) continue;
            EntryProgress entry = progress.get(id);
            if (entry == null || !entry.researched()) continue;
            counts[Math.min(tiers, entry.tier(thresholds))]++;
        }
        for (int tier = tiers - 1; tier >= 1; tier--) counts[tier] += counts[tier + 1];
        return counts;
    }
    private CollectionMilestones() {}
}
