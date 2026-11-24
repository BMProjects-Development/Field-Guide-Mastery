package org.bmp.fieldguidemastery.progress;

/** Textual labels for the existing collectible mastery ranks. */
public final class TrophyTier {
    private static final String[] LABELS = {"", "I", "II", "III", "IV", "V", "VI", "VII", "VIII", "IX", "X"};

    public static String label(int tier) {
        return tier < LABELS.length ? LABELS[Math.max(0, tier)] : Integer.toString(tier);
    }
    private TrophyTier() {}
}
