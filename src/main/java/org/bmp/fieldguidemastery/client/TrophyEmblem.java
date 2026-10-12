package org.bmp.fieldguidemastery.client;

import net.minecraft.client.gui.GuiGraphics;
import org.bmp.fieldguidemastery.network.EntryView;

/** Fixed-size front views of the same 3D medal shown in inspection. */
public final class TrophyEmblem {
    public static void draw(GuiGraphics g, TrophyVisuals visuals, EntryView view, int x, int y, boolean lit) {
        draw(g, visuals, view, x, y, lit, 1);
    }
    public static void draw(GuiGraphics g, TrophyVisuals visuals, EntryView view, int x, int y, boolean lit, float opacity) {
        draw(g, visuals, view, x, y, lit, opacity, false);
    }
    public static void drawLocked(GuiGraphics g, TrophyVisuals visuals, EntryView view, int x, int y, boolean lit) {
        draw(g, visuals, view, x, y, lit, 1, true);
    }
    private static void draw(GuiGraphics g, TrophyVisuals visuals, EntryView view, int x, int y, boolean lit, float opacity, boolean locked) {
        if (lit) InkButton.corners(g, x - 1, y - 1, 32, 32, MasteryUi.ACCENT);
        TrophyMedal.draw(g, visuals, view, x + 15, y + 15, 30, -7, -4, 0, 0, locked, opacity);
    }
    private TrophyEmblem() {}
}
