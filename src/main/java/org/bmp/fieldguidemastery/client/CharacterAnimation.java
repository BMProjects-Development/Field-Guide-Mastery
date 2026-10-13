package org.bmp.fieldguidemastery.client;

/** Menu choreography in radians: each limb has a shoulder/hip and an elbow/knee. */
public final class CharacterAnimation {
    public record Limb(float x, float y, float z, float bend) {
        private Limb blend(Limb b, float t) { return new Limb(lerp(x,b.x,t),lerp(y,b.y,t),lerp(z,b.z,t),lerp(bend,b.bend,t)); }
        private Limb sway(float xOffset, float bendOffset) { return new Limb(x+xOffset,y,z,bend+bendOffset); }
    }
    public record Frame(float lean, float roll, Limb leftLeg, Limb rightLeg, Limb leftArm, Limb rightArm, float lowering, float nod) {}
    private record Key(float time, float lean, Limb leftLeg, Limb rightLeg, Limb leftArm, Limb rightArm) {}
    private static final Key[] KEYS = {
        new Key(0,.03f,l(-1.35f,-.3f,-.85f,2.25f),l(-1.35f,.3f,.85f,2.25f),l(-.45f,-.2f,-.2f,-1.05f),l(-.45f,.2f,.2f,-1.05f)),
        new Key(.45f,.03f,l(-1.35f,-.3f,-.85f,2.25f),l(-1.35f,.3f,.85f,2.25f),l(-.45f,-.2f,-.2f,-1.05f),l(-.45f,.2f,.2f,-1.05f)),
        new Key(1.0f,.32f,l(-1.65f,-.1f,-.35f,2.4f),l(-1.5f,.2f,.5f,2.25f),l(-.15f,-.1f,-.35f,-.6f),l(-.4f,.15f,.3f,-1.3f)),
        new Key(1.55f,.42f,l(-1.3f,0,-.08f,1.85f),l(-.65f,0,.08f,2.05f),l(-.7f,0,-.15f,-1.2f),l(.12f,0,.22f,-.45f)),
        new Key(2.1f,.24f,l(-.6f,0,-.035f,1.1f),l(-.35f,0,.035f,.75f),l(.1f,0,-.06f,-.35f),l(-.1f,0,.1f,-.28f)),
        new Key(2.7f,0,l(-.04f,0,-.02f,.08f),l(.04f,0,.02f,.10f),l(.03f,0,-.06f,-.13f),l(-.03f,0,.06f,-.13f))
    };
    private static Limb l(float x,float y,float z,float bend) { return new Limb(x,y,z,bend); }
    public static Frame sample(float age, float reaction, float turnSpeed) {
        age = Math.max(0,age);
        Key a=KEYS[0],b=a;
        for (int i=1;i<KEYS.length;i++) { b=KEYS[i]; if(age<=b.time) break; a=b; }
        float t=a==b?0:smooth((age-a.time)/(b.time-a.time));
        Limb leftLeg=a.leftLeg.blend(b.leftLeg,t),rightLeg=a.rightLeg.blend(b.rightLeg,t);
        Limb leftArm=a.leftArm.blend(b.leftArm,t),rightArm=a.rightArm.blend(b.rightArm,t);
        float idle=smooth((age-2.7f)/.8f),breath=(float)Math.sin(age*1.8f)*idle;
        float response=reaction>=0 && reaction<1.2f?(float)(Math.sin(reaction*12)*Math.exp(-reaction*4)):0;
        float follow=Math.clamp(turnSpeed,-200,200)*.00018f*idle;
        leftArm=leftArm.sway(breath*.025f-follow,-response*.16f);
        rightArm=rightArm.sway(-breath*.02f+follow,-response*.1f);
        float reach=Math.max(reach(leftLeg),reach(rightLeg));
        return new Frame(lerp(a.lean,b.lean,t)+breath*.01f+response*.025f,
                (float)Math.sin(age*.7f)*.009f*idle,leftLeg,rightLeg,leftArm,rightArm,
                Math.clamp((12-reach)/16f,0,.65f),-response*.22f+breath*.012f);
    }
    private static float reach(Limb leg) { return (float)((6*Math.cos(leg.x)+6*Math.cos(leg.x+leg.bend))*Math.cos(leg.z)); }
    private static float lerp(float a,float b,float t) { return a+(b-a)*t; }
    private static float smooth(float t) { t=Math.clamp(t,0,1); return t*t*(3-2*t); }
    private CharacterAnimation() {}
}
