package org.bmp.fieldguidemastery.progress;

import org.junit.jupiter.api.Test;
import java.util.List;
import java.util.Map;
import static org.junit.jupiter.api.Assertions.*;

class BossRulesTest {
    @Test void researchDoesNotAwardATrophyUntilThreeConfirmedVictories() {
        var p = new EntryProgress(); p.discovered = true;
        p.recordAction(); p.researchedAt = 123;
        assertEquals(0, BossRules.tier(p, 7));
        p.recordAction(); assertEquals(0, BossRules.tier(p, 7));
        p.recordAction(); assertEquals(1, BossRules.tier(p, 7));
        p.actions = 4; assertEquals(1, BossRules.tier(p, 7));
        p.actions = 5; assertEquals(2, BossRules.tier(p, 7));
        p.researchedAt = 0; assertEquals(0, BossRules.tier(p, 7));
    }
    @Test void laterRanksFollowBossRulesAndRespectTheConfiguredNumberOfRanks() {
        var p = new EntryProgress(); p.discovered = true; p.researchedAt = 1;
        for (int rank = 1; rank <= 10; rank++) {
            p.actions = BossRules.required(rank) - 1;
            assertEquals(rank - 1, BossRules.tier(p, 10));
            p.actions++; assertEquals(rank, BossRules.tier(p, 10));
        }
        p.actions = Long.MAX_VALUE;
        assertEquals(3, BossRules.tier(p, 3));
    }
    @Test void researchAloneDoesNotCountForCollectionMedalsAndBossRanksUseTheirOwnThresholds() {
        var boss = new EntryProgress(); boss.discovered = true; boss.researchedAt = 1; boss.actions = 1;
        var mob = new EntryProgress(); mob.discovered = true; mob.researchedAt = 1; mob.actions = 10;
        var groups = Map.of("", List.of("boss", "mob"), "bosses", List.of("boss"));
        var progress = Map.of("boss", boss, "mob", mob);
        var counts = CollectionMilestones.countByScope(groups, progress, new int[]{10, 25}, "boss"::equals);
        assertEquals(List.of(0, 1, 1, 0), counts.get(""));
        assertEquals(List.of(0, 0, 0, 0), counts.get("bosses"));
        boss.actions = 5;
        counts = CollectionMilestones.countByScope(groups, progress, new int[]{10, 25}, "boss"::equals);
        assertEquals(List.of(0, 2, 2, 0), counts.get(""));
        assertEquals(List.of(0, 1, 1, 0), counts.get("bosses"));
    }
}
