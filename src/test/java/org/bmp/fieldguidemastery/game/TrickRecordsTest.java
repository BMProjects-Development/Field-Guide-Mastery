package org.bmp.fieldguidemastery.game;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import java.nio.file.*;
import java.util.UUID;
import static org.junit.jupiter.api.Assertions.*;

class TrickRecordsTest {
    @TempDir Path root;
    @Test void personalRecordsLessonsAndSelectedCosmeticsSurviveWorldReload() {
        UUID id=UUID.randomUUID(); Path file=root.resolve("world/trick-records.json");
        TrickRecords store=new TrickRecords(file);
        store.select(id,3); assertEquals(0,store.cosmetic(id));
        TrickRun run=TrickRunTest.caughtRun(new byte[TrickRun.MAX_REPLAY],true);
        assertTrue(store.record(id,run)); assertFalse(store.record(id,run));
        assertEquals(3,store.unlocked(id)); store.select(id,3); assertTrue(store.save());
        TrickRecords reload=new TrickRecords(file);
        assertEquals(run.score(),reload.best(id,TrickRun.Mode.CATCH).score());
        assertEquals(run.bestCombo(),reload.best(id,TrickRun.Mode.CATCH).combo());
        assertEquals(run.perfects(),reload.best(id,TrickRun.Mode.CATCH).perfects());
        assertEquals(3,reload.cosmetic(id)); assertEquals(4,reload.learned(id));
        assertEquals(0,reload.unlocked(UUID.randomUUID()));
        assertEquals(TrickRecords.EMPTY,reload.best(id,TrickRun.Mode.SPIN));
        assertEquals(TrickRecords.EMPTY,new TrickRecords(root.resolve("otherworld/trick-records.json")).best(id,TrickRun.Mode.CATCH));
        assertFalse(reload.record(id,new TrickRun(TrickRun.Mode.CATCH)));
    }
    @Test void weakerAttemptsNeverErasePersonalBests() {
        UUID id=UUID.randomUUID(); TrickRecords store=new TrickRecords(root.resolve("records.json"));
        TrickRun strong=TrickRunTest.caughtRun(new byte[TrickRun.MAX_REPLAY],true); store.record(id,strong);
        TrickRun idle=new TrickRun(TrickRun.Mode.CATCH);
        while(!idle.finished()) idle.step(new TrickRun.Input(0,0,false,false));
        assertFalse(store.record(id,idle)); assertEquals(strong.score(),store.best(id,idle.mode()).score());
    }
    @Test void newCosmeticsFollowMilestonesAndSurviveReloadWithoutChangingLegacyIds() throws Exception {
        UUID id=UUID.randomUUID(); Path file=root.resolve("styles.json");
        Files.writeString(file,"{\"version\":1,\"players\":{\""+id+"\":{\"best\":{\"CATCH\":{\"score\":100,\"combo\":1,\"perfects\":0}},\"cosmetic\":1}}}");
        TrickRecords store=new TrickRecords(file);
        assertTrue(store.writable()); assertEquals(1,store.cosmetic(id));
        store.select(id,4); assertEquals(4,store.cosmetic(id));
        for(int locked:new int[]{2,3,5,6,7,-1,8,Integer.MAX_VALUE}) { store.select(id,locked); assertEquals(4,store.cosmetic(id)); }
        assertTrue(store.save());
        TrickRecords reload=new TrickRecords(file); assertTrue(reload.writable()); assertEquals(4,reload.cosmetic(id));
        reload.record(id,TrickRunTest.caughtRun(new byte[TrickRun.MAX_REPLAY],true));
        reload.select(id,7); assertEquals(7,reload.cosmetic(id)); assertTrue(reload.save());
        assertEquals(7,new TrickRecords(file).cosmetic(id));
    }
    @Test void allFormerlyEquippedStylesRemainLoadableAtTheirOldRequirements() throws Exception {
        int[] oldPoints={0,100,350,800,100,350,800,800};
        for(int style=0;style<oldPoints.length;style++) {
            UUID id=UUID.randomUUID(); Path file=root.resolve("legacy-"+style+".json");
            Files.writeString(file,"{\"version\":1,\"players\":{\""+id+"\":{\"best\":{\"CATCH\":{\"score\":"+oldPoints[style]+",\"combo\":0,\"perfects\":0}},\"cosmetic\":"+style+"}}}");
            var store=new TrickRecords(file); assertTrue(store.writable()); assertEquals(style,store.cosmetic(id));
        }
    }
    @Test void balancePrecisionBelongsToTheBestHoldRatherThanAnUnrelatedShortAttempt() {
        UUID id=UUID.randomUUID(); TrickRecords store=new TrickRecords(root.resolve("records.json"));
        TrickRun shortHold=balance(180,0),longHold=balance(TrickRun.LIMIT,.4);
        assertTrue(longHold.score()>shortHold.score());
        assertTrue(shortHold.perfects()>longHold.perfects());
        store.record(id,shortHold); store.record(id,longHold);
        assertEquals(longHold.perfects(),store.best(id,TrickRun.Mode.BALANCE).perfects());
        assertFalse(store.record(id,shortHold));
        assertEquals(longHold.perfects(),store.best(id,TrickRun.Mode.BALANCE).perfects());
    }
    private static TrickRun balance(int hold,double target) {
        TrickRun r=new TrickRun(TrickRun.Mode.BALANCE); double previous=r.tilt();
        while(!r.finished()) {
            double speed=(r.tilt()-previous)*TrickRun.HZ; previous=r.tilt();
            double lean=r.tilt(),time=r.ticks()/(double)TrickRun.HZ;
            int hand=r.ticks()>=hold?1000:(int)Math.clamp(Math.round((3*(target-lean)-speed*1.5-lean*(2.4+time*.09)/4)*1000),-1000,1000);
            r.step(new TrickRun.Input(hand,0,false,false));
        }
        return r;
    }
    @Test void brokenAndFutureFilesArePreservedVerbatim() throws Exception {
        Path file=root.resolve("records.json");
        for(String bad:new String[]{"{broken","null","{\"version\":2,\"players\":{}}",
                "{\"version\":1,\"players\":{\""+UUID.randomUUID()+"\":{\"best\":{},\"cosmetic\":3}}}"}) {
            Files.writeString(file,bad); TrickRecords store=new TrickRecords(file); assertFalse(store.writable());
            store.select(UUID.randomUUID(),0); assertFalse(store.save()); assertEquals(bad,Files.readString(file));
        }
    }
}
