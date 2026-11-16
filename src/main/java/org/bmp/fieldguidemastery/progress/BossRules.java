package org.bmp.fieldguidemastery.progress;

/** One victory researches a boss; trophies start at three victories, independently of ordinary practice. */
public final class BossRules {
    private static final int[] DEFAULTS = {3, 5, 10, 25, 50, 100, 250};
    public static int required(int tier) {
        if (tier < 1) return 1;
        if (tier <= DEFAULTS.length) return DEFAULTS[tier - 1];
        long count = DEFAULTS[DEFAULTS.length - 1];
        for (int i = DEFAULTS.length; i < tier && count < Integer.MAX_VALUE; i++) count = Math.min(Integer.MAX_VALUE, count * 2);
        return (int) count;
    }
    public static int tier(EntryProgress progress, int levels) {
        if (!progress.researched()) return 0;
        int tier = 0;
        while (tier < levels && progress.actions >= required(tier + 1)) tier++;
        return Math.max(tier, progress.earnedTier);
    }
    private BossRules() {}
}
