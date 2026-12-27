package org.bmp.fieldguidemastery.config;

import net.neoforged.neoforge.common.ModConfigSpec;

public final class MasteryClientConfig {
    public enum Motion { FULL, REDUCED, OFF }
    public static final ModConfigSpec SPEC;
    public static final ModConfigSpec.EnumValue<Motion> ANIMATIONS;
    public static final ModConfigSpec.BooleanValue TROPHIES, LEVELS, INTRO_SEEN, TOOLTIPS, INDICATORS;
    public static final ModConfigSpec.IntValue NOTICE_MS, VISIBLE_NOTICES, BOOKMARK_OFFSET;
    static {
        var b = new ModConfigSpec.Builder();
        ANIMATIONS = b.translation("mastery.config.animations").defineEnum("animations", Motion.FULL);
        TROPHIES = b.translation("mastery.config.trophyNotices").define("trophyNotices", true);
        LEVELS = b.translation("mastery.config.levelNotices").define("levelNotices", true);
        NOTICE_MS = b.translation("mastery.config.noticeMillis").defineInRange("noticeMillis", 3600, 1500, 15000);
        VISIBLE_NOTICES = b.translation("mastery.config.visibleNotices").defineInRange("visibleNotices", 2, 1, 4);
        INTRO_SEEN = b.translation("mastery.config.introSeen").define("introSeen", false);
        TOOLTIPS = b.translation("mastery.config.tooltips").define("tooltips", true);
        INDICATORS = b.translation("mastery.config.indicators").define("indicators", true);
        BOOKMARK_OFFSET = b.comment("Preferred vertical offset from the book center. Avoids visible controls.")
                .defineInRange("bookmarkOffset", -35, -1024, 1024);
        SPEC = b.build();
    }
    private MasteryClientConfig() {}
}
