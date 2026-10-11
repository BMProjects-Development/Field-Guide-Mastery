package org.bmp.fieldguidemastery.progress;

/** Shared colors for the board, messages and comparison cards. */
public final class TrophyTier {
    private static final int[] COLORS = {0xAA9C82, 0x899579, 0xB77C47, 0x9AAAB6,
            0xD1A340, 0x499E98, 0x658BC4, 0xAE73B4};
    public static int color(int tier) { return COLORS[Math.max(0, Math.min(tier, COLORS.length - 1))]; }
    public static String label(int tier) {
        String[] labels = {"", "I", "II", "III", "IV", "V", "VI", "VII", "VIII", "IX", "X"};
        return tier < labels.length ? labels[Math.max(0, tier)] : Integer.toString(tier);
    }
    private TrophyTier() {}
}
