package org.bmp.fieldguidemastery.client;

import org.bmp.fieldguidemastery.game.CoinToss;

/** A 3D toss onto a floor: ballistic flight, a committed side, impact, bounce and settling. */
public final class CoinFlight {
    private static final double AIR = 1.6, DROP = .35, SETTLE = .35;
    public static final float FLOOR_PITCH = 55;
    public static final double DURATION = AIR+DROP+SETTLE;
    private double air, drop, settle, dropYaw, endYaw, dropPitch, dropRoll;
    private Boolean result;
    private boolean active, landing, impact, falling, thrown;
    private CoinToss.Profile profile=CoinToss.profile(0);
    public void start() {
        start(0);
    }
    public void start(long seed) {
        profile=CoinToss.profile(seed);
        air=drop=settle=dropYaw=endYaw=dropPitch=dropRoll=0; result=null;
        active=thrown=true; landing=impact=falling=false;
    }
    public void result(boolean heads) { if(active && result==null) result=heads; }
    public void advance(double seconds) {
        if(!active || !Double.isFinite(seconds) || seconds<=0) return;
        if(!falling) {
            double used=result==null?seconds:Math.min(seconds,Math.max(0,profile.air()-air));
            air+=used; seconds-=used;
            if(air<profile.air() || result==null) return;
            dropYaw=air*profile.spin(); dropPitch=airPitch(); dropRoll=airRoll();
            double face=outcome()==CoinToss.Outcome.EDGE?90:result?0:180;
            endYaw=outcome()==CoinToss.Outcome.FUMBLE?face:profile.spin()>0?Math.ceil((dropYaw+180-face)/360)*360+face:Math.floor((dropYaw-180-face)/360)*360+face;
            falling=true;
        }
        if(drop<profile.drop()) {
            double used=Math.min(seconds,profile.drop()-drop); drop+=used; seconds-=used;
            if(drop>=profile.drop()) impact=true;
        }
        if(drop>=profile.drop()) {
            settle=Math.min(profile.settle(),settle+seconds);
            if(settle>=profile.settle()) { active=false; landing=true; }
        }
    }
    public boolean active() { return active; }
    public boolean settling() { return active && falling && drop>=profile.drop(); }
    public void catchUp(double elapsed) { advance(Math.max(0,elapsed-(falling?profile.air()+drop+settle:air))); }
    public CoinToss.Outcome outcome() { return profile.outcome(); }
    public int ticks() { return profile.ticks(); }
    private float floorPitch() { return outcome()==CoinToss.Outcome.EDGE?FLOOR_PITCH-90:FLOOR_PITCH; }
    public boolean thrown() { return thrown; }
    public boolean takeImpact() { boolean value=impact; impact=false; return value; }
    public boolean takeLanding() { boolean value=landing; landing=false; return value; }
    public boolean heads() { return result==null || result; }
    public float yaw() {
        if(!thrown) return 0;
        if(!falling) return (float)(air*profile.spin());
        if(drop<profile.drop()) {
            double t=drop/profile.drop(), t2=t*t, t3=t2*t;
            return (float)((2*t3-3*t2+1)*dropYaw+(t3-2*t2+t)*profile.spin()*profile.drop()+(-2*t3+3*t2)*endYaw);
        }
        return (float)(endYaw+wobble(30,12,5));
    }
    public float pitch() {
        if(!thrown) return FLOOR_PITCH;
        if(!falling) return (float)airPitch();
        if(drop<profile.drop()) return (float)(dropPitch+(floorPitch()-dropPitch)*smooth(drop/profile.drop()));
        return floorPitch()+(float)wobble(28,13,9);
    }
    public float roll() {
        if(!thrown) return 0;
        if(!falling) return (float)airRoll();
        if(drop<profile.drop()) return (float)(dropRoll*(1-smooth(drop/profile.drop())));
        return (float)wobble(34,15,7);
    }
    public float lift() {
        if(!thrown) return 0;
        float rest=outcome()==CoinToss.Outcome.EDGE?.32f:0;
        if(!active) return rest;
        if(drop>=profile.drop()) return rest+(settle<.2?(float)(Math.sin(Math.PI*settle/.2)*.065):0);
        double t=(Math.min(air,profile.air())+drop)/(profile.air()+profile.drop());
        return (float)(4*t*(1-t))*profile.height()+(float)smooth(t)*rest;
    }
    public float drift() { return lift()*(float)(Math.sin(Math.min(air,profile.air())*2)*profile.drift()); }
    private double airPitch() {
        double t=Math.min(air,profile.air())/(profile.air()+profile.drop());
        return FLOOR_PITCH+Math.sin(Math.PI*t)*(-28+13*Math.sin(air*5));
    }
    private double airRoll() { return 22*Math.sin(air*4)*Math.sin(Math.PI*Math.min(air,profile.air())/(profile.air()+profile.drop())); }
    private double wobble(double frequency,double damping,double amplitude) {
        return active?Math.sin(settle*frequency)*Math.exp(-settle*damping)*amplitude:0;
    }
    private static double smooth(double t) { return t*t*(3-2*t); }
}
