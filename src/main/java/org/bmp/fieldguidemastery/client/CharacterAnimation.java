package org.bmp.fieldguidemastery.client;

import java.util.function.IntToDoubleFunction;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** Menu choreography in radians: each limb has a shoulder/hip and an elbow/knee. */
public final class CharacterAnimation {
    public record Limb(float x, float y, float z, float bend) {
        private Limb sway(float xOffset, float bendOffset) { return new Limb(x+xOffset,y,z,bend+bendOffset); }
    }
    /** Spine and pelvis channels, in model pixels/radians. Shoulders rise independently. */
    public record Torso(float twist,float hipRoll,float hipYaw,float shiftX,float shiftZ,float headTilt,
                        float breath,float leftShoulder,float rightShoulder) {}
    public record Frame(float lean, float roll, Limb leftLeg, Limb rightLeg, Limb leftArm, Limb rightArm,
                        float lowering, float nod, Torso torso, float time, float turnSpeed) {}
    private record Key(float time, float lean, Limb leftLeg, Limb rightLeg, Limb leftArm, Limb rightArm) {}
    private static final Key[] KEYS = {
        new Key(0,.025f,l(-.03f,-.02f,-.025f,.08f),l(.025f,.015f,.025f,.09f),l(.08f,-.035f,-.065f,-.22f),l(-.03f,.035f,.065f,-.15f)),
        new Key(.55f,-.012f,l(-.04f,0,-.02f,.09f),l(.035f,0,.02f,.1f),l(-.025f,.015f,-.055f,-.12f),l(.02f,-.01f,.06f,-.17f)),
        new Key(1.15f,.005f,l(-.04f,0,-.02f,.08f),l(.04f,0,.02f,.1f),l(.045f,-.01f,-.06f,-.15f),l(-.04f,.01f,.06f,-.12f)),
        new Key(1.8f,0,l(-.04f,0,-.02f,.08f),l(.04f,0,.02f,.1f),l(.03f,0,-.06f,-.13f),l(-.03f,0,.06f,-.13f))
    };
    // Chest roll/twist, pelvis roll/yaw, weight transfer, head counterbalance, shoulders.
    private static final float[][] BODY = {
        {-.012f,-.055f,.012f,-.025f,-.28f,.06f,.02f,-.12f,.03f},
        {.009f,.018f,-.008f,.01f,.12f,-.025f,-.009f,.035f,-.05f},
        {-.004f,-.008f,.004f,-.004f,-.04f,.01f,.004f,-.015f,.012f},
        {0,0,0,0,0,0,0,0,0}
    };
    private static Limb l(float x,float y,float z,float bend) { return new Limb(x,y,z,bend); }
    public static Frame sample(float age, float reaction, float turnSpeed) {
        age = Math.max(0,age);
        Limb leftLeg=limb(age,k->k.leftLeg),rightLeg=limb(age,k->k.rightLeg);
        Limb leftArm=limb(age,k->k.leftArm),rightArm=limb(age,k->k.rightArm);
        float idle=smooth((age-.25f)/1.5f),breath=(float)Math.sin(age*1.55f)*idle;
        float weight=(float)(Math.sin(age*.47)*.7+Math.sin(age*.83)*.3)*idle;
        float response=reaction>=0 && reaction<2?(float)(Math.sin(reaction*9)*Math.exp(-reaction*2.8)):0;
        float gesture=reaction>=0 && reaction<1.8f?(float)(Math.sin(Math.PI*reaction/1.8)*Math.sin(Math.PI*reaction/1.8)):0;
        float follow=Math.clamp(turnSpeed,-240,240)*.00045f*idle;
        leftLeg=leftLeg.sway(weight*.014f,weight*.012f);
        rightLeg=rightLeg.sway(-weight*.014f,-weight*.012f);
        leftArm=leftArm.sway((float)Math.sin(age*1.55-.6)*idle*.025f-follow,-response*.12f);
        rightArm=rightArm.sway(-breath*.02f+follow-gesture*.18f,-response*.1f-gesture*.35f);
        var torso=new Torso(channel(age,1)+weight*.018f-follow*.24f,
                channel(age,2)-weight*.018f,channel(age,3)+weight*.012f,
                channel(age,4)+weight*.42f,channel(age,5),channel(age,6)-weight*.014f,
                breath,channel(age,7)-breath*.09f,channel(age,8)-breath*.07f-gesture*.12f);
        float lean=curve(age,i->KEYS[i].lean)+breath*.012f+response*.025f;
        float reach=Math.max(reach(leftLeg,1,age,lean,torso),reach(rightLeg,-1,age,lean,torso));
        return new Frame(lean,
                channel(age,0)+weight*.023f,leftLeg,rightLeg,leftArm,rightArm,
                Math.clamp((12-reach)*.9375f/16f,-.05f,.65f),-response*.22f+breath*.012f,torso,age,turnSpeed);
    }
    private static Limb limb(float age,java.util.function.Function<Key,Limb> part) {
        return new Limb(curve(age,i->part.apply(KEYS[i]).x),curve(age,i->part.apply(KEYS[i]).y),
                curve(age,i->part.apply(KEYS[i]).z),curve(age,i->part.apply(KEYS[i]).bend));
    }
    private static float channel(float age,int channel) {
        return curve(age,i->BODY[i][channel]);
    }
    /** Shape-preserving cubic tangents keep velocity continuous without overshooting joint limits. */
    private static float curve(float age,IntToDoubleFunction value) {
        if(age<=0) return (float)value.applyAsDouble(0);
        if(age>=KEYS[KEYS.length-1].time) return (float)value.applyAsDouble(KEYS.length-1);
        int i=0;while(age>KEYS[i+1].time)i++;
        float duration=KEYS[i+1].time-KEYS[i].time,t=(age-KEYS[i].time)/duration;
        float a=(float)value.applyAsDouble(i),b=(float)value.applyAsDouble(i+1);
        return (2*t*t*t-3*t*t+1)*a+(t*t*t-2*t*t+t)*duration*tangent(i,value)
                +(-2*t*t*t+3*t*t)*b+(t*t*t-t*t)*duration*tangent(i+1,value);
    }
    private static float tangent(int i,IntToDoubleFunction value) {
        if(i==0 || i==KEYS.length-1)return 0;
        double a=(value.applyAsDouble(i)-value.applyAsDouble(i-1))/(KEYS[i].time-KEYS[i-1].time);
        double b=(value.applyAsDouble(i+1)-value.applyAsDouble(i))/(KEYS[i+1].time-KEYS[i].time);
        return a*b<=0?0:(float)(2*a*b/(a+b));
    }
    static float standing(float age) {return 1;}
    static float ankle(Limb leg,float age,float lean) {return Math.clamp(-leg.x-leg.bend-lean*.28f,-.5f,.5f)*standing(age);}
    private static float reach(Limb leg,int side,float age,float lean,Torso torso) {
        var hip=new Quaternionf().rotationZYX(torso.hipRoll,torso.hipYaw,lean*.28f);
        var legRotation=new Quaternionf(hip).mul(new Quaternionf().rotationZYX(leg.z,leg.y,leg.x));
        var shin=new Quaternionf(legRotation).rotateX(leg.bend);
        var foot=new Quaternionf(shin).mul(new Quaternionf().rotationZYX(-torso.hipRoll*standing(age),0,ankle(leg,age,lean)));
        var end=hip.transform(new Vector3f(side*1.9f,0,0))
                .add(legRotation.transform(new Vector3f(0,6,0))).add(shin.transform(new Vector3f(0,4,0)));
        float reach=-Float.MAX_VALUE;
        for(float x:new float[]{-2,2})for(float z:new float[]{-2,2})
            reach=Math.max(reach,foot.transform(new Vector3f(x,2,z)).y+end.y);
        return reach;
    }
    private static float smooth(float t) { t=Math.clamp(t,0,1); return t*t*(3-2*t); }
    private CharacterAnimation() {}
}
