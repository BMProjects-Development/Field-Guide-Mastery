package org.bmp.fieldguidemastery.client;

/** Damped, bounded toy physics. Inspection only; no world or reward state. */
public final class MedalMotion {
    public enum Catch { NONE, CAUGHT, PERFECT }
    private float yaw, pitch, yawSpeed, pitchSpeed, headX, headY, headSpeedX, headSpeedY;
    private float animationTime, duration, startYaw, startPitch, turn, lift;
    private float roll, rollSpeed, bob, bobSpeed, lookX, lookY, targetX, targetY;
    private float catchLift, restPitch, spinTravel, glow, reactionAge = 1;
    private int reaction;
    private boolean tossing, catching, landed, spun;
    public MedalMotion() { reset(); }
    public void reset() {
        yaw = -18; pitch = -8; yawSpeed = pitchSpeed = headX = headY = headSpeedX = headSpeedY = 0;
        duration = animationTime = lift = 0; tossing = landed = false;
        roll = rollSpeed = bob = bobSpeed = lookX = lookY = targetX = targetY = 0;
        catchLift = restPitch = spinTravel = glow = 0; reactionAge = 1; reaction = 0; catching = spun = false;
    }
    public void grab() { duration = lift = yawSpeed = pitchSpeed = 0; tossing = catching = landed = false; }
    public void release(boolean flick) { if (!flick) yawSpeed = pitchSpeed = 0; }
    public void flip() { animate(180, .55f, false); }
    public void toss() { animate(360, .95f, true); }
    private void animate(float degrees, float seconds, boolean toss) {
        startYaw = yaw; startPitch = pitch; turn = degrees; duration = seconds;
        animationTime = lift = yawSpeed = pitchSpeed = spinTravel = 0; tossing = toss; catching = landed = spun = false;
        glow = .7f;
    }
    public void nudge() { headSpeedX = Math.clamp(headSpeedX - 75, -100, 100); headSpeedY = Math.clamp(headSpeedY + 35, -120, 120); }
    /** Alternate a nod and a sideways shimmy, with a directional spring in the plate. */
    public void poke(float x, float y, boolean head) {
        rollSpeed = Math.clamp(rollSpeed + x * 65, -110, 110);
        bobSpeed = Math.clamp(bobSpeed + y * 9, -18, 18);
        glow = .8f;
        if (head) {
            reaction++; reactionAge = 0;
            headSpeedX = reaction % 2 == 0 ? 55 : -95;
            headSpeedY = reaction % 2 == 0 ? -115 : 40;
        }
    }
    public void lookAt(float x, float y, boolean watching) {
        targetX = watching ? Math.clamp(y, -1, 1) * 4 : 0;
        targetY = watching ? Math.clamp(x, -1, 1) * 5 : 0;
    }
    public Catch catchToss() {
        if (!tossing || duration <= 0 || animationTime / duration < .2f) return Catch.NONE;
        float phase = animationTime / duration;
        Catch result = phase >= .65f && phase <= .92f ? Catch.PERFECT : Catch.CAUGHT;
        catchLift = lift; restPitch = startPitch; startPitch = pitch; startYaw = yaw;
        duration = .34f; animationTime = 0; turn = 0; tossing = false; catching = true; landed = false;
        rollSpeed = result == Catch.PERFECT ? 100 : 45; glow = 1; reactionAge = 0; nudge();
        return result;
    }
    public boolean takeLanding() { boolean result = landed; landed = false; return result; }
    public boolean takeSpin() { boolean result = spun; spun = false; return result; }
    private void rotated(float degrees) {
        spinTravel += degrees;
        if (Math.abs(spinTravel) >= 360) { spinTravel %= 360; spun = true; glow = 1; nudge(); }
    }
    public void drag(float dx, float dy) {
        drag(dx,dy,.05f);
    }
    public void drag(float dx, float dy, float seconds) {
        duration = lift = 0; tossing = catching = landed = false;
        float turn = Math.clamp(dx * .65f, -90, 90), tilt = Math.clamp(dy * .5f, -45, 45);
        yaw += turn; pitch = Math.clamp(pitch - tilt, -65, 65);
        rotated(turn);
        rollSpeed = Math.clamp(rollSpeed - turn * .8f, -110, 110);
        float sampleTime = Math.clamp(seconds,1f/240,.08f);
        yawSpeed = Math.clamp(turn / sampleTime, -1080, 1080); pitchSpeed = Math.clamp(-tilt / sampleTime, -160, 160);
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
                lift = catching ? catchLift * (1 - ease) : tossing ? 4 * t * (1 - t) : 0;
                pitch = catching ? startPitch + (restPitch - startPitch) * ease : startPitch + (tossing ? (float)Math.sin(t*Math.PI*2)*14 : 0);
                if (animationTime >= duration) {
                    duration = lift = 0;
                    if (tossing) { landed = true; nudge(); bobSpeed = 17; rollSpeed = -55; glow = .65f; }
                    tossing = catching = false;
                }
            } else if (!dragging) { float change = yawSpeed * dt; yaw += change; rotated(change); pitch = Math.clamp(pitch + pitchSpeed * dt, -65, 65); }
            // A held medal keeps the last input velocity; friction starts on release.
            if (!dragging) { yawSpeed *= (float)Math.exp(-2.8f * dt); pitchSpeed *= (float)Math.exp(-5 * dt); }
            headSpeedX += (-90 * headX - 12 * headSpeedX) * dt;
            headSpeedY += (-90 * headY - 12 * headSpeedY) * dt;
            headX = Math.clamp(headX + headSpeedX * dt, -10, 10);
            headY = Math.clamp(headY + headSpeedY * dt, -12, 12);
            rollSpeed += (-160 * roll - 13 * rollSpeed) * dt;
            bobSpeed += (-130 * bob - 11 * bobSpeed) * dt;
            roll = Math.clamp(roll + rollSpeed * dt, -9, 9);
            bob = Math.clamp(bob + bobSpeed * dt, -2, 2);
            float follow = 1 - (float)Math.exp(-7 * dt);
            lookX += (targetX - lookX) * follow; lookY += (targetY - lookY) * follow;
            glow = Math.max(0, glow - dt * 1.3f); reactionAge += dt;
        }
    }
    public float yaw() { return yaw; }
    public float pitch() { return pitch; }
    public float headX() { return Math.clamp(headX + lookX, -10, 10); }
    public float headY() { return Math.clamp(headY + lookY, -12, 12); }
    public float lift() { return lift; }
    public float roll() { return roll; }
    public float bob() { return bob; }
    public float glow() { return Math.max(glow, Math.min(.65f, Math.abs(yawSpeed) / 350)); }
    public float headScale() { return 1 + .12f * (float)Math.exp(-reactionAge * 8) * (float)Math.sin(reactionAge * 18); }
    public boolean airborne() { return tossing && duration > 0; }
}
