package org.bmp.fieldguidemastery.client;

import net.minecraft.client.Minecraft;
import net.neoforged.neoforge.network.PacketDistributor;
import org.bmp.fieldguidemastery.network.*;
import org.bmp.fieldguidemastery.progress.BuildRules;
import java.util.*;

public final class BuildClient {
    private static BuildState state;
    private static long received, revision;
    private static final Map<String, Integer> CLAIMED = new HashMap<>();
    public static BuildState state() { return state; }
    public static long revision() { return revision; }
    public static String notice() { return state != null && System.nanoTime() - received < 4_000_000_000L ? state.notice() : ""; }
    public static void accept(BuildState packet) {
        state = packet; received = System.nanoTime(); revision++;
        if (!packet.entry().isEmpty()) CLAIMED.put(packet.entry(), packet.claimed());
        var mc = Minecraft.getInstance();
        if (packet.open() && mc.player != null) mc.setScreen(new BuildScreen(mc.screen, packet.entry()));
    }
    public static int combatSeconds() {
        if (state == null) return 0;
        return (int)Math.ceil(Math.max(0, state.combatTicks() / 20d - (System.nanoTime() - received) / 1_000_000_000d));
    }
    public static EntryView entry(String id) {
        var player = Minecraft.getInstance().player;
        return player == null || id.isEmpty() ? null : MasteryClient.entry(player.getUUID(), id);
    }
    public static List<BuildRules.Medal> medals() {
        if (state == null) return List.of();
        return state.equipped().stream().map(BuildClient::entry).filter(Objects::nonNull).filter(v -> v.tier() > 0).map(BuildClient::medal).toList();
    }
    public static BuildRules.Medal medal(EntryView v) { return new BuildRules.Medal(v.id(), v.target(), v.plant(), v.boss(), v.tier()); }
    public static int claimed(String id) { return CLAIMED.getOrDefault(id, -1); }
    public static net.minecraft.network.chat.Component cosmeticLabel(String key) {
        int split = key.lastIndexOf('|');
        if (split < 0 || MasteryClient.rules() == null) return net.minecraft.network.chat.Component.translatable("mastery.build.no_cosmetic");
        try {
            var v = entry(key.substring(0, split)); if (v == null) return net.minecraft.network.chat.Component.empty();
            var reward = org.bmp.fieldguidemastery.progress.RewardRules.reward(Integer.parseInt(key.substring(split + 1)),
                    MasteryClient.rules().levels(), v.plant(), v.boss(), v.milestone() != null);
            return net.minecraft.network.chat.Component.translatable("mastery.reward.cosmetic." + reward.cosmetic().name().toLowerCase(Locale.ROOT), v.displayName());
        } catch (IllegalArgumentException e) { return net.minecraft.network.chat.Component.empty(); }
    }
    public static void request(BuildAction.Action action, String entry, int value) {
        PacketDistributor.sendToServer(new BuildAction(action, entry, value));
    }
    public static void clear() { state = null; CLAIMED.clear(); revision++; }
    private BuildClient() {}
}
