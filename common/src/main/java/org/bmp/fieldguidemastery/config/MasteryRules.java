package org.bmp.fieldguidemastery.config;

import com.mojang.logging.LogUtils;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import org.bmp.fieldguidemastery.compat.GuideCatalog;
import org.bmp.fieldguidemastery.progress.MasteryProfile;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public final class MasteryRules {
    private enum Scope { CATEGORY, ENTITY_TAG, BLOCK_TAG, ENTRY }

    private record Rule(Scope scope, ResourceLocation id, Boolean enabled, Integer research, List<Integer> ranks,
                        List<Double> attack, List<Double> defence, List<Double> mining) {
        boolean matches(GuideCatalog.Definition entry) {
            return switch (scope) {
                case CATEGORY -> entry.categories().contains(id.toString());
                case ENTRY -> entry.id().equals(id);
                case ENTITY_TAG -> entry.core() instanceof net.minecraft.world.entity.EntityType<?> type
                        && type.is(TagKey.create(Registries.ENTITY_TYPE, id));
                case BLOCK_TAG -> entry.core() instanceof net.minecraft.world.level.block.Block block
                        && BuiltInRegistries.BLOCK.wrapAsHolder(block).is(TagKey.create(Registries.BLOCK, id));
            };
        }

        int priority() {
            return switch (scope) {
                case CATEGORY -> 0;
                case ENTITY_TAG, BLOCK_TAG -> 1;
                case ENTRY -> 2;
            };
        }
    }

    private final List<Integer> ordinaryRanks;
    private final List<Integer> bossRanks;
    private final List<Rule> overrides;
    private final boolean bonuses;
    private final double requirementMultiplier, bonusMultiplier, attackCap, defenceCap, miningCap;

    public MasteryRules() {
        List<Integer> ordinary = new ArrayList<>();
        ordinary.add(MasteryConfig.PRACTICE.get());
        ordinary.addAll(MasteryConfig.THRESHOLDS.get());
        var defaultRanks = new ArrayList<>(MasteryConfig.DEFAULT_THRESHOLDS);
        defaultRanks.addFirst(MasteryConfig.DEFAULT_PRACTICE);
        ordinaryRanks = validRanks(ordinary, defaultRanks, "trophyThresholds");
        bossRanks = validRanks(MasteryConfig.BOSS_THRESHOLDS.get(), MasteryConfig.DEFAULT_BOSS_THRESHOLDS, "bossThresholds");
        overrides = MasteryConfig.ENTRY_RULES.get().stream().map(MasteryRules::parse)
                .filter(java.util.Objects::nonNull).sorted(Comparator.comparingInt(Rule::priority)).toList();
        bonuses = MasteryConfig.BONUSES.get();
        requirementMultiplier = MasteryConfig.REQUIREMENT_MULTIPLIER.get();
        bonusMultiplier = MasteryConfig.BONUS_MULTIPLIER.get();
        attackCap = MasteryConfig.DAMAGE_CAP.get();
        defenceCap = MasteryConfig.DEFENCE_CAP.get();
        miningCap = MasteryConfig.HARVEST_CAP.get();
    }

    public MasteryProfile resolve(GuideCatalog.Definition entry) {
        boolean enabled = true;
        Integer research = null;
        List<Integer> ranks = entry.boss() ? bossRanks : ordinaryRanks;
        List<Double> attack = null, defence = null, mining = null;
        for (Rule rule : overrides) {
            if (!rule.matches(entry)) continue;
            if (rule.enabled() != null) enabled = rule.enabled();
            if (rule.research() != null) research = rule.research();
            if (rule.ranks() != null) ranks = rule.ranks();
            if (rule.attack() != null) attack = rule.attack();
            if (rule.defence() != null) defence = rule.defence();
            if (rule.mining() != null) mining = rule.mining();
        }
        if (!enabled) return null;

        int levels = ranks.size();
        int researchActions = research == null ? (entry.boss() ? 1 : ranks.getFirst()) : Math.min(research, ranks.getFirst());
        List<Integer> scaledRanks = scale(ranks, requirementMultiplier);
        return new MasteryProfile(Math.min(scaled(researchActions, requirementMultiplier), scaledRanks.getFirst()), scaledRanks,
                track(attack, levels, entry.plant() ? 0 : attackCap, !entry.plant()),
                track(defence, levels, entry.hostile() ? defenceCap : 0, !entry.plant()),
                track(mining, levels, entry.plant() ? miningCap : 0, entry.plant()));
    }

    private List<Double> track(List<Double> values, int levels, double cap, boolean applicable) {
        if (!bonuses || !applicable) return java.util.Collections.nCopies(levels, 0.0);
        if (values == null) values = MasteryProfile.linear(levels, cap);
        List<Double> result = new ArrayList<>(levels);
        for (int i = 0; i < levels; i++) result.add(Math.min(1, values.get(Math.min(i, values.size() - 1)) * bonusMultiplier));
        return result;
    }

    static List<Integer> scale(List<Integer> ranks, double multiplier) {
        List<Integer> result = new ArrayList<>(ranks.size());
        int previous = 0;
        for (int i = 0; i < ranks.size(); i++) {
            int available = Integer.MAX_VALUE - (ranks.size() - i - 1);
            previous = Math.min(available, Math.max(previous + 1, scaled(ranks.get(i), multiplier)));
            result.add(previous);
        }
        return result;
    }

    private static int scaled(int value, double multiplier) {
        return (int) Math.clamp(Math.round(value * multiplier), 1, Integer.MAX_VALUE);
    }

    private static List<Integer> validRanks(List<? extends Integer> ranks, List<Integer> fallback, String name) {
        try {
            checkRanks(ranks);
            return List.copyOf(ranks);
        } catch (IllegalArgumentException e) {
            LogUtils.getLogger().warn("Invalid {}. Using default requirements.", name);
            return fallback;
        }
    }

    private static void checkRanks(List<? extends Integer> ranks) {
        if (ranks.isEmpty() || ranks.size() > MasteryProfile.MAX_LEVELS) throw new IllegalArgumentException("Invalid rank count");
        int previous = 0;
        for (int rank : ranks) {
            if (rank <= previous) throw new IllegalArgumentException("Ranks must strictly increase");
            previous = rank;
        }
    }

    private static Rule parse(String line) {
        try {
            return parseRule(line);
        } catch (IllegalArgumentException e) {
            LogUtils.getLogger().warn("Ignoring invalid mastery entry rule: {} ({})", line, e.getMessage());
            return null;
        }
    }

    private static Rule parseRule(String line) {
        String[] parts = line.strip().split("\\s+");
        String selector = parts[0];
        Scope scope = Scope.ENTRY;
        for (var prefix : List.of("category:", "#entity:", "#block:")) {
            if (!selector.startsWith(prefix)) continue;
            scope = switch (prefix) {
                case "category:" -> Scope.CATEGORY;
                case "#entity:" -> Scope.ENTITY_TAG;
                default -> Scope.BLOCK_TAG;
            };
            selector = selector.substring(prefix.length());
            break;
        }
        ResourceLocation id = ResourceLocation.tryParse(selector);
        if (id == null || !selector.contains(":") || parts.length < 2) throw new IllegalArgumentException("Expected a selector and settings");
        Boolean enabled = null;
        Integer research = null;
        List<Integer> ranks = null;
        List<Double> attack = null, defence = null, mining = null;
        Set<String> keys = new HashSet<>();
        for (int i = 1; i < parts.length; i++) {
            String[] pair = parts[i].split("=", 2);
            if (pair.length != 2 || !keys.add(pair[0])) throw new IllegalArgumentException("Expected distinct key=value settings");
            String value = pair[1];
            switch (pair[0]) {
                case "enabled" -> {
                    if (!value.equals("true") && !value.equals("false")) throw new IllegalArgumentException("Expected true or false");
                    enabled = Boolean.valueOf(value);
                }
                case "research" -> {
                    research = Integer.valueOf(value);
                    if (research < 1) throw new IllegalArgumentException("Research requirement must be positive");
                }
                case "ranks" -> {
                    ranks = Arrays.stream(value.split(",", -1)).map(Integer::valueOf).toList();
                    checkRanks(ranks);
                }
                case "attack" -> attack = parseTrack(value);
                case "defence" -> defence = parseTrack(value);
                case "mining" -> mining = parseTrack(value);
                default -> throw new IllegalArgumentException("Unknown setting " + pair[0]);
            }
        }
        return new Rule(scope, id, enabled, research, ranks, attack, defence, mining);
    }

    private static List<Double> parseTrack(String value) {
        if (value.equals("off")) return List.of(0.0);
        List<Double> values = Arrays.stream(value.split(",", -1)).map(Double::valueOf).toList();
        if (values.size() > MasteryProfile.MAX_LEVELS
                || values.stream().anyMatch(number -> !Double.isFinite(number) || number < 0 || number > 1))
            throw new IllegalArgumentException("Bonuses must be between 0 and 1");
        return values;
    }
}
