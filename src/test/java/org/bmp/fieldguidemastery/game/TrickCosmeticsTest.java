package org.bmp.fieldguidemastery.game;

import org.junit.jupiter.api.Test;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

class TrickCosmeticsTest {
    private List<TrickRecords.Best> best(TrickRun.Mode mode,int score) {
        var result=new ArrayList<>(List.of(TrickRecords.EMPTY,TrickRecords.EMPTY,TrickRecords.EMPTY));
        result.set(mode.ordinal(),new TrickRecords.Best(score,0,0)); return result;
    }
    @Test void eachEffectHasItsOwnRecordAndAnyModeCanUnlockItAtTheBoundary() {
        for(var mode:TrickRun.Mode.values()) {
            Set<Integer> thresholds=new HashSet<>();
            for(int effect=1;effect<TrickCosmetics.COUNT;effect++) {
                int score=TrickCosmetics.required(effect,mode); assertTrue(thresholds.add(score));
                assertFalse(TrickCosmetics.unlocked(effect,best(mode,score-1)));
                assertTrue(TrickCosmetics.unlocked(effect,best(mode,score)));
            }
        }
    }
    @Test void progressUsesTheBestEligibleModeAndDifferentTargetsProduceDifferentPercentages() {
        var records=List.of(new TrickRecords.Best(30,0,0),new TrickRecords.Best(20,0,0),new TrickRecords.Best(40,0,0));
        Set<Float> percentages=new HashSet<>();
        for(int effect=1;effect<TrickCosmetics.COUNT;effect++) {
            float progress=TrickCosmetics.progress(effect,records);
            assertTrue(percentages.add(progress)); assertEquals(40f/TrickCosmetics.required(effect,TrickRun.Mode.CATCH),progress,.0001);
        }
        assertEquals(1,TrickCosmetics.unlockedCount(records)); assertEquals(60,TrickCosmetics.nextScore(TrickRun.Mode.CATCH,records));
        assertEquals(0,TrickCosmetics.nextScore(TrickRun.Mode.CATCH,best(TrickRun.Mode.CATCH,800)));
    }
}
