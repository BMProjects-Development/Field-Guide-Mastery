package org.bmp.fieldguidemastery.client;

import net.minecraft.client.gui.GuiGraphics;
import java.util.ArrayList;
import java.util.List;

/** Small, bounded GUI particles; never added to the world. */
final class TrophyToyEffects {
    private record Spark(float x, float y, float vx, float vy, int color, boolean leaf) {}
    private final List<Spark> sparks = new ArrayList<>();
    private record Trail(float x, float y, int color, float born) {}
    private final List<Trail> trail = new ArrayList<>();
    private float age, clock, lastTrail = -1;
    private float ringX, ringY, ringRadius;
    void burst(float x, float y, int color, boolean leaves) {
        sparks.clear(); age=0; ringRadius=0;
        for (int i=0;i<12;i++) {
            double angle=i*Math.PI*2/12;
            float speed=24+(i%3)*9;
            sparks.add(new Spark(x,y,(float)Math.cos(angle)*speed,(float)Math.sin(angle)*speed-12,
                    leaves ? (i%2==0?0xA8C97D:0x6EAB78) : (i%3==0?0xF5E5B5:color & 0xFFFFFF),leaves));
        }
    }
    void ring(float x, float y, int color, float radius, boolean perfect) {
        burst(x,y,color,false); ringX=x; ringY=y; ringRadius=radius;
        if (!perfect) sparks.clear();
    }
    void trail(float x, float y, int color) {
        if (clock-lastTrail<.035f) return;
        lastTrail=clock;
        if (trail.size()>=10) trail.removeFirst();
        trail.add(new Trail(x,y,color & 0xFFFFFF,clock));
    }
    void advance(float seconds) {
        float dt=Math.clamp(seconds,0,.05f); age+=dt; clock+=dt;
        if(age>=.65f) { sparks.clear(); ringRadius=0; }
        trail.removeIf(p->clock-p.born>.24f);
    }
    void clear() { sparks.clear(); trail.clear(); age=clock=ringRadius=0; lastTrail=-1; }
    void render(GuiGraphics g) {
        g.pose().pushPose(); g.pose().translate(0,0,400);
        for(var p:trail) {
            int c=Math.round(120*(1-(clock-p.born)/.24f))<<24 | p.color;
            int x=Math.round(p.x),y=Math.round(p.y);
            g.fill(x,y,x+2,y+2,c);
        }
        if(ringRadius>0) {
            float radius=ringRadius+age*22;
            int c=Math.round(150*(1-age/.65f))<<24 | 0xF5E5B5;
            for(int i=0;i<24;i++) {
                double angle=i*Math.PI*2/24;
                int x=Math.round(ringX+(float)Math.cos(angle)*radius),y=Math.round(ringY+(float)Math.sin(angle)*radius*.45f);
                g.fill(x,y,x+2,y+1,c);
            }
        }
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
