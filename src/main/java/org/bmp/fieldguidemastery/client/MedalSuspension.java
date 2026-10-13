package org.bmp.fieldguidemastery.client;

/** Damped pendants in chest space. Substeps make the response independent of frame rate. */
final class MedalSuspension {
    private final float[] roll=new float[6],pitch=new float[6],rollVelocity=new float[6],pitchVelocity=new float[6];
    private float time=-1,previousLean,previousTwist;
    void advance(CharacterAnimation.Frame frame) {
        float dt=frame.time()-time;
        if(time<0 || dt<0 || dt>.25f) {
            java.util.Arrays.fill(roll,0);java.util.Arrays.fill(pitch,-.025f);
            java.util.Arrays.fill(rollVelocity,0);java.util.Arrays.fill(pitchVelocity,0);
            dt=0;
        }
        float leanSpeed=dt>0?(frame.lean()-previousLean)/dt:0;
        float twistSpeed=dt>0?(frame.torso().twist()-previousTwist)/dt:0;
        time=frame.time();previousLean=frame.lean();previousTwist=frame.torso().twist();
        int steps=Math.max(1,(int)Math.ceil(dt*120));float h=dt/steps;
        for(int step=0;step<steps;step++)for(int i=0;i<6;i++) {
            float length=1+i%3*.08f+i/3*.06f;
            float targetRoll=Math.clamp(-frame.roll()*.7f-frame.turnSpeed()*.00055f-twistSpeed*.035f,-.22f,.22f);
            float targetPitch=Math.clamp(-.025f-frame.lean()*.38f-leanSpeed*.035f,-.3f,-.008f);
            rollVelocity[i]+=((targetRoll-roll[i])*65/length-rollVelocity[i]*7.5f)*h;
            pitchVelocity[i]+=((targetPitch-pitch[i])*85/length-pitchVelocity[i]*8)*h;
            roll[i]=Math.clamp(roll[i]+rollVelocity[i]*h,-.3f,.3f);
            // The cloth/chest is a physical stop; insignia may swing away but never into it.
            pitch[i]=Math.clamp(pitch[i]+pitchVelocity[i]*h,-.38f,-.006f);
            if(pitch[i]==-.006f && pitchVelocity[i]>0)pitchVelocity[i]*=-.15f;
        }
    }
    float roll(int slot) { return roll[slot]; }
    float pitch(int slot) { return pitch[slot]; }
}
