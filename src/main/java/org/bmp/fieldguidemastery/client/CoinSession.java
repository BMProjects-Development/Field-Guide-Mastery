package org.bmp.fieldguidemastery.client;

/** Owned by one inspection screen, never shared with another screen or world. */
public final class CoinSession {
    public final CoinFlight flight=new CoinFlight();
    public String medal="";
    public boolean choiceHeads=true, resultHeads=true;
    public int wins, losses, streak;
    public boolean played, won;
    public void toss(boolean result) {
        toss(result,0);
    }
    public void toss(boolean result,long seed) {
        if(flight.active()) return;
        resultHeads=result; flight.start(seed); flight.result(result);
    }
    public boolean advance(double seconds) {
        flight.advance(seconds);
        if(!flight.takeLanding()) return false;
        played=true;
        if(flight.outcome()!=org.bmp.fieldguidemastery.game.CoinToss.Outcome.NORMAL) { won=false; return true; }
        won=choiceHeads==resultHeads;
        if(won) { wins++; streak++; } else { losses++; streak=0; }
        return true;
    }
}
