package org.bmp.fieldguidemastery.client;

/** Camera inertia and framing are independent from medal toy physics. */
public final class CharacterView {
    public static final float MIN_ZOOM=.65f, MAX_ZOOM=3.5f;
    private float yaw=-12,pitch,velocity,turnSpeed,zoom=1,targetZoom=1,panX,panY,lookX,lookY;
    private boolean held;
    public void reset() { yaw=-12;pitch=velocity=turnSpeed=panX=panY=lookX=lookY=0; zoom=targetZoom=1; held=false; }
    public void grab() { held=true;velocity=0; }
    public void drag(float dx,float dy,float seconds) {
        yaw+=dx*.6f; pitch=Math.clamp(pitch-dy*.4f,-35,35);
        velocity=Math.clamp(dx*.6f/Math.clamp(seconds,1f/240,.08f),-240,240);
    }
    public void release(boolean flick) { held=false; if(!flick) velocity=0; }
    public void scroll(float steps) { targetZoom=Math.clamp(targetZoom*(float)Math.pow(1.17,steps),MIN_ZOOM,MAX_ZOOM); }
    public void pan(float dx,float dy) { panX=Math.clamp(panX+dx,-180,180);panY=Math.clamp(panY+dy,-360,360); }
    public void advance(float seconds,float mx,float my,boolean watching) {
        float dt=Math.clamp(seconds,0,.05f),follow=1-(float)Math.exp(-12*dt);
        if(!held) { yaw+=velocity*dt; velocity*=(float)Math.exp(-7*dt); }
        turnSpeed+=(velocity-turnSpeed)*follow; zoom+=(targetZoom-zoom)*follow;
        lookX+=((watching?Math.clamp(my,-1,1)*12:0)-lookX)*follow;
        lookY+=((watching?Math.clamp(mx,-1,1)*14:0)-lookY)*follow;
    }
    public float yaw() { return yaw; } public float pitch() { return pitch; } public float zoom() { return zoom; }
    public float panX() { return panX; } public float panY() { return panY; }
    public float lookX() { return lookX; } public float lookY() { return lookY; } public float turnSpeed() { return turnSpeed; }
    /** Full body at normal scale; gradual head/shoulder framing at close range. */
    public float focusHeight() { float t=Math.clamp((zoom-1)/2.5f,0,1);t=t*t*(3-2*t);return .86f+t*.78f; }
}
