package org.bmp.fieldguidemastery.client;

import com.evandev.fieldguide.client.ClientFieldGuideManager;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.PacketDistributor;
import org.bmp.fieldguidemastery.network.*;
import org.bmp.fieldguidemastery.config.MasteryConfig;
import org.bmp.fieldguidemastery.progress.TrophyRules;
import java.util.*;

public final class MasteryClient {
    private static final Map<String, EntryView> OWN = new LinkedHashMap<>();
    private static final Map<UUID, Map<String, EntryView>> PROFILES = new HashMap<>();
    private static final Map<String, TrophyDefinition> CATALOG = new LinkedHashMap<>(), PENDING_CATALOG = new LinkedHashMap<>();
    private static final Map<String, MasteryCatalog.CategoryView> CATEGORIES = new LinkedHashMap<>(), PENDING_CATEGORIES = new LinkedHashMap<>();
    private static TrophyRules rules;
    private static long revision;
    public static long revision() { return revision; }
    public static void acceptCatalog(MasteryCatalog packet) {
        if (packet.reset()) { PENDING_CATALOG.clear(); PENDING_CATEGORIES.clear(); }
        packet.entries().forEach(e -> PENDING_CATALOG.put(e.id(), e));
        packet.categories().forEach(c -> PENDING_CATEGORIES.put(c.id(), c));
        if (packet.complete()) {
            CATALOG.clear(); CATALOG.putAll(PENDING_CATALOG);
            CATEGORIES.clear(); CATEGORIES.putAll(PENDING_CATEGORIES);
            rules = packet.rules();
            revision++;
        }
    }
    public static Collection<TrophyDefinition> catalog() { return CATALOG.values(); }
    public static TrophyDefinition definition(String id) { return CATALOG.get(id); }
    public static TrophyRules rules() { return rules; }
    public static List<MasteryCatalog.CategoryView> categories() {
        return CATEGORIES.values().stream().sorted(Comparator.comparingInt(MasteryCatalog.CategoryView::order)
                .thenComparing(MasteryCatalog.CategoryView::id)).toList();
    }
    public static boolean inCategory(String id, String category) {
        TrophyDefinition def = CATALOG.get(id);
        return category.isEmpty() || def != null && def.categories().contains(category);
    }
    public static EntryView entry(UUID owner, String id) {
        EntryView v = entries(owner).get(id);
        TrophyDefinition def = CATALOG.get(id);
        return v != null ? v : def == null ? null : def.undiscovered(rules.practice());
    }
    public static List<EntryView> collection(UUID owner) {
        return CATALOG.isEmpty() ? List.copyOf(entries(owner).values()) : CATALOG.keySet().stream().map(id -> entry(owner, id)).toList();
    }
    private static String active = "";
    private static long researchUpdated;
    private static int remaining, duration;
    public static void accept(MasterySnapshot packet) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;
        boolean own = packet.owner().equals(mc.player.getUUID());
        Map<String, EntryView> entries = own ? OWN : PROFILES.computeIfAbsent(packet.owner(), k -> new LinkedHashMap<>());
        if (packet.reset()) entries.clear();
        for (EntryView entry : packet.entries()) entries.put(entry.id(), entry);
        if (own) {
            active = packet.activeResearch(); remaining = packet.remainingTicks(); duration = packet.totalTicks();
            researchUpdated = mc.level == null ? 0 : mc.level.getGameTime();
        }
        revision++;
        if (packet.open()) {
            var parent = own && packet.selected().isBlank() && (mc.screen instanceof MasteryScreen || mc.screen instanceof TrophyLevelsScreen || mc.screen instanceof TrophyInspectScreen || mc.screen instanceof CoinGameScreen)
                    ? null : mc.screen;
            mc.setScreen(new MasteryScreen(packet.owner(), packet.ownerName(), packet.selected(), parent));
        }
    }
    public static Map<String, EntryView> entries(UUID owner) {
        Minecraft mc = Minecraft.getInstance();
        return mc.player != null && mc.player.getUUID().equals(owner) ? OWN : PROFILES.getOrDefault(owner, Map.of());
    }
    public static EntryView entry(Object entry) {
        ResourceLocation id = ClientFieldGuideManager.getEntryId(entry);
        return id == null ? null : OWN.get(id.toString());
    }
    public static boolean researchMode() { return MasteryConfig.MODE.get() == MasteryConfig.Mode.RESEARCH; }
    public static boolean observed(Object entry) { return researchMode() && entry(entry) != null; }
    public static boolean awaitingResearch(Object entry) {
        EntryView view = entry(entry); return researchMode() && view != null && !view.boss() && view.researchedAt() == 0;
    }
    public static boolean researching() { return !active.isEmpty(); }
    public static String activeResearch() { return active; }
    public static float researchProgress() {
        Minecraft mc = Minecraft.getInstance();
        long elapsed = mc.level == null ? 0 : Math.max(0, mc.level.getGameTime() - researchUpdated);
        return duration == 0 ? 0 : Math.min(1, Math.max(0, 1 - (remaining - elapsed) / (float) duration));
    }
    public static void request(MasteryAction.Action action, String entry) {
        PacketDistributor.sendToServer(new MasteryAction(action, entry));
    }
    public static void clear() {
        BuildClient.clear();
        CoinClient.clear();
        TrophyCelebration.clear();
        TrophyChat.clear();
        OWN.clear(); PROFILES.clear(); active = ""; remaining = duration = 0; researchUpdated = 0;
        CATALOG.clear(); CATEGORIES.clear(); PENDING_CATALOG.clear(); PENDING_CATEGORIES.clear(); rules = null;
        revision++;
    }
    private MasteryClient() {}
}
