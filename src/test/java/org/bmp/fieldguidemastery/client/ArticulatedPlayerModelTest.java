package org.bmp.fieldguidemastery.client;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ArticulatedPlayerModelTest {
    @Test void bothSkinWidthsHaveRealElbowsKneesAndMatchingClothingJoints() {
        for(boolean slim:new boolean[]{false,true}) {
            var model=new ArticulatedPlayerModel(slim);
            for(var part:java.util.List.of(model.leftArm,model.rightArm,model.leftLeg,model.rightLeg,
                    model.leftSleeve,model.rightSleeve,model.leftPants,model.rightPants)) assertTrue(part.hasChild("lower"));
            assertNotSame(model.leftArm.getChild("lower"),model.leftSleeve.getChild("lower"));
        }
    }
    @Test void armorCopiesElbowAndKneeBendsFromThePreviewRig() {
        var model=new ArticulatedPlayerModel(true);
        var armor=new ArticulatedPlayerModel.ArticulatedArmorModel(1);
        model.leftArm.getChild("lower").xRot=-1.1f;model.rightLeg.getChild("lower").xRot=1.8f;
        model.copyPropertiesTo(armor);
        assertEquals(-1.1f,armor.leftArm.getChild("lower").xRot);
        assertEquals(1.8f,armor.rightLeg.getChild("lower").xRot);
        assertNotSame(model.leftArm.getChild("lower"),armor.leftArm.getChild("lower"));
    }
}
