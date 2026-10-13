package org.bmp.fieldguidemastery.client;

import org.joml.Matrix4f;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class MedalRackInteractionTest {
    @Test void hitTargetsFollowRenderedPendantsAtEveryJournalScale() {
        for(float scale:new float[]{.6f,.9f,1}) {
            var interaction=new MedalRackInteraction();var gui=new Matrix4f().scaling(scale,scale,1);
            interaction.beginFrame(gui);
            interaction.register(2,"medal",new Matrix4f(gui).translate(120,80,500).rotateZ(.4f).scale(800,800,-120));
            var hit=interaction.hits().getFirst();
            assertEquals(120-(float)Math.sin(.4)*18.4f,hit.x(),.001);
            assertEquals(80+(float)Math.cos(.4)*18.4f,hit.y(),.001);
            assertEquals(hit,interaction.hit(hit.x(),hit.y()));
            assertNull(interaction.hit(hit.x()+80,hit.y()));
            assertTrue(interaction.press(hit.x(),hit.y()));assertEquals("medal",interaction.selected());
        }
    }
    @Test void clicksNudgeOnlyTheTargetAndDragsReleaseIntoDampedMotion() {
        var interaction=new MedalRackInteraction();
        interaction.suspension.advance(CharacterAnimation.sample(2,-1,0));
        interaction.beginFrame(new Matrix4f());
        interaction.register(1,"rabbit",new Matrix4f().translation(100,70,500).scale(800,800,-120));
        var hit=interaction.hits().getFirst();
        assertFalse(interaction.press(20,20));
        assertTrue(interaction.press(hit.x(),hit.y()));assertTrue(interaction.release());
        for(int i=1;i<=12;i++)interaction.suspension.advance(CharacterAnimation.sample(2+i/120f,-1,0));
        assertTrue(interaction.suspension.pitch(1)<-.15);
        assertTrue(interaction.suspension.pitch(0)>-.05);
        assertTrue(interaction.press(hit.x(),hit.y()));interaction.drag(hit.x()+80,hit.y()-60);
        for(int i=13;i<=120;i++)interaction.suspension.advance(CharacterAnimation.sample(2+i/120f,-1,0));
        assertTrue(interaction.suspension.roll(1)<-.5);
        assertTrue(interaction.suspension.pitch(1)<-.5);
        assertFalse(interaction.release());assertFalse(interaction.holding());
        for(int i=121;i<=480;i++)interaction.suspension.advance(CharacterAnimation.sample(2+i/120f,-1,0));
        assertTrue(Math.abs(interaction.suspension.roll(1))<.03);
        assertTrue(interaction.suspension.pitch(1)>-.08);
        interaction.reset();interaction.suspension.advance(CharacterAnimation.sample(7,-1,0));
        assertEquals(0,interaction.suspension.roll(1));
    }
    @Test void equipmentUpdatesCancelAHeldPendantIfAnotherMedalTakesItsPlace() {
        var interaction=new MedalRackInteraction();
        interaction.beginFrame(new Matrix4f());
        interaction.register(0,"rabbit",new Matrix4f().translation(100,70,500).scale(800,800,-120));
        var hit=interaction.hits().getFirst();assertTrue(interaction.press(hit.x(),hit.y()));
        interaction.drag(hit.x()+50,hit.y());assertTrue(interaction.holding());
        interaction.beginFrame(new Matrix4f());
        interaction.register(0,"zombie",new Matrix4f().translation(100,70,500).scale(800,800,-120));
        interaction.endFrame();assertFalse(interaction.holding());
    }
}
