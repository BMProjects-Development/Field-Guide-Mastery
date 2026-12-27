package org.bmp.fieldguidemastery.network;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import org.bmp.fieldguidemastery.progress.MasteryProfile;

import java.util.ArrayList;
import java.util.List;

public record MasteryCatalog(boolean reset, boolean complete, boolean enabled, int collectionLevels,
                             List<CategoryView> categories, List<TrophyDefinition> entries) implements CustomPacketPayload {
    public record CategoryView(String id, String nameKey, int order, String icon) {
        public CategoryView(String id, String nameKey, int order) {
            this(id, nameKey, order, "fieldguide:textures/gui/icons/book.png");
        }
    }

    public static final Type<MasteryCatalog> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath("fieldguidemastery", "catalog"));
    public static final StreamCodec<FriendlyByteBuf, MasteryCatalog> CODEC = StreamCodec.ofMember(MasteryCatalog::write, MasteryCatalog::read);

    public MasteryCatalog {
        categories = List.copyOf(categories);
        entries = List.copyOf(entries);
    }

    private static int size(FriendlyByteBuf b, int limit) {
        int n = b.readVarInt();
        if (n < 0 || n > limit) throw new IllegalArgumentException("Invalid catalog collection size");
        return n;
    }

    private static MasteryProfile readProfile(FriendlyByteBuf b) {
        if (!b.readBoolean()) return null;
        int research = b.readVarInt();
        int levels = size(b, MasteryProfile.MAX_LEVELS);
        List<Integer> thresholds = new ArrayList<>(levels);
        List<Double> attack = new ArrayList<>(levels);
        List<Double> defence = new ArrayList<>(levels);
        List<Double> mining = new ArrayList<>(levels);
        for (int i = 0; i < levels; i++) {
            thresholds.add(b.readVarInt());
            attack.add(b.readDouble());
            defence.add(b.readDouble());
            mining.add(b.readDouble());
        }
        return new MasteryProfile(research, thresholds, attack, defence, mining);
    }

    private static void writeProfile(FriendlyByteBuf b, MasteryProfile profile) {
        b.writeBoolean(profile != null);
        if (profile == null) return;
        b.writeVarInt(profile.research());
        b.writeVarInt(profile.levels());
        for (int i = 0; i < profile.levels(); i++) {
            b.writeVarInt(profile.requirements().get(i));
            b.writeDouble(profile.attack().get(i));
            b.writeDouble(profile.defence().get(i));
            b.writeDouble(profile.mining().get(i));
        }
    }

    private static MasteryCatalog read(FriendlyByteBuf b) {
        boolean reset = b.readBoolean(), complete = b.readBoolean(), enabled = b.readBoolean();
        int levels = size(b, MasteryProfile.MAX_LEVELS);
        int categoryCount = size(b, 64);
        List<CategoryView> categories = new ArrayList<>(categoryCount);
        for (int i = 0; i < categoryCount; i++) categories.add(new CategoryView(b.readUtf(256), b.readUtf(256), b.readVarInt(), b.readUtf(256)));
        int entryCount = size(b, 64);
        List<TrophyDefinition> entries = new ArrayList<>(entryCount);
        for (int i = 0; i < entryCount; i++) {
            String id = b.readUtf(256), target = b.readUtf(256), name = b.readUtf(256);
            boolean plant = b.readBoolean(), boss = b.readBoolean();
            int membershipCount = size(b, 4096);
            List<String> membership = new ArrayList<>(membershipCount);
            for (int j = 0; j < membershipCount; j++) membership.add(b.readUtf(256));
            entries.add(new TrophyDefinition(id, target, name, plant, membership, boss, readProfile(b)));
        }
        return new MasteryCatalog(reset, complete, enabled, levels, categories, entries);
    }

    private void write(FriendlyByteBuf b) {
        b.writeBoolean(reset);
        b.writeBoolean(complete);
        b.writeBoolean(enabled);
        b.writeVarInt(collectionLevels);
        b.writeVarInt(categories.size());
        for (var c : categories) {
            b.writeUtf(c.id(), 256);
            b.writeUtf(c.nameKey(), 256);
            b.writeVarInt(c.order());
            b.writeUtf(c.icon(), 256);
        }
        b.writeVarInt(entries.size());
        for (var e : entries) {
            b.writeUtf(e.id(), 256);
            b.writeUtf(e.target(), 256);
            b.writeUtf(e.nameKey(), 256);
            b.writeBoolean(e.plant());
            b.writeBoolean(e.boss());
            b.writeVarInt(e.categories().size());
            e.categories().forEach(c -> b.writeUtf(c, 256));
            writeProfile(b, e.profile());
        }
    }

    @Override public Type<MasteryCatalog> type() { return TYPE; }
}
