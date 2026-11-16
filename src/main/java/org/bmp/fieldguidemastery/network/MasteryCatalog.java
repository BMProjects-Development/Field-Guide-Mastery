package org.bmp.fieldguidemastery.network;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import org.bmp.fieldguidemastery.progress.TrophyRules;
import java.util.*;

/** Paged independently of player progress: undiscovered trophies still count toward completion. */
public record MasteryCatalog(boolean reset, boolean complete, TrophyRules rules,
                             List<CategoryView> categories, List<TrophyDefinition> entries) implements CustomPacketPayload {
    public record CategoryView(String id, String nameKey, int order, String icon) {
        public CategoryView(String id, String nameKey, int order) {
            this(id, nameKey, order, "fieldguide:textures/gui/icons/book.png");
        }
    }
    public static final Type<MasteryCatalog> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath("fieldguidemastery", "catalog"));
    public static final StreamCodec<FriendlyByteBuf, MasteryCatalog> CODEC = StreamCodec.ofMember(MasteryCatalog::write, MasteryCatalog::read);
    public MasteryCatalog { categories = List.copyOf(categories); entries = List.copyOf(entries); }
    private static int size(FriendlyByteBuf b, int limit) {
        int n = b.readVarInt();
        if (n < 0 || n > limit) throw new IllegalArgumentException("Invalid catalog collection size");
        return n;
    }
    private static MasteryCatalog read(FriendlyByteBuf b) {
        boolean reset = b.readBoolean(), complete = b.readBoolean();
        int practice = b.readVarInt(), n = size(b, 4096);
        List<Integer> thresholds = new ArrayList<>(n);
        for (int i = 0; i < n; i++) thresholds.add(b.readVarInt());
        TrophyRules rules = new TrophyRules(practice, thresholds, b.readDouble(), b.readDouble(), b.readDouble(), b.readVarInt(), b.readBoolean());
        List<CategoryView> categories = new ArrayList<>();
        for (int i = 0, count = size(b, 4096); i < count; i++) categories.add(new CategoryView(b.readUtf(256), b.readUtf(256), b.readVarInt(), b.readUtf(256)));
        List<TrophyDefinition> entries = new ArrayList<>();
        for (int i = 0, count = size(b, 64); i < count; i++) {
            String id = b.readUtf(256), target = b.readUtf(256), name = b.readUtf(256);
            boolean plant = b.readBoolean(), boss = b.readBoolean();
            List<String> membership = new ArrayList<>();
            for (int j = 0, countCats = size(b, 4096); j < countCats; j++) membership.add(b.readUtf(256));
            entries.add(new TrophyDefinition(id, target, name, plant, membership, boss));
        }
        return new MasteryCatalog(reset, complete, rules, categories, entries);
    }
    private void write(FriendlyByteBuf b) {
        b.writeBoolean(reset); b.writeBoolean(complete); b.writeVarInt(rules.practice());
        b.writeVarInt(rules.thresholds().size()); rules.thresholds().forEach(b::writeVarInt);
        b.writeDouble(rules.attackCap()); b.writeDouble(rules.defenceCap());
        b.writeDouble(rules.harvestCap()); b.writeVarInt(rules.researchSeconds()); b.writeBoolean(rules.bonuses());
        b.writeVarInt(categories.size());
        for (var c : categories) { b.writeUtf(c.id(), 256); b.writeUtf(c.nameKey(), 256); b.writeVarInt(c.order()); b.writeUtf(c.icon(), 256); }
        b.writeVarInt(entries.size());
        for (var e : entries) {
            b.writeUtf(e.id(), 256); b.writeUtf(e.target(), 256); b.writeUtf(e.nameKey(), 256); b.writeBoolean(e.plant()); b.writeBoolean(e.boss());
            b.writeVarInt(e.categories().size()); e.categories().forEach(c -> b.writeUtf(c, 256));
        }
    }
    @Override public Type<MasteryCatalog> type() { return TYPE; }
}
