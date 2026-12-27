package org.bmp.fieldguidemastery.server;

import com.evandev.fieldguide.entry.EntryResolver;
import com.evandev.fieldguide.server.ServerFieldGuideManager;
import com.evandev.fieldguide.server.progress.FieldGuideProgressManager;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.crafting.RecipeHolder;
import org.bmp.fieldguidemastery.Platform;
import org.bmp.fieldguidemastery.api.*;
import org.bmp.fieldguidemastery.compat.GuideCatalog;
import org.bmp.fieldguidemastery.config.MasteryConfig;
import org.bmp.fieldguidemastery.network.StatisticsPacket;
import org.bmp.fieldguidemastery.progress.PlayerProgress;
import java.util.*;

final class DiscoveryStats {
    private static final String LANDMARKS = "fieldguide_overhaul:landmarks";
    private static final Map<String, Set<ResourceLocation>> groups = new LinkedHashMap<>();
    private static final Map<String, String> labels = new HashMap<>();
    private static final Map<String, List<Integer>> thresholds = new HashMap<>();
    private static final Set<UUID> dirty = new HashSet<>();
    private static final Map<UUID, Integer> sizes = new HashMap<>();
    private static List<RecipeHolder<?>> recipes = List.of();
    private static List<Integer> defaults = List.of();

    static void clear() {
        groups.clear(); labels.clear(); thresholds.clear(); dirty.clear(); sizes.clear();
        recipes = List.of();
        MasteryApi.Runtime.clear();
    }
    static void leave(UUID id) {
        dirty.remove(id); sizes.remove(id); MasteryApi.Runtime.forget(id);
    }
    static void invalidate(ServerPlayer player) { dirty.add(player.getUUID()); }

    static void rebuild(MinecraftServer server, Set<String> profiles) {
        clear();
        defaults = List.copyOf(new TreeSet<>(MasteryConfig.STAGES.get()));
        var manager = ServerFieldGuideManager.getInstance();
        Map<ResourceLocation, String> owners = new LinkedHashMap<>();
        groups.put("overall", new LinkedHashSet<>());
        labels.put("overall", "mastery.stats.overall");
        for (var category : manager.getCategories().values()) {
            String id = category.getId().toString();
            boolean landmarks = id.equals(LANDMARKS);
            if (landmarks && !MasteryConfig.STRUCTURES.get()) continue;
            String scope = "category/" + id;
            for (var key : manager.getEntryIdsForCategory(category.getId())) {
                var def = GuideCatalog.find(key);
                if (def != null && !profiles.contains(def.key())) continue;
                var raw = EntryResolver.getRawId(def == null ? key : def.target());
                if (raw == null) continue;
                String owner = raw.getNamespace();
                if (landmarks && key.getPath().startsWith("structure/")) {
                    String[] path = key.getPath().split("/", 3);
                    if (path.length == 3) owner = path[1];
                }
                if (MasteryConfig.EXCLUDED_MODS.get().contains(owner)) continue;
                var canonical = def == null ? key : def.id();
                owners.put(canonical, owner);
                groups.computeIfAbsent(scope, k -> new LinkedHashSet<>()).add(canonical);
                labels.put(scope, category.getTranslationKey());
                if (!landmarks || MasteryConfig.INCLUDE_EXTRAS.get()) {
                    groups.get("overall").add(canonical);
                    groups.computeIfAbsent("mod/" + owner, k -> new LinkedHashSet<>()).add(canonical);
                    if (!labels.containsKey("mod/" + owner)) labels.put("mod/" + owner, Platform.modName(owner));
                }
            }
        }
        for (var category : PackCategories.load(server.getResourceManager(), owners, defaults)) {
            if (groups.putIfAbsent(category.scope(), category.entries()) != null) continue;
            labels.put(category.scope(), category.name());
            thresholds.put(category.scope(), category.stages());
        }
        if (MasteryConfig.RECIPES.get() && Platform.loaded("fieldguide_overhaul")) {
            recipes = server.getRecipeManager().getRecipes().stream().filter(r -> !r.value().isSpecial()
                    && !MasteryConfig.EXCLUDED_MODS.get().contains(r.id().getNamespace())).toList();
            labels.put("category/fieldguidemastery:recipes", "mastery.stats.recipes");
        }
    }

    static boolean hasDiscovery(UUID id) { return dirty.contains(id); }
    static boolean pending(ServerPlayer player, long tick) {
        if (dirty.remove(player.getUUID())) return true;
        if ((tick + player.getId()) % 100 != 0) return false;
        var guide = FieldGuideProgressManager.getInstance().getProgress(player);
        return guide != null && (!recipes.isEmpty() || MasteryApi.Runtime.hasSources()
                || guide.getUnlockedEntries().size() != sizes.getOrDefault(player.getUUID(), -1));
    }

    static boolean sync(ServerPlayer player, PlayerProgress saved, boolean initial) {
        var guide = FieldGuideProgressManager.getInstance().getProgress(player);
        if (guide == null) return false;
        sizes.put(player.getUUID(), guide.getUnlockedEntries().size());
        Map<ResourceLocation, Boolean> known = new HashMap<>();
        Map<String, Progress> values = new LinkedHashMap<>();
        groups.forEach((key, entries) -> {
            int count = 0;
            for (var id : entries) if (known.computeIfAbsent(id, guide::isUnlocked)) count++;
            values.put(key, new Progress(count, entries.size(), thresholds.getOrDefault(key, defaults)));
        });
        if (!recipes.isEmpty()) {
            int count = (int) recipes.stream().filter(player.getRecipeBook()::contains).count();
            values.put("category/fieldguidemastery:recipes", new Progress(count, recipes.size(), defaults));
            if (MasteryConfig.INCLUDE_EXTRAS.get()) {
                var base = values.get("overall");
                values.put("overall", new Progress(base.known() + count, base.total() + recipes.size(), defaults));
            }
        }
        MasteryApi.Runtime.collect(player, values);
        var previous = MasteryApi.Runtime.replace(player, values);
        boolean reset = initial || previous == null || !previous.keySet().equals(values.keySet());
        List<StatisticsPacket.Row> rows = new ArrayList<>();
        boolean changed = false;
        for (var entry : values.entrySet()) {
            String key = entry.getKey();
            var value = entry.getValue();
            var old = previous == null ? null : previous.get(key);
            if (!reset && value.equals(old)) continue;
            rows.add(new StatisticsPacket.Row(key, labels.getOrDefault(key, key), value));
            if (!initial && old != null && !value.equals(old))
                MasteryApi.Runtime.fire(l -> l.changed(player, key, old, value));
            for (int n : value.thresholds()) {
                String milestone = key + "@" + n;
                if (value.reached(n) && saved.stages.add(milestone)) {
                    changed = true;
                    if (!initial && old != null && !old.reached(n)) {
                        if (!MasteryConfig.DISABLED_ADVANCEMENTS.get().contains("stages")) {
                            if (key.equals("overall")) MasteryAdvancements.stage(player, n);
                            StageTrigger.INSTANCE.crossed(player, key, n);
                        }
                        MasteryApi.Runtime.fire(l -> l.milestone(player, key, n));
                    }
                }
                if (initial && key.equals("overall") && saved.stages.contains(milestone)) MasteryAdvancements.stage(player, n);
            }
        }
        if (Platform.supports(player, StatisticsPacket.TYPE)) {
            for (int start = 0; start < rows.size(); start += 64)
                Platform.send(player, new StatisticsPacket(reset && start == 0, rows.subList(start, Math.min(start + 64, rows.size()))));
        }
        return changed;
    }
    private DiscoveryStats() {}
}
