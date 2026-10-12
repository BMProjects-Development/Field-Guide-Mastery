package org.bmp.fieldguidemastery.network;

import net.minecraft.network.FriendlyByteBuf;
public record EntryView(String id, String target, String nameKey, boolean plant, long actions,
                        long researchedAt, int tier, int required, long nextThreshold,
                        double attackBonus, double defenceBonus, boolean discovered, boolean boss) {
    public EntryView(String id, String target, String nameKey, boolean plant, long actions,
                     long researchedAt, int tier, int required, long nextThreshold, double attackBonus, double defenceBonus, boolean discovered) {
        this(id, target, nameKey, plant, actions, researchedAt, tier, required, nextThreshold, attackBonus, defenceBonus, discovered, false);
    }
    public org.bmp.fieldguidemastery.progress.CollectionMilestones.Milestone milestone() {
        return org.bmp.fieldguidemastery.progress.CollectionMilestones.parse(id);
    }
    public net.minecraft.network.chat.MutableComponent displayName() {
        var goal = milestone();
        if (goal == null) return net.minecraft.network.chat.Component.translatable(nameKey);
        return net.minecraft.network.chat.Component.translatable(goal.category().isEmpty() ? "mastery.medal.name" : "mastery.medal.category_name",
                goal.count(), org.bmp.fieldguidemastery.progress.TrophyTier.label(goal.tier()), collectionScope());
    }
    public net.minecraft.network.chat.MutableComponent collectionScope() {
        var goal = milestone();
        return net.minecraft.network.chat.Component.translatable(goal == null || goal.category().isEmpty() ? "mastery.medal.global" : nameKey);
    }
    public net.minecraft.network.chat.MutableComponent collectionRequirement() {
        var goal = milestone();
        if (goal == null) return net.minecraft.network.chat.Component.empty();
        return net.minecraft.network.chat.Component.translatable(goal.category().isEmpty() ? "mastery.medal.requirement" : "mastery.medal.category_requirement",
                goal.count(), org.bmp.fieldguidemastery.progress.TrophyTier.label(goal.tier()), collectionScope());
    }
    public int color() {
        var goal = milestone();
        return goal == null ? org.bmp.fieldguidemastery.progress.TrophyTier.color(tier) : goal.metalColor();
    }
    public EntryView(String id, String target, String nameKey, boolean plant, long actions,
                     long researchedAt, int tier, int required, long nextThreshold, double attackBonus, double defenceBonus) {
        this(id, target, nameKey, plant, actions, researchedAt, tier, required, nextThreshold, attackBonus, defenceBonus, true);
    }
    public EntryView(FriendlyByteBuf b) {
        this(b.readUtf(256), b.readUtf(256), b.readUtf(256), b.readBoolean(), b.readVarLong(),
                b.readVarLong(), b.readVarInt(), b.readVarInt(), b.readVarLong(), b.readDouble(), b.readDouble(), b.readBoolean(), b.readBoolean());
    }
    public void write(FriendlyByteBuf b) {
        b.writeUtf(id, 256); b.writeUtf(target, 256); b.writeUtf(nameKey, 256);
        b.writeBoolean(plant); b.writeVarLong(actions); b.writeVarLong(researchedAt);
        b.writeVarInt(tier); b.writeVarInt(required); b.writeVarLong(nextThreshold);
        b.writeDouble(attackBonus); b.writeDouble(defenceBonus); b.writeBoolean(discovered); b.writeBoolean(boss);
    }
}
