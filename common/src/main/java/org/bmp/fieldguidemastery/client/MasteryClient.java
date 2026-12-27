package org.bmp.fieldguidemastery.client;

import com.evandev.fieldguide.client.ClientFieldGuideManager;
import com.evandev.fieldguide.client.FieldGuideClient;
import com.evandev.fieldguide.config.ServerConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import org.bmp.fieldguidemastery.network.*;
import org.bmp.fieldguidemastery.progress.MasteryProfile;
import java.util.*;

public final class MasteryClient {
    private static final Map<String, EntryView> OWN = new LinkedHashMap<>();
    private static final Map<String, TrophyDefinition> CATALOG = new LinkedHashMap<>(), PENDING = new LinkedHashMap<>();
    private static final Map<String, MasteryCatalog.CategoryView> CATEGORIES = new LinkedHashMap<>(), PENDING_CATEGORIES = new LinkedHashMap<>();
    private static final Map<ResourceLocation, Double> HARVEST_BONUSES = new HashMap<>();
    private static final Map<String, StatisticsPacket.Row> STATS = new LinkedHashMap<>();
    static Collection<StatisticsPacket.Row> statistics() { return STATS.values(); }
    public static void acceptStats(StatisticsPacket packet) {
        if (packet.reset()) STATS.clear();
        packet.rows().forEach(row -> STATS.put(row.scope(), row));
        revision++;
    }
    private static boolean enabled;
    private static int collectionLevels;
    private static long revision;
    public static long revision() { return revision; }
    public static boolean enabled() { return enabled; }
    public static int collectionLevels() { return collectionLevels; }
    public static MasteryProfile profile(String id) {
        var definition = CATALOG.get(id);
        return definition == null ? null : definition.profile();
    }
    public static void acceptCatalog(MasteryCatalog packet) {
        if (packet.reset()) { PENDING.clear(); PENDING_CATEGORIES.clear(); }
        packet.entries().forEach(e -> PENDING.put(e.id(), e)); packet.categories().forEach(c -> PENDING_CATEGORIES.put(c.id(), c));
        if (packet.complete()) {
            CATALOG.clear(); CATALOG.putAll(PENDING);
            CATEGORIES.clear(); CATEGORIES.putAll(PENDING_CATEGORIES);
            PENDING.clear(); PENDING_CATEGORIES.clear();
            enabled = packet.enabled(); collectionLevels = packet.collectionLevels();
            HARVEST_BONUSES.clear(); revision++;
            if (!enabled && Minecraft.getInstance().screen instanceof JournalScreen screen) {
                screen.onClose();
                if (Minecraft.getInstance().screen instanceof JournalScreen parent) parent.onClose();
            }
            GuideControls.updateBookmark();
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
    public static EntryView entry(String id) {
        var v = OWN.get(id); var def = CATALOG.get(id);
        return def == null ? null : v == null ? def.undiscovered() : v;
    }
    public static List<EntryView> collection() { return CATALOG.keySet().stream().map(MasteryClient::entry).toList(); }
    public static void accept(MasterySnapshot packet) {
        var mc = Minecraft.getInstance(); if (mc.player == null || !mc.player.getUUID().equals(packet.owner())) return;
        if (packet.reset()) OWN.clear();
        boolean changed = packet.reset();
        if (packet.reset()) HARVEST_BONUSES.clear();
        for (var v : packet.entries()) {
            var previous = OWN.put(v.id(), v);
            if (!v.equals(previous)) changed = true;
            if (v.plant() && (previous == null ? v.harvestBonus() != 0 : previous.harvestBonus() != v.harvestBonus())) {
                HARVEST_BONUSES.clear();
            }
        }
        if (changed) revision++;
        if (packet.open() && FieldGuideClient.canOpenGuide()) {
            var parent = mc.screen instanceof MasteryScreen page ? page.parent()
                    : mc.screen instanceof TrophyScreen trophy ? trophy.collection().parent() : mc.screen;
            mc.setScreen(new MasteryScreen(packet.selected(), parent));
        }
    }
    public static void request(MasteryAction.Action action, String id) {
        if (enabled && (action != MasteryAction.Action.OPEN || FieldGuideClient.canOpenGuide())) {
            MasteryClientSetup.send(new MasteryAction(action, id));
        }
    }
    public static void requestMedalNotes(String id) { MasteryClientSetup.send(new MedalNotes(id, "", false)); }
    public static void saveMedalNotes(String id, String text) { MasteryClientSetup.send(new MedalNotes(id, text, true)); }
    public static void acceptMedalNotes(MedalNotes packet) {
        if (Minecraft.getInstance().screen instanceof TrophyScreen trophy) trophy.acceptMedalNotes(packet.entry(), packet.text());
    }
    public static double harvestBonus(Object block) {
        if (!enabled) return 0;
        var id = com.evandev.fieldguide.entry.EntryResolver.getEntryId(block);
        if (id == null) return 0;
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
        STATS.clear(); OWN.clear(); CATALOG.clear(); PENDING.clear(); CATEGORIES.clear(); PENDING_CATEGORIES.clear(); HARVEST_BONUSES.clear();
        MasteryNotifications.clear(); enabled = false; collectionLevels = 0; revision++;
    }
    private MasteryClient() {}
}
