package org.bmp.fieldguidemastery.progress;

import java.util.List;

/** Server rules shared with collection statistics and previews. */
public record TrophyRules(int practice, List<Integer> thresholds, double attackCap, double defenceCap) {
    public TrophyRules {
        thresholds = List.copyOf(thresholds);
        EntryProgress.validateThresholds(thresholds);
        if (practice < 1 || !Double.isFinite(attackCap) || !Double.isFinite(defenceCap)
                || attackCap < 0 || defenceCap < 0) throw new IllegalArgumentException("Invalid trophy rules");
    }
    public int levels() { return thresholds.size() + 1; }
    public long required(int tier) { return tier <= 1 ? practice : thresholds.get(Math.min(tier, levels()) - 2); }
    public double bonus(int tier, boolean plant, boolean defence) {
        return plant ? 0 : EntryProgress.bonus(tier, levels(), defence ? defenceCap : attackCap);
    }
}
