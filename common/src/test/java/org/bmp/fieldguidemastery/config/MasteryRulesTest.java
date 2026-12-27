package org.bmp.fieldguidemastery.config;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class MasteryRulesTest {
    @Test
    void scaledThresholdsRemainStrictlyIncreasingAfterRounding() {
        assertEquals(List.of(1, 2, 3), MasteryRules.scale(List.of(1, 2, 3), 0.01));
        assertEquals(List.of(5, 13, 15), MasteryRules.scale(List.of(2, 5, 6), 2.5));
    }

    @Test
    void scalingReservesRoomForHigherRanksAtTheIntegerLimit() {
        assertEquals(List.of(Integer.MAX_VALUE - 1, Integer.MAX_VALUE),
                MasteryRules.scale(List.of(Integer.MAX_VALUE - 1, Integer.MAX_VALUE), 100));
    }
}
