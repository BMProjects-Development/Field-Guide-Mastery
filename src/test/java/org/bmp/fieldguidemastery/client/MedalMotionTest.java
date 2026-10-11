package org.bmp.fieldguidemastery.client;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class MedalMotionTest {
    @Test void tossReturnsToTheSameFaceAndEmitsExactlyOneLanding() {
        var motion=new MedalMotion(); float start=motion.yaw(); motion.toss();
        for(int i=0;i<10;i++) motion.advance(.05f,false);
        assertTrue(motion.lift()>.8);
        for(int i=0;i<20;i++) motion.advance(.05f,false);
        assertEquals(start+360,motion.yaw(),.01);
        assertEquals(-8,motion.pitch(),.01); assertEquals(0,motion.lift());
        assertTrue(motion.takeLanding()); assertFalse(motion.takeLanding());
    }
    @Test void flipShowsTheReverseAndGrabbingCancelsATossWithoutALanding() {
        var motion=new MedalMotion(); float start=motion.yaw(); motion.flip();
        for(int i=0;i<20;i++) motion.advance(.05f,false);
        assertEquals(start+180,motion.yaw(),.01);
        motion.toss(); motion.advance(.05f,false); motion.grab();
        float grabbed=motion.yaw();
        for(int i=0;i<30;i++) motion.advance(.05f,true);
        assertEquals(grabbed,motion.yaw(),.01); assertEquals(0,motion.lift());
        assertFalse(motion.takeLanding());
    }
    @Test void turningHasBoundedHeadLagAndSettlesAfterRelease() {
        var motion = new MedalMotion();
        motion.drag(90, 30); motion.advance(.05f, true);
        assertTrue(motion.headY() < 0);
        assertTrue(Math.abs(motion.headY()) <= 12);
        float releaseYaw = motion.yaw();
        for (int i = 0; i < 400; i++) motion.advance(.02f, false);
        assertTrue(motion.yaw() > releaseYaw);
        assertEquals(0, motion.headX(), .001);
        assertEquals(0, motion.headY(), .001);
    }
    @Test void inspectionAllowsFullTurnsButBoundsTiltAndResetsCleanly() {
        var motion = new MedalMotion();
        for (int i=0;i<100;i++) { motion.drag(1000, 1000); motion.advance(.02f, true); }
        assertTrue(motion.yaw() > 360);
        assertEquals(-65, motion.pitch());
        assertTrue(Math.abs(motion.headX()) <= 10 && Math.abs(motion.headY()) <= 12);
        motion.reset();
        assertEquals(-18, motion.yaw()); assertEquals(-8, motion.pitch());
        assertEquals(0, motion.headX()); assertEquals(0, motion.headY());
    }
    @Test void springIsStableAcrossFrameRatesAndLongFrames() {
        var fast = new MedalMotion(); var slow = new MedalMotion();
        fast.drag(40, 20); slow.drag(40, 20);
        for (int i=0;i<240;i++) fast.advance(1f/120, false);
        for (int i=0;i<40;i++) slow.advance(.05f, false);
        assertEquals(fast.yaw(),slow.yaw(),.01);
        assertEquals(fast.headY(),slow.headY(),.001);
        slow.advance(200, false);
        assertTrue(Float.isFinite(slow.headX()) && Float.isFinite(slow.yaw()));
    }
}
