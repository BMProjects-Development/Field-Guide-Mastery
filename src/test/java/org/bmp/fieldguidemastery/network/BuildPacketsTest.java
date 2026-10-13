package org.bmp.fieldguidemastery.network;

import io.netty.buffer.Unpooled;
import net.minecraft.network.FriendlyByteBuf;
import org.junit.jupiter.api.Test;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

class BuildPacketsTest {
    @Test void buildStatePreservesSlotOrderClaimsAndCosmetics() {
        var packet = new BuildState(true, List.of("guide:zombie", "", "guide:spider", "", "", "guide:flower"),
                "guide:zombie", 6, "guide:zombie|5", "guide:zombie|6", 299, "mastery.build.no_room");
        var b = new FriendlyByteBuf(Unpooled.buffer());
        try { BuildState.CODEC.encode(b, packet); assertEquals(packet, BuildState.CODEC.decode(b)); assertEquals(0, b.readableBytes()); }
        finally { b.release(); }
    }
    @Test void everyActionRoundTripsIncludingNegativeUntrustedSlots() {
        for (var action : BuildAction.Action.values()) {
            var packet = new BuildAction(action, "guide:zombie", -1);
            var b = new FriendlyByteBuf(Unpooled.buffer());
            try { BuildAction.CODEC.encode(b, packet); assertEquals(packet, BuildAction.CODEC.decode(b)); }
            finally { b.release(); }
        }
    }
    @Test void invalidStateCannotAllocateUnboundedSlotLists() {
        assertThrows(IllegalArgumentException.class, () -> new BuildState(false, List.of(), "", 0, "", "", 0, ""));
        assertThrows(IllegalArgumentException.class, () -> new BuildState(false, Collections.nCopies(6, ""), "", -1, "", "", 0, ""));
        assertThrows(IllegalArgumentException.class, () -> new BuildState(false, Collections.nCopies(6, ""), "", 0, "", "", 301, ""));
    }
}
