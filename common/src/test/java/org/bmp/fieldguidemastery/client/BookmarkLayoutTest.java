package org.bmp.fieldguidemastery.client;

import org.junit.jupiter.api.Test;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

class BookmarkLayoutTest {
    @Test void avoidsEitherOrBothNeighborsAcrossScales() {
        for (int w : new int[]{320, 356, 427, 640, 960, 1280, 1920}) {
            int h = Math.max(240, w * 9 / 16);
            int x = Math.min(w - 24, (w - 300) / 2 + 297);
            for (int flags = 0; flags < 4; flags++) {
                var occupied = new ArrayList<BookmarkLayout.Rect>();
                if ((flags & 1) != 0) occupied.add(new BookmarkLayout.Rect(x, h / 2 - 35, 24, 24));
                if ((flags & 2) != 0) occupied.add(new BookmarkLayout.Rect(x - 2, h / 2 - 10, 26, 24));
                var slot = BookmarkLayout.find(w, h, -35, occupied);
                assertNotNull(slot);
                assertTrue(slot.x() >= 0 && slot.x() + 24 <= w && slot.y() >= 0 && slot.y() + 24 <= h);
                assertTrue(occupied.stream().noneMatch(slot::intersects));
            }
        }
    }

    @Test void fullScreenOverlayLeavesKeyboardAccessOnly() {
        assertNull(BookmarkLayout.find(320, 240, -1000, List.of(new BookmarkLayout.Rect(0, 0, 320, 240))));
    }
}
