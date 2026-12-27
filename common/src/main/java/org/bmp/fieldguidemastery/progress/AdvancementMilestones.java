package org.bmp.fieldguidemastery.progress;

import java.util.*;

/** Stable advancement paths, independent of catalog order and configurable thresholds. */
public final class AdvancementMilestones {
    public static final List<Integer> KILLS = List.of(5, 10, 25, 50, 100, 250, 500, 1000);
    public static String discovery(String entry) { return "discoveries/" + entry.replace(':', '/'); }
    public static String trophy(String entry, int tier) { return "trophies/" + entry.replace(':', '/') + "/" + tier; }
    public static String collection(String entry) { return "medals/" + entry.replace(':', '/'); }
    public static String categoryRoot(String category) { return "categories/" + category.replace(':', '/'); }
    /** One stable home per species, regardless of Field Guide's category iteration order. */
    public static String category(Collection<String> categories, boolean boss) {
        return boss ? "fieldguide:bosses" : categories.stream().sorted().findFirst().orElse("fieldguidemastery:other");
    }

    /** One introductory global medal per rank; catalog size and category count cannot widen the overview. */
    public static List<CollectionMilestones.Milestone> overviewCollections(Collection<CollectionMilestones.Milestone> goals) {
        Map<Integer, CollectionMilestones.Milestone> first = new TreeMap<>();
        for (var goal : goals) if (goal.category().isEmpty())
            first.merge(goal.tier(), goal, (a, b) -> a.count() <= b.count() ? a : b);
        return List.copyOf(first.values());
    }

    public static List<String> entry(String id, boolean plant, boolean discovered, int tier) {
        if (!discovered) return List.of();
        List<String> result = new ArrayList<>();
        result.add("root");
        if (!plant) result.add("first_mob");
        result.add(discovery(id));
        if (tier > 0) result.add("first_trophy");
        for (int rank = 1; rank <= tier; rank++) result.add(trophy(id, rank));
        return List.copyOf(result);
    }

    public static List<String> kills(long count) {
        if (count < KILLS.getFirst()) return List.of();
        List<String> result = new ArrayList<>(); result.add("root");
        for (int goal : KILLS) if (count >= goal) result.add("kills/" + goal);
        return List.copyOf(result);
    }
    private AdvancementMilestones() {}
}
