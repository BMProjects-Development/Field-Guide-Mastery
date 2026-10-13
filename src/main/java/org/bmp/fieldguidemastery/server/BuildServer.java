package org.bmp.fieldguidemastery.server;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;
import org.bmp.fieldguidemastery.network.*;
import org.bmp.fieldguidemastery.progress.*;
import java.util.*;

public final class BuildServer {
    private static final Map<UUID, Long> COMBAT = new HashMap<>(), REQUESTS = new HashMap<>();
    private static final Map<UUID, Map<BuildRules.Stat, Double>> BONUSES = new HashMap<>();
    private static final Map<UUID, List<BuildRules.Medal>> MEDALS = new HashMap<>();
    private static final Map<UUID, String> SELECTIONS = new HashMap<>();
    private static long tick;
    public static BuildRules.Medal medal(EntryView v) { return new BuildRules.Medal(v.id(), v.target(), v.plant(), v.boss(), v.tier()); }
    private static EntryView earned(ServerPlayer player, String id) {
        return MasteryServer.earnedMedal(player, ResourceLocation.tryParse(id));
    }
    private static List<BuildRules.Medal> medals(ServerPlayer player) {
        var data = MasteryServer.buildData(player);
        if (data == null) return List.of();
        List<BuildRules.Medal> medals = new ArrayList<>();
        for (String id : data.equippedMedals) if (!id.isEmpty()) {
            var v = earned(player, id); if (v != null) medals.add(medal(v));
        }
        return medals;
    }
    public static double bonus(ServerPlayer player, BuildRules.Stat stat) {
        return BONUSES.getOrDefault(player.getUUID(), Map.of()).getOrDefault(stat, 0d);
    }
    public static double affinity(ServerPlayer player, String target) {
        return MEDALS.getOrDefault(player.getUUID(), List.of()).stream().mapToDouble(m -> BuildRules.affinity(m, target)).max().orElse(0);
    }
    public static double harvestMultiplier(ServerPlayer player, String target) {
        return BuildRules.harvestMultiplier(MEDALS.getOrDefault(player.getUUID(), List.of()), target);
    }
    public static void combat(ServerPlayer player) {
        COMBAT.put(player.getUUID(), tick + 300);
        if (SELECTIONS.containsKey(player.getUUID())) send(player, false, "");
    }
    public static void tick(MinecraftServer server) {
        tick++;
        COMBAT.entrySet().removeIf(e -> e.getValue() < tick - 20);
        // Keep the open menu's countdown authoritative when combat resumes.
        if (tick % 20 == 0) for (ServerPlayer p : server.getPlayerList().getPlayers())
            if (SELECTIONS.containsKey(p.getUUID()) && COMBAT.getOrDefault(p.getUUID(), 0L) >= tick - 20) send(p, false, "");
    }
    public static void refresh(ServerPlayer player) {
        var data = MasteryServer.buildData(player); if (data == null) return;
        Set<String> families = new HashSet<>(); boolean changed = false;
        for (int i = 0; i < BuildRules.SLOTS; i++) {
            String id = data.equippedMedals.get(i); if (id.isEmpty()) continue;
            var v = earned(player, id);
            if (v == null || !families.add(medal(v).family())) { data.equippedMedals.set(i, ""); changed = true; }
        }
        if (changed && MasteryServer.buildWritable(player)) MasteryServer.saveBuild(player);
        var medals = List.copyOf(medals(player)); MEDALS.put(player.getUUID(), medals);
        BONUSES.put(player.getUUID(), BuildRules.total(medals));
        attribute(player, Attributes.MAX_HEALTH, BuildRules.Stat.HEALTH, AttributeModifier.Operation.ADD_MULTIPLIED_BASE);
        attribute(player, Attributes.MOVEMENT_SPEED, BuildRules.Stat.SPEED, AttributeModifier.Operation.ADD_MULTIPLIED_BASE);
        attribute(player, Attributes.ATTACK_SPEED, BuildRules.Stat.ATTACK_SPEED, AttributeModifier.Operation.ADD_MULTIPLIED_BASE);
        attribute(player, Attributes.BLOCK_BREAK_SPEED, BuildRules.Stat.MINING, AttributeModifier.Operation.ADD_MULTIPLIED_BASE);
        attribute(player, Attributes.KNOCKBACK_RESISTANCE, BuildRules.Stat.KNOCKBACK, AttributeModifier.Operation.ADD_VALUE);
        attribute(player, Attributes.LUCK, BuildRules.Stat.LUCK, AttributeModifier.Operation.ADD_VALUE);
        if (player.getHealth() > player.getMaxHealth()) player.setHealth(player.getMaxHealth());
        player.refreshDisplayName(); player.refreshTabListName();
        send(player, false, "");
    }
    private static void attribute(ServerPlayer player, net.minecraft.core.Holder<Attribute> attribute, BuildRules.Stat stat, AttributeModifier.Operation operation) {
        AttributeInstance instance = player.getAttribute(attribute); if (instance == null) return;
        var id = ResourceLocation.parse("fieldguidemastery:medal_" + stat.name().toLowerCase(Locale.ROOT));
        instance.removeModifier(id);
        double value = bonus(player, stat);
        if (value != 0) instance.addTransientModifier(new AttributeModifier(id, value, operation));
    }
    public static void action(ServerPlayer player, BuildAction packet) {
        var data = MasteryServer.buildData(player); if (data == null) return;
        if (tick - REQUESTS.getOrDefault(player.getUUID(), -10L) < 4) return;
        REQUESTS.put(player.getUUID(), tick);
        if (packet.action() == BuildAction.Action.OPEN) {
            SELECTIONS.put(player.getUUID(), packet.entry());
            MasteryServer.sync(player, player, false, ""); send(player, true, ""); return;
        }
        if (packet.action() == BuildAction.Action.SELECT) {
            SELECTIONS.put(player.getUUID(), packet.entry()); send(player, false, ""); return;
        }
        if (!MasteryServer.buildWritable(player)) { send(player, false, "mastery.build.storage"); return; }
        if (!player.isAlive() || player.isSpectator()) return;
        String notice = "";
        switch (packet.action()) {
            case SWAP -> {
                if (packet.value() < 0 || packet.value() >= BuildRules.SLOTS * BuildRules.SLOTS) return;
                int from = packet.value() / BuildRules.SLOTS, to = packet.value() % BuildRules.SLOTS;
                if (from == to || data.equippedMedals.get(from).isEmpty() || !data.equippedMedals.get(from).equals(packet.entry())) return;
                if (COMBAT.getOrDefault(player.getUUID(), 0L) > tick) { send(player, false, "mastery.build.in_combat"); return; }
                Collections.swap(data.equippedMedals, from, to);
                if (!MasteryServer.saveBuild(player)) {
                    Collections.swap(data.equippedMedals, from, to); MasteryServer.saveBuild(player);
                    send(player, false, "mastery.build.storage"); return;
                }
                refresh(player);
            }
            case EQUIP, REMOVE -> {
                if (packet.value() < 0 || packet.value() >= BuildRules.SLOTS) return;
                if (COMBAT.getOrDefault(player.getUUID(), 0L) > tick) { send(player, false, "mastery.build.in_combat"); return; }
                String previous = data.equippedMedals.get(packet.value());
                if (packet.action() == BuildAction.Action.REMOVE) data.equippedMedals.set(packet.value(), "");
                else {
                    var selected = earned(player, packet.entry()); if (selected == null) return;
                    String family = medal(selected).family();
                    for (int i = 0; i < BuildRules.SLOTS; i++) if (i != packet.value()) {
                        var existing = earned(player, data.equippedMedals.get(i));
                        if (existing != null && medal(existing).family().equals(family)) {
                            send(player, false, "mastery.build.duplicate"); return;
                        }
                    }
                    data.equippedMedals.set(packet.value(), selected.id());
                }
                if (!MasteryServer.saveBuild(player)) {
                    data.equippedMedals.set(packet.value(), previous); MasteryServer.saveBuild(player);
                    send(player, false, "mastery.build.storage"); return;
                }
                refresh(player);
            }
            case CLAIM -> {
                var v = earned(player, packet.entry()); if (v == null) return;
                int old = data.claimedRewards.getOrDefault(v.id(), 0);
                int next = RewardRules.next(v.tier(), old, v.milestone() != null);
                if (next == 0) return;
                var reward = RewardRules.reward(next, MasteryServer.levels(), v.plant(), v.boss(), v.milestone() != null);
                ItemStack stack = reward.count() == 0 ? ItemStack.EMPTY : new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse(reward.item())), reward.count());
                if (!fits(player, stack)) { send(player, false, "mastery.build.no_room"); return; }
                data.claimedRewards.put(v.id(), next);
                if (!MasteryServer.saveBuild(player)) {
                    if (old == 0) data.claimedRewards.remove(v.id()); else data.claimedRewards.put(v.id(), old);
                    MasteryServer.saveBuild(player); send(player, false, "mastery.build.storage"); return;
                }
                if (!stack.isEmpty()) player.getInventory().add(stack);
                player.giveExperiencePoints(reward.experience()); player.containerMenu.broadcastChanges();
                notice = "mastery.build.claimed";
            }
            case COSMETIC -> {
                var v = earned(player, packet.entry()); if (v == null) return;
                int rank = packet.value();
                if (rank < 1 || rank > v.tier() || rank > data.claimedRewards.getOrDefault(v.id(), 0)
                        || v.milestone() != null && rank != v.tier()) return;
                var reward = RewardRules.reward(rank, MasteryServer.levels(), v.plant(), v.boss(), v.milestone() != null);
                String key = RewardRules.cosmeticKey(v.id(), rank);
                if (reward.cosmetic() == RewardRules.Cosmetic.PREFIX) { if (!cosmetics(player, data.title, key)) return; }
                else if (reward.cosmetic() != RewardRules.Cosmetic.NONE) { if (!cosmetics(player, key, data.prefix)) return; }
                else return;
            }
            case CLEAR_TITLE -> { if (!cosmetics(player, "", data.prefix)) return; }
            case CLEAR_PREFIX -> { if (!cosmetics(player, data.title, "")) return; }
            default -> { return; }
        }
        SELECTIONS.put(player.getUUID(), packet.entry()); send(player, false, notice);
    }
    private static boolean cosmetics(ServerPlayer player, String title, String prefix) {
        var data = MasteryServer.buildData(player); String previousTitle = data.title, previousPrefix = data.prefix;
        data.title = title; data.prefix = prefix;
        if (!MasteryServer.saveBuild(player)) {
            data.title = previousTitle; data.prefix = previousPrefix; MasteryServer.saveBuild(player);
            send(player, false, "mastery.build.storage"); return false;
        }
        player.refreshDisplayName(); player.refreshTabListName(); return true;
    }
    private static boolean fits(ServerPlayer player, ItemStack stack) {
        int left = stack.getCount(); if (stack.isEmpty()) return true;
        for (ItemStack slot : player.getInventory().items) {
            if (slot.isEmpty()) left -= stack.getMaxStackSize();
            else if (ItemStack.isSameItemSameComponents(slot, stack)) left -= Math.max(0, slot.getMaxStackSize() - slot.getCount());
            if (left <= 0) return true;
        }
        return false;
    }
    private static void send(ServerPlayer player, boolean open, String notice) {
        var data = MasteryServer.buildData(player);
        if (data == null || !player.connection.hasChannel(BuildState.TYPE)) return;
        String selected = SELECTIONS.getOrDefault(player.getUUID(), "");
        PacketDistributor.sendToPlayer(player, new BuildState(open, data.equippedMedals, selected,
                data.claimedRewards.getOrDefault(selected, 0), data.title, data.prefix,
                (int)Math.clamp(COMBAT.getOrDefault(player.getUUID(), 0L) - tick, 0, 300), notice));
    }
    public static Component cosmetic(ServerPlayer player, String key) {
        int separator = key.lastIndexOf('|'); if (separator < 0) return Component.empty();
        try {
            String id = key.substring(0, separator); int rank = Integer.parseInt(key.substring(separator + 1));
            var data = MasteryServer.buildData(player); var v = earned(player, id);
            if (data == null || v == null || rank > v.tier() || rank > data.claimedRewards.getOrDefault(id, 0)) return Component.empty();
            var reward = RewardRules.reward(rank, MasteryServer.levels(), v.plant(), v.boss(), v.milestone() != null);
            if (reward.cosmetic() == RewardRules.Cosmetic.NONE) return Component.empty();
            return Component.translatable("mastery.reward.cosmetic." + reward.cosmetic().name().toLowerCase(Locale.ROOT), v.displayName()).withColor(v.color());
        } catch (IllegalArgumentException e) { return Component.empty(); }
    }
    public static Component name(ServerPlayer player, Component original) {
        var data = MasteryServer.buildData(player); if (data == null) return original;
        Component title = cosmetic(player, data.title), prefix = cosmetic(player, data.prefix);
        MutableComponent name = Component.empty();
        if (!prefix.getString().isEmpty()) name.append("[").append(prefix).append("] ");
        name.append(original);
        if (!title.getString().isEmpty()) name.append(" · ").append(title);
        return name;
    }
    public static void leave(ServerPlayer player) { UUID id = player.getUUID(); REQUESTS.remove(id); BONUSES.remove(id); MEDALS.remove(id); SELECTIONS.remove(id); }
    public static void clear() { COMBAT.clear(); REQUESTS.clear(); BONUSES.clear(); MEDALS.clear(); SELECTIONS.clear(); tick = 0; }
    private BuildServer() {}
}
