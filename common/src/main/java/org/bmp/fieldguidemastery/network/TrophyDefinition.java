package org.bmp.fieldguidemastery.network;

import org.bmp.fieldguidemastery.progress.CollectionMilestones;
import org.bmp.fieldguidemastery.progress.MasteryProfile;

import java.util.List;

public record TrophyDefinition(String id, String target, String nameKey, boolean plant,
                               List<String> categories, boolean boss, MasteryProfile profile) {
    public TrophyDefinition {
        categories = List.copyOf(categories);
    }

    public EntryView undiscovered() {
        var goal = CollectionMilestones.parse(id);
        if (goal != null) return new EntryView(id, target, nameKey, true, 0, 0, 0, goal.count(), goal.count(), 0, 0, true);
        return new EntryView(id, target, nameKey, plant, 0, 0, 0, profile.research(), profile.next(0), 0, 0, false, boss);
    }
}
