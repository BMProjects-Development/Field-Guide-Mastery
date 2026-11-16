package org.bmp.fieldguidemastery.progress;

/** A server-tick hold expires without heartbeats and completes only on an explicit, timely request. */
public final class ResearchHold {
    private final String entry, dimension;
    private final long start;
    private final int duration;
    private long heartbeat;
    public ResearchHold(String entry, long start, int duration, String dimension) {
        this.entry = entry; this.start = start; this.duration = duration; this.dimension = dimension; heartbeat = start;
    }
    public String entry() { return entry; }
    public int duration() { return duration; }
    public int remaining(long tick) { return (int) Math.max(0, duration - (tick - start)); }
    public boolean valid(long tick, String dimension) {
        return this.dimension.equals(dimension) && tick >= start && tick - heartbeat <= 20 && tick - start <= duration + 60;
    }
    public void touch(long tick) { if (valid(tick, dimension)) heartbeat = tick; }
    public boolean complete(long tick, String dimension) { return valid(tick, dimension) && remaining(tick) == 0; }
}
