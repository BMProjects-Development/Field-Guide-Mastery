package org.bmp.fieldguidemastery.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ArmorItem;
import org.bmp.fieldguidemastery.network.EntryView;
import java.util.*;

/** A tailored ribbon rack with small metal insignia; no trophy miniatures or hit targets. */
public final class PlayerMedalLayer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
    public PlayerMedalLayer(PlayerRenderer renderer) { super(renderer); }
    @Override public void render(PoseStack pose,MultiBufferSource buffers,int light,AbstractClientPlayer player,
                                 float swing,float amount,float partial,float age,float yaw,float pitch) {
        if(BuildClient.state()==null) return;
        List<EntryView> medals=BuildClient.state().equipped().stream().map(BuildClient::entry).filter(Objects::nonNull).filter(v->v.tier()>0).toList();
        if(medals.isEmpty()) return;
        pose.pushPose();
        try {
            getParentModel().body.translateAndRotate(pose);
            var out=buffers.getBuffer(RenderType.debugQuads());
            float z=player.getItemBySlot(EquipmentSlot.CHEST).getItem() instanceof ArmorItem?-.194f:-.146f;
            int columns=Math.min(3,medals.size()),rows=(medals.size()+2)/3;
            box(pose,out,.015f,.105f,columns*.068f+.018f,rows*.078f+.014f,z,.004f,0xFF292F2D);
            box(pose,out,.019f,.108f,columns*.068f+.010f,.004f,z-.004f,.002f,0xFFB8A271);
            for(int i=0;i<medals.size();i++) {
                EntryView medal=medals.get(i); float x=.027f+(i%3)*.068f,y=.118f+(i/3)*.078f;
                int ribbon=ribbon(medal),metal=medal.tier()<3?0xFFBD8952:medal.tier()<5?0xFFCED2CF:0xFFE0C17A;
                box(pose,out,x,y,.059f,.026f,z-.005f,.002f,ribbon);
                box(pose,out,x+.007f,y,.004f,.026f,z-.0075f,.001f,0xFFDDCBA4);
                box(pose,out,x+.048f,y,.004f,.026f,z-.0075f,.001f,0xFFDDCBA4);
                box(pose,out,x+.026f,y,.007f,.026f,z-.0075f,.001f,shade(ribbon,1.4f));
                for(int thread=0;thread<4;thread++) box(pose,out,x+.001f,y+.003f+thread*.006f,.057f,.0007f,z-.009f,.0005f,shade(ribbon,1.15f));
                box(pose,out,x-.001f,y-.002f,.061f,.003f,z-.009f,.003f,metal);
                box(pose,out,x+.026f,y+.025f,.007f,.008f,z-.010f,.003f,metal);
                float cx=x+.0295f,cy=y+.048f;
                disc(pose,out,cx,cy,.0205f,z-.010f,8,shade(metal,.65f));
                disc(pose,out,cx,cy,.018f,z-.013f,8,metal);
                disc(pose,out,cx,cy,.0125f,z-.014f,8,shade(ribbon,.8f));
                if(medal.boss()) star(pose,out,cx,cy,.011f,z-.0155f,metal);
                else if(medal.plant() && medal.milestone()==null) {
                    box(pose,out,cx-.001f,cy-.007f,.002f,.015f,z-.016f,.001f,metal);
                    diamond(pose,out,cx-.003f,cy-.002f,.005f,.0035f,z-.017f,metal);
                    diamond(pose,out,cx+.003f,cy+.003f,.005f,.0035f,z-.017f,metal);
                } else if(medal.milestone()!=null) {
                    diamond(pose,out,cx,cy,.007f,.009f,z-.016f,metal);
                    disc(pose,out,cx,cy,.0028f,z-.017f,6,shade(ribbon,1.5f));
                } else {
                    diamond(pose,out,cx,cy,.008f,.009f,z-.016f,metal);
                    diamond(pose,out,cx,cy-.001f,.004f,.005f,z-.017f,shade(ribbon,1.1f));
                }
            }
        } finally { pose.popPose(); }
    }
    private static int ribbon(EntryView v) {
        if(v.boss()) return 0xFF695178;
        if(v.milestone()!=null) return 0xFF3A6870;
        if(v.plant()) return 0xFF456145;
        var def=MasteryClient.definition(v.id());
        if(def!=null && def.categories().contains("fieldguide:monsters")) return 0xFF783E3B;
        return 0xFF446477;
    }
    private static void box(PoseStack p,VertexConsumer out,float x,float y,float w,float h,float z,float depth,int color) {
        float r=x+w,b=y+h,f=z-depth;
        quad(p,out,color,x,y,f,r,y,f,r,b,f,x,b,f);
        quad(p,out,shade(color,.7f),x,y,z,x,y,f,x,b,f,x,b,z);
        quad(p,out,shade(color,.85f),r,y,f,r,y,z,r,b,z,r,b,f);
        quad(p,out,shade(color,1.3f),x,y,z,r,y,z,r,y,f,x,y,f);
        quad(p,out,shade(color,.65f),x,b,f,r,b,f,r,b,z,x,b,z);
    }
    private static void disc(PoseStack p,VertexConsumer out,float x,float y,float radius,float z,int sides,int color) {
        for(int i=0;i<sides;i++) {
            double a=Math.PI*2*i/sides,b=Math.PI*2*(i+1)/sides;
            float ax=x+(float)Math.cos(a)*radius,ay=y+(float)Math.sin(a)*radius,bx=x+(float)Math.cos(b)*radius,by=y+(float)Math.sin(b)*radius;
            quad(p,out,color,x,y,z,ax,ay,z,bx,by,z,bx,by,z);
        }
    }
    private static void diamond(PoseStack p,VertexConsumer out,float x,float y,float rx,float ry,float z,int color) { quad(p,out,color,x,y-ry,z,x+rx,y,z,x,y+ry,z,x-rx,y,z); }
    private static void star(PoseStack p,VertexConsumer out,float x,float y,float r,float z,int color) {
        for(int i=0;i<10;i++) {
            double a=-Math.PI/2+Math.PI*i/5,b=a+Math.PI/5;
            float ra=i%2==0?r:r*.42f,rb=i%2==0?r*.42f:r;
            float ax=x+(float)Math.cos(a)*ra,ay=y+(float)Math.sin(a)*ra,bx=x+(float)Math.cos(b)*rb,by=y+(float)Math.sin(b)*rb;
            quad(p,out,color,x,y,z,ax,ay,z,bx,by,z,bx,by,z);
        }
    }
    private static void quad(PoseStack p,VertexConsumer out,int color,float... xyz) {
        for(int i=0;i<12;i+=3) out.addVertex(p.last().pose(),xyz[i],xyz[i+1],xyz[i+2]).setColor(color);
    }
    private static int shade(int c,float f) { return c&0xFF000000|Math.min(255,Math.round((c>>16&255)*f))<<16|Math.min(255,Math.round((c>>8&255)*f))<<8|Math.min(255,Math.round((c&255)*f)); }
}
