package org.bmp.fieldguidemastery.server;

import com.evandev.fieldguide.entry.EntryResolver;
import com.evandev.fieldguide.server.progress.FieldGuideProgressManager;
import com.evandev.fieldguide.server.progress.PlayerFieldGuideProgress;
import com.evandev.fieldguide.server.ServerFieldGuideManager;
import com.mojang.logging.LogUtils;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.*;
import net.neoforged.neoforge.network.PacketDistributor;
import org.bmp.fieldguidemastery.compat.GuideCatalog;
import org.bmp.fieldguidemastery.config.MasteryConfig;
import org.bmp.fieldguidemastery.network.*;
import org.bmp.fieldguidemastery.progress.*;
import java.util.*;

public final class MasteryServer {
    private record Research(ResourceLocation entry, long endTick, int duration) {}
    private static ProgressStore store;
    private static final Map<UUID, Research> RESEARCH = new HashMap<>();
    private static final Map<UUID, Long> REQUESTS = new HashMap<>(), SHARES = new HashMap<>();
    private static final Set<UUID> PENDING_JOINS = new HashSet<>();
    private static final Set<String> DYING = new HashSet<>();
    private static ResourceLocation permittedUnlock;
    private static UUID permittedPlayer;
    private static volatile boolean rebuild;
    private static long tick;
    private static int[] thresholds = {10, 25, 50, 100, 250, 500};
    private static List<CollectionMilestones.Milestone> collectionMedals = List.of();
    private static Map<ResourceLocation, CollectionMilestones.Milestone> collectionGoals = Map.of();
    private static Map<String, List<String>> collectionCatalog = Map.of();
    private static final Map<UUID, Map<String, List<Integer>>> COLLECTION_COUNTS = new HashMap<>();

    public static void start(MinecraftServer server) {
        stop();
        store = new ProgressStore(server.getWorldPath(LevelResource.ROOT).resolve("fieldguidemastery"));
        CoinServer.start(server);
        TrickServer.start(server);
        rebuild = true;
    }
    public static void stop() {
        CoinServer.stop();
        TrickServer.stop();
        if (store != null) store.saveAll();
        store = null; RESEARCH.clear(); REQUESTS.clear(); SHARES.clear(); PENDING_JOINS.clear();
        BuildServer.clear();
        DYING.clear(); GuideCatalog.clear(); permittedUnlock = null; permittedPlayer = null; tick = 0;
        collectionMedals = List.of(); collectionGoals = Map.of(); collectionCatalog = Map.of(); COLLECTION_COUNTS.clear();
    }
    public static void reload() { rebuild = true; }
    public static void join(ServerPlayer player) { PENDING_JOINS.add(player.getUUID()); }
    public static void leave(ServerPlayer player) {
        CoinServer.leave(player);
        TrickServer.leave(player);
        UUID id = player.getUUID(); RESEARCH.remove(id); REQUESTS.remove(id); SHARES.remove(id);
        COLLECTION_COUNTS.remove(id);
        PENDING_JOINS.remove(id); if (store != null) store.unload(id);
        BuildServer.leave(player);
    }
    public static void tick(MinecraftServer server) {
        if (store == null) return;
        tick++;
        CoinServer.tick();
        TrickServer.tick();
        DYING.clear(); // Cancelled death attempts must not accumulate between ticks.
        if (rebuild) {
            GuideCatalog.rebuild();
            try { thresholds = EntryProgress.validateThresholds(MasteryConfig.THRESHOLDS.get()); }
            catch (IllegalArgumentException e) { LogUtils.getLogger().error("Invalid trophy thresholds; using previous valid values", e); }
            Map<String, List<String>> memberships = new LinkedHashMap<>();
            for (var def : GuideCatalog.all()) memberships.put(def.id().toString(), def.categories());
            collectionCatalog = CollectionMilestones.group(memberships);
            collectionMedals = CollectionMilestones.generate(collectionCatalog, thresholds.length + 1);
            Map<ResourceLocation, CollectionMilestones.Milestone> goals = new LinkedHashMap<>();
            for (var goal : collectionMedals) goals.put(ResourceLocation.parse(goal.id()), goal);
            collectionGoals = Map.copyOf(goals); COLLECTION_COUNTS.clear();
            rebuild = false;
            for (ServerPlayer p : server.getPlayerList().getPlayers()) { refreshCollection(p, false); sync(p, p, false, ""); BuildServer.refresh(p); }
        }
        for (UUID id : Set.copyOf(PENDING_JOINS)) {
            ServerPlayer p = server.getPlayerList().getPlayer(id);
            if (p != null && FieldGuideProgressManager.getInstance().getProgress(p) != null) {
                importExisting(p); COLLECTION_COUNTS.remove(id); refreshCollection(p, false); sync(p, p, false, ""); BuildServer.refresh(p); PENDING_JOINS.remove(id);
            }
        }
        for (var e : Map.copyOf(RESEARCH).entrySet()) {
            ServerPlayer p = server.getPlayerList().getPlayer(e.getKey());
            if (p == null || !p.isAlive()) { RESEARCH.remove(e.getKey()); continue; }
            if (tick >= e.getValue().endTick()) finish(p, e.getValue().entry());
            else if (tick % 20 == 0) syncOne(p, e.getValue().entry());
        }
        if (tick % 200 == 0) store.saveAll();
        BuildServer.tick(server);
    }
    private static PlayerProgress data(ServerPlayer player) { return store.get(player.getUUID()); }
    static PlayerProgress buildData(ServerPlayer player) { return store == null ? null : data(player); }
    static boolean buildWritable(ServerPlayer player) { return store != null && store.writable(player.getUUID()); }
    static boolean saveBuild(ServerPlayer player) { store.changed(player.getUUID()); return store.save(player.getUUID()); }
    static int levels() { return thresholds.length + 1; }
    public static EntryProgress progress(ServerPlayer player, ResourceLocation id) {
        return store == null ? null : data(player).entries.get(id.toString());
    }
    public static EntryView earnedMedal(ServerPlayer player, ResourceLocation id) {
        if(id==null) return null;
        EntryProgress p=progress(player,id);
        EntryView medal = p == null || !p.researched() ? null : view(player, id, p);
        return medal == null || medal.tier() == 0 ? null : medal;
    }
    private static Map<String, List<Integer>> collectionCounts(ServerPlayer player) {
        return CollectionMilestones.countByScope(collectionCatalog, data(player).entries, thresholds, id -> {
            var def = GuideCatalog.find(ResourceLocation.parse(id));
            return def != null && def.boss();
        });
    }
    private static TrophyDefinition collectionDefinition(CollectionMilestones.Milestone goal) {
        var category = goal.category().isEmpty() ? null : ServerFieldGuideManager.getInstance().getCategories().get(ResourceLocation.parse(goal.category()));
        return new TrophyDefinition(goal.id(), category == null ? "fieldguidemastery:collection_cup" : category.getIcon().toString(),
                category == null ? "mastery.medal.name" : category.getTranslationKey(), true,
                goal.category().isEmpty() ? List.of(CollectionMilestones.CATEGORY) : List.of(CollectionMilestones.CATEGORY, goal.category()));
    }
    private static EntryView collectionView(ServerPlayer player, CollectionMilestones.Milestone goal, Map<String, List<Integer>> counts) {
        EntryProgress earned = data(player).entries.get(goal.id());
        boolean unlocked = earned != null && earned.researched();
        int current = counts.get(goal.category()).get(goal.tier());
        long count = unlocked ? Math.max(current, earned.actions) : current;
        var def = collectionDefinition(goal);
        return new EntryView(goal.id(), def.target(), def.nameKey(), true, count,
                unlocked ? earned.researchedAt : 0, unlocked ? goal.tier() : 0, goal.count(), goal.count(), 0, 0, true);
    }
    private static void refreshCollection(ServerPlayer player, boolean announce) {
        if (!store.writable(player.getUUID())) return;
        var counts = collectionCounts(player);
        if (counts.equals(COLLECTION_COUNTS.get(player.getUUID()))) return;
        COLLECTION_COUNTS.put(player.getUUID(), counts);
        List<EntryView> views = new ArrayList<>();
        for (var goal : collectionMedals) {
            var earned = data(player).entries.get(goal.id());
            int current = counts.get(goal.category()).get(goal.tier());
            if (current >= goal.count() && (earned == null || !earned.researched())) {
                earned = new EntryProgress(); earned.discovered = true; earned.researchedAt = Math.max(1, System.currentTimeMillis()); earned.actions = current;
                data(player).entries.put(goal.id(), earned); store.changed(player.getUUID());
                if (announce && player.connection.hasChannel(TrophyEarnedPacket.TYPE))
                    PacketDistributor.sendToPlayer(player, new TrophyEarnedPacket(collectionView(player, goal, counts), true));
            }
            views.add(collectionView(player, goal, counts));
        }
        for (int i = 0; i < views.size(); i += 64) send(player, player, false, false, "", List.copyOf(views.subList(i, Math.min(i + 64, views.size()))));
    }
    private static void importExisting(ServerPlayer player) {
        PlayerProgress data = data(player);
        if (!store.writable(player.getUUID())) return;
        var guide = FieldGuideProgressManager.getInstance().getProgress(player);
        for (var def : GuideCatalog.all()) if ((!data.imported || def.boss()) && guide.isUnlocked(def.id())) {
            EntryProgress entry = data.entries.computeIfAbsent(def.id().toString(), k -> new EntryProgress());
            entry.discovered = true;
            if (!entry.researched()) entry.researchedAt = Math.max(1, System.currentTimeMillis());
            if (def.boss()) entry.actions = Math.max(1, entry.actions);
        }
        data.imported = true; store.changed(player.getUUID());
    }
    public static boolean blockUnlock(ServerPlayer player, ResourceLocation id) {
        if (store == null || MasteryConfig.MODE.get() != MasteryConfig.Mode.RESEARCH) return false;
        var def = GuideCatalog.find(id);
        if (def == null || def.boss()) return false;
        if (player.getUUID().equals(permittedPlayer) && def.id().equals(permittedUnlock)) return false;
        var p = progress(player, def.id());
        return p == null || !p.researched();
    }
    public static void classicUnlock(ServerPlayer player, ResourceLocation id) {
        if (store == null || MasteryConfig.MODE.get() != MasteryConfig.Mode.CLASSIC) return;
        var def = GuideCatalog.find(id);
        if (def == null || def.boss() || !store.writable(player.getUUID())) return;
        EntryProgress entry = data(player).entries.computeIfAbsent(def.id().toString(), k -> new EntryProgress());
        if (entry.researched()) return;
        entry.discovered = true; entry.researchedAt = Math.max(1, System.currentTimeMillis());
        changed(player, def.id());
        celebrate(player, def.id(), entry, true);
    }
    /** Invoked only after the original scan verifier succeeds. */
    public static boolean scan(ServerPlayer player, ResourceLocation id, String variant,
                               BlockPos position, int entityId) {
        if (store == null || MasteryConfig.MODE.get() != MasteryConfig.Mode.RESEARCH) return false;
        var def = GuideCatalog.find(id);
        if (def == null || def.boss()) return false;
        if (!store.writable(player.getUUID())) return true;
        EntryProgress old = progress(player, def.id());
        if (old != null && old.researched()) return false; // preserve native variant unlocks
        // The prototype requires an active spyglass and verifies the actual server-side target.
        if (!player.isUsingItem() || !(player.getUseItem().is(Items.SPYGLASS)
                || player.getUseItem().is(com.evandev.fieldguide.ModTags.Items.SPYGLASSES))) return true;
        double distance = com.evandev.fieldguide.config.ServerConfig.getLocal().spyglassScanDistance;
        if (!Double.isFinite(distance) || distance <= 0) return true;
        distance = Math.min(distance, 256);
        if (entityId != 0) {
            Entity entity = player.serverLevel().getEntity(entityId);
            if (!(entity instanceof LivingEntity) || !entity.isAlive() || !GuideCatalog.matches(def, entity.getType())
                    || player.distanceToSqr(entity) > distance * distance || !player.hasLineOfSight(entity)) return true;
            Vec3 eye = player.getEyePosition(), end = eye.add(player.getLookAngle().scale(distance));
            if (entity.getBoundingBox().inflate(0.5).clip(eye, end).isEmpty()) return true;
        } else {
            if (position == null || !player.serverLevel().hasChunkAt(position)
                    || !GuideCatalog.matches(def, player.serverLevel().getBlockState(position).getBlock())
                    || player.distanceToSqr(Vec3.atCenterOf(position)) > distance * distance) return true;
            BlockHitResult hit = player.serverLevel().clip(new ClipContext(player.getEyePosition(),
                    Vec3.atCenterOf(position), ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, player));
            if (hit.getType() == HitResult.Type.BLOCK && !hit.getBlockPos().equals(position)) return true;
        }
        EntryProgress entry = data(player).entries.computeIfAbsent(def.id().toString(), k -> new EntryProgress());
        boolean fresh = !entry.discovered;
        entry.discovered = true;
        if (variant != null && !variant.isBlank()) entry.variants.add(variant);
        changed(player, def.id());
        if (fresh) player.displayClientMessage(Component.translatable("mastery.discovered",
                Component.translatable(def.nameKey())), true);
        return true;
    }
    public static void practice(ServerPlayer player, Object target) {
        if (store == null || player.isCreative() || player.isSpectator() || !store.writable(player.getUUID())) return;
        ResourceLocation targetId = EntryResolver.getEntryId(target);
        for (ResourceLocation id : GuideCatalog.forTarget(targetId)) {
            var def = GuideCatalog.find(id);
            EntryProgress entry = progress(player, id);
            if (def.boss()) {
                entry = data(player).entries.computeIfAbsent(id.toString(), k -> new EntryProgress());
                int oldTier = BossRules.tier(entry, thresholds.length + 1);
                entry.discovered = true;
                entry.recordAction();
                boolean firstResearch = !entry.researched();
                var guide = FieldGuideProgressManager.getInstance().getProgress(player);
                if (firstResearch && guide != null) {
                    if (!guide.isUnlocked(id) && guide.canUnlock(id)) guide.unlock(player, id, null, true);
                    if (guide.isUnlocked(id)) entry.researchedAt = Math.max(1, System.currentTimeMillis());
                }
                changed(player, id);
                if (firstResearch && entry.researched()) notify(player, id, Component.translatable("mastery.boss.researched",
                        Component.translatable(def.nameKey())), 0, false);
                int newTier = BossRules.tier(entry, thresholds.length + 1);
                if (newTier > oldTier) {
                    celebrate(player, id, entry, oldTier == 0);
                    notify(player, id, Component.translatable("mastery.level_up", Component.translatable(def.nameKey()),
                            TrophyTier.label(newTier)), newTier, false);
                }
                continue;
            }
            if (entry == null || !entry.discovered) continue;
            int oldTier = entry.tier(thresholds);
            boolean wasReady = entry.ready(MasteryConfig.PRACTICE.get());
            entry.recordAction();
            changed(player, id);
            if (!wasReady && entry.ready(MasteryConfig.PRACTICE.get())) {
                notify(player, id, Component.translatable(GuideCatalog.find(id).plant() ? "mastery.ready.plant" : "mastery.ready.mob",
                        Component.translatable(GuideCatalog.find(id).nameKey()), MasteryConfig.PRACTICE.get()), 1, true);
            }
            if (entry.tier(thresholds) > oldTier) {
                celebrate(player, id, entry, false);
                notify(player, id, Component.translatable("mastery.level_up",
                        Component.translatable(GuideCatalog.find(id).nameKey()), TrophyTier.label(entry.tier(thresholds))), entry.tier(thresholds), false);
            }
        }
    }
    public static void pendingDeath(LivingEntity entity) {
        if (store != null) DYING.add(entity.level().dimension().location() + "/" + entity.getUUID());
    }
    public static void confirmDeath(LivingEntity entity) {
        if (store == null || !DYING.remove(entity.level().dimension().location() + "/" + entity.getUUID())) return;
        if (entity.getKillCredit() instanceof ServerPlayer player) practice(player, entity.getType());
    }
    public static double bonus(ServerPlayer player, Entity target, boolean defence) {
        if (store == null) return 0;
        double maximum = 0;
        for (ResourceLocation id : GuideCatalog.forTarget(EntryResolver.getEntryId(target.getType()))) {
            EntryProgress entry = progress(player, id);
            if (entry != null) maximum = Math.max(maximum, EntryProgress.bonus(tier(GuideCatalog.find(id), entry),
                    thresholds.length + 1, defence ? MasteryConfig.DEFENCE_CAP.get() : MasteryConfig.DAMAGE_CAP.get()));
        }
        return maximum;
    }
    public static void action(ServerPlayer player, MasteryAction packet) {
        if (store == null) return;
        if (packet.action() != MasteryAction.Action.CANCEL) {
            if (tick - REQUESTS.getOrDefault(player.getUUID(), -100L) < 4) return;
            REQUESTS.put(player.getUUID(), tick);
        }
        ResourceLocation id = packet.entry().isBlank() ? null : ResourceLocation.tryParse(packet.entry());
        switch (packet.action()) {
            case OPEN -> sync(player, player, true, id == null ? "" : id.toString());
            case RESEARCH -> { if (id != null) begin(player, id); }
            case CANCEL -> { RESEARCH.remove(player.getUUID()); sync(player, player, false, ""); }
            case SHARE, TELL, BOAST, COMPARE -> { if (id != null) publish(player, id, packet.action()); }
            case PRIVACY -> {
                data(player).publicProfile = !data(player).publicProfile; store.changed(player.getUUID());
                player.displayClientMessage(Component.translatable(data(player).publicProfile
                        ? "mastery.public_on" : "mastery.public_off"), false);
            }
        }
    }
    public static void begin(ServerPlayer player, ResourceLocation id) {
        if (store == null || MasteryConfig.MODE.get() != MasteryConfig.Mode.RESEARCH) return;
        var def = GuideCatalog.find(id);
        if (def == null || def.boss() || !player.isAlive() || RESEARCH.containsKey(player.getUUID())
                || !store.writable(player.getUUID())) return;
        EntryProgress entry = progress(player, def.id());
        PlayerFieldGuideProgress guide = FieldGuideProgressManager.getInstance().getProgress(player);
        if (entry == null || !entry.ready(MasteryConfig.PRACTICE.get()) || guide == null || !guide.canUnlock(def.id())) {
            player.displayClientMessage(Component.translatable("mastery.not_ready"), true); return;
        }
        int duration = MasteryConfig.RESEARCH_SECONDS.get() * 20;
        RESEARCH.put(player.getUUID(), new Research(def.id(), tick + duration, duration));
        syncOne(player, def.id());
    }
    private static void finish(ServerPlayer player, ResourceLocation id) {
        RESEARCH.remove(player.getUUID());
        EntryProgress entry = progress(player, id);
        var guide = FieldGuideProgressManager.getInstance().getProgress(player);
        if (entry == null || !entry.ready(MasteryConfig.PRACTICE.get()) || guide == null || !guide.canUnlock(id)) {
            syncOne(player, id); return;
        }
        permittedPlayer = player.getUUID(); permittedUnlock = id;
        try {
            guide.unlock(player, id, null, true);
            for (String variant : entry.variants) guide.unlock(player, id, variant, false);
        } finally { permittedPlayer = null; permittedUnlock = null; }
        if (!guide.isUnlocked(id)) return;
        entry.researchedAt = Math.max(1, System.currentTimeMillis());
        changed(player, id); store.save(player.getUUID());
        celebrate(player, id, entry, true);
        notify(player, id, Component.translatable("mastery.completed",
                Component.translatable(GuideCatalog.find(id).nameKey())), entry.tier(thresholds), false);
    }
    private static void celebrate(ServerPlayer player, ResourceLocation id, EntryProgress entry, boolean first) {
        if (player.connection.hasChannel(TrophyEarnedPacket.TYPE))
            PacketDistributor.sendToPlayer(player, new TrophyEarnedPacket(view(player, id, entry), first));
    }
    private static void notify(ServerPlayer player, ResourceLocation id, MutableComponent body, int tier, boolean research) {
        int color = TrophyTier.color(tier);
        MutableComponent message = Component.literal("◆ ").append(body).append(" ")
                .append(Component.translatable(research ? "mastery.open_research" : "mastery.social.view_link")
                        .withStyle(s -> s.withUnderlined(true)
                                .withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, "/mastery view " + player.getUUID() + " " + id))
                                .withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT,
                                        Component.translatable(research ? "mastery.hint.tab" : "mastery.view_trophy")))));
        player.displayClientMessage(message.withStyle(s -> s.withColor(color)), false);
    }
    public static void share(ServerPlayer player, ResourceLocation id) {
        publish(player, id, MasteryAction.Action.SHARE);
    }
    public static void publish(ServerPlayer player, ResourceLocation id, MasteryAction.Action action) {
        if (store == null) return;
        var def = GuideCatalog.find(id);
        var goal = collectionGoals.get(id);
        if (def == null && goal == null) return;
        ResourceLocation canonical = goal == null ? def.id() : id;
        EntryProgress entry = progress(player, canonical);
        if (entry == null || !entry.researched()) return;
        EntryView trophy = view(player, canonical, entry);
        if (trophy == null || trophy.tier() == 0) return;
        if (action == MasteryAction.Action.COMPARE && !data(player).publicProfile) {
            player.displayClientMessage(Component.translatable("mastery.social.compare_private"), false); return;
        }
        if (tick - SHARES.getOrDefault(player.getUUID(), -1000L) < 100) {
            player.displayClientMessage(Component.translatable("mastery.social.cooldown"), true); return;
        }
        SHARES.put(player.getUUID(), tick);
        int color = trophy.color();
        if (action == MasteryAction.Action.SHARE) {
            TrophyChatPacket packet = new TrophyChatPacket(UUID.randomUUID(), player.getUUID(),
                    player.getGameProfile().getName(), trophy);
            for (ServerPlayer receiver : player.getServer().getPlayerList().getPlayers()) {
                if (receiver.connection.hasChannel(TrophyChatPacket.TYPE)) PacketDistributor.sendToPlayer(receiver, packet);
            }
            return;
        }
        String key = switch (action) {
            case TELL -> "mastery.social.tell";
            case BOAST -> "mastery.social.boast";
            case COMPARE -> "mastery.social.challenge";
            default -> throw new IllegalArgumentException("Not a social action: " + action);
        };
        var message = Component.literal("◆ ").append(Component.translatable(key, player.getDisplayName(), trophy.displayName(), TrophyTier.label(trophy.tier())));
        if (action != MasteryAction.Action.COMPARE) {
            message.append(action == MasteryAction.Action.TELL ? " · " : "\n").append(Component.translatable(goal != null ? "mastery.medal.collected" : def.plant() ? "mastery.total.plant" : "mastery.total.mob", trophy.actions()));
            if (action == MasteryAction.Action.TELL && !trophy.plant()) {
                message.append("\n").append(Component.translatable("mastery.social.bonuses",
                        String.format(Locale.ROOT, "%.1f", trophy.attackBonus() * 100),
                        String.format(Locale.ROOT, "%.1f", trophy.defenceBonus() * 100)));
            }
        }
        boolean compare = action == MasteryAction.Action.COMPARE;
        message.append(compare ? "\n" : " · ").append(Component.translatable(compare ? "mastery.social.compare_link" : "mastery.social.view_link")
                .withStyle(s -> s.withUnderlined(true)
                        .withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND,
                                "/mastery " + (compare ? "compare " : "view ") + player.getUUID() + " " + canonical))
                        .withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT,
                                Component.translatable(compare ? "mastery.social.compare_hint" : "mastery.view_hint")))));
        player.getServer().getPlayerList().broadcastSystemMessage(message.withStyle(s -> s.withColor(color)), false);
    }
    public static void compare(ServerPlayer viewer, UUID owner, ResourceLocation entryId) {
        if (store == null) return;
        ServerPlayer player = viewer.getServer().getPlayerList().getPlayer(owner);
        if (player == null || (!owner.equals(viewer.getUUID()) && !data(player).publicProfile)) {
            viewer.displayClientMessage(Component.translatable("mastery.private"), false); return;
        }
        if (owner.equals(viewer.getUUID())) {
            viewer.displayClientMessage(Component.translatable("mastery.social.compare_self"), false); return;
        }
        var def = GuideCatalog.find(entryId);
        var goal = collectionGoals.get(entryId);
        if (def == null && goal == null) return;
        ResourceLocation canonical = goal == null ? def.id() : entryId;
        EntryProgress other = progress(player, canonical), own = progress(viewer, canonical);
        if (other == null || !other.researched() || view(player, canonical, other).tier() == 0) return;
        if (viewer.connection.hasChannel(TrophyComparePacket.TYPE)) PacketDistributor.sendToPlayer(viewer,
                new TrophyComparePacket(owner, player.getGameProfile().getName(), view(player, canonical, other),
                        own == null ? null : view(viewer, canonical, own)));
    }
    public static void view(ServerPlayer viewer, UUID owner, ResourceLocation entryId) {
        if (store == null) return;
        ServerPlayer player = viewer.getServer().getPlayerList().getPlayer(owner);
        if (player == null || (!owner.equals(viewer.getUUID()) && !data(player).publicProfile)) {
            viewer.displayClientMessage(Component.translatable("mastery.private"), false); return;
        }
        sync(viewer, player, true, entryId == null ? "" : entryId.toString());
    }
    private static EntryView view(ServerPlayer player, ResourceLocation id, EntryProgress p) {
        var goal = collectionGoals.get(id);
        if (goal != null) return collectionView(player, goal, collectionCounts(player));
        var def = GuideCatalog.find(id);
        if (def == null) return null;
        int tier = tier(def, p);
        long next = def.boss() ? tier >= thresholds.length + 1 ? 0 : BossRules.required(tier + 1)
                : tier == 0 ? MasteryConfig.PRACTICE.get() : tier <= thresholds.length ? thresholds[tier - 1] : 0;
        return new EntryView(id.toString(), def.target().toString(), def.nameKey(), def.plant(), p.actions,
                p.researchedAt, tier, def.boss() ? 1 : MasteryConfig.PRACTICE.get(), next,
                def.plant() ? 0 : EntryProgress.bonus(tier, thresholds.length + 1, MasteryConfig.DAMAGE_CAP.get()),
                def.plant() ? 0 : EntryProgress.bonus(tier, thresholds.length + 1, MasteryConfig.DEFENCE_CAP.get()), p.discovered || p.researched(), def.boss());
    }
    private static int tier(GuideCatalog.Definition def, EntryProgress p) {
        return def != null && def.boss() ? BossRules.tier(p, thresholds.length + 1) : p.tier(thresholds);
    }
    private static void changed(ServerPlayer player, ResourceLocation id) {
        store.changed(player.getUUID()); syncOne(player, id); refreshCollection(player, true);
        BuildServer.refresh(player);
    }
    private static void syncOne(ServerPlayer player, ResourceLocation id) {
        EntryProgress p = progress(player, id);
        EntryView view = p == null ? null : view(player, id, p);
        send(player, player, false, false, "", view == null ? List.of() : List.of(view));
    }
    public static void sync(ServerPlayer receiver, ServerPlayer owner, boolean open, String selected) {
        if (store == null) return;
        sendCatalog(receiver);
        List<EntryView> views = new ArrayList<>();
        for (var e : data(owner).entries.entrySet()) {
            ResourceLocation id = ResourceLocation.tryParse(e.getKey());
            if (id == null || collectionGoals.containsKey(id) || (!owner.equals(receiver) && !e.getValue().researched())) continue;
            EntryView view = view(owner, id, e.getValue());
            if (view != null) views.add(view);
        }
        var counts = collectionCounts(owner);
        for (var goal : collectionMedals) views.add(collectionView(owner, goal, counts));
        views.sort(Comparator.comparing(EntryView::id));
        for (int i = 0; i < Math.max(1, views.size()); i += 64) {
            boolean last = i + 64 >= views.size();
            send(receiver, owner, i == 0, open && last, selected,
                    List.copyOf(views.subList(i, Math.min(i + 64, views.size()))));
        }
    }
    private static void sendCatalog(ServerPlayer receiver) {
        if (!receiver.connection.hasChannel(MasteryCatalog.TYPE)) return;
        List<TrophyDefinition> entries = new ArrayList<>(GuideCatalog.all().stream().sorted(Comparator.comparing(d -> d.id().toString()))
                .map(d -> new TrophyDefinition(d.id().toString(), d.target().toString(), d.nameKey(), d.plant(), d.categories(), d.boss())).toList());
        for (var goal : collectionMedals) entries.add(collectionDefinition(goal));
        Set<String> used = new HashSet<>(); entries.forEach(d -> used.addAll(d.categories()));
        var categories = new ArrayList<>(ServerFieldGuideManager.getInstance().getCategories().values().stream()
                .filter(c -> used.contains(c.getId().toString()))
                .map(c -> new MasteryCatalog.CategoryView(c.getId().toString(), c.getTranslationKey(), c.getSortIndex(), c.getIcon().toString())).toList());
        if (!collectionMedals.isEmpty()) categories.add(new MasteryCatalog.CategoryView(CollectionMilestones.CATEGORY, "mastery.category.medals", Integer.MAX_VALUE,
                "fieldguidemastery:textures/gui/icons/trophy.png"));
        TrophyRules rules = new TrophyRules(MasteryConfig.PRACTICE.get(), Arrays.stream(thresholds).boxed().toList(),
                MasteryConfig.DAMAGE_CAP.get(), MasteryConfig.DEFENCE_CAP.get());
        for (int i = 0; i < Math.max(1, entries.size()); i += 64) PacketDistributor.sendToPlayer(receiver,
                new MasteryCatalog(i == 0, i + 64 >= entries.size(), rules, i == 0 ? categories : List.of(),
                        entries.subList(i, Math.min(i + 64, entries.size()))));
    }
    private static void send(ServerPlayer receiver, ServerPlayer owner, boolean reset, boolean open,
                             String selected, List<EntryView> views) {
        // Fake players and connections that have not completed negotiation have no client UI.
        if (!receiver.connection.hasChannel(MasterySnapshot.TYPE)) return;
        Research research = owner.equals(receiver) ? RESEARCH.get(owner.getUUID()) : null;
        PacketDistributor.sendToPlayer(receiver, new MasterySnapshot(owner.getUUID(), owner.getGameProfile().getName(),
                reset, open, selected, research == null ? "" : research.entry().toString(),
                research == null ? 0 : (int) Math.max(0, research.endTick() - tick),
                research == null ? 0 : research.duration(), views));
    }
    private MasteryServer() {}
}
