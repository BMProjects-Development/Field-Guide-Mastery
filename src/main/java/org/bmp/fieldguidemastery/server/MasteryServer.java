package org.bmp.fieldguidemastery.server;

import com.evandev.fieldguide.entry.EntryResolver;
import com.evandev.fieldguide.server.ServerFieldGuideManager;
import com.evandev.fieldguide.server.progress.FieldGuideProgressManager;
import com.mojang.logging.LogUtils;
import net.minecraft.network.chat.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.storage.LevelResource;
import net.neoforged.neoforge.network.PacketDistributor;
import org.bmp.fieldguidemastery.compat.GuideCatalog;
import org.bmp.fieldguidemastery.config.MasteryConfig;
import org.bmp.fieldguidemastery.network.*;
import org.bmp.fieldguidemastery.progress.*;
import java.util.*;

public final class MasteryServer {
    private static ProgressStore store;
    private static long tick;
    private static volatile boolean rebuild;
    private static int[] thresholds = {10, 25, 50, 100, 250, 500};
    private static final Map<UUID, ResearchHold> RESEARCH = new HashMap<>();
    private static final Map<UUID, Long> REQUESTS = new HashMap<>(), SHARES = new HashMap<>();
    private static final Set<UUID> JOINS = new HashSet<>();
    private static List<CollectionMilestones.Milestone> goals = List.of();
    private static Map<String, List<String>> groups = Map.of();
    private static final Map<UUID, Map<String, List<Integer>>> COUNTS = new HashMap<>();
    private static Map<String, String> interactions = Map.of();
    private static UUID restoringPlayer;
    public static boolean restoringDiscovery(ServerPlayer player) { return player.getUUID().equals(restoringPlayer); }

    public static void start(MinecraftServer server) {
        stop();
        store = new ProgressStore(server.getWorldPath(LevelResource.ROOT).resolve("fieldguidemastery"));
        try { thresholds = EntryProgress.validateThresholds(MasteryConfig.THRESHOLDS.get()); }
        catch (IllegalArgumentException e) { LogUtils.getLogger().error("Invalid initial trophy thresholds", e); }
        rebuild = true;
    }
    public static void stop() {
        if (store != null) store.saveAll();
        store = null; RESEARCH.clear(); REQUESTS.clear(); SHARES.clear(); JOINS.clear(); COUNTS.clear();
        GuideCatalog.clear(); MasteryAdvancements.clear(); groups = Map.of(); goals = List.of(); interactions = Map.of(); restoringPlayer = null; tick = 0;
    }
    public static void reload() { rebuild = true; }
    public static void join(ServerPlayer player) {
        JOINS.add(player.getUUID());
        // Remove only modifiers owned by the retired equipment system.
        var attributes = List.of(Attributes.MAX_HEALTH, Attributes.MOVEMENT_SPEED, Attributes.ATTACK_SPEED,
                Attributes.BLOCK_BREAK_SPEED, Attributes.KNOCKBACK_RESISTANCE, Attributes.LUCK);
        String[] names = {"health", "speed", "attack_speed", "mining", "knockback", "luck"};
        for (int i = 0; i < names.length; i++) {
            var value = player.getAttribute(attributes.get(i));
            if (value != null) value.removeModifier(ResourceLocation.parse("fieldguidemastery:medal_" + names[i]));
        }
        if (player.getHealth() > player.getMaxHealth()) player.setHealth(player.getMaxHealth());
        player.refreshDisplayName(); player.refreshTabListName();
    }
    public static void leave(ServerPlayer player) {
        UUID id = player.getUUID(); RESEARCH.remove(id); REQUESTS.remove(id); SHARES.remove(id); JOINS.remove(id); COUNTS.remove(id);
        if (store != null) store.unload(id);
    }
    public static void cancel(ServerPlayer player) { if (RESEARCH.remove(player.getUUID()) != null) syncResearch(player); }
    public static void tick(MinecraftServer server) {
        if (store == null) return;
        tick++;
        if (rebuild) {
            GuideCatalog.rebuild();
            // Freeze already earned ranks under the preceding valid rules before applying a config change.
            for (ServerPlayer p : server.getPlayerList().getPlayers()) preserveRanks(p);
            try { thresholds = EntryProgress.validateThresholds(MasteryConfig.THRESHOLDS.get()); }
            catch (IllegalArgumentException e) { LogUtils.getLogger().error("Invalid trophy thresholds; retaining previous rules", e); }
            Map<String, String> overrides = new HashMap<>();
            for (String rule : MasteryConfig.ACTION_OVERRIDES.get()) {
                String[] parts = rule.split("=", 2); overrides.put(parts[0], parts[1]);
            }
            interactions = Map.copyOf(overrides);
            Map<String, List<String>> membership = new LinkedHashMap<>();
            for (var def : GuideCatalog.all()) membership.put(def.id().toString(), def.categories());
            groups = CollectionMilestones.group(membership);
            goals = CollectionMilestones.generate(groups, thresholds.length + 1); COUNTS.clear();
            MasteryAdvancements.rebuild(server, thresholds.length + 1, goals);
            RESEARCH.clear(); rebuild = false;
            for (ServerPlayer p : server.getPlayerList().getPlayers()) JOINS.add(p.getUUID());
        }
        for (var iterator = JOINS.iterator(); iterator.hasNext();) {
            var p = server.getPlayerList().getPlayer(iterator.next());
            if (p != null && FieldGuideProgressManager.getInstance().getProgress(p) != null) {
                if (!store.writable(p.getUUID())) p.displayClientMessage(Component.translatable("mastery.save_unavailable"), false);
                reconcile(p); refreshCollection(p, false); restoreAdvancements(p); sync(p, p, false, ""); iterator.remove();
            }
        }
        for (var iterator = RESEARCH.entrySet().iterator(); iterator.hasNext();) {
            var e = iterator.next(); var p = server.getPlayerList().getPlayer(e.getKey());
            if (p == null || !p.isAlive() || p.isSpectator() || !e.getValue().valid(tick, p.level().dimension().location().toString())) {
                iterator.remove(); if (p != null) syncResearch(p);
            }
        }
        if (tick % 200 == 0) store.saveAll();
    }
    private static PlayerProgress data(ServerPlayer p) { return store.get(p.getUUID()); }
    /** Called once per committed mob death, independently of species practice or discovery. */
    public static void mobKilled(ServerPlayer player) {
        if (store == null || player.isCreative() || player.isSpectator() || !store.writable(player.getUUID())) return;
        var data = data(player);
        if (data.mobKills < Long.MAX_VALUE) data.mobKills++;
        store.changed(player.getUUID()); MasteryAdvancements.kills(player, data.mobKills);
    }
    private static void restoreAdvancements(ServerPlayer player) {
        if (!store.writable(player.getUUID())) return;
        for (var saved : data(player).entries.entrySet()) {
            var id = ResourceLocation.tryParse(saved.getKey());
            var entry = id == null ? null : view(player, id, saved.getValue());
            if (entry != null) MasteryAdvancements.update(player, entry);
        }
        MasteryAdvancements.kills(player, data(player).mobKills);
    }
    public static EntryProgress progress(ServerPlayer p, ResourceLocation id) {
        if (store == null || id == null) return null;
        var def = GuideCatalog.find(id);
        return data(p).entries.get((def == null ? id : def.id()).toString());
    }
    private static void preserveRanks(ServerPlayer player) {
        if (!store.writable(player.getUUID())) return;
        for (var def : GuideCatalog.all()) {
            var entry = progress(player, def.id());
            if (entry != null && entry.researched()) entry.earnedTier = tier(def, entry);
        }
        store.changed(player.getUUID());
    }
    private static void reconcile(ServerPlayer player) {
        if (!store.writable(player.getUUID())) return;
        var guide = FieldGuideProgressManager.getInstance().getProgress(player);
        var data = data(player);
        boolean migrationPending = false;
        for (var e : List.copyOf(data.entries.entrySet())) {
            var def = GuideCatalog.find(ResourceLocation.tryParse(e.getKey()));
            if (def != null && !def.id().toString().equals(e.getKey())) {
                data.entries.computeIfAbsent(def.id().toString(), key -> new EntryProgress()).merge(e.getValue());
                data.entries.remove(e.getKey()); store.changed(player.getUUID());
            }
        }
        for (var def : GuideCatalog.all()) {
            var old = progress(player, def.id());
            // Prototype scans used to suppress native unlocks. Restore those validated discoveries once.
            if (data.migrateDiscovery && old != null && old.discovered && !guide.isUnlocked(def.id())) {
                if (guide.canUnlock(def.id())) {
                    try {
                        restoringPlayer = player.getUUID();
                        guide.unlock(player, def.id(), null, false);
                        for (String variant : old.variants) guide.unlock(player, def.id(), variant, false);
                    } finally { restoringPlayer = null; }
                } else migrationPending = true;
            }
            if (guide.isUnlocked(def.id())) discovered(player, def.id());
        }
        if (data.migrateDiscovery) for (var e : data.entries.entrySet()) {
            if (e.getValue().discovered && CollectionMilestones.parse(e.getKey()) == null
                    && GuideCatalog.find(ResourceLocation.tryParse(e.getKey())) == null) migrationPending = true;
        }
        data.migrateDiscovery = migrationPending; data.imported = true; preserveRanks(player);
    }
    public static void discovered(ServerPlayer player, ResourceLocation id) {
        if (store == null || rebuild || !store.writable(player.getUUID())) return;
        var def = GuideCatalog.find(id);
        var guide = FieldGuideProgressManager.getInstance().getProgress(player);
        if (def == null || guide == null || !guide.isUnlocked(def.id())) return;
        var entry = data(player).entries.computeIfAbsent(def.id().toString(), key -> new EntryProgress());
        if (!entry.discovered) { entry.discovered = true; changed(player, def.id()); }
    }
    public static String interaction(GuideCatalog.Definition def) {
        String override = interactions.get(def.id().toString());
        if (override != null) return override;
        if (def.plant()) return "harvest";
        Object core = EntryResolver.resolveRegistryObject(def.target());
        return def.boss() || core instanceof EntityType<?> type && type.getCategory() == MobCategory.MONSTER ? "kill" : "care";
    }
    public static void practice(ServerPlayer player, Object target, String action) {
        if (store == null || rebuild || player.isCreative() || player.isSpectator() || !store.writable(player.getUUID())) return;
        var guide = FieldGuideProgressManager.getInstance().getProgress(player);
        if (guide == null) return;
        for (var id : GuideCatalog.forTarget(EntryResolver.getEntryId(target))) {
            var def = GuideCatalog.find(id);
            String expected = interaction(def);
            if (!expected.equals(action) && !(expected.equals("care") && Set.of("breed", "tame", "shear", "milk", "trade", "repair").contains(action))) continue;
            if (!guide.isUnlocked(id)) continue;
            discovered(player, id);
            var entry = progress(player, id);
            if (entry == null) continue;
            int previous = tier(def, entry);
            entry.recordAction(); entry.earnedTier = tier(def, entry);
            changed(player, id);
            if (entry.earnedTier > previous) celebrate(player, view(player, id, entry), previous == 0, previous);
        }
    }
    public static double bonus(ServerPlayer player, Entity target, boolean defence) {
        return targetBonus(player, target.getType(), defence ? "defence" : "attack");
    }
    public static double harvestBonus(ServerPlayer player, Block block) { return targetBonus(player, block, "harvest"); }
    private static double targetBonus(ServerPlayer player, Object target, String kind) {
        if (store == null || !MasteryConfig.BONUSES.get()) return 0;
        double maximum = 0;
        for (var id : GuideCatalog.forTarget(EntryResolver.getEntryId(target))) {
            var entry = progress(player, id); var def = GuideCatalog.find(id);
            if (entry != null && def.plant() == kind.equals("harvest")) maximum = Math.max(maximum,
                    EntryProgress.bonus(tier(def, entry), thresholds.length + 1,
                            kind.equals("harvest") ? MasteryConfig.HARVEST_CAP.get() : kind.equals("defence") ? MasteryConfig.DEFENCE_CAP.get() : MasteryConfig.DAMAGE_CAP.get()));
        }
        return maximum;
    }
    public static void action(ServerPlayer player, MasteryAction packet) {
        if (store == null) return;
        UUID uuid = player.getUUID();
        ResourceLocation id = ResourceLocation.tryParse(packet.entry());
        if (packet.action() == MasteryAction.Action.CANCEL) { cancel(player); return; }
        if (packet.action() == MasteryAction.Action.KEEP_ALIVE) {
            var hold = RESEARCH.get(uuid);
            if (hold != null && hold.entry().equals(packet.entry())) hold.touch(tick);
            return;
        }
        if (packet.action() == MasteryAction.Action.COMPLETE) { if (id != null) finish(player, id); return; }
        if (tick - REQUESTS.getOrDefault(uuid, -100L) < 4) return;
        REQUESTS.put(uuid, tick);
        switch (packet.action()) {
            case OPEN -> { reconcile(player); sync(player, player, true, id == null ? "" : id.toString()); }
            case RESEARCH -> { if (id != null) begin(player, id); }
            case SHARE -> { if (id != null) share(player, id); }
            default -> {}
        }
    }
    public static void begin(ServerPlayer player, ResourceLocation id) {
        if (store == null || !store.writable(player.getUUID()) || !player.isAlive() || player.isSpectator() || RESEARCH.containsKey(player.getUUID())) return;
        var def = GuideCatalog.find(id); var entry = def == null ? null : progress(player, def.id());
        var guide = FieldGuideProgressManager.getInstance().getProgress(player);
        if (entry == null || guide == null || !guide.isUnlocked(def.id()) || !entry.ready(def.boss() ? 1 : MasteryConfig.PRACTICE.get())) return;
        RESEARCH.put(player.getUUID(), new ResearchHold(def.id().toString(), tick, MasteryConfig.RESEARCH_SECONDS.get() * 20,
                player.level().dimension().location().toString()));
        syncResearch(player);
    }
    private static void finish(ServerPlayer player, ResourceLocation id) {
        var hold = RESEARCH.get(player.getUUID());
        if (hold == null || !hold.entry().equals(id.toString()) || !hold.complete(tick, player.level().dimension().location().toString())
                || !player.isAlive() || !store.writable(player.getUUID())) return;
        RESEARCH.remove(player.getUUID());
        var def = GuideCatalog.find(id); var entry = def == null ? null : progress(player, def.id());
        var guide = FieldGuideProgressManager.getInstance().getProgress(player);
        if (entry == null || guide == null || !guide.isUnlocked(id) || !entry.ready(def.boss() ? 1 : MasteryConfig.PRACTICE.get())) { syncResearch(player); return; }
        entry.researchedAt = Math.max(1, System.currentTimeMillis()); entry.earnedTier = tier(def, entry);
        changed(player, id); store.save(player.getUUID()); celebrate(player, view(player, id, entry), true);
    }
    private static void celebrate(ServerPlayer player, EntryView entry, boolean first) {
        celebrate(player, entry, first, 0);
    }
    private static void celebrate(ServerPlayer player, EntryView entry, boolean first, int previousTier) {
        boolean bonus = previousTier <= 1 && (entry.attackBonus() > 0 || entry.defenceBonus() > 0 || entry.harvestBonus() > 0);
        if (player.connection.hasChannel(TrophyEarnedPacket.TYPE)) PacketDistributor.sendToPlayer(player, new TrophyEarnedPacket(entry, first, bonus));
    }
    public static void share(ServerPlayer player, ResourceLocation id) {
        if (store == null) return;
        var entry = progress(player, id); var trophy = entry == null ? null : view(player, id, entry);
        if (trophy == null || trophy.tier() == 0) return;
        if (tick - SHARES.getOrDefault(player.getUUID(), -1000L) < 100) {
            player.displayClientMessage(Component.translatable("mastery.social.cooldown"), true); return;
        }
        SHARES.put(player.getUUID(), tick);
        var card = Component.translatable("mastery.social.share", player.getDisplayName(), trophy.displayName(), TrophyTier.label(trophy.tier()))
                .withStyle(s -> s.withColor(0x899579).withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT,
                        Component.translatable("mastery.social.card", trophy.actions(), TrophyTier.label(trophy.tier())))));
        player.getServer().getPlayerList().broadcastSystemMessage(card, false);
    }
    private static int tier(GuideCatalog.Definition def, EntryProgress entry) {
        return def.boss() ? BossRules.tier(entry, thresholds.length + 1) : entry.tier(thresholds);
    }
    private static TrophyRules rules() {
        return new TrophyRules(MasteryConfig.PRACTICE.get(), Arrays.stream(thresholds).boxed().toList(), MasteryConfig.DAMAGE_CAP.get(),
                MasteryConfig.DEFENCE_CAP.get(), MasteryConfig.HARVEST_CAP.get(), MasteryConfig.RESEARCH_SECONDS.get(), MasteryConfig.BONUSES.get());
    }
    private static EntryView view(ServerPlayer player, ResourceLocation id, EntryProgress entry) {
        var goal = CollectionMilestones.parse(id.toString());
        if (goal != null) return collectionView(player, goal, counts(player));
        var def = GuideCatalog.find(id);
        if (def == null) return null;
        int rank = tier(def, entry); var rules = rules();
        int required = def.boss() ? 1 : rules.practice();
        long next = def.boss() ? rank >= rules.levels() ? 0 : BossRules.required(rank + 1)
                : rank == 0 ? required : rank <= thresholds.length ? thresholds[rank - 1] : 0;
        return new EntryView(id.toString(), def.target().toString(), def.nameKey(), def.plant(), entry.actions, entry.researchedAt,
                rank, required, next, rules.bonus(rank, def.plant(), false), rules.bonus(rank, def.plant(), true),
                true, def.boss(), interaction(def), def.plant() ? rules.harvestBonus(rank) : 0);
    }
    private static Map<String, List<Integer>> counts(ServerPlayer player) {
        return CollectionMilestones.countByScope(groups, data(player).entries, thresholds, id -> {
            var def = GuideCatalog.find(ResourceLocation.parse(id)); return def != null && def.boss();
        });
    }
    private static List<CollectionMilestones.Milestone> playerGoals(ServerPlayer player) {
        Map<String, CollectionMilestones.Milestone> all = new LinkedHashMap<>();
        for (var goal : goals) all.put(goal.id(), goal);
        // Pack changes must not erase an already earned collection achievement.
        data(player).entries.forEach((id, entry) -> {
            var goal = CollectionMilestones.parse(id); if (goal != null && entry.researched()) all.putIfAbsent(id, goal);
        });
        return List.copyOf(all.values());
    }
    private static TrophyDefinition collectionDefinition(CollectionMilestones.Milestone goal) {
        var category = goal.category().isEmpty() ? null : ServerFieldGuideManager.getInstance().getCategories().get(ResourceLocation.parse(goal.category()));
        String name = category != null ? category.getTranslationKey() : goal.category().isEmpty() ? "mastery.medal.global" : "mastery.medal.unavailable";
        return new TrophyDefinition(goal.id(), "fieldguide:textures/gui/icons/book.png", name,
                true, goal.category().isEmpty() ? List.of(CollectionMilestones.CATEGORY) : List.of(CollectionMilestones.CATEGORY, goal.category()));
    }
    private static EntryView collectionView(ServerPlayer player, CollectionMilestones.Milestone goal, Map<String, List<Integer>> counts) {
        var entry = data(player).entries.get(goal.id());
        boolean earned = entry != null && entry.researched();
        var scope = counts.get(goal.category()); int current = scope == null || goal.tier() >= scope.size() ? 0 : scope.get(goal.tier());
        var def = collectionDefinition(goal);
        return new EntryView(goal.id(), def.target(), def.nameKey(), true, earned ? Math.max(current, entry.actions) : current,
                earned ? entry.researchedAt : 0, earned ? goal.tier() : 0, goal.count(), goal.count(), 0, 0, true, false, "collection", 0);
    }
    private static void refreshCollection(ServerPlayer player, boolean announce) {
        if (!store.writable(player.getUUID())) return;
        var counts = counts(player);
        if (counts.equals(COUNTS.get(player.getUUID()))) return;
        COUNTS.put(player.getUUID(), counts);
        List<EntryView> changed = new ArrayList<>();
        for (var goal : goals) {
            int current = counts.get(goal.category()).get(goal.tier()); var entry = data(player).entries.get(goal.id());
            if (current >= goal.count() && (entry == null || !entry.researched())) {
                entry = new EntryProgress(); entry.discovered = true; entry.researchedAt = Math.max(1, System.currentTimeMillis()); entry.actions = current;
                entry.earnedTier = goal.tier(); data(player).entries.put(goal.id(), entry); store.changed(player.getUUID());
                if (announce) celebrate(player, collectionView(player, goal, counts), true);
            }
            if (entry != null && entry.researched()) MasteryAdvancements.update(player, collectionView(player, goal, counts));
            changed.add(collectionView(player, goal, counts));
        }
        sendPages(player, false, false, "", changed);
    }
    private static void changed(ServerPlayer player, ResourceLocation id) {
        store.changed(player.getUUID());
        var entry = progress(player, id); var view = entry == null ? null : view(player, id, entry);
        if (view != null) MasteryAdvancements.update(player, view);
        send(player, false, false, "", view == null ? List.of() : List.of(view)); refreshCollection(player, true);
    }
    private static void syncResearch(ServerPlayer player) { send(player, false, false, "", List.of()); }
    public static void sync(ServerPlayer receiver, ServerPlayer owner, boolean open, String selected) {
        if (store == null || !receiver.equals(owner)) return;
        sendCatalog(receiver);
        List<EntryView> entries = new ArrayList<>();
        for (var e : data(owner).entries.entrySet()) {
            var id = ResourceLocation.tryParse(e.getKey());
            if (id == null || CollectionMilestones.parse(e.getKey()) != null) continue;
            var view = view(owner, id, e.getValue()); if (view != null) entries.add(view);
        }
        var counts = counts(owner);
        for (var goal : playerGoals(owner)) entries.add(collectionView(owner, goal, counts));
        sendPages(receiver, true, open, selected, entries);
    }
    private static void sendCatalog(ServerPlayer player) {
        if (!player.connection.hasChannel(MasteryCatalog.TYPE)) return;
        var entries = new ArrayList<>(GuideCatalog.all().stream().map(d -> new TrophyDefinition(d.id().toString(), d.target().toString(),
                d.nameKey(), d.plant(), d.categories(), d.boss())).toList());
        for (var goal : playerGoals(player)) entries.add(collectionDefinition(goal));
        Set<String> used = new HashSet<>(); entries.forEach(d -> used.addAll(d.categories()));
        var categories = new ArrayList<>(ServerFieldGuideManager.getInstance().getCategories().values().stream().filter(c -> used.contains(c.getId().toString()))
                .map(c -> new MasteryCatalog.CategoryView(c.getId().toString(), c.getTranslationKey(), c.getSortIndex(), c.getIcon().toString())).toList());
        categories.add(new MasteryCatalog.CategoryView(CollectionMilestones.CATEGORY, "mastery.category.medals", Integer.MAX_VALUE));
        var rules = rules();
        for (int i = 0; i < Math.max(1, entries.size()); i += 64) PacketDistributor.sendToPlayer(player,
                new MasteryCatalog(i == 0, i + 64 >= entries.size(), rules, i == 0 ? categories : List.of(), entries.subList(i, Math.min(i + 64, entries.size()))));
    }
    private static void sendPages(ServerPlayer player, boolean reset, boolean open, String selected, List<EntryView> entries) {
        for (int i = 0; i < Math.max(1, entries.size()); i += 64)
            send(player, reset && i == 0, open && i + 64 >= entries.size(), selected, entries.subList(i, Math.min(i + 64, entries.size())));
    }
    private static void send(ServerPlayer player, boolean reset, boolean open, String selected, List<EntryView> entries) {
        if (!player.connection.hasChannel(MasterySnapshot.TYPE)) return;
        var hold = RESEARCH.get(player.getUUID());
        PacketDistributor.sendToPlayer(player, new MasterySnapshot(player.getUUID(), player.getGameProfile().getName(), reset, open, selected,
                hold == null ? "" : hold.entry(), hold == null ? 0 : hold.remaining(tick), hold == null ? 0 : hold.duration(), entries));
    }
    private MasteryServer() {}
}
