package org.bmp.fieldguidemastery.client;

import net.minecraft.client.model.*;
import net.minecraft.client.model.geom.*;
import net.minecraft.client.model.geom.builders.*;
import net.minecraft.client.player.AbstractClientPlayer;

/** A private preview rig with continuous vanilla skin UVs across elbows and knees. */
final class ArticulatedPlayerModel extends PlayerModel<AbstractClientPlayer> {
    private CharacterAnimation.Frame frame=CharacterAnimation.sample(10,-1,0);
    private final float shoulder;
    ArticulatedPlayerModel(boolean slim) { super(skin(slim),slim);shoulder=slim?2.5f:2; }
    void frame(CharacterAnimation.Frame value) { frame=value; }
    private static ModelPart skin(boolean slim) {
        MeshDefinition mesh=PlayerModel.createMesh(CubeDeformation.NONE,slim); PartDefinition root=mesh.getRoot();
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
        upper.addOrReplaceChild("lower",CubeListBuilder.create().texOffs(u,v+6).mirror(mirror).addBox(x,0,-2,width,6,4,fat),PartPose.offset(0,y+6,0));
    }
    @Override public void setupAnim(AbstractClientPlayer player,float swing,float amount,float age,float yaw,float pitch) {
        crouching=false;riding=false;attackTime=0;
        super.setupAnim(player,0,0,age,yaw,pitch);
        float lean=frame.lean(),lift=12-(float)Math.cos(lean)*12,forward=-(float)Math.sin(lean)*12;
        body.setPos(0,lift,forward);body.xRot=lean;body.yRot=0;body.zRot=frame.roll();
        head.setPos(0,lift,forward);head.xRot+=frame.nod();hat.copyFrom(head);
        leftLeg.setPos(1.9f,12,0);rightLeg.setPos(-1.9f,12,0);
        limb(leftLeg,frame.leftLeg());limb(rightLeg,frame.rightLeg());
        limb(leftArm,frame.leftArm());limb(rightArm,frame.rightArm());
        leftArm.y=rightArm.y=lift+shoulder*(float)Math.cos(lean);
        leftArm.z=rightArm.z=forward+shoulder*(float)Math.sin(lean);
        leftArm.xRot+=lean;rightArm.xRot+=lean;
        jacket.copyFrom(body);copyLimb(leftLeg,leftPants);copyLimb(rightLeg,rightPants);
        copyLimb(leftArm,leftSleeve);copyLimb(rightArm,rightSleeve);
    }
    private static void limb(ModelPart part,CharacterAnimation.Limb pose) { part.xRot=pose.x();part.yRot=pose.y();part.zRot=pose.z();part.getChild("lower").xRot=pose.bend(); }
    private static void copyLimb(ModelPart from,ModelPart to) { to.copyFrom(from);to.getChild("lower").copyFrom(from.getChild("lower")); }
    @Override public void copyPropertiesTo(HumanoidModel<AbstractClientPlayer> target) {
        super.copyPropertiesTo(target);
        if(target instanceof ArticulatedArmorModel) {
            for (ModelPart[] pair:new ModelPart[][]{{leftArm,target.leftArm},{rightArm,target.rightArm},{leftLeg,target.leftLeg},{rightLeg,target.rightLeg}})
                pair[1].getChild("lower").copyFrom(pair[0].getChild("lower"));
        }
    }
    static final class ArticulatedArmorModel extends HumanoidArmorModel<AbstractClientPlayer> {
        ArticulatedArmorModel(float inflation) { super(armor(inflation)); }
        private static ModelPart armor(float inflation) {
            CubeDeformation fat=new CubeDeformation(inflation);MeshDefinition mesh=HumanoidArmorModel.createBodyLayer(fat);PartDefinition root=mesh.getRoot();
            split(root,"left_arm",40,16,-1,-2,4,5,2,true,fat);
            split(root,"right_arm",40,16,-3,-2,4,-5,2,false,fat);
            split(root,"left_leg",0,16,-2,0,4,1.9f,12,true,fat.extend(-.1f));
            split(root,"right_leg",0,16,-2,0,4,-1.9f,12,false,fat.extend(-.1f));
            return LayerDefinition.create(mesh,64,32).bakeRoot();
        }
    }
}
