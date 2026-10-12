package org.bmp.fieldguidemastery.game;

import java.util.*;

/** Server-thread-only invitation lifecycle. Accepted tosses cannot be abandoned to avoid a loss. */
public final class CoinMatches {
    public static final int INVITE_TICKS = 600, FLIGHT_TICKS = 48;
    public record Match(UUID id, UUID host, UUID guest, String medal, boolean hostHeads,
                        long expires, long lands, boolean resultHeads,long tossSeed) {
        public boolean started() { return lands > 0; }
        public UUID other(UUID player) { return host.equals(player) ? guest : host; }
        public boolean choice(UUID player) { return host.equals(player) ? hostHeads : !hostHeads; }
        public CoinToss.Profile toss() { return CoinToss.profile(tossSeed); }
        public UUID winner() { return toss().outcome()!=CoinToss.Outcome.NORMAL?null:hostHeads == resultHeads ? host : guest; }
    }
    private final Map<UUID, Match> matches = new HashMap<>();
    private final Map<UUID, UUID> players = new HashMap<>();
    public Match current(UUID player) { return matches.get(players.get(player)); }
    public Match invite(UUID host, UUID guest, String medal, boolean heads, long tick) {
        if (host.equals(guest) || current(host) != null || current(guest) != null) return null;
        Match m = new Match(UUID.randomUUID(), host, guest, medal, heads, tick + INVITE_TICKS, 0, false,0);
        matches.put(m.id(), m); players.put(host, m.id()); players.put(guest, m.id()); return m;
    }
    public Match accept(UUID guest, UUID id, long tick, boolean result) {
        return accept(guest,id,tick,result,0);
    }
    public Match accept(UUID guest, UUID id, long tick, boolean result,long seed) {
        Match m = current(guest);
        if (m == null || !m.id().equals(id) || !m.guest().equals(guest) || m.started() || tick >= m.expires()) return null;
        Match started = new Match(m.id(), m.host(), m.guest(), m.medal(), m.hostHeads(), m.expires(), tick + CoinToss.profile(seed).ticks(), result,seed);
        matches.put(id, started); return started;
    }
    public Match cancel(UUID player, UUID id) {
        Match m = current(player);
        if (m == null || !m.id().equals(id) || m.started()) return null;
        remove(m); return m;
    }
    public List<Match> expired(long tick) { return take(tick, false); }
    public List<Match> landed(long tick) { return take(tick, true); }
    private List<Match> take(long tick, boolean started) {
        List<Match> due = matches.values().stream().filter(m -> m.started() == started
                && tick >= (started ? m.lands() : m.expires())).toList();
        due.forEach(this::remove); return due;
    }
    private void remove(Match m) { matches.remove(m.id()); players.remove(m.host()); players.remove(m.guest()); }
}
