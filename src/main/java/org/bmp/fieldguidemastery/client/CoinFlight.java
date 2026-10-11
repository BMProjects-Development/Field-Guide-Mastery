package org.bmp.fieldguidemastery.client;

/** A 3D toss onto a floor: ballistic flight, a committed side, impact, bounce and settling. */
public final class CoinFlight {
    private static final double AIR = 1.6, DROP = .35, SETTLE = .35, SPIN = 1080;
    public static final float FLOOR_PITCH = 55;
    public static final double DURATION = AIR+DROP+SETTLE;
    private double air, drop, settle, dropYaw, endYaw, dropPitch, dropRoll;
    private Boolean result;
    private boolean active, landing, impact, falling, thrown;
    public void start() {
        air=drop=settle=dropYaw=endYaw=dropPitch=dropRoll=0; result=null;
        active=thrown=true; landing=impact=falling=false;
    }
    public void result(boolean heads) { if(active && result==null) result=heads; }
    public void advance(double seconds) {
        if(!active || !Double.isFinite(seconds) || seconds<=0) return;
        if(!falling) {
            double used=result==null?seconds:Math.min(seconds,Math.max(0,AIR-air));
            air+=used; seconds-=used;
            if(air<AIR || result==null) return;
            dropYaw=air*SPIN; dropPitch=airPitch(); dropRoll=airRoll();
            double face=result?0:180;
            endYaw=Math.ceil((dropYaw+180-face)/360)*360+face;
            falling=true;
        }
        if(drop<DROP) {
            double used=Math.min(seconds,DROP-drop); drop+=used; seconds-=used;
            if(drop>=DROP) impact=true;
        }
        if(drop>=DROP) {
            settle=Math.min(SETTLE,settle+seconds);
            if(settle>=SETTLE) { active=false; landing=true; }
        }
    }
    public boolean active() { return active; }
    public boolean settling() { return active && falling && drop>=DROP; }
    public void catchUp(double elapsed) { advance(Math.max(0,elapsed-(falling?AIR+drop+settle:air))); }
    public boolean thrown() { return thrown; }
    public boolean takeImpact() { boolean value=impact; impact=false; return value; }
    public boolean takeLanding() { boolean value=landing; landing=false; return value; }
    public boolean heads() { return result==null || result; }
    public float yaw() {
        if(!thrown) return 0;
        if(!falling) return (float)(air*SPIN);
        if(drop<DROP) {
            double t=drop/DROP, t2=t*t, t3=t2*t;
            return (float)((2*t3-3*t2+1)*dropYaw+(t3-2*t2+t)*SPIN*DROP+(-2*t3+3*t2)*endYaw);
        }
        return (float)(endYaw+wobble(30,12,5));
    }
    public float pitch() {
        if(!thrown) return FLOOR_PITCH;
        if(!falling) return (float)airPitch();
        if(drop<DROP) return (float)(dropPitch+(FLOOR_PITCH-dropPitch)*smooth(drop/DROP));
        return FLOOR_PITCH+(float)wobble(28,13,9);
    }
    public float roll() {
        if(!thrown) return 0;
        if(!falling) return (float)airRoll();
        if(drop<DROP) return (float)(dropRoll*(1-smooth(drop/DROP)));
        return (float)wobble(34,15,7);
    }
    public float lift() {
        if(!thrown || !active) return 0;
        if(drop>=DROP) return settle<.2?(float)(Math.sin(Math.PI*settle/.2)*.065):0;
        double t=(Math.min(air,AIR)+drop)/(AIR+DROP);
        return (float)(4*t*(1-t));
    }
    public float drift() { return lift()*(float)(Math.sin(Math.min(air,AIR)*2)*7); }
    private double airPitch() {
        double t=Math.min(air,AIR)/(AIR+DROP);
        return FLOOR_PITCH+Math.sin(Math.PI*t)*(-28+13*Math.sin(air*5));
    }
    private double airRoll() { return 22*Math.sin(air*4)*Math.sin(Math.PI*Math.min(air,AIR)/(AIR+DROP)); }
    private double wobble(double frequency,double damping,double amplitude) {
        return active?Math.sin(settle*frequency)*Math.exp(-settle*damping)*amplitude:0;
    }
    private static double smooth(double t) { return t*t*(3-2*t); }
}
