package org.bmp.fieldguidemastery.config;

import net.neoforged.neoforge.common.ModConfigSpec;
import java.util.List;

public final class MasteryConfig {
    public enum Mode { RESEARCH, CLASSIC }
    public static final ModConfigSpec SPEC;
    public static final ModConfigSpec.EnumValue<Mode> MODE;
    public static final ModConfigSpec.IntValue PRACTICE, RESEARCH_SECONDS;
    public static final ModConfigSpec.DoubleValue DAMAGE_CAP, DEFENCE_CAP;
    public static final ModConfigSpec.ConfigValue<List<? extends Integer>> THRESHOLDS;
    static {
        ModConfigSpec.Builder b = new ModConfigSpec.Builder();
        MODE = b.comment("RESEARCH: scan, practice, study. CLASSIC: normal Field Guide unlocks.")
                .defineEnum("mode", Mode.RESEARCH);
        PRACTICE = b.defineInRange("practiceActions", 3, 1, 10000);
        RESEARCH_SECONDS = b.defineInRange("researchSeconds", 8, 1, 120);
        DAMAGE_CAP = b.comment("Maximum extra damage against a researched species; 0.05 = 5%.")
                .defineInRange("damageCap", 0.05, 0, 0.1);
        DEFENCE_CAP = b.defineInRange("defenceCap", 0.04, 0, 0.1);
        THRESHOLDS = b.comment("Total actions for tiers II and above. Must strictly increase.")
                .defineList("trophyThresholds", List.of(10, 25, 50, 100, 250, 500),
                        x -> x instanceof Integer n && n > 0);
        SPEC = b.build();
    }
    private MasteryConfig() {}
}
