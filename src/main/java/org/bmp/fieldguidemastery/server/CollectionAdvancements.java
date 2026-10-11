package org.bmp.fieldguidemastery.server;

import net.minecraft.advancements.*;
import net.minecraft.advancements.critereon.ImpossibleTrigger;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundUpdateAdvancementsPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Items;
import org.bmp.fieldguidemastery.mixin.AdvancementManagerAccessor;
import org.bmp.fieldguidemastery.mixin.PlayerAdvancementsAccessor;
import org.bmp.fieldguidemastery.progress.CollectionMilestones.Milestone;
import org.bmp.fieldguidemastery.progress.TrophyTier;
import java.util.*;

/** Generated after Field Guide resolves the pack's actual, deduplicated trophy catalog. */
public final class CollectionAdvancements {
    private static final ResourceLocation ROOT = ResourceLocation.parse("fieldguidemastery:collection/root");
    private static final String CRITERION = "collected";
    public static void rebuild(MinecraftServer server, List<Milestone> goals) {
        var manager = server.getAdvancements();
        Map<ResourceLocation, AdvancementHolder> all = new LinkedHashMap<>();
        Set<ResourceLocation> removed = new HashSet<>();
        for (var entry : manager.getAllAdvancements()) {
            if (entry.id().getNamespace().equals("fieldguidemastery") && entry.id().getPath().startsWith("collection/")) removed.add(entry.id());
            else all.put(entry.id(), entry);
        }
        if (manager.tree().get(ROOT) != null) manager.tree().remove(Set.of(ROOT));
        List<AdvancementHolder> generated = new ArrayList<>();
        if (!goals.isEmpty()) {
            var root = Advancement.Builder.advancement().display(Items.SPYGLASS,
                    Component.translatable("mastery.advancement.root"), Component.translatable("mastery.advancement.description"),
                    ResourceLocation.withDefaultNamespace("textures/block/sandstone_top.png"), AdvancementType.TASK, false, false, false)
                    .addCriterion(CRITERION, CriteriaTriggers.IMPOSSIBLE.createCriterion(new ImpossibleTrigger.TriggerInstance())).build(ROOT);
            generated.add(root);
            Map<Integer, AdvancementHolder> parents = new HashMap<>();
            for (var goal : goals) {
                var advancement = Advancement.Builder.advancement().parent(parents.getOrDefault(goal.tier(), root))
                        .display(Items.GOLD_NUGGET, Component.translatable("mastery.medal.name", goal.count(), TrophyTier.label(goal.tier())),
                                Component.translatable("mastery.medal.requirement", goal.count(), TrophyTier.label(goal.tier())), null,
                                AdvancementType.GOAL, false, false, false)
                        .addCriterion(CRITERION, CriteriaTriggers.IMPOSSIBLE.createCriterion(new ImpossibleTrigger.TriggerInstance()))
                        .build(ResourceLocation.parse(goal.id()));
                generated.add(advancement); parents.put(goal.tier(), advancement);
            }
            for (var entry : generated) all.put(entry.id(), entry);
            manager.tree().addAll(generated);
            TreeNodePosition.run(manager.tree().get(ROOT));
        }
        ((AdvancementManagerAccessor) manager).mastery$setAdvancements(Map.copyOf(all));
        // Keep existing vanilla/mod advancement progress in memory; never reload it from disk here.
        for (var player : server.getPlayerList().getPlayers()) {
            var progress = (PlayerAdvancementsAccessor) player.getAdvancements();
            progress.mastery$visible().removeIf(a -> removed.contains(a.id()));
            progress.mastery$rootsToUpdate().removeIf(n -> n.holder().id().equals(ROOT));
            var root = manager.tree().get(ROOT);
            if (root != null) progress.mastery$rootsToUpdate().add(root);
            if (!removed.isEmpty()) player.connection.send(new ClientboundUpdateAdvancementsPacket(false, Set.of(), removed, Map.of()));
        }
    }
    public static void root(ServerPlayer player) { award(player, ROOT); }
    public static void award(ServerPlayer player, Milestone goal) { award(player, ResourceLocation.parse(goal.id())); }
    private static void award(ServerPlayer player, ResourceLocation id) {
        var holder = player.getServer().getAdvancements().get(id);
        if (holder != null) player.getAdvancements().award(holder, CRITERION);
    }
    private CollectionAdvancements() {}
}
