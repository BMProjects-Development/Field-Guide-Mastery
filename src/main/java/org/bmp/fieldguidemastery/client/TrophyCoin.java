package org.bmp.fieldguidemastery.client;

import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.RenderType;
import org.bmp.fieldguidemastery.network.EntryView;

/** The inspection medal in a small 3D stage with a floor and a height-dependent contact shadow. */
public final class TrophyCoin {
    public static void draw(GuiGraphics g,TrophyVisuals visuals,EntryView entry,String owner,
                            float cx,float groundY,float size,CoinFlight flight) {
        g.flush(); g.pose().pushPose();
        g.pose().translate(cx,groundY,260); float scale=size/32;
        g.pose().scale(scale,scale,scale); g.pose().mulPose(Axis.XP.rotationDegrees(CoinFlight.FLOOR_PITCH));
        // A real depth-tested plane also hides the sculpture when it lands face down.
        quad(g,0xFF302D28,-34,-22,-6,34,-22,-6,34,12,-6,-34,12,-6);
        quad(g,0xFF4A443A,-34,-22,-4.5f,34,-22,-4.5f,34,12,-4.5f,-34,12,-4.5f);
        quad(g,0xFF76674F,-34,-22,-4.45f,34,-22,-4.45f,34,-21.7f,-4.45f,-34,-21.7f,-4.45f);
        quad(g,0xFF655A48,-34,12,-6,34,12,-6,34,12,-4.5f,-34,12,-4.5f);
        float radius=14.9f*(1-flight.lift()*.4f), dx=flight.drift()/scale;
        for(int layer=2;layer>=0;layer--) {
            float r=radius+layer*1.2f, z=-4.2f+(2-layer)*.04f;
            float shade=1-(.29f-layer*.08f)*(1-flight.lift()*.65f);
            int color=0xFF000000 | Math.round(74*shade)<<16 | Math.round(68*shade)<<8 | Math.round(58*shade);
            // Opaque preblended strips avoid coplanar alpha fans fighting for depth.
            for(int row=-(int)Math.ceil(r);row<r;row++) {
                float top=Math.max(-r,row),bottom=Math.min(r,row+1);
                float half=(float)Math.sqrt(Math.max(0,r*r-Math.pow((top+bottom)/2,2)));
                quad(g,color,dx-half,-1+top,z,dx+half,-1+top,z,dx+half,-1+bottom,z,dx-half,-1+bottom,z);
            }
        }
        g.flush(); g.pose().popPose();
        TrophyMedal.draw(g,visuals,entry,cx+flight.drift(),groundY-flight.lift()*45,size,
                flight.yaw(),flight.pitch(),0,0,false,1,owner,1,flight.roll());
    }
    private static void quad(GuiGraphics g,int color,float... xyz) {
        VertexConsumer buffer=g.bufferSource().getBuffer(RenderType.debugQuads());
        for(int i=0;i<12;i+=3) buffer.addVertex(g.pose().last().pose(),xyz[i],xyz[i+1],xyz[i+2]).setColor(color);
    }
    private TrophyCoin() {}
}
