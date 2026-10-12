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
        public int metalColor() {
            int[] colors = {0xB77C47, 0x9AAAB6, 0xD1A340, 0x658BC4, 0xAE73B4, 0x499E98, 0xE5D4A2};
            return colors[Math.min(colors.length - 1, grade() - 1)];
        }
        public int enamelColor() {
            int[] colors = {0x607B52, 0x9C5547, 0x4A768A, 0x886391, 0xA3813D, 0x547A76};
            return category.isEmpty() ? 0x685341 : colors[Math.floorMod(category.hashCode(), colors.length)];
        }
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
    public static List<Milestone> generate(int total, int tiers) {
        var counts = thresholds(total);
        List<Milestone> result = new ArrayList<>();
        for (int tier = 1; tier <= tiers; tier++) for (int count : counts) result.add(new Milestone(tier, count));
        return List.copyOf(result);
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
    public static List<Milestone> generate(Map<String, ? extends Collection<String>> groups, int tiers) {
        List<Milestone> result = new ArrayList<>();
        groups.entrySet().stream().sorted(Map.Entry.comparingByKey()).forEach(group -> {
            for (var goal : generate(new HashSet<>(group.getValue()).size(), tiers))
                result.add(new Milestone(group.getKey(), goal.tier(), goal.count()));
        });
        return List.copyOf(result);
    }
    public static Map<String, List<Integer>> countByScope(Map<String, ? extends Collection<String>> groups,
                                                         Map<String, EntryProgress> progress, int[] thresholds) {
        return countByScope(groups, progress, thresholds, id -> false);
    }
    public static Map<String, List<Integer>> countByScope(Map<String, ? extends Collection<String>> groups,
                                                         Map<String, EntryProgress> progress, int[] thresholds,
                                                         java.util.function.Predicate<String> bosses) {
        Map<String, List<Integer>> result = new LinkedHashMap<>();
        groups.forEach((scope, ids) -> result.put(scope, Arrays.stream(count(ids, progress, thresholds, bosses)).boxed().toList()));
        return Map.copyOf(result);
    }
    public static int[] count(Collection<String> catalog, Map<String, EntryProgress> progress, int[] thresholds) {
        return count(catalog, progress, thresholds, id -> false);
    }
    public static int[] count(Collection<String> catalog, Map<String, EntryProgress> progress, int[] thresholds,
                              java.util.function.Predicate<String> bosses) {
        int tiers = thresholds.length + 1;
        int[] counts = new int[tiers + 1];
        for (String id : new HashSet<>(catalog)) {
            if (parse(id) != null) continue;
            EntryProgress entry = progress.get(id);
            if (entry == null || !entry.researched()) continue;
            int tier = bosses.test(id) ? BossRules.tier(entry, tiers) : entry.tier(thresholds);
            if (tier > 0) counts[Math.min(tiers, tier)]++;
        }
        for (int tier = tiers - 1; tier >= 1; tier--) counts[tier] += counts[tier + 1];
        return counts;
    }
    private CollectionMilestones() {}
}
