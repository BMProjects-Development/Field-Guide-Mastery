package org.bmp.fieldguidemastery.progress;

import java.util.*;

/** Bounded, deterministic build rules shared by the server and previews. */
public final class BuildRules {
    public static final int SLOTS = 6;
    public enum Stat {
        DAMAGE(.20), HEALTH(.20), SPEED(.15), DEFENCE(.15), MINING(.25), ATTACK_SPEED(.15), LUCK(2), KNOCKBACK(.30), EXPERIENCE(.25);
        public final double cap;
        Stat(double cap) { this.cap = cap; }
        public String key() { return "mastery.build.stat." + name().toLowerCase(Locale.ROOT); }
    }
    public record Medal(String id, String target, boolean plant, boolean boss, int tier) {
        public Medal { Objects.requireNonNull(id); Objects.requireNonNull(target); }
        public CollectionMilestones.Milestone goal() { return CollectionMilestones.parse(id); }
        public String family() {
            var goal = goal();
            return goal == null ? "target/" + target : "collection/" + goal.category();
        }
    }
    public record Effect(Stat stat, double value) {}
    public static List<Effect> effects(Medal medal) {
        int rank = Math.clamp(medal.tier(), 1, 4);
        double power = .55 + rank * .15;
        var goal = medal.goal();
        Stat primary;
        String theme = (goal == null ? medal.target() : goal.category()).toLowerCase(Locale.ROOT);
        if (goal != null && goal.category().isEmpty()) primary = Stat.EXPERIENCE;
        else if (medal.boss()) primary = Stat.DAMAGE;
        else if (medal.plant() && goal == null || theme.contains("plant")) primary = Stat.MINING;
        else if (theme.contains("zombie") || theme.contains("animal") || theme.contains("cow") || theme.contains("pig")) primary = Stat.HEALTH;
        else if (theme.contains("creeper") || theme.contains("golem") || theme.contains("turtle")) primary = Stat.DEFENCE;
        else if (theme.contains("spider") || theme.contains("rabbit") || theme.contains("horse")) primary = Stat.SPEED;
        else if (theme.contains("skeleton") || theme.contains("monster")) primary = Stat.ATTACK_SPEED;
        else primary = Stat.values()[Math.floorMod(medal.target().hashCode(), Stat.values().length)];
        // A stable secondary trait keeps modded species useful without hard-coded registry lists.
        Stat secondary = Stat.values()[Math.floorMod(medal.family().hashCode(), Stat.values().length)];
        if (secondary == primary) secondary = Stat.values()[(secondary.ordinal() + 1) % Stat.values().length];
        return List.of(new Effect(primary, primary.cap * .38 * power), new Effect(secondary, secondary.cap * .18 * power));
    }
    public static Map<Stat, Double> total(Collection<Medal> medals) {
        Map<Stat, Double> result = new EnumMap<>(Stat.class);
        Set<String> families = new HashSet<>();
        int count = 0;
        for (Medal medal : medals) {
            if (medal.tier() < 1 || !families.add(medal.family())) continue;
            if (count++ >= SLOTS) break;
            for (Effect effect : effects(medal)) result.merge(effect.stat(), effect.value(), Double::sum);
        }
        result.replaceAll((stat, value) -> Math.min(stat.cap, value));
        return Collections.unmodifiableMap(result);
    }
    /** A species-specific signature supplements the two general traits. */
    public static double affinity(Medal medal, String target) {
        return medal.goal() == null && !medal.plant() && medal.target().equals(target) ? .04 * (.55 + Math.clamp(medal.tier(), 1, 4) * .15) : 0;
    }
    public static double harvestAffinity(Medal medal, String target) {
        return medal.goal() == null && medal.plant() && medal.target().equals(target) ? .12 * (.55 + Math.clamp(medal.tier(), 1, 4) * .15) : 0;
    }
    public static double harvestMultiplier(Collection<Medal> medals, String target) {
        double general = total(medals).getOrDefault(Stat.MINING, 0d);
        double affinity = medals.stream().mapToDouble(m -> harvestAffinity(m, target)).max().orElse(0);
        // The synced block-break attribute already contributes the general bonus.
        return (1 + Math.min(Stat.MINING.cap, general + affinity)) / (1 + general);
    }
    private BuildRules() {}
}
