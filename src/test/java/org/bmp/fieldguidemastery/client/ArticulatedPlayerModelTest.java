package org.bmp.fieldguidemastery.client;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ArticulatedPlayerModelTest {
    @Test void bothSkinWidthsHaveRealElbowsKneesAndMatchingClothingJoints() {
        for(boolean slim:new boolean[]{false,true}) {
            var model=new ArticulatedPlayerModel(slim);
            for(var part:java.util.List.of(model.leftArm,model.rightArm,model.leftLeg,model.rightLeg,
                    model.leftSleeve,model.rightSleeve,model.leftPants,model.rightPants)) {
                assertTrue(part.hasChild("lower"));assertTrue(part.getChild("lower").hasChild("tip"));
            }
            assertNotSame(model.leftArm.getChild("lower"),model.leftSleeve.getChild("lower"));
            assertTrue(model.body.hasChild("waist"));assertTrue(model.jacket.hasChild("waist"));
        }
    }
    @Test void armorCopiesElbowAndKneeBendsFromThePreviewRig() {
        var model=new ArticulatedPlayerModel(true);
        var armor=new ArticulatedPlayerModel.ArticulatedArmorModel(1);
        model.leftArm.getChild("lower").xRot=-1.1f;model.rightLeg.getChild("lower").xRot=1.8f;
        model.body.getChild("waist").yRot=.13f;
        model.rightLeg.getChild("lower").getChild("tip").xRot=-.22f;
        model.copyPropertiesTo(armor);
        assertEquals(-1.1f,armor.leftArm.getChild("lower").xRot);
        assertEquals(1.8f,armor.rightLeg.getChild("lower").xRot);
        assertEquals(.13f,armor.body.getChild("waist").yRot);
        assertEquals(-.22f,armor.rightLeg.getChild("lower").getChild("tip").xRot);
        assertNotSame(model.leftArm.getChild("lower"),armor.leftArm.getChild("lower"));
    }
    @Test void supportingFootStaysOnTheSameFloorThroughoutArrivalAndIdle() {
        var model=new ArticulatedPlayerModel(false);
        for(int i=0;i<500;i++) {
            var frame=CharacterAnimation.sample(i/60f,-1,0);model.frame(frame);model.applyFrame();
            float lowest=-Float.MAX_VALUE;
            for(var leg:java.util.List.of(model.leftLeg,model.rightLeg)) {
                var pose=new com.mojang.blaze3d.vertex.PoseStack();leg.translateAndRotate(pose);
                leg.getChild("lower").translateAndRotate(pose);leg.getChild("lower").getChild("tip").translateAndRotate(pose);
                for(float x:new float[]{-2,2})for(float z:new float[]{-2,2})
                    lowest=Math.max(lowest,pose.last().pose().transformPosition(new org.joml.Vector3f(x/16,2/16f,z/16)).y);
            }
            var expected=new org.joml.Quaternionf().rotationZYX(frame.torso().hipRoll(),frame.torso().hipYaw(),frame.lean()*.28f)
                    .mul(new org.joml.Quaternionf().rotationZYX(frame.leftLeg().z(),frame.leftLeg().y(),frame.leftLeg().x()));
            var actual=new org.joml.Quaternionf().rotationZYX(model.leftLeg.zRot,model.leftLeg.yRot,model.leftLeg.xRot);
            assertEquals(1,Math.abs(expected.dot(actual)),.00001,"Quaternion roundtrip");
            assertEquals(1.5f,lowest+frame.lowering()/.9375f,.002,"Foot floated through the floor at "+frame.time()+" lowering="+frame.lowering()+" lowest="+lowest);
        }
    }
}
