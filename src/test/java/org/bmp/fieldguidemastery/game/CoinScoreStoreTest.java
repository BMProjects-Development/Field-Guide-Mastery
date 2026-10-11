package org.bmp.fieldguidemastery.game;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import java.nio.file.*;
import java.util.UUID;
import static org.junit.jupiter.api.Assertions.*;

class CoinScoreStoreTest {
    @TempDir Path root;
    @Test void winnersLosersAndRenamesSurviveWorldReload() {
        var a=UUID.randomUUID(); var b=UUID.randomUUID(); var file=root.resolve("world/coin-scores.json");
        var store=new CoinScoreStore(file);
        store.record(a,"Alpha",b,"Beta"); store.record(b,"Бета",a,"Альфа"); store.record(a,"Альфа",b,"Бета");
        assertTrue(store.save()); var reloaded=new CoinScoreStore(file);
        assertEquals(new CoinScoreStore.Score("Альфа",2,1),reloaded.get(a));
        assertEquals(new CoinScoreStore.Score("Бета",1,2),reloaded.get(b));
        assertEquals(2,reloaded.scores().size());
        assertTrue(new CoinScoreStore(root.resolve("otherworld/coin-scores.json")).scores().isEmpty());
    }
    @Test void malformedAndFutureSavesAreProtected() throws Exception {
        var file=root.resolve("coin-scores.json");
        for(String invalid:new String[]{"{broken","{\"version\":2,\"scores\":{}}","null"}) {
            Files.writeString(file,invalid); var store=new CoinScoreStore(file);
            assertFalse(store.writable()); store.record(UUID.randomUUID(),"A",UUID.randomUUID(),"B");
            assertFalse(store.save()); assertEquals(invalid,Files.readString(file));
        }
    }
}
