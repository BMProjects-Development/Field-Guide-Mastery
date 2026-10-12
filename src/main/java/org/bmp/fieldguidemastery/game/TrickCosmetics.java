package org.bmp.fieldguidemastery.game;

/** Stable IDs and distinct records. Every new requirement is at or below its former milestone. */
public final class TrickCosmetics {
    public static final int COUNT = 8;
    private static final int[] BALANCE = {0,300,900,1500,180,600,1080,1320};
    private static final int[] POINTS = {0,100,350,800,60,220,500,650};
    public static int required(int effect, TrickRun.Mode mode) {
        if (!valid(effect)) throw new IllegalArgumentException("Invalid cosmetic");
        return (mode == TrickRun.Mode.BALANCE ? BALANCE : POINTS)[effect];
    }
    public static java.util.List<Integer> ordered() { return java.util.List.of(0,4,1,5,2,6,7,3); }
    public static boolean valid(int effect) { return effect >= 0 && effect < COUNT; }
    public static float progress(int effect, java.util.List<TrickRecords.Best> bests) {
        if (!valid(effect) || bests.size()!=3) return 0;
        if (effect==0) return 1;
        float progress=0;
        for (var mode:TrickRun.Mode.values()) progress=Math.max(progress,bests.get(mode.ordinal()).score()/(float)required(effect,mode));
        return Math.min(1,progress);
    }
    public static boolean unlocked(int effect, java.util.List<TrickRecords.Best> bests) { return valid(effect) && progress(effect,bests)>=1; }
    public static int unlockedCount(java.util.List<TrickRecords.Best> bests) {
        int count = 0;
        for (int i = 0; i < COUNT; i++) if (unlocked(i, bests)) count++;
        return count;
    }
    public static int nextScore(TrickRun.Mode mode,java.util.List<TrickRecords.Best> bests) {
        return ordered().stream().filter(i->!unlocked(i,bests)).mapToInt(i->required(i,mode)).min().orElse(0);
    }
    private TrickCosmetics() {}
}
