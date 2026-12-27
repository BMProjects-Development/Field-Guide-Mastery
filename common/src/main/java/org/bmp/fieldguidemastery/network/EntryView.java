package org.bmp.fieldguidemastery.network;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import org.bmp.fieldguidemastery.progress.CollectionMilestones;
import org.bmp.fieldguidemastery.progress.TrophyTier;

public record EntryView(String id, String target, String nameKey, boolean plant, long actions,
                        long researchedAt, int tier, int required, long nextThreshold,
                        double attackBonus, double defenceBonus, boolean discovered, boolean boss,
                        String interaction, double harvestBonus, long lastTrophyAt, long lastTrophyGameTime) {
    public EntryView(String id, String target, String nameKey, boolean plant, long actions, long researchedAt,
                     int tier, int required, long nextThreshold, double attackBonus, double defenceBonus,
                     boolean discovered, boolean boss, String interaction, double harvestBonus) {
        this(id, target, nameKey, plant, actions, researchedAt, tier, required, nextThreshold, attackBonus,
                defenceBonus, discovered, boss, interaction, harvestBonus, 0, 0);
    }
    public EntryView(String id, String target, String nameKey, boolean plant, long actions, long researchedAt,
                     int tier, int required, long nextThreshold, double attackBonus, double defenceBonus,
                     boolean discovered, boolean boss) {
        this(id, target, nameKey, plant, actions, researchedAt, tier, required, nextThreshold, attackBonus,
                defenceBonus, discovered, boss, plant ? "harvest" : "kill", 0);
    }
    public EntryView(String id, String target, String nameKey, boolean plant, long actions, long researchedAt,
                     int tier, int required, long nextThreshold, double attackBonus, double defenceBonus, boolean discovered) {
        this(id, target, nameKey, plant, actions, researchedAt, tier, required, nextThreshold, attackBonus, defenceBonus, discovered, false);
    }
    public EntryView(String id, String target, String nameKey, boolean plant, long actions, long researchedAt,
                     int tier, int required, long nextThreshold, double attackBonus, double defenceBonus) {
        this(id, target, nameKey, plant, actions, researchedAt, tier, required, nextThreshold, attackBonus, defenceBonus, true);
    }
    public CollectionMilestones.Milestone milestone() { return CollectionMilestones.parse(id); }
    public MutableComponent displayName() {
        if (!discovered) return Component.translatable("mastery.unknown");
        var goal = milestone();
        return goal == null ? Component.translatable(nameKey) : Component.translatable(
                goal.category().isEmpty() ? "mastery.medal.name" : "mastery.medal.category_name",
                goal.count(), TrophyTier.label(goal.tier()), collectionScope());
    }
    public MutableComponent collectionScope() {
        var goal = milestone();
        return Component.translatable(goal == null || goal.category().isEmpty() ? "mastery.medal.global" : nameKey);
    }
    public MutableComponent collectionRequirement() {
        var goal = milestone();
        return goal == null ? Component.empty() : Component.translatable(
                goal.category().isEmpty() ? "mastery.medal.requirement" : "mastery.medal.category_requirement",
                goal.count(), TrophyTier.label(goal.tier()), collectionScope());
    }
    public EntryView(FriendlyByteBuf b) {
        this(b.readUtf(256), b.readUtf(256), b.readUtf(256), b.readBoolean(), b.readVarLong(), b.readVarLong(),
                b.readVarInt(), b.readVarInt(), b.readVarLong(), b.readDouble(), b.readDouble(), b.readBoolean(),
                b.readBoolean(), b.readUtf(32), b.readDouble(), b.readVarLong(), b.readVarLong());
    }
    public void write(FriendlyByteBuf b) {
        b.writeUtf(id, 256); b.writeUtf(target, 256); b.writeUtf(nameKey, 256); b.writeBoolean(plant);
        b.writeVarLong(actions); b.writeVarLong(researchedAt); b.writeVarInt(tier); b.writeVarInt(required);
        b.writeVarLong(nextThreshold); b.writeDouble(attackBonus); b.writeDouble(defenceBonus);
        b.writeBoolean(discovered); b.writeBoolean(boss); b.writeUtf(interaction, 32); b.writeDouble(harvestBonus);
        b.writeVarLong(lastTrophyAt); b.writeVarLong(lastTrophyGameTime);
    }
}
