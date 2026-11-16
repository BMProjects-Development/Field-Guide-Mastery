package org.bmp.fieldguidemastery.config;

import net.neoforged.neoforge.common.ModConfigSpec;
import java.util.List;

public final class MasteryConfig {
    public static final ModConfigSpec SPEC;
    public static final ModConfigSpec.BooleanValue BONUSES;
    public static final ModConfigSpec.IntValue PRACTICE, RESEARCH_SECONDS;
    public static final ModConfigSpec.DoubleValue DAMAGE_CAP, DEFENCE_CAP, HARVEST_CAP;
    public static final ModConfigSpec.ConfigValue<List<? extends String>> ACTION_OVERRIDES;
    public static final ModConfigSpec.ConfigValue<List<? extends Integer>> THRESHOLDS;
    static {
        ModConfigSpec.Builder b = new ModConfigSpec.Builder();
        PRACTICE = b.translation("mastery.config.practiceActions").defineInRange("practiceActions", 3, 1, 10000);
        RESEARCH_SECONDS = b.translation("mastery.config.researchSeconds").defineInRange("researchSeconds", 8, 1, 120);
        BONUSES = b.translation("mastery.config.bonuses").define("bonuses", true);
        DAMAGE_CAP = b.comment("Maximum extra damage against a researched species; 0.05 = 5%.")
                .translation("mastery.config.damageCap").defineInRange("damageCap", 0.05, 0, 0.1);
        DEFENCE_CAP = b.translation("mastery.config.defenceCap").defineInRange("defenceCap", 0.04, 0, 0.1);
        HARVEST_CAP = b.translation("mastery.config.harvestCap").defineInRange("harvestCap", 0.05, 0, 0.1);
        THRESHOLDS = b.comment("Total actions for tiers II and above. Must strictly increase.")
                .translation("mastery.config.trophyThresholds").defineList("trophyThresholds", List.of(10, 25, 50, 100, 250, 500),
                        x -> x instanceof Integer n && n > 0);
        ACTION_OVERRIDES = b.comment("Canonical Field Guide entry id=action. Actions: kill, breed, tame, shear, milk, trade, repair, harvest. Unlisted peaceful species use care; monsters use kills.")
                .translation("mastery.config.actionOverrides").defineListAllowEmpty("actionOverrides", List.of(),
                        x -> x instanceof String s && s.matches("[a-z0-9_.-]+:[a-z0-9/._-]+=(kill|breed|tame|shear|milk|trade|repair|harvest)"));
        SPEC = b.build();
    }
    private MasteryConfig() {}
}
