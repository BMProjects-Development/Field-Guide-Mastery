package org.bmp.fieldguidemastery.progress;

/** Textual labels for the existing collectible mastery ranks. */
public final class TrophyTier {
    public static String label(int tier) {
        String[] labels = {"", "I", "II", "III", "IV", "V", "VI", "VII", "VIII", "IX", "X"};
        return tier < labels.length ? labels[Math.max(0, tier)] : Integer.toString(tier);
    }
    private TrophyTier() {}
}
