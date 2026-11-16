package org.bmp.fieldguidemastery.progress;

import java.util.List;

/** The authoritative, synchronized server rules also drive every UI preview. */
public record TrophyRules(int practice, List<Integer> thresholds, double attackCap, double defenceCap,
                          double harvestCap, int researchSeconds, boolean bonuses) {
    public TrophyRules(int practice, List<Integer> thresholds, double attackCap, double defenceCap) {
        this(practice, thresholds, attackCap, defenceCap, .05, 8, true);
    }
    public TrophyRules {
        thresholds = List.copyOf(thresholds);
        EntryProgress.validateThresholds(thresholds);
        if (practice < 1 || researchSeconds < 1 || !validCap(attackCap) || !validCap(defenceCap) || !validCap(harvestCap))
            throw new IllegalArgumentException("Invalid trophy rules");
    }
    private static boolean validCap(double value) { return Double.isFinite(value) && value >= 0 && value <= .1; }
    public int levels() { return thresholds.size() + 1; }
    public long required(int tier) { return tier <= 1 ? practice : thresholds.get(Math.min(tier, levels()) - 2); }
    public double bonus(int tier, boolean plant, boolean defence) {
        return !bonuses || plant ? 0 : EntryProgress.bonus(tier, levels(), defence ? defenceCap : attackCap);
    }
    public double harvestBonus(int tier) { return bonuses ? EntryProgress.bonus(tier, levels(), harvestCap) : 0; }
}
