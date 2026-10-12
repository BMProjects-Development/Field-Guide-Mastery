package org.bmp.fieldguidemastery.client;

import java.util.Collection;

/** Small heraldic differences; the rank still determines the medal's metal. */
enum MedalStyle {
    ANIMALS(16, 0x768263), PLANTS(12, 0x52754C), MONSTERS(8, 0x854B40),
    BOSSES(12, 0x735278), COLLECTION(16, 0x497B78);

    final int sides, enamel;
    MedalStyle(int sides, int enamel) { this.sides = sides; this.enamel = enamel; }

    static MedalStyle choose(boolean collection, boolean boss, boolean plant, Collection<String> categories, boolean hostile) {
        if (collection) return COLLECTION;
        if (boss || categories.contains("fieldguide:bosses")) return BOSSES;
        if (plant) return PLANTS;
        if (hostile || categories.contains("fieldguide:monsters")) return MONSTERS;
        return ANIMALS;
    }
}
