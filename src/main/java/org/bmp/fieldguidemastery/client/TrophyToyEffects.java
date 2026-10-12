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
    private int style;
    private float ringX, ringY, ringRadius;
    void style(int value) { style = Math.clamp(value,0,7); }
    private float trailLife() { return style==3 || style==7 ? .48f : style==2 || style==6 ? .36f : .24f; }
    void burst(float x, float y, int color, boolean leaves) {
        sparks.clear(); age=0; ringRadius=0;
        boolean foliage=leaves || style==4;
        int count=style==6 || style==7?18:12;
        for (int i=0;i<count;i++) {
            double angle=i*Math.PI*2/count;
            float speed=(style==1?34:24)+(i%3)*9;
            sparks.add(new Spark(x,y,(float)Math.cos(angle)*speed,(float)Math.sin(angle)*speed-12,
                    foliage ? (i%2==0?0xA8C97D:0x6EAB78) : (i%3==0?0xF5E5B5:color & 0xFFFFFF),foliage));
        }
    }
    void ring(float x, float y, int color, float radius, boolean perfect) {
        burst(x,y,color,false); ringX=x; ringY=y; ringRadius=radius;
        if (!perfect) sparks.clear();
    }
    void trail(float x, float y, int color) {
        if (clock-lastTrail<.035f) return;
        lastTrail=clock;
        if (trail.size()>=24) trail.removeFirst();
        trail.add(new Trail(x,y,color & 0xFFFFFF,clock));
    }
    void advance(float seconds) {
        float dt=Math.clamp(seconds,0,.05f); age+=dt; clock+=dt;
        if(age>=.65f) { sparks.clear(); ringRadius=0; }
        trail.removeIf(p->clock-p.born>trailLife());
    }
    void clear() { sparks.clear(); trail.clear(); age=clock=ringRadius=0; lastTrail=-1; }
    void render(GuiGraphics g) {
        g.pose().pushPose(); g.pose().translate(0,0,400);
        for(var p:trail) {
            float life=1-(clock-p.born)/trailLife();
            int c=Math.round(160*life)<<24 | p.color;
            int x=Math.round(p.x),y=Math.round(p.y);
            float t=clock-p.born;
            if(style==2 || style==6) {
                y+=Math.round(Math.sin(p.born*25)*4);
                g.fill(x,y,x+2,y+2,c);
                g.fill(x,y-6,x+1,y-4,(Math.round(80*life)<<24)|p.color);
            } else if(style==4) leaf(g,x,y+Math.round(t*12),c);
            else if(style==5) diamond(g,x,y,2,c);
            else if(style==3 || style==7) star(g,x,y,style==7?3:2,c);
            else g.fill(x,y,x+(style==1?3:2),y+2,c);
        }
        if(ringRadius>0) {
            float radius=ringRadius+age*22;
            int c=Math.round(150*(1-age/.65f))<<24 | (style==0?0xF5E5B5:TrickEffectsScreen.color(style,0xFFF5E5B5)&0xFFFFFF);
            for(int i=0;i<24;i++) {
                double angle=i*Math.PI*2/24+(style==6?age*4:0);
                float r=style==6?radius*(.4f+i/40f):radius;
                int x=Math.round(ringX+(float)Math.cos(angle)*r),y=Math.round(ringY+(float)Math.sin(angle)*r*.45f);
                if(style==5) diamond(g,x,y,1,c);
                else if(style==7 && i%3==0) star(g,x,y,3,c);
                else if(style==4 && i%3==0) leaf(g,x,y,c);
                else if(style!=4) g.fill(x,y,x+2,y+1,c);
            }
        }
        for(var p:sparks) {
            int x=Math.round(p.x+p.vx*age),y=Math.round(p.y+p.vy*age+30*age*age);
            int c=Math.round(220*(1-age/.65f))<<24 | p.color;
            if(p.leaf) leaf(g,x,y,c);
            else if(style==5) diamond(g,x,y,2,c);
            else star(g,x,y,style==7?3:1,c);
        }
        g.pose().popPose();
    }
    private static void star(GuiGraphics g,int x,int y,int size,int color) {
        g.fill(x-size,y,x+size+1,y+1,color); g.fill(x,y-size,x+1,y+size+1,color);
    }
    private static void diamond(GuiGraphics g,int x,int y,int size,int color) {
        for(int dy=-size;dy<=size;dy++) {
            int half=size-Math.abs(dy); g.fill(x-half,y+dy,x+half+1,y+dy+1,color);
        }
    }
    private static void leaf(GuiGraphics g,int x,int y,int color) {
        g.fill(x-2,y,x+1,y+2,color); g.fill(x,y-2,x+2,y+1,color);
        g.fill(x-1,y+2,x,y+3,color);
    }
    static void token(GuiGraphics g,int x,int y,int style,int color) {
        if(style==4) leaf(g,x,y,color);
        else if(style==5) diamond(g,x,y,3,color);
        else if(style==2 || style==6) for(int i=0;i<10;i++) {
            double a=i*Math.PI/5; int px=x+(int)Math.round(Math.cos(a)*(style==6?i*.4:4)),py=y+(int)Math.round(Math.sin(a)*3);
            g.fill(px,py,px+1,py+1,color);
        }
        else { star(g,x,y,3,color); if(style==7 || style==3) { star(g,x-4,y+3,1,color); star(g,x+4,y-3,1,color); } }
    }
}
