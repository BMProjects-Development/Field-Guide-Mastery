package org.bmp.fieldguidemastery.network;

import java.util.List;

public record TrophyDefinition(String id, String target, String nameKey, boolean plant, List<String> categories) {
    public TrophyDefinition { categories = List.copyOf(categories); }
    public EntryView undiscovered(int practice) {
        var goal = org.bmp.fieldguidemastery.progress.CollectionMilestones.parse(id);
        if (goal != null) return new EntryView(id, target, nameKey, plant, 0, 0, 0, goal.count(), goal.count(), 0, 0, true);
        return new EntryView(id, target, nameKey, plant, 0, 0, 0, practice, practice, 0, 0, false);
    }
}
