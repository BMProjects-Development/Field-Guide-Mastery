package org.bmp.fieldguidemastery.progress;

/** Rewards are per species rank; a collector medal grants only its own rank once. */
public final class RewardRules {
    public enum Cosmetic { NONE, TITLE, PREFIX, LEGEND }
    public record Reward(int tier, int experience, String item, int count, Cosmetic cosmetic) {}
    public static Reward reward(int tier, int levels, boolean plant, boolean boss, boolean collection) {
        if (tier < 1 || tier > levels) throw new IllegalArgumentException("Invalid reward rank");
        int materials = Math.min(4, Math.max(1, levels - 3));
        if (tier > materials) {
            Cosmetic cosmetic = tier == materials + 1 ? Cosmetic.TITLE : tier == materials + 2 ? Cosmetic.PREFIX : Cosmetic.LEGEND;
            return new Reward(tier, 0, "", 0, cosmetic);
        }
        int experience = new int[]{12, 24, 40, 60}[tier - 1] * (collection ? 2 : 1);
        String item = boss ? "minecraft:emerald" : plant && !collection ? "minecraft:bone_meal"
                : new String[]{"minecraft:copper_ingot", "minecraft:bread", "minecraft:iron_ingot", "minecraft:gold_ingot"}[tier - 1];
        int count = boss ? tier : plant && !collection ? tier * 3 : new int[]{2, 4, 2, 1}[tier - 1];
        return new Reward(tier, experience, item, count, Cosmetic.NONE);
    }
    public static int next(int earned, int claimed, boolean collection) {
        return earned <= claimed ? 0 : collection ? earned : claimed + 1;
    }
    public static String cosmeticKey(String id, int tier) { return id + "|" + tier; }
    private RewardRules() {}
}
