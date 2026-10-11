package org.bmp.fieldguidemastery.client;

/** Damped rotation and a bounded spring for the loosely mounted head. Inspection only. */
public final class MedalMotion {
    private float yaw, pitch, yawSpeed, pitchSpeed, headX, headY, headSpeedX, headSpeedY;
    public MedalMotion() { reset(); }
    public void reset() { yaw = -18; pitch = -8; yawSpeed = pitchSpeed = headX = headY = headSpeedX = headSpeedY = 0; }
    public void drag(float dx, float dy) {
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
            if (!dragging) { yaw += yawSpeed * dt; pitch = Math.clamp(pitch + pitchSpeed * dt, -65, 65); }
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
}
