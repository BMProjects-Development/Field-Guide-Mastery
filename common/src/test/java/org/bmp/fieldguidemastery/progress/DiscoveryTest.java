package org.bmp.fieldguidemastery.progress;

import org.bmp.fieldguidemastery.api.Progress;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import java.nio.file.Path;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

class DiscoveryTest {
    @Test void emptyAndLargeCatalogsUseExactCutoffs() {
        assertFalse(Progress.EMPTY.reached(100));
        var almost = new Progress(Integer.MAX_VALUE - 1, Integer.MAX_VALUE, List.of(100, 25, 25, -5, 120));
        assertEquals(25, almost.current());
        assertEquals(100, almost.next());
        assertEquals(1, almost.remaining());
        assertFalse(almost.reached(100));
        assertTrue(new Progress(1, 4, List.of()).reached(25));
        assertFalse(new Progress(1, 4, List.of()).reached(26));
        assertThrows(IllegalArgumentException.class, () -> new Progress(2, 1, List.of()));
    }

    @Test void stagesSurviveRejoinAndCatalogGrowth(@TempDir Path path) {
        UUID id = UUID.randomUUID();
        var store = new ProgressStore(path);
        store.get(id).stages.add("overall@50");
        store.changed(id);
        store.unload(id);
        var saved = new ProgressStore(path).get(id);
        assertFalse(new Progress(1, 4, List.of(50)).reached(50));
        assertFalse(saved.stages.add("overall@50"));
    }
}
