package org.bmp.fieldguidemastery.client;

import org.junit.jupiter.api.Test;
import java.util.List;
import static org.junit.jupiter.api.Assertions.assertEquals;

class MedalStyleTest {
    @Test void bossWinsOverItsNativeMonsterMembership() {
        assertEquals(MedalStyle.BOSSES, MedalStyle.choose(false, true, false, List.of("fieldguide:monsters"), true));
        assertEquals(MedalStyle.BOSSES, MedalStyle.choose(false, false, false, List.of("fieldguide:bosses", "fieldguide:monsters"), true));
    }
    @Test void scopedCollectorKeepsItsOwnDesign() {
        assertEquals(MedalStyle.COLLECTION, MedalStyle.choose(true, true, true, List.of("fieldguide:bosses"), true));
    }
    @Test void nativeCategoriesAndRegistryFallbackAgree() {
        assertEquals(MedalStyle.MONSTERS, MedalStyle.choose(false, false, false, List.of("fieldguide:monsters"), false));
        assertEquals(MedalStyle.MONSTERS, MedalStyle.choose(false, false, false, List.of(), true));
        assertEquals(MedalStyle.PLANTS, MedalStyle.choose(false, false, true, List.of(), false));
        assertEquals(MedalStyle.ANIMALS, MedalStyle.choose(false, false, false, List.of("anothermod:creatures"), false));
    }
}
