package org.bmp.fieldguidemastery.game;

import java.util.Random;

/** One server seed describes the flight for both viewers; the chosen face is independent. */
public final class CoinToss {
    public static final int MAX_TICKS=64;
    public enum Outcome { NORMAL, FUMBLE, EDGE }
    public record Profile(Outcome outcome,double air,double drop,double settle,double spin,float height,float drift,int ticks) {
        public double duration() { return air+drop+settle; }
    }
    public static Profile profile(long seed) {
        if(seed==0) return new Profile(Outcome.NORMAL,1.6,.35,.35,1080,1,7,48);
        Random r=new Random(seed);
        int rare=r.nextInt(8000);
        Outcome outcome=rare<4?Outcome.FUMBLE:rare<6?Outcome.EDGE:Outcome.NORMAL;
        double air=.9+r.nextDouble()*.85, drop=.24+r.nextDouble()*.12, settle=.28+r.nextDouble()*.18;
        double spin=(650+r.nextDouble()*1150)*(r.nextBoolean()?1:-1);
        float height=.55f+r.nextFloat()*.8f, drift=(r.nextFloat()-.5f)*22;
        if(outcome==Outcome.FUMBLE) { air=.2; drop=.18; settle=.45; height=.12f; spin=90; drift=3; }
        if(outcome==Outcome.EDGE) settle=.95;
        return new Profile(outcome,air,drop,settle,spin,height,drift,(int)Math.ceil((air+drop+settle)*20));
    }
    private CoinToss() {}
}
