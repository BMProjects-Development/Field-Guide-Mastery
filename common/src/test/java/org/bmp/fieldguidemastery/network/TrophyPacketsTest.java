package org.bmp.fieldguidemastery.network;

import io.netty.buffer.Unpooled;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import org.junit.jupiter.api.Test;
import org.bmp.fieldguidemastery.progress.MasteryProfile;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

class TrophyPacketsTest {
    private final EntryView mob = new EntryView("entity:pack/moth", "entity:pack/moth", "entity.pack.moth", false,
            Long.MAX_VALUE, 1, 7, 3, 0, .05, .04, true, false, "kill", 0, 1_794_900_000_000L, 86000);
    private final EntryView plant = new EntryView("block:pack/flower", "block:pack/flower", "block.pack.flower", true,
            25, 1, 3, 3, 50, 0, 0, true, false, "harvest", .025);
    @Test void progressAndRewardsPreserveCanonicalIdentityAndLargeCounts() {
        for (var view : List.of(mob, plant, new EntryView("entity:minecraft/wither", "entity:minecraft/wither", "entity.minecraft.wither",
                false, 1, 123, 0, 1, 3, 0, 0, true, true))) {
            roundTrip(MasterySnapshot.CODEC, new MasterySnapshot(UUID.randomUUID(), true, true, view.id(), List.of(view)));
            roundTrip(TrophyEarnedPacket.CODEC, new TrophyEarnedPacket(view, true));
            roundTrip(TrophyEarnedPacket.CODEC, new TrophyEarnedPacket(view, false));
            roundTrip(TrophyEarnedPacket.CODEC, new TrophyEarnedPacket(view, false, true));
        }
    }
    @Test void statisticsPreserveCountsAndLimitPages() {
        var row = new StatisticsPacket.Row("mod/example", "Пример",
                new org.bmp.fieldguidemastery.api.Progress(1, 3, List.of(10, 25, 50, 75)));
        roundTrip(StatisticsPacket.CODEC, new StatisticsPacket(true, Collections.nCopies(64, row)));
        var buffer = new FriendlyByteBuf(Unpooled.buffer());
        try {
            buffer.writeBoolean(false).writeVarInt(65);
            assertThrows(io.netty.handler.codec.DecoderException.class, () -> StatisticsPacket.CODEC.decode(buffer));
        } finally { buffer.release(); }
    }

    @Test void onlyOpeningAndTextSharingActionsRemain() {
        for (var action : MasteryAction.Action.values()) roundTrip(MasteryAction.CODEC, new MasteryAction(action, mob.id()));
        assertEquals(Set.of("OPEN", "SHARE"),
                Arrays.stream(MasteryAction.Action.values()).map(Enum::name).collect(java.util.stream.Collectors.toSet()));
    }
    @Test void medalNotesPreserveUnicodeNewlinesAndTheFullEditingLimit() {
        String id = "fieldguidemastery:collection/category/fieldguide/animals/3/10";
        roundTrip(MedalNotes.CODEC, new MedalNotes(id, "", false));
        roundTrip(MedalNotes.CODEC, new MedalNotes(id, "Заметка о трофее\nSecond line", true));
        roundTrip(MedalNotes.CODEC, new MedalNotes(id, "я".repeat(1024), true));
        var buffer = new FriendlyByteBuf(Unpooled.buffer());
        try {
            assertThrows(io.netty.handler.codec.EncoderException.class,
                    () -> MedalNotes.CODEC.encode(buffer, new MedalNotes(id, "x".repeat(1025), true)));
        } finally { buffer.release(); }
    }
    @Test void customRulesAndNativeCategoryResourcesSurviveCatalogPaging() {
        var rules = new MasteryProfile(5, List.of(20, 100, 700), List.of(0.0, .03, .08),
                List.of(0.0, .01, .03), List.of(0.0, 0.0, 0.0));
        var category = new MasteryCatalog.CategoryView("pack:animals", "category.pack.animals", -2, "fieldguide:textures/gui/icons/book.png");
        var def = new TrophyDefinition(mob.id(), mob.target(), mob.nameKey(), false, List.of(category.id()), true, rules);
        roundTrip(MasteryCatalog.CODEC, new MasteryCatalog(true, false, true, 3, List.of(category), Collections.nCopies(64, def)));
        roundTrip(MasteryCatalog.CODEC, new MasteryCatalog(false, true, true, 3, List.of(), List.of()));
        assertFalse(def.undiscovered().discovered());
        assertEquals(20, def.undiscovered().nextThreshold());
    }
    @Test void malformedCollectionSizesAreRejectedBeforeAllocation() {
        var b = new FriendlyByteBuf(Unpooled.buffer());
        try {
            b.writeBoolean(true); b.writeBoolean(true); b.writeBoolean(true); b.writeVarInt(3); b.writeVarInt(5000);
            assertThrows(IllegalArgumentException.class, () -> MasteryCatalog.CODEC.decode(b));
        } finally { b.release(); }
        var buffer = new FriendlyByteBuf(Unpooled.buffer());
        try {
            buffer.writeUUID(UUID.randomUUID()); buffer.writeBoolean(true); buffer.writeBoolean(false);
            buffer.writeUtf(""); buffer.writeVarInt(65);
            assertThrows(IllegalArgumentException.class, () -> MasterySnapshot.CODEC.decode(buffer));
        } finally { buffer.release(); }
    }
    private static <T> void roundTrip(StreamCodec<FriendlyByteBuf, T> codec, T value) {
        var buffer = new FriendlyByteBuf(Unpooled.buffer());
        try { codec.encode(buffer, value); assertEquals(value, codec.decode(buffer)); assertEquals(0, buffer.readableBytes()); }
        finally { buffer.release(); }
    }
}
