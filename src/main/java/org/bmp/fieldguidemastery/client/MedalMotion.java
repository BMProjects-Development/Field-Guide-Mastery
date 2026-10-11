package org.bmp.fieldguidemastery.client;

/** Damped rotation and a bounded spring for the loosely mounted head. Inspection only. */
public final class MedalMotion {
    private float yaw, pitch, yawSpeed, pitchSpeed, headX, headY, headSpeedX, headSpeedY;
    private float animationTime, duration, startYaw, startPitch, turn, lift;
    private boolean tossing, landed;
    public MedalMotion() { reset(); }
    public void reset() {
        yaw = -18; pitch = -8; yawSpeed = pitchSpeed = headX = headY = headSpeedX = headSpeedY = 0;
        duration = animationTime = lift = 0; tossing = landed = false;
    }
    public void grab() { duration = lift = yawSpeed = pitchSpeed = 0; tossing = landed = false; }
    public void flip() { animate(180, .55f, false); }
    public void toss() { animate(360, .95f, true); }
    private void animate(float degrees, float seconds, boolean toss) {
        startYaw = yaw; startPitch = pitch; turn = degrees; duration = seconds;
        animationTime = lift = yawSpeed = pitchSpeed = 0; tossing = toss; landed = false;
    }
    public void nudge() { headSpeedX = Math.clamp(headSpeedX - 75, -100, 100); headSpeedY = Math.clamp(headSpeedY + 35, -120, 120); }
    public boolean takeLanding() { boolean result = landed; landed = false; return result; }
    public void drag(float dx, float dy) {
        duration = lift = 0; tossing = landed = false;
        float turn = Math.clamp(dx * .65f, -90, 90), tilt = Math.clamp(dy * .5f, -45, 45);
        yaw += turn; pitch = Math.clamp(pitch - tilt, -65, 65);
        yawSpeed = Math.clamp(turn * 20, -240, 240); pitchSpeed = Math.clamp(-tilt * 20, -120, 120);
        headSpeedY = Math.clamp(headSpeedY - turn * 7, -120, 120);
        headSpeedX = Math.clamp(headSpeedX + tilt * 7, -100, 100);
    }
    public void advance(float seconds, boolean dragging) {
        float time = Math.clamp(seconds, 0, .05f);
        while (time > 0) {
            float dt = Math.min(time, 1f / 120); time -= dt;
            if (duration > 0) {
                animationTime = Math.min(duration, animationTime + dt);
                float t = animationTime / duration;
                float ease = t * t * (3 - 2 * t);
                yaw = startYaw + turn * ease;
                lift = tossing ? 4 * t * (1 - t) : 0;
                pitch = startPitch + (tossing ? (float)Math.sin(t*Math.PI*2)*14 : 0);
                if (animationTime >= duration) { duration = lift = 0; if (tossing) { landed = true; nudge(); } }
            } else if (!dragging) { yaw += yawSpeed * dt; pitch = Math.clamp(pitch + pitchSpeed * dt, -65, 65); }
            float decay = (float) Math.exp(-5 * dt); yawSpeed *= decay; pitchSpeed *= decay;
            headSpeedX += (-90 * headX - 12 * headSpeedX) * dt;
            headSpeedY += (-90 * headY - 12 * headSpeedY) * dt;
            headX = Math.clamp(headX + headSpeedX * dt, -10, 10);
            headY = Math.clamp(headY + headSpeedY * dt, -12, 12);
        }
    }
    public float yaw() { return yaw; }
    public float pitch() { return pitch; }
    public float headX() { return headX; }
    public float headY() { return headY; }
    public float lift() { return lift; }
}
