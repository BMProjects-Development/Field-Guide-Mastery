package org.bmp.fieldguidemastery.client;

import com.evandev.fieldguide.client.ClientFieldGuideManager;
import com.evandev.fieldguide.config.ServerConfig;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.PacketDistributor;
import org.bmp.fieldguidemastery.network.*;
import org.bmp.fieldguidemastery.progress.TrophyRules;
import java.util.*;

public final class MasteryClient {
    private static final Map<String, EntryView> OWN = new LinkedHashMap<>();
    private static final Map<String, TrophyDefinition> CATALOG = new LinkedHashMap<>(), PENDING = new LinkedHashMap<>();
    private static final Map<String, MasteryCatalog.CategoryView> CATEGORIES = new LinkedHashMap<>(), PENDING_CATEGORIES = new LinkedHashMap<>();
    private static final Map<ResourceLocation, Double> HARVEST_BONUSES = new HashMap<>();
    private static TrophyRules rules;
    private static long revision, updated;
    private static String active = "";
    private static int remaining, duration;
    public static long revision() { return revision; }
    public static TrophyRules rules() { return rules; }
    public static Collection<TrophyDefinition> catalog() { return CATALOG.values(); }
    public static void acceptCatalog(MasteryCatalog packet) {
        if (packet.reset()) { PENDING.clear(); PENDING_CATEGORIES.clear(); }
        packet.entries().forEach(e -> PENDING.put(e.id(), e)); packet.categories().forEach(c -> PENDING_CATEGORIES.put(c.id(), c));
        if (packet.complete()) {
            CATALOG.clear(); CATALOG.putAll(PENDING); CATEGORIES.clear(); CATEGORIES.putAll(PENDING_CATEGORIES); rules = packet.rules(); HARVEST_BONUSES.clear(); revision++;
        }
    }
    public static List<MasteryCatalog.CategoryView> categories() {
        return CATEGORIES.values().stream().filter(c -> !ServerConfig.get().hideTabsUntilUnlocked || c.id().equals(org.bmp.fieldguidemastery.progress.CollectionMilestones.CATEGORY)
                || OWN.values().stream().anyMatch(v -> v.discovered() && inCategory(v.id(), c.id())))
                .sorted(Comparator.comparingInt(MasteryCatalog.CategoryView::order).thenComparing(MasteryCatalog.CategoryView::id)).toList();
    }
    public static boolean inCategory(String id, String category) {
        var def = CATALOG.get(id); return category.isEmpty() || def != null && def.categories().contains(category);
    }
    public static EntryView entry(UUID owner, String id) {
        var v = OWN.get(id); var def = CATALOG.get(id);
        return v != null ? v : def == null || rules == null ? null : def.undiscovered(rules.practice());
    }
    public static Map<String, EntryView> entries(UUID owner) { return Collections.unmodifiableMap(OWN); }
    public static List<EntryView> collection(UUID owner) { return CATALOG.keySet().stream().map(id -> entry(owner, id)).filter(Objects::nonNull).toList(); }
    public static EntryView entry(Object entry) {
        ResourceLocation id = ClientFieldGuideManager.getEntryId(entry); return id == null ? null : OWN.get(id.toString());
    }
    public static void accept(MasterySnapshot packet) {
        var mc = Minecraft.getInstance(); if (mc.player == null || !mc.player.getUUID().equals(packet.owner())) return;
        if (packet.reset()) OWN.clear();
        if (packet.reset() || !packet.entries().isEmpty()) HARVEST_BONUSES.clear();
        for (var v : packet.entries()) {
            var previous = OWN.put(v.id(), v);
            if (!packet.reset() && previous != null && previous.researchedAt() == 0 && previous.actions() < previous.required()
                    && v.researchedAt() == 0 && v.actions() >= v.required() && v.milestone() == null) MasteryNotifications.ready(v);
        }
        active = packet.activeResearch(); remaining = packet.remainingTicks(); duration = packet.totalTicks(); updated = Util.getMillis(); revision++;
        if (packet.open()) {
            var parent = mc.screen instanceof MasteryScreen page ? page.parent() : mc.screen;
            mc.setScreen(new MasteryScreen(packet.owner(), packet.ownerName(), packet.selected(), parent));
        }
    }
    public static String activeResearch() { return active; }
    public static float researchProgress() {
        return duration == 0 ? 0 : (float) Math.clamp(1 - (remaining - (Util.getMillis() - updated) / 50d) / duration, 0, 1);
    }
    public static void request(MasteryAction.Action action, String id) { PacketDistributor.sendToServer(new MasteryAction(action, id)); }
    public static double harvestBonus(Object block) {
        var id = com.evandev.fieldguide.entry.EntryResolver.getEntryId(block);
        return HARVEST_BONUSES.computeIfAbsent(id, key -> {
            double maximum = 0;
            for (var entry : ClientFieldGuideManager.getInstance().getEntriesForTarget(block)) {
                var v = OWN.get(ClientFieldGuideManager.getEntryId(entry).toString());
                if (v != null) maximum = Math.max(maximum, v.harvestBonus());
            }
            return maximum;
        });
    }
    public static void clear() {
        OWN.clear(); CATALOG.clear(); PENDING.clear(); CATEGORIES.clear(); PENDING_CATEGORIES.clear(); HARVEST_BONUSES.clear();
        MasteryNotifications.clear(); active = ""; remaining = duration = 0; rules = null; revision++;
    }
    private MasteryClient() {}
}
