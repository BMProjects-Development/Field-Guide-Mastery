package org.bmp.fieldguidemastery.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import org.bmp.fieldguidemastery.network.EntryView;

/** A deliberately flat coin. The portrait and engraving flip together with the circular face. */
public final class TrophyCoin {
    public static void draw(GuiGraphics g,TrophyVisuals visuals,EntryView entry,String owner,
                            float cx,float cy,float size,float squash,boolean heads) {
        int color=MasteryUi.tierColor(entry.tier());
        g.pose().pushPose(); g.pose().translate(cx,cy,100); g.pose().scale(1,squash,1);
        float r=size/2;
        disc(g,r,0xFF392B22); disc(g,r-1,0xFF000000|shade(color,.56f));
        disc(g,r-3,0xFF000000|color); disc(g,r-5,0xFF000000|shade(color,1.28f));
        disc(g,r-6,0xFF000000|shade(color,.45f)); disc(g,r-9,0xFF000000|shade(color,.72f));
        for(int i=0;i<24;i++) {
            double a=i*Math.PI/12; int px=Math.round((float)Math.cos(a)*(r-4)),py=Math.round((float)Math.sin(a)*(r-4));
            g.fill(px-1,py-1,px+1,py+1,0xFFD9CA9F);
        }
        var font=Minecraft.getInstance().font;
        if(heads) {
            visuals.head(g,entry,-(int)(size*.25f),-(int)(size*.29f),(int)(size*.5f));
            g.drawCenteredString(font,MasteryScreen.roman(entry.tier()),0,(int)(r*.46f),0xFFF0E3C5);
        } else {
            g.pose().pushPose();
            float s=Math.min(.8f,(size*.67f)/Math.max(1,font.width(owner))); g.pose().scale(s,s,1);
            g.drawCenteredString(font,owner,0,-7,0xFFF0E3C5); g.pose().popPose();
            g.pose().pushPose(); g.pose().scale(.7f,.7f,1);
            g.drawCenteredString(font,Component.translatable("mastery.medal.rank",MasteryScreen.roman(entry.tier())),0,9,0xFFD9CA9F);
            g.pose().popPose();
        }
        g.flush(); g.pose().popPose();
    }
    private static void disc(GuiGraphics g,float r,int color) {
        for(int y=-(int)r;y<r;y++) {
            int half=(int)Math.sqrt(Math.max(0,r*r-(y+.5f)*(y+.5f)));
            g.fill(-half,y,half,y+1,color);
        }
    }
    private static int shade(int rgb,float amount) {
        return Math.min(255,Math.round((rgb>>16&255)*amount))<<16 | Math.min(255,Math.round((rgb>>8&255)*amount))<<8 | Math.min(255,Math.round((rgb&255)*amount));
    }
    private TrophyCoin() {}
}
