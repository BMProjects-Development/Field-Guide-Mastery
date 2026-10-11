package org.bmp.fieldguidemastery.client;

import com.evandev.fieldguide.client.ClientFieldGuideManager;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.PacketDistributor;
import org.bmp.fieldguidemastery.network.*;
import org.bmp.fieldguidemastery.config.MasteryConfig;
import java.util.*;

public final class MasteryClient {
    private static final Map<String, EntryView> OWN = new LinkedHashMap<>();
    private static final Map<UUID, Map<String, EntryView>> PROFILES = new HashMap<>();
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
        if (packet.open()) mc.setScreen(new MasteryScreen(packet.owner(), packet.ownerName(), packet.selected(), mc.screen));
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
        EntryView view = entry(entry); return researchMode() && view != null && view.researchedAt() == 0;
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
        TrophyChat.clear();
        OWN.clear(); PROFILES.clear(); active = ""; remaining = duration = 0; researchUpdated = 0;
    }
    private MasteryClient() {}
}
