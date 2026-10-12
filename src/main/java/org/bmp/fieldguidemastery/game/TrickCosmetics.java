package org.bmp.fieldguidemastery.game;

/** Stable cosmetic IDs: new alternatives share the original three record milestones. */
public final class TrickCosmetics {
    public static final int COUNT = 8;
    private static final int[] LEVELS = {0, 1, 2, 3, 1, 2, 3, 3};
    public static boolean valid(int effect) { return effect >= 0 && effect < COUNT; }
    public static int level(int effect) {
        if (!valid(effect)) throw new IllegalArgumentException("Invalid cosmetic");
        return LEVELS[effect];
    }
    public static boolean unlocked(int effect, int level) { return valid(effect) && level >= 0 && level <= 3 && LEVELS[effect] <= level; }
    public static int unlockedCount(int level) {
        int count = 0;
        for (int i = 0; i < COUNT; i++) if (unlocked(i, level)) count++;
        return count;
    }
    private TrickCosmetics() {}
}
