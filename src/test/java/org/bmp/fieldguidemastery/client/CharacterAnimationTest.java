package org.bmp.fieldguidemastery.client;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class CharacterAnimationTest {
    @Test void riseUsesBentJointsAndTransfersWeightBeforeStanding() {
        var seated=CharacterAnimation.sample(0,-1,0);
        var transfer=CharacterAnimation.sample(1.55f,-1,0);
        var standing=CharacterAnimation.sample(4,-1,0);
        assertTrue(seated.leftLeg().bend()>2);
        assertTrue(Math.abs(seated.leftArm().bend())>.8);
        assertTrue(transfer.lean()>.3);
        assertNotEquals(transfer.leftLeg(),transfer.rightLeg());
        assertTrue(standing.leftLeg().bend()<.2);
        assertTrue(seated.lowering()>standing.lowering()+.15);
    }
    @Test void clipTransitionsHaveNoPoseJumpsAndStayWithinJointLimits() {
        for(float time:new float[]{.45f,1,1.55f,2.1f,2.7f}) {
            var before=CharacterAnimation.sample(time-.0001f,-1,0);
            var after=CharacterAnimation.sample(time+.0001f,-1,0);
            assertEquals(before.lean(),after.lean(),.001);
            assertEquals(before.leftLeg().bend(),after.leftLeg().bend(),.001);
            assertEquals(before.leftArm().x(),after.leftArm().x(),.001);
        }
        for(int i=0;i<1200;i++) {
            var frame=CharacterAnimation.sample(i/120f,-1,120);
            assertTrue(Float.isFinite(frame.lowering()));assertTrue(frame.lowering()>=-.05 && frame.lowering()<=.65);
            for(var limb:new CharacterAnimation.Limb[]{frame.leftLeg(),frame.rightLeg(),frame.leftArm(),frame.rightArm()})
                assertTrue(Math.abs(limb.bend())<Math.PI);
        }
    }
    @Test void idleAndReactionMoveJointsWithoutRestartingTheRise() {
        var idle=CharacterAnimation.sample(10,-1,0);
        var breathing=CharacterAnimation.sample(10.5f,-1,0);
        var reaction=CharacterAnimation.sample(10,.12f,0);
        assertNotEquals(idle.leftArm(),breathing.leftArm());
        assertTrue(Math.abs(reaction.nod()-idle.nod())>.05);
        assertEquals(idle.leftLeg(),reaction.leftLeg());
    }
    @Test void spineTransfersWeightAndPoseVelocityIsContinuousAcrossClips() {
        var left=CharacterAnimation.sample(1,-1,0).torso();
        var right=CharacterAnimation.sample(1.55f,-1,0).torso();
        assertTrue(left.shiftX()<0 && right.shiftX()>0);
        assertTrue(left.twist()<0 && right.twist()>0);
        assertNotEquals(left.leftShoulder(),left.rightShoulder());
        float h=.001f;
        for(float time:new float[]{.45f,1,1.55f,2.1f,2.7f,3.25f,3.9f}) {
            var a=CharacterAnimation.sample(time-h,-1,0);var b=CharacterAnimation.sample(time,-1,0);var c=CharacterAnimation.sample(time+h,-1,0);
            assertEquals((b.lean()-a.lean())/h,(c.lean()-b.lean())/h,.035,"Spine stops/jerks at "+time);
            assertEquals((b.leftArm().x()-a.leftArm().x())/h,(c.leftArm().x()-b.leftArm().x())/h,.045,"Arm stops/jerks at "+time);
        }
    }
}
