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
    @Test void catchesRespectTheWindowAndSettleWithoutAnotherLanding() {
        var motion=new MedalMotion();
        assertEquals(MedalMotion.Catch.NONE,motion.catchToss());
        motion.toss(); motion.advance(.05f,false);
        assertEquals(MedalMotion.Catch.NONE,motion.catchToss());
        for(int i=0;i<5;i++) motion.advance(.05f,false);
        float before=motion.lift();
        assertEquals(MedalMotion.Catch.CAUGHT,motion.catchToss());
        assertEquals(before,motion.lift(),.001); // Catching must not teleport back to the stand.
        assertFalse(motion.airborne());
        assertEquals(MedalMotion.Catch.NONE,motion.catchToss());
        for(int i=0;i<40;i++) motion.advance(.05f,false);
        assertEquals(0,motion.lift()); assertFalse(motion.takeLanding());
        assertEquals(-8,motion.pitch(),.01);
        motion.toss();
        for(int i=0;i<14;i++) motion.advance(.05f,false);
        assertEquals(MedalMotion.Catch.PERFECT,motion.catchToss());
        motion.grab();
        for(int i=0;i<40;i++) motion.advance(.05f,false);
        assertEquals(0,motion.lift()); assertFalse(motion.takeLanding());
    }
    @Test void fullTurnsChimeOnceButScriptedFlipsAndTossesDoNot() {
        var motion=new MedalMotion();
        for(int i=0;i<4;i++) motion.drag(1000,0);
        assertTrue(motion.takeSpin()); assertFalse(motion.takeSpin());
        motion.flip(); for(int i=0;i<20;i++) motion.advance(.05f,false);
        assertFalse(motion.takeSpin());
        motion.toss(); for(int i=0;i<20;i++) motion.advance(.05f,false);
        assertFalse(motion.takeSpin());
    }
    @Test void attentionAndRepeatedTouchesAreBoundedAndRelaxWhenLeftAlone() {
        var motion=new MedalMotion();
        motion.lookAt(100,100,true);
        for(int i=0;i<60;i++) { motion.poke(100,100,true); motion.advance(.05f,false); }
        assertTrue(Math.abs(motion.roll())<=9 && Math.abs(motion.bob())<=2);
        assertTrue(Math.abs(motion.headX())<=10 && Math.abs(motion.headY())<=12);
        assertTrue(motion.glow()>0);
        motion.lookAt(0,0,false);
        for(int i=0;i<160;i++) motion.advance(.05f,false);
        assertEquals(0,motion.roll(),.001); assertEquals(0,motion.bob(),.001);
        assertEquals(0,motion.headX(),.001); assertEquals(0,motion.headY(),.001);
        assertEquals(0,motion.glow(),.001); assertEquals(1,motion.headScale(),.001);
    }
    @Test void flickVelocityUsesInputTimeAndHoldingStopsTheSpin() {
        var fast=new MedalMotion(); var slow=new MedalMotion();
        fast.drag(10,0,.01f); slow.drag(50,0,.05f);
        float fastStart=fast.yaw(),slowStart=slow.yaw();
        fast.release(true); slow.release(true);
        for(int i=0;i<40;i++) { fast.advance(.05f,false); slow.advance(.05f,false); }
        assertEquals(fast.yaw()-fastStart,slow.yaw()-slowStart,.001);
        slow.release(false); float held=slow.yaw(); slow.advance(.05f,false);
        assertEquals(held,slow.yaw());
        var wiggle=new MedalMotion();
        for(int i=0;i<10;i++) { wiggle.drag(100,0); wiggle.drag(-100,0); }
        assertFalse(wiggle.takeSpin());
    }
}
