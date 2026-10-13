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
import org.joml.Quaternionf;
import java.util.*;

/** A tailored ribbon rack with small metal insignia; no trophy miniatures or hit targets. */
public final class PlayerMedalLayer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
    private final MedalSuspension suspension=new MedalSuspension();
    private MedalRackInteraction interaction;
    void interaction(MedalRackInteraction value) {interaction=value;}
    public PlayerMedalLayer(PlayerRenderer renderer) { super(renderer); }
    @Override public void render(PoseStack pose,MultiBufferSource buffers,int light,AbstractClientPlayer player,
                                 float swing,float amount,float partial,float age,float yaw,float pitch) {
        if(BuildClient.state()==null) return;
        List<EntryView> medals=BuildClient.state().equipped().stream().map(BuildClient::entry).filter(Objects::nonNull).filter(v->v.tier()>0).toList();
        if(medals.isEmpty()) return;
        var motion=interaction==null?suspension:interaction.suspension;
        if(getParentModel() instanceof ArticulatedPlayerModel rig)motion.advance(rig.frame());
        pose.pushPose();
        try {
            getParentModel().body.translateAndRotate(pose);
            var out=buffers.getBuffer(RenderType.debugQuads());
            float z=player.getItemBySlot(EquipmentSlot.CHEST).getItem() instanceof ArmorItem?-.194f:-.146f;
            int rows=(medals.size()+2)/3;
            // Separate sewn carriers follow the garment rather than a solid rectangular plaque.
            for(int row=0;row<rows;row++) {
                int columns=Math.min(3,medals.size()-row*3);float y=.105f+row*.078f;
                box(pose,out,.021f,y-.005f,columns*.068f+.003f,.038f,z,.002f,0xFF34352F);
                for(int seam=0;seam<columns*7;seam++) {
                    box(pose,out,.024f+seam*.0095f,y-.004f,.003f,.0008f,z-.0025f,.0004f,0xFF9A8E6F);
                    box(pose,out,.024f+seam*.0095f,y+.030f,.003f,.0008f,z-.0025f,.0004f,0xFF9A8E6F);
                }
            }
            for(int i=0;i<medals.size();i++) {
                EntryView medal=medals.get(i); float x=.027f+(i%3)*.068f,y=.105f+(i/3)*.078f;
                int ribbon=ribbon(medal),metal=medal.tier()<3?0xFFBD8952:medal.tier()<5?0xFFCED2CF:0xFFE0C17A;
                // A shallow textile fold, edge piping and woven threads give each ribbon volume.
                box(pose,out,x,y,.019f,.026f,z-.003f,.002f,shade(ribbon,.78f));
                box(pose,out,x+.019f,y,.020f,.026f,z-.005f,.0025f,shade(ribbon,1.12f));
                box(pose,out,x+.039f,y,.020f,.026f,z-.003f,.002f,ribbon);
                box(pose,out,x+.006f,y,.003f,.026f,z-.008f,.001f,0xFFDDCBA4);
                box(pose,out,x+.050f,y,.003f,.026f,z-.008f,.001f,0xFFDDCBA4);
                box(pose,out,x+.027f,y,.005f,.026f,z-.008f,.001f,shade(ribbon,1.45f));
                for(int thread=0;thread<6;thread++) box(pose,out,x+.001f,y+.002f+thread*.004f,.057f,.0005f,z-.009f,.0004f,shade(ribbon,1.18f));
                box(pose,out,x-.001f,y-.002f,.061f,.0025f,z-.009f,.002f,metal);
                for(float pin:new float[]{x+.003f,x+.056f})disc(pose,out,pin,y-.0008f,.0015f,z-.012f,8,shade(metal,1.2f));
                for(int rank=0;rank<Math.min(3,(medal.tier()+1)/2);rank++)diamond(pose,out,x+.0235f+rank*.006f,y+.021f,.0016f,.002f,z-.011f,metal);
                pose.pushPose();
                try {
                pose.translate(x+.0295f,y+.027f,z-.012f);
                pose.mulPose(new Quaternionf().rotateZ(motion.roll(i)).rotateX(motion.pitch(i)));
                if(interaction!=null)interaction.register(i,medal.id(),pose.last().pose());
                ring(pose,out,0,.004f,.004f,.0025f,0,metal);
                float cx=0,cy=.023f;
                medallion(pose,out,cx,cy,.0195f,-.001f,metal,ribbon);
                if(medal.boss()) star(pose,out,cx,cy,.0105f,-.010f,metal);
                else if(medal.plant() && medal.milestone()==null) {
                    box(pose,out,cx-.001f,cy-.007f,.002f,.015f,-.009f,.001f,metal);
                    diamond(pose,out,cx-.003f,cy-.002f,.005f,.0035f,-.011f,metal);
                    diamond(pose,out,cx+.003f,cy+.003f,.005f,.0035f,-.011f,metal);
                } else if(medal.milestone()!=null) {
                    diamond(pose,out,cx,cy,.007f,.009f,-.010f,metal);
                    disc(pose,out,cx,cy,.0028f,-.011f,6,shade(ribbon,1.5f));
                } else if(monster(medal)) {
                    for(int blade:new int[]{-1,1}) {
                        quad(pose,out,metal,-.008f,cy-.007f*blade,-.010f,-.006f,cy-.009f*blade,-.010f,.008f,cy+.007f*blade,-.010f,.006f,cy+.009f*blade,-.010f);
                    }
                } else {
                    disc(pose,out,0,cy+.003f,.005f,-.010f,8,metal);
                    for(int toe=-1;toe<=1;toe++)disc(pose,out,toe*.006f,cy-.005f-Math.abs(toe)*-.002f,.0025f,-.010f,8,metal);
                }
                } finally {pose.popPose();}
            }
        } finally { pose.popPose(); }
    }
    private static int ribbon(EntryView v) {
        if(v.boss()) return 0xFF695178;
        if(v.milestone()!=null) return 0xFF3A6870;
        if(v.plant()) return 0xFF456145;
        if(monster(v)) return 0xFF783E3B;
        return 0xFF446477;
    }
    private static boolean monster(EntryView v) {var def=MasteryClient.definition(v.id());return def!=null && def.categories().contains("fieldguide:monsters");}
    private static void medallion(PoseStack p,VertexConsumer out,float x,float y,float r,float z,int metal,int enamel) {
        // Closed side wall and a faceted bevel catch light independently of the enamel centre.
        for(int i=0;i<16;i++) {
            double a=Math.PI*2*i/16,b=Math.PI*2*(i+1)/16;
            float ax=(float)Math.cos(a),ay=(float)Math.sin(a),bx=(float)Math.cos(b),by=(float)Math.sin(b);
            int facet=shade(metal,.85f-.22f*(float)Math.sin((a+b)/2));
            quad(p,out,shade(facet,.65f),x+ax*r,y+ay*r,z,x+bx*r,y+by*r,z,x+bx*r,y+by*r,z-.003f,x+ax*r,y+ay*r,z-.003f);
            quad(p,out,facet,x+ax*r,y+ay*r,z-.003f,x+bx*r,y+by*r,z-.003f,x+bx*r*.83f,y+by*r*.83f,z-.006f,x+ax*r*.83f,y+ay*r*.83f,z-.006f);
        }
        disc(p,out,x,y,r*.83f,z-.006f,16,shade(enamel,.68f));
        ring(p,out,x,y,r*.68f,r*.64f,z-.0063f,shade(metal,.9f));
    }
    private static void ring(PoseStack p,VertexConsumer out,float x,float y,float outer,float inner,float z,int color) {
        for(int i=0;i<16;i++) {
            double a=Math.PI*2*i/16,b=Math.PI*2*(i+1)/16;
            float ax=(float)Math.cos(a),ay=(float)Math.sin(a),bx=(float)Math.cos(b),by=(float)Math.sin(b);
            quad(p,out,shade(color,1-ay*.18f),x+ax*outer,y+ay*outer,z,x+bx*outer,y+by*outer,z,x+bx*inner,y+by*inner,z,x+ax*inner,y+ay*inner,z);
        }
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
