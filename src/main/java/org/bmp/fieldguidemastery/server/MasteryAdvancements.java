package org.bmp.fieldguidemastery.server;

import com.evandev.fieldguide.server.ServerFieldGuideManager;
import net.minecraft.advancements.*;
import net.minecraft.advancements.critereon.ImpossibleTrigger;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ItemLike;
import org.bmp.fieldguidemastery.compat.GuideCatalog;
import org.bmp.fieldguidemastery.mixin.ServerAdvancementManagerAccessor;
import org.bmp.fieldguidemastery.network.EntryView;
import org.bmp.fieldguidemastery.progress.*;
import java.util.*;

/** Native advancements are generated after Field Guide has resolved the installed pack catalog. */
public final class MasteryAdvancements {
    private static final Map<ResourceLocation, AdvancementHolder> GENERATED = new LinkedHashMap<>();
    private static final Map<ResourceLocation, AdvancementHolder> INSTALLED = new HashMap<>();
    private static final Map<String, String> COLLECTION_PARENTS = new HashMap<>();
    private static final String CRITERION = "earned";
    public static void clear() { GENERATED.clear(); INSTALLED.clear(); COLLECTION_PARENTS.clear(); }
    private static ResourceLocation id(String path) { return ResourceLocation.fromNamespaceAndPath("fieldguidemastery", path); }

    public static void rebuild(MinecraftServer server, int levels, List<CollectionMilestones.Milestone> goals) {
        GENERATED.clear(); COLLECTION_PARENTS.clear();
        add("root", null, Items.BOOK, Component.translatable("mastery.advancement.root"),
                Component.translatable("mastery.advancement.root.description"), false, false);
        add("first_mob", "root", Items.SPYGLASS, Component.translatable("mastery.advancement.first_mob"),
                Component.translatable("mastery.advancement.first_mob.description"), false, true);
        add("first_trophy", "root", Items.GOLD_INGOT, Component.translatable("mastery.advancement.first_trophy"),
                Component.translatable("mastery.advancement.first_trophy.description"), false, true);
        String parent = "root";
        for (int goal : AdvancementMilestones.KILLS) {
            String path = "kills/" + goal;
            add(path, parent, Items.IRON_SWORD, Component.translatable("mastery.advancement.kills", goal),
                    Component.translatable("mastery.advancement.kills.description", goal), false, true);
            parent = path;
        }
        for (var def : GuideCatalog.all().stream().sorted(Comparator.comparing(d -> d.id().toString())).toList())
            ensureEntry(def.id().toString(), Component.translatable(def.nameKey()), def.plant(), levels);
        for (var goal : goals.stream().sorted(Comparator.comparing(CollectionMilestones.Milestone::category)
                .thenComparingInt(CollectionMilestones.Milestone::tier).thenComparingInt(CollectionMilestones.Milestone::count)).toList())
            ensureCollection(goal, collectionName(goal));
        install(server);
    }

    private static boolean add(String path, String parent, ItemLike icon, Component title, Component description, boolean hidden, boolean toast) {
        if (GENERATED.containsKey(id(path))) return false;
        var builder = Advancement.Builder.recipeAdvancement().addCriterion(CRITERION, CriteriaTriggers.IMPOSSIBLE.createCriterion(new ImpossibleTrigger.TriggerInstance()))
                .display(icon, title, description, parent == null ? ResourceLocation.withDefaultNamespace("textures/gui/advancements/backgrounds/stone.png") : null,
                        AdvancementType.TASK, toast, false, hidden);
        if (parent != null) builder.parent(GENERATED.get(id(parent)));
        GENERATED.put(id(path), builder.build(id(path)));
        return true;
    }

    private static boolean ensureEntry(String entry, Component name, boolean plant, int levels) {
        String root = ensureCategory(entryCategory(entry));
        String parent = AdvancementMilestones.discovery(entry);
        boolean changed = add(parent, root, plant ? Items.WHEAT : Items.SPYGLASS,
                Component.translatable("mastery.advancement.discovery", name),
                Component.translatable("mastery.advancement.discovery.description", name), true, true);
        for (int rank = 1; rank <= levels; rank++) {
            String path = AdvancementMilestones.trophy(entry, rank);
            changed |= add(path, parent, Items.GOLD_INGOT, Component.translatable("mastery.advancement.trophy", name, TrophyTier.label(rank)),
                    Component.translatable("mastery.advancement.trophy.description", name, TrophyTier.label(rank)), true, true);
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
        var nativeCategory = ServerFieldGuideManager.getInstance().getCategories().get(ResourceLocation.parse(category));
        Component name = Component.translatable(nativeCategory == null ? "mastery.advancement.other" : nativeCategory.getTranslationKey());
        ItemLike icon = switch (category) {
            case "fieldguide:bosses" -> Items.DRAGON_HEAD;
            case "fieldguide:monsters" -> Items.IRON_SWORD;
            case "fieldguide:plants" -> Items.WHEAT;
            default -> Items.SPYGLASS;
        };
        add(root, null, icon, Component.translatable("mastery.advancement.category", name),
                Component.translatable("mastery.advancement.category.description", name), false, false);
        return root;
    }

    private static Component collectionName(CollectionMilestones.Milestone goal) {
        var category = goal.category().isEmpty() ? null : ServerFieldGuideManager.getInstance().getCategories().get(ResourceLocation.parse(goal.category()));
        Component scope = Component.translatable(goal.category().isEmpty() ? "mastery.medal.global"
                : category == null ? "mastery.medal.unavailable" : category.getTranslationKey());
        return Component.translatable("mastery.advancement.collection", goal.count(), TrophyTier.label(goal.tier()), scope);
    }
    private static boolean ensureCollection(CollectionMilestones.Milestone goal, Component name) {
        String path = AdvancementMilestones.collection(goal.id());
        if (GENERATED.containsKey(id(path))) return false;
        String root = goal.category().isEmpty() ? "first_trophy" : ensureCategory(goal.category());
        String scope = goal.category() + "/" + goal.tier();
        boolean changed = add(path, COLLECTION_PARENTS.getOrDefault(scope, root), Items.BOOK, name,
                Component.translatable("mastery.advancement.collection.description"), true, true);
        COLLECTION_PARENTS.put(scope, path);
        return changed;
    }

    private static void install(MinecraftServer server) {
        var manager = server.getAdvancements();
        Map<ResourceLocation, AdvancementHolder> all = new LinkedHashMap<>();
        for (var advancement : manager.getAllAdvancements()) {
            // Replace only definitions we installed; retain explicit datapack overrides, including on reload.
            if (INSTALLED.get(advancement.id()) != advancement) all.put(advancement.id(), advancement);
        }
        // Explicit datapack definitions take precedence over generated defaults.
        GENERATED.forEach(all::putIfAbsent);
        INSTALLED.clear();
        GENERATED.forEach((key, value) -> { if (all.get(key) == value) INSTALLED.put(key, value); });
        var tree = new AdvancementTree(); tree.addAll(all.values());
        for (var root : tree.roots()) if (root.holder().value().display().isPresent()) TreeNodePosition.run(root);
        for (var player : server.getPlayerList().getPlayers()) player.getAdvancements().save();
        var access = (ServerAdvancementManagerAccessor) manager;
        access.mastery$advancements(Map.copyOf(all)); access.mastery$tree(tree);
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
            if (ensureEntry(entry.id(), Component.translatable(entry.nameKey()), entry.plant(), entry.tier())) install(player.getServer());
            grant(player, AdvancementMilestones.categoryRoot(entryCategory(entry.id())));
            for (String path : AdvancementMilestones.entry(entry.id(), entry.plant(), true, entry.tier())) grant(player, path);
        }
    }
    public static void kills(ServerPlayer player, long count) {
        for (String path : AdvancementMilestones.kills(count)) grant(player, path);
    }
    private static void grant(ServerPlayer player, String path) {
        var advancement = player.getServer().getAdvancements().get(id(path));
        if (advancement != null && !player.getAdvancements().getOrStartProgress(advancement).isDone())
            player.getAdvancements().award(advancement, CRITERION);
    }
    private MasteryAdvancements() {}
}
