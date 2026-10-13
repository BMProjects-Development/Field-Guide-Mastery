package org.bmp.fieldguidemastery.progress;

import org.junit.jupiter.api.Test;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

class BuildRulesTest {
    private BuildRules.Medal species(String target, int tier) { return new BuildRules.Medal("guide:" + target, "minecraft:" + target, false, false, tier); }
    @Test void lateRanksAreCosmeticAndNeverIncreaseBuildPower() {
        var rank4 = species("zombie", 4); var rank7 = species("zombie", 7);
        assertEquals(BuildRules.effects(rank4), BuildRules.effects(rank7));
        assertEquals(BuildRules.affinity(rank4, "minecraft:zombie"), BuildRules.affinity(rank7, "minecraft:zombie"));
        assertEquals(0, BuildRules.affinity(rank7, "minecraft:skeleton"));
        assertTrue(BuildRules.effects(species("zombie", 1)).getFirst().value() < BuildRules.effects(rank4).getFirst().value());
    }
    @Test void duplicateSpeciesAndCollectionRanksCannotStack() {
        var first = species("zombie", 4);
        assertEquals(BuildRules.total(List.of(first)), BuildRules.total(List.of(first, species("zombie", 7))));
        var a = new BuildRules.Medal(new CollectionMilestones.Milestone("guide:plants", 1, 10).id(), "icon:a", true, false, 1);
        var b = new BuildRules.Medal(new CollectionMilestones.Milestone("guide:plants", 7, 50).id(), "icon:b", true, false, 7);
        assertEquals(a.family(), b.family());
        assertEquals(BuildRules.total(List.of(a)), BuildRules.total(List.of(a, b)));
    }
    @Test void onlySixMedalsCountAndAllStatsAreCapped() {
        List<BuildRules.Medal> medals = new ArrayList<>();
        for (int i = 0; i < 100; i++) medals.add(species("zombie_" + i, 7));
        assertEquals(BuildRules.total(medals.subList(0, 6)), BuildRules.total(medals));
        BuildRules.total(medals).forEach((stat, value) -> assertTrue(value <= stat.cap));
        assertEquals(.20, BuildRules.total(medals).get(BuildRules.Stat.HEALTH), 1e-9);
    }
    @Test void plantsAndCollectorsHaveUsefulTraitsWithoutCombatAffinity() {
        var plant = new BuildRules.Medal("guide:flower", "minecraft:poppy", true, false, 3);
        assertEquals(BuildRules.Stat.MINING, BuildRules.effects(plant).getFirst().stat());
        assertEquals(0, BuildRules.affinity(plant, plant.target()));
        assertTrue(BuildRules.harvestMultiplier(List.of(plant), plant.target()) > 1);
        assertEquals(1, BuildRules.harvestMultiplier(List.of(plant), "minecraft:stone"));
        assertEquals(0, BuildRules.harvestAffinity(plant, "minecraft:stone"));
        double general = BuildRules.total(List.of(plant)).get(BuildRules.Stat.MINING);
        assertTrue((1 + general) * BuildRules.harvestMultiplier(List.of(plant), plant.target()) <= 1.25);
        var global = new BuildRules.Medal(new CollectionMilestones.Milestone(4, 100).id(), "cup", true, false, 4);
        assertEquals(BuildRules.Stat.EXPERIENCE, BuildRules.effects(global).getFirst().stat());
        assertNotEquals(BuildRules.effects(species("zombie", 4)), BuildRules.effects(species("skeleton", 4)));
    }
}
