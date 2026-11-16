package org.bmp.fieldguidemastery.progress;

import org.junit.jupiter.api.Test;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;

class TrophyRulesTest {
    @Test void passiveHarvestIsBoundedAndDisablingBonusesDisablesAllKinds() {
        var rules = new TrophyRules(3, List.of(10, 25), .05, .04, .05, 8, true);
        assertEquals(0, rules.harvestBonus(1)); assertEquals(.05, rules.harvestBonus(999));
        var disabled = new TrophyRules(3, List.of(10, 25), .05, .04, .05, 8, false);
        assertEquals(0, disabled.bonus(3, false, false)); assertEquals(0, disabled.bonus(3, false, true));
        assertEquals(0, disabled.harvestBonus(3));
    }
    @Test void CustomServerRulesDriveRequirementsAndBonusesForEveryPreview() {
        var rules = new TrophyRules(5, List.of(15, 60, 200), .09, .06);
        assertEquals(4, rules.levels()); assertEquals(5, rules.required(1));
        assertEquals(15, rules.required(2)); assertEquals(200, rules.required(4));
        assertEquals(.03, rules.bonus(2, false, false), 1e-8);
        assertEquals(.02, rules.bonus(2, false, true), 1e-8);
        assertEquals(.09, rules.bonus(4, false, false), 1e-8);
    }
    @Test void FirstTierAndPlantTrophiesNeverPromiseCombatEffects() {
        var rules = new TrophyRules(3, List.of(10, 25), .05, .04);
        assertEquals(0, rules.bonus(1, false, false));
        assertEquals(0, rules.bonus(3, true, false)); assertEquals(0, rules.bonus(3, true, true));
    }
    @Test void InvalidRulesAreRejected() {
        assertThrows(IllegalArgumentException.class, () -> new TrophyRules(0, List.of(10), .05, .04));
        assertThrows(IllegalArgumentException.class, () -> new TrophyRules(3, List.of(25, 10), .05, .04));
        assertThrows(IllegalArgumentException.class, () -> new TrophyRules(3, List.of(10), Double.NaN, .04));
    }
}
