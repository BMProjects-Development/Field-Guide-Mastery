package org.bmp.fieldguidemastery.game;

/** A seekable, deterministic demonstration using the actual game rules. Never submitted as a player run. */
public final class TrickLesson {
    private final TrickRun.Mode mode;
    private TrickRun run;
    private TrickRun.Input input;
    private int frame;
    private double previousTilt;
    public TrickLesson(TrickRun.Mode mode) { this.mode=mode; reset(); }
    private void reset() { run=new TrickRun(mode); frame=0; previousTilt=run.tilt(); input=new TrickRun.Input(0,0,false,false); }
    public int length() { return switch(mode) { case BALANCE,SPIN->360; case CATCH->240; }; }
    public void advance() {
        if(frame>=length()) reset();
        switch(mode) {
            case BALANCE -> {
                double velocity=(run.tilt()-previousTilt)*TrickRun.HZ; previousTilt=run.tilt();
                double target=frame<45?.34:0;
                int hand=(int)Math.clamp(Math.round((3*(target-run.tilt())-velocity*1.5)*1000),-1000,1000);
                input=new TrickRun.Input(hand,0,false,false);
            }
            case SPIN -> {
                boolean drag=frame<131;
                int x=drag?(frame<121?0:(frame-120)*80):frame<142?Math.max(0,800-(frame-131)*80):0;
                boolean catchNow=run.released() && run.turns()>=2 && Math.abs(StrictMath.IEEEremainder(run.angle(),180))<=12 && frame>=150;
                input=new TrickRun.Input(x,0,drag||catchNow,false);
            }
            case CATCH -> input=new TrickRun.Input((int)Math.round(run.medalX()*1000),(int)Math.round(run.medalY()*1000),
                    run.airborne()&&run.phase()>=.75,frame==60);
        }
        run.step(input); frame++;
    }
    public void seek(int position) {
        reset(); int target=Math.clamp(position,0,length());
        while(frame<target) advance();
    }
    public TrickRun run() { return run; }
    public TrickRun.Input input() { return input; }
    public int frame() { return frame; }
    public String stage() {
        return switch(mode) {
            case BALANCE -> frame<45?"balance.lean":frame<130?"balance.correct":"balance.steady";
            case SPIN -> frame<131?"spin.drag":run.successes()>0?"spin.caught":run.turns()<1?"spin.release":"spin.wait";
            case CATCH -> frame<61?"catch.toss":run.successes()>0?"catch.caught":run.phase()<.5?"catch.rise":"catch.descend";
        };
    }
}
