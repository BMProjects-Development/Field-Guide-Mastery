package org.bmp.fieldguidemastery.config;

import net.neoforged.neoforge.common.ModConfigSpec;

import java.util.List;

public final class MasteryConfig {
    static final int DEFAULT_PRACTICE = 3;
    static final List<Integer> DEFAULT_THRESHOLDS = List.of(8, 18, 36, 72, 125, 200);
    static final List<Integer> DEFAULT_BOSS_THRESHOLDS = List.of(3, 5, 8, 12, 20, 35, 60);
    public static final ModConfigSpec SPEC;
    public static final ModConfigSpec.BooleanValue ENABLED, BONUSES, ALLOW_CREATIVE, ALLOW_FAKE_PLAYERS,
            ALLOW_INDIRECT_KILLS, ALLOW_PLACED_BLOCKS;
    public static final ModConfigSpec.IntValue PRACTICE;
    public static final ModConfigSpec.DoubleValue DAMAGE_CAP, DEFENCE_CAP, HARVEST_CAP, REQUIREMENT_MULTIPLIER, BONUS_MULTIPLIER;
    public static final ModConfigSpec.ConfigValue<List<? extends Integer>> THRESHOLDS, BOSS_THRESHOLDS;
    public static final ModConfigSpec.ConfigValue<List<? extends String>> ENTRY_RULES;

    public static final ModConfigSpec.ConfigValue<List<? extends Integer>> STAGES;
    public static final ModConfigSpec.ConfigValue<List<? extends String>> EXCLUDED_MODS, DISABLED_ADVANCEMENTS;
    public static final ModConfigSpec.BooleanValue STRUCTURES, RECIPES, INCLUDE_EXTRAS;

    static {
        var b = new ModConfigSpec.Builder();
        ENABLED = b.comment("Enable mastery progression, bonuses and the collection. Saved progress is retained.").define("enabled", true);
        BONUSES = b.translation("mastery.config.bonuses").define("bonuses", true);
        PRACTICE = b.translation("mastery.config.practiceActions").defineInRange("practiceActions", DEFAULT_PRACTICE, 1, 1_000_000);
        THRESHOLDS = b.comment("Cumulative actions for ranks II and above. The first threshold must exceed practiceActions.")
                .translation("mastery.config.trophyThresholds").defineListAllowEmpty("trophyThresholds",
                        DEFAULT_THRESHOLDS, () -> 300, MasteryConfig::positiveInteger);
        BOSS_THRESHOLDS = b.comment("Cumulative kills for boss ranks, starting with rank I.")
                .defineList("bossThresholds", DEFAULT_BOSS_THRESHOLDS, () -> 100, MasteryConfig::positiveInteger);
        DAMAGE_CAP = b.comment("Default maximum extra damage against the researched species. 0.05 means 5%.")
                .translation("mastery.config.damageCap").defineInRange("damageCap", 0.05, 0, 1);
        DEFENCE_CAP = b.comment("Default maximum incoming damage reduction from hostile mobs and bosses.")
                .translation("mastery.config.defenceCap").defineInRange("defenceCap", 0.04, 0, 1);
        HARVEST_CAP = b.comment("Default maximum mining speed increase against the researched block.")
                .translation("mastery.config.harvestCap").defineInRange("harvestCap", 0.05, 0, 1);
        REQUIREMENT_MULTIPLIER = b.comment("Scales cumulative action requirements. Rounded thresholds remain strictly increasing.")
                .defineInRange("requirementMultiplier", 1.0, 0.01, 100.0);
        BONUS_MULTIPLIER = b.comment("Scales all bonus tracks. Results are capped at 1.0.")
                .defineInRange("bonusMultiplier", 1.0, 0.0, 100.0);
        ALLOW_CREATIVE = b.comment("Allow creative players to gain mastery. Spectators never gain mastery.").define("allowCreative", false);
        ALLOW_FAKE_PLAYERS = b.comment("Allow NeoForge FakePlayer progression when the player also has a Field Guide save.")
                .define("allowFakePlayers", false);
        ALLOW_INDIRECT_KILLS = b.comment("Allow kills attributed by vanilla kill credit, including indirect environmental deaths.")
                .define("allowIndirectKills", false);
        ALLOW_PLACED_BLOCKS = b.comment("Allow progression from player-placed blocks. Mature crops always qualify.")
                .define("allowPlacedBlocks", false);
        ENTRY_RULES = b.comment("Rules use category:<id>, #entity:<tag>, #block:<tag>, or a canonical Field Guide entry id.",
                        "Example: category:fieldguide:animals ranks=3,10,25 attack=0,0.02,0.05",
                        "Fields: enabled, research, ranks, attack, defence, mining. Set a bonus to off to disable it.",
                        "Categories apply first, then tags, then exact entries. Within each group later rules win.")
                .defineListAllowEmpty("entryRules", List.of(), () -> "entity:minecraft:cow enabled=true",
                        value -> value instanceof String s && !s.isBlank() && s.length() <= 2048);
        // Keep NeoForge from discarding this key in existing configurations.
        b.comment("Legacy action overrides. Creatures now use kills and blocks use mining or harvesting.")
                .translation("mastery.config.actionOverrides")
                .defineListAllowEmpty("actionOverrides", List.<String>of(), null, value -> value instanceof String);
        STAGES = b.comment("Discovery milestone percentages. Values are sorted and deduplicated.")
                .defineListAllowEmpty("discoveryStages", List.of(10, 25, 50, 75, 90, 100), () -> 50,
                        v -> v instanceof Integer n && n > 0 && n <= 100);
        EXCLUDED_MODS = b.defineListAllowEmpty("excludedMods", List.of(), () -> "example",
                v -> v instanceof String s && s.matches("[a-z0-9_.-]+"));
        DISABLED_ADVANCEMENTS = b.comment("Disable grants by group: kills, discoveries, trophies, medals, stages.")
                .defineListAllowEmpty("disabledAdvancements", List.of(), () -> "kills", v -> v instanceof String);
        STRUCTURES = b.define("trackStructures", true);
        RECIPES = b.define("trackRecipes", true);
        INCLUDE_EXTRAS = b.define("includeIntegrationsInOverall", false);
        SPEC = b.build();
    }

    private static boolean positiveInteger(Object value) {
        return value instanceof Integer number && number > 0;
    }

    private MasteryConfig() {}
}
