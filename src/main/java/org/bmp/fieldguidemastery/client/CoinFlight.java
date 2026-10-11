package org.bmp.fieldguidemastery.client;

/** Flat coin flip: ballistic rise, fast somersaults, then a short reveal. */
public final class CoinFlight {
    private double age, reveal;
    private Boolean result;
    private boolean active, landing;
    public void start() { age=reveal=0; result=null; active=true; landing=false; }
    public void result(boolean heads) { if(active) result=heads; }
    public void advance(double seconds) {
        if(!active || !Double.isFinite(seconds) || seconds<=0) return;
        age+=seconds;
        if(age>=1.5 && result!=null) {
            reveal+=Math.min(seconds,age-1.5);
            if(reveal>=.3) { reveal=.3; active=false; landing=true; }
        }
    }
    public boolean active() { return active; }
    public boolean takeLanding() { boolean value=landing; landing=false; return value; }
    public boolean heads() { return Math.cos(angle())>=0; }
    public float squash() { return Math.max(.025f,(float)Math.abs(Math.cos(angle()))); }
    public float lift() {
        double t=Math.min(1,age/1.5);
        return (float)(4*t*(1-t));
    }
    private double angle() {
        double t=Math.min(1,age/1.5), eased=1-Math.pow(1-t,2);
        double r=Math.min(1,reveal/.3); r=r*r*(3-2*r);
        return 11.5*Math.PI*eased+(Boolean.TRUE.equals(result)?.5:-.5)*Math.PI*r;
    }
}
