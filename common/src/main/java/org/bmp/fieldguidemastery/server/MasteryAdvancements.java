package org.bmp.fieldguidemastery.server;

import net.minecraft.advancements.*;
import net.minecraft.advancements.critereon.ImpossibleTrigger;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ItemLike;
import org.bmp.fieldguidemastery.compat.GuideCatalog;
import org.bmp.fieldguidemastery.config.MasteryConfig;
import org.bmp.fieldguidemastery.network.EntryView;
import org.bmp.fieldguidemastery.progress.*;
import java.util.*;

/** Native advancements are generated after Field Guide has resolved the installed pack catalog. */
public final class MasteryAdvancements {
    private static final Map<ResourceLocation, AdvancementHolder> GENERATED = new LinkedHashMap<>();
    private static volatile Map<ResourceLocation, AdvancementHolder> installed = Map.of();
    public interface Manager {
        void mastery$install(Map<ResourceLocation, AdvancementHolder> definitions, AdvancementTree tree);
    }
    public static void carryForward(Manager manager, Map<ResourceLocation, AdvancementHolder> loaded) {
        var prior = installed;
        if (prior.isEmpty()) return;
        var all = new LinkedHashMap<>(loaded);
        prior.forEach(all::putIfAbsent);
        replaceTree(manager, all);
    }
    private static void replaceTree(Manager manager, Map<ResourceLocation, AdvancementHolder> all) {
        var tree = new AdvancementTree();
        tree.addAll(all.values());
        for (var root : tree.roots()) if (root.holder().value().display().isPresent()) TreeNodePosition.run(root);
        manager.mastery$install(Map.copyOf(all), tree);
    }
    private static final Map<String, String> COLLECTION_PARENTS = new HashMap<>();
    private static final Map<String, String> OVERVIEW_PARENTS = new HashMap<>();
    private static ServerPlayer restoring;
    private static boolean restored;
    private static final String CRITERION = "earned";
    public static void clear() { GENERATED.clear(); installed = Map.of(); COLLECTION_PARENTS.clear(); OVERVIEW_PARENTS.clear(); }
    private static ResourceLocation id(String path) { return ResourceLocation.fromNamespaceAndPath("fieldguidemastery", path); }

    public static void rebuild(MinecraftServer server, Map<String, MasteryProfile> profiles,
                               List<CollectionMilestones.Milestone> goals, boolean enabled) {
        GENERATED.clear(); COLLECTION_PARENTS.clear(); OVERVIEW_PARENTS.clear();
        if (!enabled) {
            if (!installed.isEmpty()) install(server);
            return;
        }
        String medalParent = "first_trophy";
        for (var goal : AdvancementMilestones.overviewCollections(goals)) {
            String path = AdvancementMilestones.collection(goal.id());
            OVERVIEW_PARENTS.put(path, medalParent);
            medalParent = path;
        }
        add("root", null, Items.BOOK, Component.translatable("mastery.advancement.root"),
                Component.translatable("mastery.advancement.root.description"), false, false);
        add("first_mob", "root", Items.SPYGLASS, Component.translatable("mastery.advancement.first_mob"),
                Component.translatable("mastery.advancement.first_mob.description"), false, true);
        add("first_trophy", "root", Items.GOLD_INGOT, Component.translatable("mastery.advancement.first_trophy"),
                Component.translatable("mastery.advancement.first_trophy.description"), false, true);
        String stageParent = "root";
        for (int threshold : new TreeSet<>(MasteryConfig.STAGES.get())) {
            String path = "stages/" + threshold;
            add(path, stageParent, Items.WRITABLE_BOOK, Component.translatable("mastery.stage.title", threshold),
                    Component.translatable("mastery.stage.description", threshold), false, true);
            stageParent = path;
        }
        String parent = "root";
        for (int goal : AdvancementMilestones.KILLS) {
            String path = "kills/" + goal;
            add(path, parent, Items.IRON_SWORD, Component.translatable("mastery.advancement.kills", goal),
                    Component.translatable("mastery.advancement.kills.description", goal), false, true);
            parent = path;
        }
        profiles.entrySet().stream().sorted(Map.Entry.comparingByKey())
                .forEach(entry -> ensureEntry(entry.getKey(), entry.getValue().levels()));
        for (var goal : goals.stream().sorted(Comparator.comparing(CollectionMilestones.Milestone::category)
                .thenComparingInt(CollectionMilestones.Milestone::tier).thenComparingInt(CollectionMilestones.Milestone::count)).toList())
            ensureCollection(goal, collectionName(goal));
        install(server);
    }

    private static boolean add(String path, String parent, ItemLike icon, Component title, Component description, boolean hidden, boolean toast) {
        if (GENERATED.containsKey(id(path))) return false;
        var builder = definition(parent)
                .display(icon, title, description, parent == null ? ResourceLocation.withDefaultNamespace("textures/gui/advancements/backgrounds/stone.png") : null,
                        AdvancementType.TASK, toast, toast, hidden);
        GENERATED.put(id(path), builder.build(id(path)));
        return true;
    }

    private static Advancement.Builder definition(String parent) {
        var builder = Advancement.Builder.recipeAdvancement().addCriterion(CRITERION,
                CriteriaTriggers.IMPOSSIBLE.createCriterion(new ImpossibleTrigger.TriggerInstance()));
        if (parent != null) builder.parent(GENERATED.get(id(parent)));
        return builder;
    }

    /** Displayless definitions retain saved awards and datapack hooks without ever becoming tree widgets. */
    private static boolean addRecord(String path, String parent) {
        if (GENERATED.containsKey(id(path))) return false;
        GENERATED.put(id(path), definition(parent).build(id(path)));
        return true;
    }

    private static boolean ensureEntry(String entry, int levels) {
        String root = ensureCategory(entryCategory(entry));
        String parent = AdvancementMilestones.discovery(entry);
        boolean changed = addRecord(parent, root);
        for (int rank = 1; rank <= levels; rank++) {
            String path = AdvancementMilestones.trophy(entry, rank);
            changed |= addRecord(path, parent);
            parent = path;
        }
        return changed;
    }

    private static String entryCategory(String entry) {
        var def = GuideCatalog.find(ResourceLocation.tryParse(entry));
        return def == null ? "fieldguidemastery:other" : AdvancementMilestones.category(def.categories(), def.boss());
    }
    private static String ensureCategory(String category) {
        String root = AdvancementMilestones.categoryRoot(category);
        addRecord(root, null);
        return root;
    }

    private static Component collectionName(CollectionMilestones.Milestone goal) {
        var category = goal.category().isEmpty() ? null : GuideCatalog.categories().get(ResourceLocation.parse(goal.category()));
        Component scope = Component.translatable(goal.category().isEmpty() ? "mastery.medal.global"
                : category == null ? "mastery.medal.unavailable" : category.getTranslationKey());
        return Component.translatable("mastery.advancement.collection", goal.count(), TrophyTier.label(goal.tier()), scope);
    }
    private static boolean ensureCollection(CollectionMilestones.Milestone goal, Component name) {
        String path = AdvancementMilestones.collection(goal.id());
        if (GENERATED.containsKey(id(path))) return false;
        String root = goal.category().isEmpty() ? "first_trophy" : ensureCategory(goal.category());
        String scope = goal.category() + "/" + goal.tier();
        boolean changed = OVERVIEW_PARENTS.containsKey(path)
                ? add(path, OVERVIEW_PARENTS.get(path), Items.BOOK, name,
                        Component.translatable("mastery.advancement.collection.description"), false, true)
                : addRecord(path, COLLECTION_PARENTS.getOrDefault(scope, root));
        COLLECTION_PARENTS.put(scope, path);
        return changed;
    }

    private static void install(MinecraftServer server) {
        var manager = server.getAdvancements();
        Map<ResourceLocation, AdvancementHolder> all = new LinkedHashMap<>();
        for (var advancement : manager.getAllAdvancements()) {
            // Replace only definitions we installed; retain explicit datapack overrides, including on reload.
            if (installed.get(advancement.id()) != advancement) all.put(advancement.id(), advancement);
        }
        // Explicit datapack definitions take precedence over generated defaults.
        GENERATED.forEach(all::putIfAbsent);
        var active = new HashMap<ResourceLocation, AdvancementHolder>();
        GENERATED.forEach((key, value) -> { if (all.get(key) == value) active.put(key, value); });
        installed = Map.copyOf(active);
        for (var player : server.getPlayerList().getPlayers()) player.getAdvancements().save();
        replaceTree((Manager) manager, all);
        // Reset the native client tree as well; initial synchronization suppresses historical toasts.
        for (var player : server.getPlayerList().getPlayers()) player.getAdvancements().reload(manager);
    }

    public static void update(ServerPlayer player, EntryView entry) {
        if (GENERATED.isEmpty()) return;
        var goal = CollectionMilestones.parse(entry.id());
        if (goal != null) {
            if (entry.tier() == 0) return;
            if (ensureCollection(goal, collectionName(goal))) install(player.getServer());
            grant(player, "root"); grant(player, "first_trophy"); grant(player, AdvancementMilestones.collection(entry.id()));
            if (!goal.category().isEmpty()) grant(player, AdvancementMilestones.categoryRoot(goal.category()));
        } else {
            if (!entry.discovered()) return;
            if (ensureEntry(entry.id(), entry.tier())) install(player.getServer());
            grant(player, AdvancementMilestones.categoryRoot(entryCategory(entry.id())));
            for (String path : AdvancementMilestones.entry(entry.id(), entry.plant(), true, entry.tier())) grant(player, path);
        }
    }
    public static void kills(ServerPlayer player, long count) {
        for (String path : AdvancementMilestones.kills(count)) grant(player, path);
    }
    /** Run only while reconciling persisted facts. Never dispatch an award event or run datapack rewards. */
    static void restore(ServerPlayer player, Runnable reconcile) {
        restoring = player;
        restored = false;
        try {
            reconcile.run();
            if (restored) {
                // Initial sync displays the tree and suppresses historical client toasts.
                player.getAdvancements().save();
                player.getAdvancements().reload(player.getServer().getAdvancements());
            }
        } finally {
            restoring = null;
            restored = false;
        }
    }

    static void stage(ServerPlayer player, int threshold) {
        grant(player, "root");
        grant(player, "stages/" + threshold);
    }

    private static void grant(ServerPlayer player, String path) {
        if (GENERATED.isEmpty()) return;
        String group = switch (path) {
            case "first_mob" -> "discoveries";
            case "first_trophy" -> "trophies";
            default -> path.split("/", 2)[0];
        };
        if (MasteryConfig.DISABLED_ADVANCEMENTS.get().contains(group)) return;
        var advancement = player.getServer().getAdvancements().get(id(path));
        if (advancement == null || !advancement.value().criteria().containsKey(CRITERION)) return;
        var progress = player.getAdvancements().getOrStartProgress(advancement);
        if (progress.isDone()) return;
        if (restoring == player) restored |= progress.grantProgress(CRITERION);
        else player.getAdvancements().award(advancement, CRITERION);
    }
    private MasteryAdvancements() {}
}
