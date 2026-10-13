package org.bmp.fieldguidemastery.client;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class MedalSuspensionTest {
    @Test void pendantsFollowTurningWithLagAndSettleAfterRelease() {
        var motion=new MedalSuspension();
        for(int i=0;i<60;i++)motion.advance(CharacterAnimation.sample(5+i/60f,-1,200));
        assertTrue(Math.abs(motion.roll(0))>.05);
        assertNotEquals(motion.roll(0),motion.roll(5));
        float turning=Math.abs(motion.roll(0));
        for(int i=60;i<240;i++)motion.advance(CharacterAnimation.sample(5+i/60f,-1,0));
        assertTrue(Math.abs(motion.roll(0))<turning*.3);
    }
    @Test void frameRateDoesNotChangeTheBuildAndPendantsNeverPenetrateClothing() {
        var slow=simulate(30);var fast=simulate(144);
        for(int i=0;i<6;i++) {
            assertEquals(slow.roll(i),fast.roll(i),.012);
            assertEquals(slow.pitch(i),fast.pitch(i),.012);
        }
        var motion=new MedalSuspension();
        for(int i=0;i<1200;i++) {
            motion.advance(CharacterAnimation.sample(i/120f,-1,i<600?240:-240));
            for(int slot=0;slot<6;slot++) {
                assertTrue(motion.pitch(slot)<=-.006f && motion.pitch(slot)>=-.38f);
                assertTrue(Math.abs(motion.roll(slot))<=.3f);
            }
        }
        motion.advance(CharacterAnimation.sample(0,-1,0));assertEquals(0,motion.roll(0));
    }
    private static MedalSuspension simulate(int fps) {
        var motion=new MedalSuspension();
        for(int i=0;i<=fps*3;i++)motion.advance(CharacterAnimation.sample(i/(float)fps,-1,i<fps?180:0));
        return motion;
    }
}
