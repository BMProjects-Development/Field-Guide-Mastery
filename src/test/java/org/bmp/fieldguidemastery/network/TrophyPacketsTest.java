package org.bmp.fieldguidemastery.network;

import io.netty.buffer.Unpooled;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import org.junit.jupiter.api.Test;
import java.util.UUID;
import java.util.List;
import org.bmp.fieldguidemastery.progress.TrophyRules;
import static org.junit.jupiter.api.Assertions.*;

class TrophyPacketsTest {
    @Test void bossIdentityAndResearchedWithoutTrophySurviveEveryRelevantPacket() {
        var boss = new EntryView("entity:minecraft/wither", "entity:minecraft/wither", "entity.minecraft.wither",
                false, 1, 123, 0, 1, 3, 0, 0, true, true);
        var def = new TrophyDefinition(boss.id(), boss.target(), boss.nameKey(), false, List.of("fieldguide:bosses"), true);
        assertTrue(def.undiscovered(8).boss());
        assertEquals(1, def.undiscovered(8).required());
        roundTrip(MasteryCatalog.CODEC, new MasteryCatalog(true, true, new TrophyRules(8, List.of(20, 100), .05, .04), List.of(), List.of(def)));
        roundTrip(MasterySnapshot.CODEC, new MasterySnapshot(UUID.randomUUID(), "Boss Hunter", true, true, boss.id(), "", 0, 0, List.of(boss)));
        roundTrip(TrophyComparePacket.CODEC, new TrophyComparePacket(UUID.randomUUID(), "Boss Hunter", mob, boss));
    }
    @Test void coinPacketsKeepMatchIdentitySidesAndWorldScores() {
        for(var phase:CoinState.Phase.values()) roundTrip(CoinState.CODEC,new CoinState(phase,false,UUID.randomUUID(),UUID.randomUUID(),"Соперник",
                phase==CoinState.Phase.LOBBY?null:plant,"Владелец",true,false,Long.MAX_VALUE,123,"mastery.coin.expired",phase==CoinState.Phase.FLIPPING?48:0,
                List.of(new CoinState.Player(UUID.randomUUID(),"Игрок",42,5)),List.of()));
        for(var action:CoinAction.Action.values()) roundTrip(CoinAction.CODEC,new CoinAction(action,UUID.randomUUID(),mob.id(),true));
    }
    @Test void tossSeedsAndLongerFlightsSurviveTransportIncludingRareOutcomes() {
        for(long seed:new long[]{1,-507,1968,4212,Long.MIN_VALUE}) {
            var profile=org.bmp.fieldguidemastery.game.CoinToss.profile(seed);
            roundTrip(CoinState.CODEC,new CoinState(CoinState.Phase.FLIPPING,false,UUID.randomUUID(),UUID.randomUUID(),"Друг",mob,"Владелец",
                    true,false,12,5,"",profile.ticks(),List.of(),List.of(),seed));
        }
        assertThrows(IllegalArgumentException.class,()->new CoinState(CoinState.Phase.FLIPPING,false,UUID.randomUUID(),UUID.randomUUID(),"",null,"",
                false,false,0,0,"",65,List.of(),List.of(),1));
    }
    private final EntryView mob = new EntryView("entity:minecraft/zombie", "entity:minecraft/zombie",
            "entity.minecraft.zombie", false, Long.MAX_VALUE, 1, 7, 3, 0, .05, .04);
    private final EntryView plant = new EntryView("block:minecraft/dandelion", "block:minecraft/dandelion",
            "block.minecraft.dandelion", true, 25, 1, 3, 3, 50, 0, 0);

    @Test void picturesKeepTheirIdentityColorTierAndLargeCounters() {
        roundTrip(TrophyChatPacket.CODEC, new TrophyChatPacket(UUID.randomUUID(), UUID.randomUUID(), "Игрок", mob));
        roundTrip(TrophyChatPacket.CODEC, new TrophyChatPacket(UUID.randomUUID(), UUID.randomUUID(), "Игрок", plant));
    }
    @Test void earnedEventsPreserveBothMobAndPlantMedals() {
        roundTrip(TrophyEarnedPacket.CODEC, new TrophyEarnedPacket(mob, true));
        roundTrip(TrophyEarnedPacket.CODEC, new TrophyEarnedPacket(mob, false));
        roundTrip(TrophyEarnedPacket.CODEC, new TrophyEarnedPacket(plant, true));
    }
    @Test void comparisonsSupportEarnedUnresearchedAndMissingOwnTrophies() {
        roundTrip(TrophyComparePacket.CODEC, new TrophyComparePacket(UUID.randomUUID(), "Игрок", mob, mob));
        roundTrip(TrophyComparePacket.CODEC, new TrophyComparePacket(UUID.randomUUID(), "Игрок", plant, null));
        var unresearched = new EntryView(mob.id(), mob.target(), mob.nameKey(), false, 2, 0, 0, 3, 3, 0, 0);
        roundTrip(TrophyComparePacket.CODEC, new TrophyComparePacket(UUID.randomUUID(), "Игрок", mob, unresearched));
    }
    @Test void allSocialActionsSurviveTheClientServerBoundary() {
        for (var action : new MasteryAction.Action[]{MasteryAction.Action.SHARE, MasteryAction.Action.TELL,
                MasteryAction.Action.BOAST, MasteryAction.Action.COMPARE}) {
            roundTrip(MasteryAction.CODEC, new MasteryAction(action, mob.id()));
        }
    }
    @Test void catalogKeepsNativeCategoryMembershipAndCustomServerRules() {
        var rules = new TrophyRules(5, List.of(20, 100, 700), .08, .03);
        var cat = new MasteryCatalog.CategoryView("mod:animals", "category.mod.fieldguide.animals", -2, "mod:textures/gui/animals.png");
        var def = new TrophyDefinition(mob.id(), mob.target(), mob.nameKey(), false, List.of(cat.id(), "mod:monsters"));
        roundTrip(MasteryCatalog.CODEC, new MasteryCatalog(true, false, rules, List.of(cat), List.of(def)));
        roundTrip(MasteryCatalog.CODEC, new MasteryCatalog(false, true, rules, List.of(), List.of()));
        var unseen = def.undiscovered(rules.practice());
        assertFalse(unseen.discovered());
        roundTrip(TrophyComparePacket.CODEC, new TrophyComparePacket(UUID.randomUUID(), "Игрок", mob, unseen));
    }
    @Test void oversizedCatalogPagesAreRejected() {
        var buffer = new FriendlyByteBuf(Unpooled.buffer());
        try {
            buffer.writeBoolean(true); buffer.writeBoolean(true); buffer.writeVarInt(3);
            buffer.writeVarInt(1); buffer.writeVarInt(10); buffer.writeDouble(.05); buffer.writeDouble(.04);
            buffer.writeVarInt(0); buffer.writeVarInt(65);
            assertThrows(IllegalArgumentException.class, () -> MasteryCatalog.CODEC.decode(buffer));
        } finally { buffer.release(); }
    }
    @Test void collectorMedalsKeepGoalsCountersAndOwnershipAcrossPackets() {
        var goal = new org.bmp.fieldguidemastery.progress.CollectionMilestones.Milestone(3, 25);
        var def = new TrophyDefinition(goal.id(), "fieldguidemastery:collection_cup", "mastery.medal.name", true,
                List.of(org.bmp.fieldguidemastery.progress.CollectionMilestones.CATEGORY));
        var locked = def.undiscovered(3);
        assertEquals(25, locked.required()); assertEquals(goal, locked.milestone()); assertEquals(0, locked.tier());
        var earned = new EntryView(def.id(), def.target(), def.nameKey(), true, 31, 123, 3, 25, 25, 0, 0, true);
        roundTrip(TrophyEarnedPacket.CODEC, new TrophyEarnedPacket(earned, true));
        roundTrip(TrophyComparePacket.CODEC, new TrophyComparePacket(UUID.randomUUID(), "Игрок", earned, locked));
        roundTrip(MasteryCatalog.CODEC, new MasteryCatalog(true, true, new TrophyRules(3, List.of(10,25), .05,.04),
                List.of(new MasteryCatalog.CategoryView("medals", "mastery.category.medals", 0, "fieldguidemastery:textures/gui/icons/trophy.png")), List.of(def)));
    }
    @Test void categoryMedalsKeepTheirScopeNameIconAndGoalAcrossPackets() {
        var goal = new org.bmp.fieldguidemastery.progress.CollectionMilestones.Milestone("pack:creatures/animals",2,37);
        var def = new TrophyDefinition(goal.id(), "pack:textures/gui/animals.png", "category.pack.animals", true,
                List.of(org.bmp.fieldguidemastery.progress.CollectionMilestones.CATEGORY, goal.category()));
        var earned = new EntryView(def.id(), def.target(), def.nameKey(), true, 37, 456, 2, 37, 37, 0, 0, true);
        roundTrip(TrophyEarnedPacket.CODEC, new TrophyEarnedPacket(earned,true));
        roundTrip(TrophyChatPacket.CODEC, new TrophyChatPacket(UUID.randomUUID(),UUID.randomUUID(),"Игрок",earned));
        roundTrip(MasteryCatalog.CODEC, new MasteryCatalog(true,true,new TrophyRules(3,List.of(10),.05,.04),List.of(),List.of(def)));
        assertEquals(goal, def.undiscovered(3).milestone());
    }
    private static <T> void roundTrip(StreamCodec<FriendlyByteBuf, T> codec, T value) {
        var buffer = new FriendlyByteBuf(Unpooled.buffer());
        try {
            codec.encode(buffer, value);
            assertEquals(value, codec.decode(buffer));
            assertEquals(0, buffer.readableBytes(), "The entire payload must be consumed");
        } finally { buffer.release(); }
    }
}
