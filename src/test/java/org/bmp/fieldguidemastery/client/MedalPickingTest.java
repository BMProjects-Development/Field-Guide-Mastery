package org.bmp.fieldguidemastery.client;

import org.junit.jupiter.api.Test;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import static org.junit.jupiter.api.Assertions.*;

class MedalPickingTest {
    @Test void headCanBeTappedFromFrontButIsOccludedByTheReverse() {
        assertTrue(MedalPicking.head(0,-2,0,0,false));
        assertTrue(MedalPicking.head(0,-2,0,0,true));
        assertFalse(MedalPicking.head(0,-2,180,0,false));
        assertTrue(MedalPicking.medal(0,-2,180,0));
    }
    @Test void tiltedHeadUsesTheSameTransformAsTheRenderedMedal() {
        var center=new Matrix4f().rotateX((float)Math.toRadians(-24)).rotateY((float)Math.toRadians(50))
                .transformPosition(new Vector3f(0,-2,6.5f));
        assertTrue(MedalPicking.head(center.x,center.y,50,-24,false));
    }
    @Test void frameAndEmptyCanvasDoNotActivateTheHead() {
        assertFalse(MedalPicking.head(12,0,0,0,false));
        assertFalse(MedalPicking.head(0,11,0,0,false));
        assertFalse(MedalPicking.medal(30,30,0,0));
    }
    @Test void wobblingMedalUsesRollInItsPickingTransform() {
        var center=new Matrix4f().rotateX((float)Math.toRadians(-24)).rotateY((float)Math.toRadians(50)).rotateZ((float)Math.toRadians(9))
                .transformPosition(new Vector3f(0,-2,6.5f));
        assertTrue(MedalPicking.head(center.x,center.y,50,-24,9,false));
        assertFalse(MedalPicking.head(0,-2,180,0,9,false));
        assertTrue(MedalPicking.medal(center.x,center.y,50,-24,9));
    }
}
