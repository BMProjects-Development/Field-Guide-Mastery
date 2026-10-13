package org.bmp.fieldguidemastery.client;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class CharacterViewTest {
    @Test void closeInspectionZoomsFarBeyondFullBodyAndCanBePanned() {
        var view=new CharacterView();view.scroll(100);
        for(int i=0;i<240;i++) view.advance(1f/60,0,0,false);
        assertEquals(3.5,view.zoom(),.001);assertTrue(view.focusHeight()>1.4);
        view.pan(40,-35);assertEquals(40,view.panX());assertEquals(-35,view.panY());
        view.reset();assertEquals(1,view.zoom());assertEquals(0,view.panX());assertEquals(0,view.panY());
    }
    @Test void draggingFollowsThePointerAndTiltRemainsBounded() {
        var view=new CharacterView();float initial=view.yaw();view.grab();view.drag(50,50,.05f);
        assertTrue(view.yaw()>initial);assertTrue(view.pitch()<0);
        view.drag(0,10000,.05f);assertEquals(-35,view.pitch());
        view.release(false);float released=view.yaw();view.advance(.05f,0,0,false);assertEquals(released,view.yaw());
    }
    @Test void zoomLimitsAndIdleGazeRemainStableUnderExtremeInput() {
        var view=new CharacterView();view.scroll(-10000);
        for(int i=0;i<240;i++) view.advance(1f/60,100,-100,true);
        assertEquals(.65,view.zoom(),.001);assertTrue(Math.abs(view.lookX())<=12.001);assertTrue(Math.abs(view.lookY())<=14.001);
        for(int i=0;i<240;i++) view.advance(1f/60,0,0,false);
        assertEquals(0,view.lookX(),.001);assertEquals(0,view.lookY(),.001);
    }
    @Test void extremeTiltsOrbitTheFocusAndNeverGoBehindTheJournalBackground() {
        for(float tilt:new float[]{-35,0,35})for(float turn:new float[]{0,90,180,270}) {
            var view=new CharacterView();view.grab();view.drag((turn+12)/.6f,-tilt/.4f,.05f);
            for(float zoom:new float[]{.65f,1,3.5f}) {
                float focus=zoom<2?.86f:1.64f;
                var transform=view.transform(91,97,52*zoom,focus);
                var anchor=transform.transformPosition(new org.joml.Vector3f(0,focus,0));
                assertEquals(91,anchor.x,.001);assertEquals(97,anchor.y,.001);
                for(float x:new float[]{-.8f,.8f})for(float y:new float[]{0,2.1f})for(float z:new float[]{-.6f,.6f}) {
                    var corner=transform.transformPosition(new org.joml.Vector3f(x,y,z));
                    assertTrue(corner.z>0 && corner.z<1000,"Avatar was obscured by GUI depth at tilt "+tilt);
                }
            }
        }
    }
}
