package org.bmp.fieldguidemastery.progress;

import java.util.List;

public record MasteryProfile(int research, List<Integer> requirements, List<Double> attack,
                             List<Double> defence, List<Double> mining) {
    public static final int MAX_LEVELS = 32;

    public MasteryProfile {
        requirements = List.copyOf(requirements);
        if (requirements.isEmpty() || requirements.size() > MAX_LEVELS || research < 1 || research > requirements.getFirst())
            throw new IllegalArgumentException("Invalid research or rank requirements");
        int previous = 0;
        for (int requirement : requirements) {
            if (requirement <= previous) throw new IllegalArgumentException("Rank requirements must strictly increase");
            previous = requirement;
        }
        attack = validate(attack, requirements.size());
        defence = validate(defence, requirements.size());
        mining = validate(mining, requirements.size());
    }

    private static List<Double> validate(List<Double> values, int size) {
        if (values.size() != size || values.stream().anyMatch(value -> !Double.isFinite(value) || value < 0 || value > 1))
            throw new IllegalArgumentException("Invalid bonus values");
        return List.copyOf(values);
    }

    public int levels() {
        return requirements.size();
    }

    public int tier(EntryProgress entry) {
        if (!entry.researched()) return 0;
        int earned = Math.min(entry.earnedTier, levels());
        while (earned < levels() && entry.actions >= requirements.get(earned)) earned++;
        return earned;
    }

    public int required(int tier) {
        return requirements.get(tier - 1);
    }

    public int next(int tier) {
        return tier < levels() ? required(tier + 1) : 0;
    }

    public double bonus(List<Double> values, int tier) {
        return tier == 0 ? 0 : values.get(tier - 1);
    }

    public static List<Double> linear(int levels, double cap) {
        return java.util.stream.IntStream.rangeClosed(1, levels)
                .mapToObj(tier -> levels == 1 ? 0.0 : cap * (tier - 1) / (levels - 1)).toList();
    }
}
