package org.bmp.fieldguidemastery.client;

import net.minecraft.Util;
import org.bmp.fieldguidemastery.config.MasteryClientConfig;

/** Real-time interpolation with continuous retargeting; independent of ticks and frame rate. */
public final class AnimatedValue {
    private double from, target;
    private long started;
    public AnimatedValue(double initial) { from = target = initial; }
    public void target(double next, long now) {
        if (next == target) return;
        from = value(now); target = next; started = now;
    }
    public double value(long now) {
        if (MasteryClientConfig.ANIMATIONS.get() == MasteryClientConfig.Motion.OFF) return target;
        return from + (target - from) * ease(Math.clamp((now - started) / 220d, 0, 1));
    }
    public double value() { return value(Util.getMillis()); }
    public static double ease(double t) { return t * t * (3 - 2 * t); }
    public static float fade(long elapsed, long duration) {
        return MasteryClientConfig.ANIMATIONS.get() == MasteryClientConfig.Motion.OFF ? 1 : (float) ease(Math.clamp(elapsed / (double) duration, 0, 1));
    }
}
