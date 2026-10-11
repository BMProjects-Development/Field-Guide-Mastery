package org.bmp.fieldguidemastery.progress;

import org.bmp.fieldguidemastery.network.*;
import java.util.*;

public record CollectionStats(int total, int unlocked, int mastered, long levels, long totalLevels) {
    public static CollectionStats of(Collection<TrophyDefinition> catalog, Map<String, EntryView> progress, int maxTier) {
        Set<String> ids = new HashSet<>();
        int opened = 0, mastered = 0;
        long levels = 0, totalLevels = 0;
        for (var def : catalog) if (ids.add(def.id())) {
            var entry = progress.get(def.id());
            boolean medal = CollectionMilestones.parse(def.id()) != null;
            int limit = medal ? 1 : maxTier;
            int tier = entry == null ? 0 : Math.max(0, Math.min(limit, entry.tier()));
            if (tier > 0) opened++;
            if (tier == limit) mastered++;
            levels += tier;
            totalLevels += limit;
        }
        return new CollectionStats(ids.size(), opened, mastered, levels, totalLevels);
    }
}
