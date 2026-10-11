package org.bmp.fieldguidemastery.client;

import net.minecraft.client.gui.GuiGraphics;
import java.util.ArrayList;
import java.util.List;

/** Small, bounded GUI particles; never added to the world. */
final class TrophyToyEffects {
    private record Spark(float x, float y, float vx, float vy, int color, boolean leaf) {}
    private final List<Spark> sparks = new ArrayList<>();
    private float age;
    void burst(float x, float y, int color, boolean leaves) {
        sparks.clear(); age=0;
        for (int i=0;i<12;i++) {
            double angle=i*Math.PI*2/12;
            float speed=24+(i%3)*9;
            sparks.add(new Spark(x,y,(float)Math.cos(angle)*speed,(float)Math.sin(angle)*speed-12,
                    leaves ? (i%2==0?0xA8C97D:0x6EAB78) : (i%3==0?0xF5E5B5:color & 0xFFFFFF),leaves));
        }
    }
    void advance(float seconds) { age+=Math.clamp(seconds,0,.05f); if(age>=.65f) sparks.clear(); }
    void clear() { sparks.clear(); age=0; }
    void render(GuiGraphics g) {
        if(sparks.isEmpty()) return;
        g.pose().pushPose(); g.pose().translate(0,0,400);
        for(var p:sparks) {
            int x=Math.round(p.x+p.vx*age),y=Math.round(p.y+p.vy*age+30*age*age);
            int c=Math.round(220*(1-age/.65f))<<24 | p.color;
            int size=p.leaf?2:1;
            g.fill(x-size,y,x+size+1,y+1,c);
            g.fill(x,y-size,x+1,y+size+1,c);
        }
        g.pose().popPose();
    }
}
