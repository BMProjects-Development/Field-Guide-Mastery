package org.bmp.fieldguidemastery.client;

import net.minecraft.client.model.*;
import net.minecraft.client.model.geom.*;
import net.minecraft.client.model.geom.builders.*;
import net.minecraft.client.player.AbstractClientPlayer;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** A private preview rig with continuous vanilla skin UVs across elbows and knees. */
final class ArticulatedPlayerModel extends PlayerModel<AbstractClientPlayer> {
    private CharacterAnimation.Frame frame=CharacterAnimation.sample(10,-1,0);
    private final float shoulder;
    ArticulatedPlayerModel(boolean slim) { super(skin(slim),slim);shoulder=slim?2.5f:2; }
    void frame(CharacterAnimation.Frame value) { frame=value; }
    CharacterAnimation.Frame frame() { return frame; }
    private static ModelPart skin(boolean slim) {
        MeshDefinition mesh=PlayerModel.createMesh(CubeDeformation.NONE,slim); PartDefinition root=mesh.getRoot();
        splitTorso(root,"body",16,16,CubeDeformation.NONE);
        splitTorso(root,"jacket",16,32,new CubeDeformation(.25f));
        float width=slim?3:4,shoulder=slim?2.5f:2;
        split(root,"left_arm",32,48,-1,-2,width,5,shoulder,false,CubeDeformation.NONE);
        split(root,"right_arm",40,16,slim?-2:-3,-2,width,-5,shoulder,false,CubeDeformation.NONE);
        split(root,"left_sleeve",48,48,-1,-2,width,5,shoulder,false,new CubeDeformation(.25f));
        split(root,"right_sleeve",40,32,slim?-2:-3,-2,width,-5,shoulder,false,new CubeDeformation(.25f));
        split(root,"left_leg",16,48,-2,0,4,1.9f,12,false,CubeDeformation.NONE);
        split(root,"right_leg",0,16,-2,0,4,-1.9f,12,false,CubeDeformation.NONE);
        split(root,"left_pants",0,48,-2,0,4,1.9f,12,false,new CubeDeformation(.25f));
        split(root,"right_pants",0,32,-2,0,4,-1.9f,12,false,new CubeDeformation(.25f));
        return LayerDefinition.create(mesh,64,64).bakeRoot();
    }
    static void split(PartDefinition root,String name,int u,int v,float x,float y,float width,float pivotX,float pivotY,boolean mirror,CubeDeformation fat) {
        PartDefinition upper=root.addOrReplaceChild(name,CubeListBuilder.create().texOffs(u,v).mirror(mirror).addBox(x,y,-2,width,6,4,fat),PartPose.offset(pivotX,pivotY,0));
        PartDefinition lower=upper.addOrReplaceChild("lower",CubeListBuilder.create().texOffs(u,v+6).mirror(mirror).addBox(x,0,-2,width,4,4,fat),PartPose.offset(0,y+6,0));
        lower.addOrReplaceChild("tip",CubeListBuilder.create().texOffs(u,v+10).mirror(mirror).addBox(x,0,-2,width,2,4,fat),PartPose.offset(0,4,0));
    }
    private static void splitTorso(PartDefinition root,String name,int u,int v,CubeDeformation fat) {
        PartDefinition chest=root.addOrReplaceChild(name,CubeListBuilder.create().texOffs(u,v).addBox(-4,0,-2,8,7,4,fat),PartPose.ZERO);
        chest.addOrReplaceChild("waist",CubeListBuilder.create().texOffs(u,v+7).addBox(-4,0,-2,8,5,4,fat),PartPose.offset(0,7,0));
    }
    @Override public void setupAnim(AbstractClientPlayer player,float swing,float amount,float age,float yaw,float pitch) {
        crouching=false;riding=false;attackTime=0;
        super.setupAnim(player,0,0,age,yaw,pitch);
        applyFrame();
    }
    void applyFrame() {
        var torso=frame.torso();
        var chest=new Quaternionf().rotationZYX(frame.roll(),torso.twist(),frame.lean());
        var pelvis=new Quaternionf().rotationZYX(torso.hipRoll(),torso.hipYaw(),frame.lean()*.28f);
        var hip=new Vector3f(torso.shiftX(),12,torso.shiftZ());
        var top=new Vector3f(hip).sub(pelvis.transform(new Vector3f(0,5,0))).sub(chest.transform(new Vector3f(0,7,0)));
        body.setPos(top.x,top.y,top.z);rotation(body,chest);
        body.xScale=1+torso.breath()*.004f;body.zScale=1+torso.breath()*.012f;
        rotation(body.getChild("waist"),new Quaternionf(chest).conjugate().mul(pelvis));
        head.setPos(top.x,top.y,top.z);head.xRot+=frame.lean()*.55f+frame.nod();head.yRot+=torso.twist()*.65f;
        head.zRot=frame.roll()+torso.headTilt();hat.copyFrom(head);
        position(leftLeg,hip,pelvis,1.9f,0);position(rightLeg,hip,pelvis,-1.9f,0);
        limb(leftLeg,frame.leftLeg(),pelvis,true);limb(rightLeg,frame.rightLeg(),pelvis,true);
        position(leftArm,top,chest,5,shoulder+torso.leftShoulder());
        position(rightArm,top,chest,-5,shoulder+torso.rightShoulder());
        limb(leftArm,frame.leftArm(),chest,false);limb(rightArm,frame.rightArm(),chest,false);
        jacket.copyFrom(body);jacket.getChild("waist").copyFrom(body.getChild("waist"));
        copyLimb(leftLeg,leftPants);copyLimb(rightLeg,rightPants);
        copyLimb(leftArm,leftSleeve);copyLimb(rightArm,rightSleeve);
    }
    private static void position(ModelPart part,Vector3f origin,Quaternionf rotation,float x,float y) {
        var p=rotation.transform(new Vector3f(x,y,0)).add(origin);part.setPos(p.x,p.y,p.z);
    }
    private static void rotation(ModelPart part,Quaternionf rotation) {
        // Explicit ZYX extraction also works with Minecraft's bundled JOML versions.
        float x=rotation.x,y=rotation.y,z=rotation.z,w=rotation.w;
        part.xRot=(float)Math.atan2(2*(w*x+y*z),1-2*(x*x+y*y));
        part.yRot=(float)Math.asin(Math.clamp(2*(w*y-z*x),-1,1));
        part.zRot=(float)Math.atan2(2*(w*z+x*y),1-2*(y*y+z*z));
    }
    private void limb(ModelPart part,CharacterAnimation.Limb pose,Quaternionf parent,boolean leg) {
        rotation(part,new Quaternionf(parent).mul(new Quaternionf().rotationZYX(pose.z(),pose.y(),pose.x())));
        part.getChild("lower").xRot=pose.bend();
        var tip=part.getChild("lower").getChild("tip");
        float standing=CharacterAnimation.standing(frame.time());
        tip.xRot=leg?CharacterAnimation.ankle(pose,frame.time(),frame.lean()):-pose.bend()*.14f;
        tip.yRot=leg?0:pose.y()*.35f;tip.zRot=leg?-frame.torso().hipRoll()*standing:pose.z()*.2f;
    }
    private static void copyLimb(ModelPart from,ModelPart to) {
        to.copyFrom(from);to.getChild("lower").copyFrom(from.getChild("lower"));
        to.getChild("lower").getChild("tip").copyFrom(from.getChild("lower").getChild("tip"));
    }
    @Override public void copyPropertiesTo(HumanoidModel<AbstractClientPlayer> target) {
        super.copyPropertiesTo(target);
        if(target instanceof ArticulatedArmorModel) {
            target.body.getChild("waist").copyFrom(body.getChild("waist"));
            for (ModelPart[] pair:new ModelPart[][]{{leftArm,target.leftArm},{rightArm,target.rightArm},{leftLeg,target.leftLeg},{rightLeg,target.rightLeg}})
                copyLimb(pair[0],pair[1]);
        }
    }
    static final class ArticulatedArmorModel extends HumanoidArmorModel<AbstractClientPlayer> {
        ArticulatedArmorModel(float inflation) { super(armor(inflation)); }
        private static ModelPart armor(float inflation) {
            CubeDeformation fat=new CubeDeformation(inflation);MeshDefinition mesh=HumanoidArmorModel.createBodyLayer(fat);PartDefinition root=mesh.getRoot();
            splitTorso(root,"body",16,16,fat);
            split(root,"left_arm",40,16,-1,-2,4,5,2,true,fat);
            split(root,"right_arm",40,16,-3,-2,4,-5,2,false,fat);
            split(root,"left_leg",0,16,-2,0,4,1.9f,12,true,fat.extend(-.1f));
            split(root,"right_leg",0,16,-2,0,4,-1.9f,12,false,fat.extend(-.1f));
            return LayerDefinition.create(mesh,64,32).bakeRoot();
        }
    }
}
