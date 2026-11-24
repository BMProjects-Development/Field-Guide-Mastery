package org.bmp.fieldguidemastery.progress;

import java.util.*;

/** Pack-sized, non-recursive collection goals. Higher ranks also satisfy lower-rank goals. */
public final class CollectionMilestones {
    public static final String CATEGORY = "fieldguidemastery:collection_medals";
    private static final String PREFIX = "fieldguidemastery:collection/";
    public record Milestone(String category, int tier, int count) {
        public Milestone(int tier, int count) { this("", tier, count); }
        public Milestone {
            if (tier < 1 || count < 1) throw new IllegalArgumentException("Positive collection goal required");
            if (category == null || !category.isEmpty() && !category.matches("[a-z0-9_.-]+:[a-z0-9/._-]+"))
                throw new IllegalArgumentException("Canonical category id required");
        }
        // Preserve existing global medal IDs and their saved ownership.
        public String id() { return PREFIX + (category.isEmpty() ? "" : "category/" + category.replace(':', '/') + "/") + tier + "/" + count; }
        public int grade() { return thresholds(count).size(); }
    }
    public static Milestone parse(String id) {
        if (id == null || !id.startsWith(PREFIX)) return null;
        try {
            String rest = id.substring(PREFIX.length()), category = "";
            if (rest.startsWith("category/")) {
                rest = rest.substring("category/".length());
                int countSlash = rest.lastIndexOf('/'), tierSlash = rest.lastIndexOf('/', countSlash - 1);
                if (tierSlash < 0) return null;
                String scope = rest.substring(0, tierSlash); int namespaceSlash = scope.indexOf('/');
                if (namespaceSlash < 0) return null;
                category = scope.substring(0, namespaceSlash) + ":" + scope.substring(namespaceSlash + 1);
                rest = rest.substring(tierSlash + 1);
            }
            String[] parts = rest.split("/", -1);
            if (parts.length != 2) return null;
            var result = new Milestone(category, Integer.parseInt(parts[0]), Integer.parseInt(parts[1]));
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
    /** Each real trophy counts once globally and once in each of its native categories. */
    public static Map<String, List<String>> group(Map<String, ? extends Collection<String>> memberships) {
        Map<String, Set<String>> groups = new TreeMap<>(); groups.put("", new LinkedHashSet<>());
        memberships.forEach((id, categories) -> {
            if (parse(id) != null) return;
            groups.get("").add(id);
            for (String category : categories) if (!category.isEmpty() && !category.equals(CATEGORY))
                groups.computeIfAbsent(category, k -> new LinkedHashSet<>()).add(id);
        });
        Map<String, List<String>> result = new LinkedHashMap<>();
        groups.forEach((scope, ids) -> result.put(scope, List.copyOf(ids)));
        return Collections.unmodifiableMap(result);
    }
    public static List<Milestone> generate(Map<String, List<String>> groups, int levels,
                                           java.util.function.ToIntFunction<String> maxRank) {
        List<Milestone> result = new ArrayList<>();
        groups.forEach((scope, ids) -> {
            int[] byLevel = new int[levels + 1];
            for (var id : ids) byLevel[maxRank.applyAsInt(id)]++;
            int eligible = 0;
            for (int rank = levels; rank > 0; rank--) {
                eligible += byLevel[rank];
                for (int requirement : thresholds(eligible)) result.add(new Milestone(scope, rank, requirement));
            }
        });
        return List.copyOf(result);
    }
    public static Map<String, List<Integer>> countByScope(Map<String, ? extends Collection<String>> groups,
                                                         int levels, java.util.function.ToIntFunction<String> rank) {
        Map<String, List<Integer>> result = new LinkedHashMap<>();
        groups.forEach((scope, ids) -> result.put(scope, Arrays.stream(count(ids, levels, rank)).boxed().toList()));
        return Map.copyOf(result);
    }
    static int[] count(Collection<String> catalog, int tiers, java.util.function.ToIntFunction<String> rank) {
        int[] counts = new int[tiers + 1];
        for (String id : new HashSet<>(catalog)) {
            if (parse(id) != null) continue;
            int tier = rank.applyAsInt(id);
            if (tier > 0) counts[Math.min(tiers, tier)]++;
        }
        for (int tier = tiers - 1; tier >= 1; tier--) counts[tier] += counts[tier + 1];
        return counts;
    }
    private CollectionMilestones() {}
}
