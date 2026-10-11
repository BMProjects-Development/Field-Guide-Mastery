package org.bmp.fieldguidemastery.network;

import net.minecraft.network.FriendlyByteBuf;
public record EntryView(String id, String target, String nameKey, boolean plant, long actions,
                        long researchedAt, int tier, int required, long nextThreshold,
                        double attackBonus, double defenceBonus, boolean discovered) {
    public org.bmp.fieldguidemastery.progress.CollectionMilestones.Milestone milestone() {
        return org.bmp.fieldguidemastery.progress.CollectionMilestones.parse(id);
    }
    public net.minecraft.network.chat.MutableComponent displayName() {
        var goal = milestone();
        return goal == null ? net.minecraft.network.chat.Component.translatable(nameKey)
                : net.minecraft.network.chat.Component.translatable("mastery.medal.name", goal.count(),
                        org.bmp.fieldguidemastery.progress.TrophyTier.label(goal.tier()));
    }
    public EntryView(String id, String target, String nameKey, boolean plant, long actions,
                     long researchedAt, int tier, int required, long nextThreshold, double attackBonus, double defenceBonus) {
        this(id, target, nameKey, plant, actions, researchedAt, tier, required, nextThreshold, attackBonus, defenceBonus, true);
    }
    public EntryView(FriendlyByteBuf b) {
        this(b.readUtf(256), b.readUtf(256), b.readUtf(256), b.readBoolean(), b.readVarLong(),
                b.readVarLong(), b.readVarInt(), b.readVarInt(), b.readVarLong(), b.readDouble(), b.readDouble(), b.readBoolean());
    }
    public void write(FriendlyByteBuf b) {
        b.writeUtf(id, 256); b.writeUtf(target, 256); b.writeUtf(nameKey, 256);
        b.writeBoolean(plant); b.writeVarLong(actions); b.writeVarLong(researchedAt);
        b.writeVarInt(tier); b.writeVarInt(required); b.writeVarLong(nextThreshold);
        b.writeDouble(attackBonus); b.writeDouble(defenceBonus); b.writeBoolean(discovered);
    }
}
