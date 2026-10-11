package org.bmp.fieldguidemastery.game;

/** Fixed-step rules shared by the GUI and server replay. No character stats, GUI scale or FPS inputs. */
public final class TrickRun {
    public enum Mode { BALANCE, SPIN, CATCH }
    public enum Event { NONE, GOOD, PERFECT, MISS }
    public static final int HZ = 60, LIMIT = 30 * HZ, SAMPLE_BYTES = 5, MAX_REPLAY = LIMIT * SAMPLE_BYTES;
    public record Input(int x, int y, boolean down, boolean toss) {
        public Input {
            if (Math.abs((long)x) > 1000 || Math.abs((long)y) > 1000) throw new IllegalArgumentException("Invalid pointer");
        }
        public void write(byte[] data, int tick) {
            int i = tick * SAMPLE_BYTES;
            data[i] = (byte)(x >> 8); data[i+1] = (byte)x;
            data[i+2] = (byte)(y >> 8); data[i+3] = (byte)y;
            data[i+4] = (byte)((down ? 1 : 0) | (toss ? 2 : 0));
        }
        public static Input read(byte[] data, int tick) {
            int i = tick * SAMPLE_BYTES, flags = data[i+4] & 255;
            if (flags > 3) throw new IllegalArgumentException("Invalid buttons");
            return new Input((short)((data[i]&255)<<8 | data[i+1]&255),
                    (short)((data[i+2]&255)<<8 | data[i+3]&255), (flags&1)!=0, (flags&2)!=0);
        }
    }
    private final Mode mode;
    private int ticks, score, combo, bestCombo, perfects, successes, misses, flight, flightLength, feedback;
    private double tilt = .055, tiltSpeed, angle, speed, travel, lastX;
    private boolean wasDown, wasToss, held, released, finished;
    private Event event = Event.NONE;
    private Event feedbackEvent = Event.NONE;
    public TrickRun(Mode mode) { this.mode = java.util.Objects.requireNonNull(mode); }
    public void step(Input input) {
        if (finished) throw new IllegalStateException("Run already finished");
        boolean click = input.down() && !wasDown, toss = input.toss() && !wasToss;
        event = Event.NONE; if (feedback > 0) feedback--;
        double x = input.x()/1000.0, y = input.y()/1000.0;
        switch (mode) {
            case BALANCE -> {
                // Pointer acts as a hand under the rim. Smooth anticipation beats frantic corrections.
                double t = ticks/(double)HZ;
                double wind = StrictMath.sin(t*2.3)*.18 + StrictMath.sin(t*5.1)*.07;
                tiltSpeed += (tilt*(2.4+t*.09) + x*4 + wind) / HZ;
                tiltSpeed *= .984;
                tilt += tiltSpeed/HZ;
                if (StrictMath.abs(tilt) >= 1) { finished = true; miss(); }
                else { score++; if (StrictMath.abs(tilt)<.1) perfects++; }
            }
            case SPIN -> {
                if (click && released && StrictMath.abs(speed) >= 180) {
                    double alignment = StrictMath.abs(StrictMath.IEEEremainder(angle, 180));
                    int turns = (int)(StrictMath.abs(travel)/360);
                    if (turns >= 1 && alignment <= 55 && StrictMath.hypot(x,y)<=.36) good(alignment <= 12, Math.min(12, turns)*10);
                    else miss();
                    speed = travel = 0; released = false;
                }
                if (input.down()) {
                    if (!wasDown) { held = true; lastX = x; travel = 0; }
                    double movement = Math.clamp(x-lastX, -.18, .18)*900;
                    angle += movement; travel += movement;
                    if (StrictMath.abs(movement) > .2) speed = Math.clamp(speed*.35 + movement*HZ*.65, -2160, 2160);
                    else speed *= .9;
                } else {
                    if (held) { released = true; held = false; travel = 0; }
                    double movement = speed/HZ; angle += movement; travel += movement; speed *= .991;
                    if (released && StrictMath.abs(speed) < 180) { if (StrictMath.abs(travel) >= 360) miss(); travel = 0; released = false; }
                }
            }
            case CATCH -> {
                if (flight == 0 && toss) { flight = 1; flightLength = Math.max(36, 68-combo*2); }
                else if (flight > 0) {
                    if (click) {
                        double phase = flight/(double)flightLength;
                        double distance = StrictMath.hypot(x-medalX(), y-medalY());
                        if (phase >= .2 && distance <= .26) {
                            good(phase >= .68 && phase <= .88 && distance <= .12, 10);
                            flight = 0;
                        } else { miss(); flight = 0; }
                    } else if (++flight >= flightLength) { flight = 0; miss(); }
                }
            }
        }
        lastX = x; wasDown = input.down(); wasToss = input.toss();
        ticks++; if (ticks == LIMIT) finished = true;
    }
    private void good(boolean perfect, int base) {
        successes++; combo++; bestCombo = Math.max(combo, bestCombo);
        score += base * (perfect ? 2 : 1) + Math.min(combo, 20)*2;
        if (perfect) perfects++;
        event = feedbackEvent = perfect ? Event.PERFECT : Event.GOOD; feedback = 36;
    }
    private void miss() { misses++; combo = 0; event = feedbackEvent = Event.MISS; feedback = 36; }
    public static TrickRun replay(Mode mode, byte[] data) {
        if (data.length == 0 || data.length > MAX_REPLAY || data.length % SAMPLE_BYTES != 0)
            throw new IllegalArgumentException("Invalid replay length");
        TrickRun run = new TrickRun(mode);
        for (int tick = 0; tick < data.length/SAMPLE_BYTES; tick++) run.step(Input.read(data, tick));
        if (!run.finished()) throw new IllegalArgumentException("Incomplete run");
        return run;
    }
    public Mode mode() { return mode; }
    public int ticks() { return ticks; }
    public boolean finished() { return finished; }
    public int score() { return score; }
    public int combo() { return combo; }
    public int bestCombo() { return bestCombo; }
    public int perfects() { return perfects; }
    public int successes() { return successes; }
    public int misses() { return misses; }
    public Event event() { return event; }
    public Event feedbackEvent() { return feedbackEvent; }
    public int feedback() { return feedback; }
    public double tilt() { return tilt; }
    public double angle() { return angle; }
    public double speed() { return speed; }
    public boolean released() { return released; }
    public int turns() { return (int)(StrictMath.abs(travel)/360); }
    public boolean airborne() { return flight > 0; }
    public double phase() { return flightLength == 0 ? 0 : flight/(double)flightLength; }
    public double medalX() { return flight == 0 ? 0 : StrictMath.sin((successes+misses)*2.4)*.42*StrictMath.sin(phase()*StrictMath.PI); }
    public double medalY() { return flight == 0 ? .55 : .55-3.6*phase()*(1-phase()); }
    public static int cosmeticLevel(Mode mode, int score) {
        int[] thresholds = thresholds(mode);
        return score >= thresholds[2] ? 3 : score >= thresholds[1] ? 2 : score >= thresholds[0] ? 1 : 0;
    }
    public static int[] thresholds(Mode mode) {
        return mode == Mode.BALANCE ? new int[]{300, 900, 1500} : new int[]{100, 350, 800};
    }
    public static String format(Mode mode, int score) {
        return mode == Mode.BALANCE ? String.format(java.util.Locale.ROOT, "%.2f", score/(double)HZ) : Integer.toString(score);
    }
}
