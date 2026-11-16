package org.bmp.fieldguidemastery.progress;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ResearchHoldTest {
    @Test void elapsedTimeAloneDoesNotCompleteAnAbandonedHold() {
        var hold = new ResearchHold("entity:pack/moth", 10, 160, "minecraft:overworld");
        assertFalse(hold.complete(170, "minecraft:overworld"));
        hold.touch(170); assertFalse(hold.complete(170, "minecraft:overworld"));
    }
    @Test void timelyHeartbeatsAllowCompletionOnlyAfterTheWholeDuration() {
        var hold = new ResearchHold("entity:pack/moth", 10, 160, "minecraft:overworld");
        for (long tick = 10; tick < 170; tick += 5) { hold.touch(tick); assertFalse(hold.complete(tick, "minecraft:overworld")); }
        hold.touch(170); assertTrue(hold.complete(170, "minecraft:overworld"));
        assertEquals(0, hold.remaining(170));
        assertFalse(hold.complete(170, "minecraft:the_nether"));
    }
    @Test void missingHeartbeatsOrStaleCompletionCannotResurrectResearch() {
        var hold = new ResearchHold("entry", 10, 20, "world"); hold.touch(20);
        assertFalse(hold.valid(41, "world")); hold.touch(41); assertFalse(hold.complete(41, "world"));
        assertFalse(hold.valid(9, "world"));
    }
}
