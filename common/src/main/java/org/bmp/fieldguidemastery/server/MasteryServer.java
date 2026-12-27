package org.bmp.fieldguidemastery.server;

import com.evandev.fieldguide.config.ServerConfig;
import com.evandev.fieldguide.server.progress.FieldGuideProgressManager;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.storage.LevelResource;
import org.bmp.fieldguidemastery.Platform;
import org.bmp.fieldguidemastery.compat.GuideCatalog;
import org.bmp.fieldguidemastery.config.MasteryConfig;
import org.bmp.fieldguidemastery.config.MasteryRules;
import org.bmp.fieldguidemastery.network.*;
import org.bmp.fieldguidemastery.progress.*;

import java.util.*;
import java.util.concurrent.atomic.AtomicBoolean;

public final class MasteryServer {
    private enum Bonus { ATTACK, DEFENCE, MINING }

    private static final AtomicBoolean REBUILD = new AtomicBoolean();
    private static final Set<UUID> JOINS = new HashSet<>();
    private static final Set<UUID> READY = new HashSet<>();
    private static final Map<UUID, Long> OPEN_REQUESTS = new HashMap<>();
    private static final Map<UUID, Long> SHARE_REQUESTS = new HashMap<>();
    private static final Map<UUID, Long> NOTE_REQUESTS = new HashMap<>();
    private static final Map<UUID, Map<String, EntryView>> UPDATES = new HashMap<>();
    private static final Set<UUID> COLLECTION_UPDATES = new HashSet<>();
    private static final Map<UUID, Map<String, List<Integer>>> COUNTS = new HashMap<>();
    private static final List<ResourceLocation> LEGACY_MODIFIERS = List.of("health", "speed", "attack_speed", "mining", "knockback", "luck")
            .stream().map(name -> ResourceLocation.fromNamespaceAndPath("fieldguidemastery", "medal_" + name)).toList();

    private static ProgressStore store;
    private static long tick;
    private static boolean enabled;
    private static Map<String, MasteryProfile> profiles = Map.of();
    private static Map<String, List<String>> groups = Map.of();
    private static List<CollectionMilestones.Milestone> goals = List.of();
    private static List<TrophyDefinition> catalog = List.of();
    private static List<MasteryCatalog.CategoryView> categories = List.of();
    private static Set<String> goalIds = Set.of();
    private static int levels;
    private static UUID restoringPlayer;

    public static void start(MinecraftServer server) {
        stop();
        store = new ProgressStore(server.getWorldPath(LevelResource.ROOT).resolve("fieldguidemastery"));
        reload();
    }

    public static void stop() {
        if (store != null) store.saveAll();
        store = null;
        enabled = false;
        tick = 0;
        restoringPlayer = null;
        JOINS.clear();
        READY.clear();
        OPEN_REQUESTS.clear();
        SHARE_REQUESTS.clear();
        NOTE_REQUESTS.clear();
        UPDATES.clear();
        COLLECTION_UPDATES.clear();
        COUNTS.clear();
        DiscoveryStats.clear();
        GuideCatalog.clear();
        MasteryAdvancements.clear();
        profiles = Map.of();
        groups = Map.of();
        goals = List.of();
        goalIds = Set.of();
        catalog = List.of();
        categories = List.of();
        levels = 0;
    }

    public static void reload() {
        REBUILD.set(true);
    }

    public static void join(ServerPlayer player) {
        JOINS.add(player.getUUID());
        var attributes = List.of(Attributes.MAX_HEALTH, Attributes.MOVEMENT_SPEED, Attributes.ATTACK_SPEED,
                Attributes.BLOCK_BREAK_SPEED, Attributes.KNOCKBACK_RESISTANCE, Attributes.LUCK);
        for (int i = 0; i < attributes.size(); i++) {
            var value = player.getAttribute(attributes.get(i));
            if (value != null) value.removeModifier(LEGACY_MODIFIERS.get(i));
        }
        if (player.getHealth() > player.getMaxHealth()) player.setHealth(player.getMaxHealth());
    }

    public static void leave(ServerPlayer player) {
        UUID id = player.getUUID();
        DiscoveryStats.leave(id);
        READY.remove(id);
        JOINS.remove(id);
        OPEN_REQUESTS.remove(id);
        SHARE_REQUESTS.remove(id);
        NOTE_REQUESTS.remove(id);
        UPDATES.remove(id);
        COLLECTION_UPDATES.remove(id);
        COUNTS.remove(id);
        if (store != null) store.unload(id);
    }

    public static void tick(MinecraftServer server) {
        if (store == null) return;
        tick++;
        if (REBUILD.getAndSet(false)) {
            // Complete real discoveries from this tick before replacing the catalog and its baseline.
            for (var player : server.getPlayerList().getPlayers()) {
                UUID id = player.getUUID();
                if (enabled && READY.contains(id) && DiscoveryStats.hasDiscovery(id) && store.writable(id)
                        && DiscoveryStats.sync(player, data(player), false)) store.changed(id);
            }
            rebuild(server);
        }

        for (var iterator = JOINS.iterator(); iterator.hasNext();) {
            var id = iterator.next();
            var player = server.getPlayerList().getPlayer(id);
            if (player == null) {
                iterator.remove();
                continue;
            }
            if (guide(player) == null) continue;
            if (!store.writable(id)) player.displayClientMessage(Component.translatable("mastery.save_unavailable"), false);
            MasteryAdvancements.restore(player, () -> {
                reconcile(player);
                if (enabled) {
                    refreshCollection(player, false);
                    MasteryAdvancements.kills(player, data(player).mobKills);
                    if (store.writable(id) && DiscoveryStats.sync(player, data(player), true)) store.changed(id);
                }
            });
            READY.add(id);
            sendCatalog(player);
            sendSnapshot(player);
            UPDATES.remove(id);
            COLLECTION_UPDATES.remove(id);
            iterator.remove();
        }
        for (UUID id : COLLECTION_UPDATES) {
            var player = server.getPlayerList().getPlayer(id);
            if (player != null) refreshCollection(player, true);
        }
        COLLECTION_UPDATES.clear();
        UPDATES.forEach((id, entries) -> {
            var player = server.getPlayerList().getPlayer(id);
            if (player != null) sendPages(player, false, List.copyOf(entries.values()));
        });
        UPDATES.clear();
        if (enabled) for (var player : server.getPlayerList().getPlayers()) {
            UUID id = player.getUUID();
            if (READY.contains(id) && DiscoveryStats.pending(player, tick) && store.writable(id)
                    && DiscoveryStats.sync(player, data(player), false)) store.changed(id);
        }
        if (tick % 200 == 0) store.saveAll();
    }

    private static void rebuild(MinecraftServer server) {
        GuideCatalog.rebuild();
        enabled = MasteryConfig.ENABLED.get();
        READY.clear();
        UPDATES.clear();
        COUNTS.clear();

        var rules = new MasteryRules();
        Map<String, MasteryProfile> resolved = new LinkedHashMap<>();
        Map<String, List<String>> membership = new LinkedHashMap<>();
        List<TrophyDefinition> entries = new ArrayList<>();
        if (enabled) {
            for (var def : GuideCatalog.all()) {
                var raw = com.evandev.fieldguide.entry.EntryResolver.getRawId(def.target());
                if (raw != null && MasteryConfig.EXCLUDED_MODS.get().contains(raw.getNamespace())) continue;
                var profile = rules.resolve(def);
                if (profile == null) continue;
                resolved.put(def.key(), profile);
                membership.put(def.key(), def.categories());
                entries.add(new TrophyDefinition(def.key(), def.target().toString(), def.nameKey(),
                        def.plant(), def.categories(), def.boss(), profile));
            }
        }
        profiles = Map.copyOf(resolved);
        if (enabled) DiscoveryStats.rebuild(server, profiles.keySet());
        else DiscoveryStats.clear();
        levels = profiles.values().stream().mapToInt(MasteryProfile::levels).max().orElse(0);
        groups = CollectionMilestones.group(membership);

        goals = CollectionMilestones.generate(groups, levels, id -> profiles.get(id).levels());
        goalIds = goals.stream().map(CollectionMilestones.Milestone::id).collect(java.util.stream.Collectors.toUnmodifiableSet());
        for (var goal : goals) entries.add(collectionDefinition(goal));
        catalog = List.copyOf(entries);

        Set<String> used = new HashSet<>();
        membership.values().forEach(used::addAll);
        var tabs = new ArrayList<>(GuideCatalog.categories().values().stream().filter(c -> used.contains(c.getId().toString()))
                .map(c -> new MasteryCatalog.CategoryView(c.getId().toString(), c.getTranslationKey(), c.getSortIndex(), c.getIcon().toString()))
                .toList());
        if (enabled) tabs.add(new MasteryCatalog.CategoryView(CollectionMilestones.CATEGORY, "mastery.category.medals", Integer.MAX_VALUE));
        categories = List.copyOf(tabs);

        MasteryAdvancements.rebuild(server, profiles, goals, enabled);
        for (var player : server.getPlayerList().getPlayers()) JOINS.add(player.getUUID());
    }

    private static PlayerProgress data(ServerPlayer player) {
        return store.get(player.getUUID());
    }

    private static com.evandev.fieldguide.server.progress.PlayerFieldGuideProgress guide(ServerPlayer player) {
        return FieldGuideProgressManager.getInstance().getProgress(player);
    }

    public static boolean canPractice(ServerPlayer player) {
        return enabled && store != null && !player.hasDisconnected() && !player.isSpectator()
                && (!player.isCreative() || MasteryConfig.ALLOW_CREATIVE.get())
                && (!(Platform.fake(player)) || MasteryConfig.ALLOW_FAKE_PLAYERS.get())
                && guide(player) != null;
    }

    public static void mobKilled(ServerPlayer player) {
        if (!store.writable(player.getUUID())) return;
        var data = data(player);
        if (data.mobKills == Long.MAX_VALUE) return;
        data.mobKills++;
        store.changed(player.getUUID());
        if (data.mobKills <= Integer.MAX_VALUE && AdvancementMilestones.KILLS.contains((int) data.mobKills)) {
            MasteryAdvancements.kills(player, data.mobKills);
        }
    }

    public static boolean restoringDiscovery(ServerPlayer player) {
        return player.getUUID().equals(restoringPlayer);
    }

    private static void reconcile(ServerPlayer player) {
        if (!store.writable(player.getUUID())) return;
        var guide = guide(player);
        var data = data(player);
        for (var saved : List.copyOf(data.entries.entrySet())) {
            var def = GuideCatalog.find(ResourceLocation.tryParse(saved.getKey()));
            if (def == null || def.key().equals(saved.getKey())) continue;
            data.entries.computeIfAbsent(def.key(), key -> new EntryProgress()).merge(saved.getValue());
            data.entries.remove(saved.getKey());
            store.changed(player.getUUID());
        }

        boolean migrationPending = false;
        if (data.migrateDiscovery) {
            for (var saved : data.entries.entrySet()) {
                if (!saved.getValue().discovered || CollectionMilestones.parse(saved.getKey()) != null) continue;
                var def = GuideCatalog.find(ResourceLocation.tryParse(saved.getKey()));
                if (def == null || !guide.canUnlock(def.id()) && !guide.isUnlocked(def.id())) {
                    migrationPending = true;
                    continue;
                }
                try {
                    restoringPlayer = player.getUUID();
                    guide.unlock(player, def.id(), null, false);
                    for (String variant : saved.getValue().variants) guide.unlock(player, def.id(), variant, false);
                } finally {
                    restoringPlayer = null;
                }
            }
        }
        if (data.migrateDiscovery != migrationPending) {
            data.migrateDiscovery = migrationPending;
            store.changed(player.getUUID());
        }
        if (!enabled) return;

        for (var def : GuideCatalog.all()) {
            var profile = profiles.get(def.key());
            if (profile == null || !guide.isUnlocked(def.id())) continue;
            var entry = resolveEntry(player, def, profile);
            MasteryAdvancements.update(player, view(def, profile, entry));
        }
    }

    private static EntryProgress resolveEntry(ServerPlayer player, GuideCatalog.Definition def, MasteryProfile profile) {
        var entry = data(player).entries.computeIfAbsent(def.key(), key -> new EntryProgress());
        if (!entry.discovered) {
            entry.discovered = true;
            store.changed(player.getUUID());
        }
        updateRank(player, profile, entry);
        return entry;
    }

    private static void updateRank(ServerPlayer player, MasteryProfile profile, EntryProgress entry) {
        long now = System.currentTimeMillis();
        boolean completed = entry.completeResearch(profile.research(), now);
        if (entry.awardTier(profile.tier(entry), now, player.serverLevel().getDayTime()) || completed) {
            store.changed(player.getUUID());
            COLLECTION_UPDATES.add(player.getUUID());
        }
    }

    public static void discovered(ServerPlayer player, ResourceLocation id) {
        if (!enabled || store == null || restoringDiscovery(player) || !READY.contains(player.getUUID())) return;
        DiscoveryStats.invalidate(player);
        var def = GuideCatalog.find(id);
        var profile = def == null ? null : profiles.get(def.key());
        var guide = guide(player);
        if (profile == null || guide == null || !guide.isUnlocked(def.id()) || !store.writable(player.getUUID())) return;

        var old = data(player).entries.get(def.key());
        if (old != null && old.discovered) return;
        var view = view(def, profile, resolveEntry(player, def, profile));
        MasteryAdvancements.update(player, view);
        queue(player, view);
    }

    public static void practice(ServerPlayer player, Object target) {
        if (!canPractice(player)) return;
        var definitions = GuideCatalog.forTarget(target);
        if (definitions.isEmpty() || !store.writable(player.getUUID())) return;
        var guide = guide(player);
        for (var def : definitions) {
            var profile = profiles.get(def.key());
            if (profile == null || !guide.isUnlocked(def.id())) continue;
            var entry = resolveEntry(player, def, profile);
            int previous = profile.tier(entry);
            boolean researched = entry.researched();
            if (entry.actions == Long.MAX_VALUE) continue;

            entry.recordAction();
            store.changed(player.getUUID());
            updateRank(player, profile, entry);
            var view = view(def, profile, entry);
            boolean newRank = view.tier() > previous;
            if (newRank || !researched && entry.researched()) {
                MasteryAdvancements.update(player, view);
                boolean firstBonus = (view.attackBonus() > 0 || view.defenceBonus() > 0 || view.harvestBonus() > 0)
                        && profile.bonus(profile.attack(), previous) == 0 && profile.bonus(profile.defence(), previous) == 0
                        && profile.bonus(profile.mining(), previous) == 0;
                celebrate(player, view, !researched, firstBonus);
            }
            queue(player, view);
        }
    }

    public static double bonus(ServerPlayer player, Entity target, boolean defence) {
        return targetBonus(player, target.getType(), defence ? Bonus.DEFENCE : Bonus.ATTACK);
    }

    public static double harvestBonus(ServerPlayer player, Block block) {
        return targetBonus(player, block, Bonus.MINING);
    }

    private static double targetBonus(ServerPlayer player, Object target, Bonus kind) {
        if (!enabled || store == null || !MasteryConfig.BONUSES.get() || player.isSpectator()
                || Platform.fake(player) && !MasteryConfig.ALLOW_FAKE_PLAYERS.get()) return 0;

        var definitions = GuideCatalog.forTarget(target);
        if (definitions.isEmpty()) return 0;
        var data = store.loaded(player.getUUID());
        if (data == null) return 0;
        double maximum = 0;
        for (var def : definitions) {
            var entry = data.entries.get(def.key());
            var profile = profiles.get(def.key());
            if (entry == null || profile == null || entry.earnedTier == 0) continue;
            int rank = Math.min(entry.earnedTier, profile.levels());
            double bonus = switch (kind) {
                case ATTACK -> profile.bonus(profile.attack(), rank);
                case DEFENCE -> profile.bonus(profile.defence(), rank);
                case MINING -> profile.bonus(profile.mining(), rank);
            };
            maximum = Math.max(maximum, bonus);
        }
        return maximum;
    }

    public static void action(ServerPlayer player, MasteryAction packet) {
        var id = ResourceLocation.tryParse(packet.entry());
        switch (packet.action()) {
            case OPEN -> open(player, id);
            case SHARE -> {
                if (id != null) share(player, id);
            }
        }
    }

    public static void open(ServerPlayer player, ResourceLocation id) {
        if (store == null || !READY.contains(player.getUUID()) || !allow(OPEN_REQUESTS, player, 10)) return;
        if (!enabled) {
            player.displayClientMessage(Component.translatable("mastery.disabled"), true);
            return;
        }
        var def = GuideCatalog.find(id);
        String selected = def == null || !profiles.containsKey(def.key()) ? "" : def.key();
        send(player, false, true, selected, List.of());
    }

    public static void share(ServerPlayer player, ResourceLocation id) {
        if (!enabled || store == null || !READY.contains(player.getUUID())) return;
        var trophy = shareableEntry(player, id);
        if (trophy == null || trophy.tier() == 0) return;
        if (!allow(SHARE_REQUESTS, player, 100)) {
            player.displayClientMessage(Component.translatable("mastery.social.cooldown"), true);
            return;
        }
        var card = Component.translatable("mastery.social.share", player.getDisplayName(), trophy.displayName(), TrophyTier.label(trophy.tier()))
                .withStyle(style -> style.withColor(0x899579).withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT,
                        Component.translatable("mastery.social.card", trophy.actions(), TrophyTier.label(trophy.tier())))));
        player.serverLevel().getServer().getPlayerList().broadcastSystemMessage(card, false);
    }

    private static EntryView shareableEntry(ServerPlayer player, ResourceLocation id) {
        var data = data(player);
        var goal = CollectionMilestones.parse(id.toString());
        if (goal != null) {
            var entry = data.entries.get(goal.id());
            if (entry == null || !entry.researched()) return null;
            var counts = COUNTS.getOrDefault(player.getUUID(), Map.of());
            return collectionView(goal, entry, count(counts, goal));
        }
        var def = GuideCatalog.find(id);
        if (def == null) return null;
        var profile = profiles.get(def.key());
        var entry = data.entries.get(def.key());
        return profile == null || entry == null ? null : view(def, profile, entry);
    }

    private static boolean allow(Map<UUID, Long> requests, ServerPlayer player, int delay) {
        UUID id = player.getUUID();
        if (tick - requests.getOrDefault(id, -1000L) < delay) return false;
        requests.put(id, tick);
        return true;
    }

    public static void medalNotes(ServerPlayer player, MedalNotes packet) {
        if (!enabled || store == null || !READY.contains(player.getUUID()) || !allow(NOTE_REQUESTS, player, 2)
                || CollectionMilestones.parse(packet.entry()) == null || packet.text().length() > 1024) return;

        var data = data(player);
        var earned = data.entries.get(packet.entry());
        if (!goalIds.contains(packet.entry()) && (earned == null || !earned.researched())) return;
        if (!packet.save()) {
            Platform.send(player, new MedalNotes(packet.entry(), data.medalNotes.getOrDefault(packet.entry(), ""), false));
            return;
        }
        if (!store.writable(player.getUUID()) || ServerConfig.getLocal().disableEditingDescriptions) return;
        var old = data.medalNotes.getOrDefault(packet.entry(), "");
        if (old.equals(packet.text())) return;
        if (packet.text().isEmpty()) data.medalNotes.remove(packet.entry());
        else data.medalNotes.put(packet.entry(), packet.text());
        store.changed(player.getUUID());
    }

    private static void celebrate(ServerPlayer player, EntryView entry, boolean first, boolean bonus) {
        if (Platform.supports(player, TrophyEarnedPacket.TYPE)) {
            Platform.send(player, new TrophyEarnedPacket(entry, first, bonus));
        }
    }

    private static EntryView view(GuideCatalog.Definition def, MasteryProfile profile, EntryProgress entry) {
        int rank = profile.tier(entry);
        return new EntryView(def.key(), def.target().toString(), def.nameKey(), def.plant(), entry.actions, entry.researchedAt,
                rank, profile.research(), profile.next(rank), profile.bonus(profile.attack(), rank), profile.bonus(profile.defence(), rank),
                true, def.boss(), def.plant() ? "harvest" : "kill", profile.bonus(profile.mining(), rank), entry.lastTrophyAt, entry.lastTrophyGameTime);
    }

    private static Map<String, List<Integer>> counts(PlayerProgress data) {
        return CollectionMilestones.countByScope(groups, levels, id -> {
            var entry = data.entries.get(id);
            return entry == null ? 0 : profiles.get(id).tier(entry);
        });
    }

    private static List<CollectionMilestones.Milestone> retainedGoals(PlayerProgress data) {
        List<CollectionMilestones.Milestone> retained = new ArrayList<>();
        data.entries.forEach((id, entry) -> {
            if (!entry.researched() || goalIds.contains(id)) return;
            var goal = CollectionMilestones.parse(id);
            if (goal != null && goal.tier() <= 4097) retained.add(goal);
        });
        return retained;
    }

    private static TrophyDefinition collectionDefinition(CollectionMilestones.Milestone goal) {
        var category = goal.category().isEmpty() ? null : GuideCatalog.categories().get(ResourceLocation.parse(goal.category()));
        String name = category != null ? category.getTranslationKey() : goal.category().isEmpty() ? "mastery.medal.global" : "mastery.medal.unavailable";
        return new TrophyDefinition(goal.id(), "fieldguide:textures/gui/icons/book.png", name, true,
                goal.category().isEmpty() ? List.of(CollectionMilestones.CATEGORY) : List.of(CollectionMilestones.CATEGORY, goal.category()), false, null);
    }

    private static EntryView collectionView(CollectionMilestones.Milestone goal, EntryProgress entry, int current) {
        boolean earned = entry != null && entry.researched();
        var def = collectionDefinition(goal);
        return new EntryView(goal.id(), def.target(), def.nameKey(), true, earned ? Math.max(current, entry.actions) : current,
                earned ? entry.researchedAt : 0, earned ? goal.tier() : 0, goal.count(), goal.count(), 0, 0, true, false, "collection", 0,
                earned ? entry.lastTrophyAt : 0, earned ? entry.lastTrophyGameTime : 0);
    }

    private static int count(Map<String, List<Integer>> counts, CollectionMilestones.Milestone goal) {
        var scope = counts.get(goal.category());
        return scope == null || goal.tier() >= scope.size() ? 0 : scope.get(goal.tier());
    }

    private static void refreshCollection(ServerPlayer player, boolean announce) {
        if (!store.writable(player.getUUID())) return;
        var data = data(player);
        var counts = counts(data);
        var previous = COUNTS.put(player.getUUID(), counts);
        if (counts.equals(previous)) return;
        for (var goal : goals) {
            int current = count(counts, goal);
            if (previous != null && current == count(previous, goal)) continue;
            var entry = data.entries.get(goal.id());
            boolean earned = entry != null && entry.researched();
            if (current >= goal.count() && !earned) {
                entry = new EntryProgress();
                entry.discovered = true;
                entry.actions = current;
                entry.researchedAt = Math.max(1, System.currentTimeMillis());
                entry.awardTier(goal.tier(), entry.researchedAt, player.serverLevel().getDayTime());
                data.entries.put(goal.id(), entry);
                store.changed(player.getUUID());
                var view = collectionView(goal, entry, current);
                MasteryAdvancements.update(player, view);
                if (announce) celebrate(player, view, true, false);
            } else if (earned && previous == null) {
                MasteryAdvancements.update(player, collectionView(goal, entry, current));
            }
            if (announce) queue(player, collectionView(goal, entry, current));
        }
        if (previous == null) {
            for (var goal : retainedGoals(data)) {
                MasteryAdvancements.update(player, collectionView(goal, data.entries.get(goal.id()), count(counts, goal)));
            }
        }
    }

    private static void queue(ServerPlayer player, EntryView entry) {
        if (READY.contains(player.getUUID())) {
            UPDATES.computeIfAbsent(player.getUUID(), id -> new LinkedHashMap<>()).put(entry.id(), entry);
        }
    }

    private static void sendSnapshot(ServerPlayer player) {
        List<EntryView> entries = new ArrayList<>();
        if (enabled) {
            var data = data(player);
            data.entries.forEach((id, entry) -> {
                var profile = profiles.get(id);
                if (profile != null) entries.add(view(GuideCatalog.find(ResourceLocation.parse(id)), profile, entry));
            });
            var counts = COUNTS.getOrDefault(player.getUUID(), Map.of());
            for (var goal : goals) entries.add(collectionView(goal, data.entries.get(goal.id()), count(counts, goal)));
            for (var goal : retainedGoals(data)) entries.add(collectionView(goal, data.entries.get(goal.id()), count(counts, goal)));
        }
        sendPages(player, true, entries);
    }

    private static void sendCatalog(ServerPlayer player) {
        if (!Platform.supports(player, MasteryCatalog.TYPE)) return;
        List<TrophyDefinition> entries = new ArrayList<>(catalog);
        if (enabled) for (var goal : retainedGoals(data(player))) entries.add(collectionDefinition(goal));
        int pages = Math.max(1, (Math.max(entries.size(), categories.size()) + 63) / 64);
        for (int page = 0; page < pages; page++) {
            Platform.send(player, new MasteryCatalog(page == 0, page == pages - 1, enabled, levels,
                    page(categories, page), page(entries, page)));
        }
    }

    private static <T> List<T> page(List<T> values, int page) {
        int start = Math.min(page * 64, values.size());
        return values.subList(start, Math.min(start + 64, values.size()));
    }

    private static void sendPages(ServerPlayer player, boolean reset, List<EntryView> entries) {
        for (int i = 0; i < Math.max(1, (entries.size() + 63) / 64); i++) {
            send(player, reset && i == 0, false, "", page(entries, i));
        }
    }

    private static void send(ServerPlayer player, boolean reset, boolean open, String selected, List<EntryView> entries) {
        if (Platform.supports(player, MasterySnapshot.TYPE)) {
            Platform.send(player, new MasterySnapshot(player.getUUID(), reset, open, selected, entries));
        }
    }

    private MasteryServer() {}
}
