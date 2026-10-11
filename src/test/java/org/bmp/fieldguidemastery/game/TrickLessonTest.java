package org.bmp.fieldguidemastery.game;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class TrickLessonTest {
    @Test void videoDemonstrationsActuallySucceedUnderTheGameRules() {
        for(var mode:TrickRun.Mode.values()) {
            var lesson=new TrickLesson(mode);
            for(int i=0;i<lesson.length();i++) lesson.advance();
            assertEquals(0,lesson.run().misses(),mode.toString());
            if(mode==TrickRun.Mode.BALANCE) {
                assertFalse(lesson.run().finished()); assertTrue(lesson.run().perfects()>120);
                assertTrue(Math.abs(lesson.run().tilt())<.1);
            } else { assertEquals(1,lesson.run().successes(),mode.toString()); assertEquals(1,lesson.run().perfects(),mode.toString()); }
        }
    }
    @Test void seekingAndLoopingKeepTheCursorAndMedalInSync() {
        for(var mode:TrickRun.Mode.values()) {
            var played=new TrickLesson(mode); var scrubbed=new TrickLesson(mode);
            for(int i=0;i<100;i++) played.advance(); scrubbed.seek(100);
            assertEquals(played.input(),scrubbed.input()); assertEquals(played.run().angle(),scrubbed.run().angle());
            assertEquals(played.run().tilt(),scrubbed.run().tilt()); assertEquals(played.run().score(),scrubbed.run().score());
            scrubbed.seek(Integer.MAX_VALUE); assertEquals(scrubbed.length(),scrubbed.frame());
            scrubbed.advance(); assertEquals(1,scrubbed.frame());
            var first=new TrickLesson(mode); first.advance(); assertEquals(first.input(),scrubbed.input());
            scrubbed.seek(-10); assertEquals(0,scrubbed.frame());
        }
    }
}
