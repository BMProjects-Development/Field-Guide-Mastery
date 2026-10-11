package org.bmp.fieldguidemastery.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import org.bmp.fieldguidemastery.network.EntryView;

/** Fixed-size medals: higher ranks add weight and ornament without changing the grid. */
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
        int tier = view.tier(), color = alpha(locked ? 0xFF99978E : MasteryUi.tierColor(tier), opacity);
        int dark = shade(color, 0.55f), light = shade(color, 1.35f);
        // A cast plate, with bevels, corner studs, then increasingly elaborate shoulders.
        g.fill(x + 1, y + 1, x + 29, y + 29, alpha(lit ? 0xFFF3E3BD : 0xFFE7D7B4, opacity));
        // Stepped edges and a recessed center read as a medal rather than a flat rectangle.
        g.fill(x + 2, y, x + 28, y + 2, color);
        g.fill(x + 2, y + 28, x + 28, y + 30, dark);
        g.fill(x, y + 2, x + 2, y + 28, color);
        g.fill(x + 28, y + 2, x + 30, y + 28, dark);
        if (tier >= 2) {
            g.fill(x + 4, y + 4, x + 26, y + 21, alpha(locked ? 0xFFC4C2B9 : 0xFFD4C19A, opacity));
            g.fill(x + 4, y + 4, x + 26, y + 5, dark);
        }
        if (tier >= 2) {
            g.renderOutline(x + 1, y + 1, 28, 28, dark);
            g.fill(x + 2, y + 2, x + 28, y + 3, light);
            g.fill(x + 2, y + 27, x + 28, y + 29, dark);
        }
        if (tier >= 3) {
            for (int ox : new int[]{2, 26}) for (int oy : new int[]{2, 26}) {
                g.fill(x + ox, y + oy, x + ox + 2, y + oy + 2, light);
            }
        }
        if (tier >= 4) {
            g.fill(x + 5, y, x + 25, y + 4, dark);
            for (int ox : new int[]{6, 13, 22}) g.fill(x + ox, y, x + ox + 2, y + 3, light);
        }
        if (tier >= 5) {
            // Broad shoulders give the high ranks a cast-metal silhouette.
            g.fill(x, y + 5, x + 4, y + 24, dark);
            g.fill(x + 26, y + 5, x + 30, y + 24, dark);
            for (int oy = 7; oy < 22; oy += 5) {
                g.fill(x, y + oy, x + 3, y + oy + 3, color);
                g.fill(x + 27, y + oy, x + 30, y + oy + 3, color);
                g.fill(x + 1, y + oy, x + 2, y + oy + 1, light);
                g.fill(x + 28, y + oy, x + 29, y + oy + 1, light);
            }
        }
        if (tier >= 6) {
            g.fill(x + 3, y + 5, x + 4, y + 24, dark);
            g.fill(x + 26, y + 5, x + 27, y + 24, dark);
            for (int oy : new int[]{8, 14, 20}) {
                g.fill(x + 2, y + oy, x + 5, y + oy + 2, light);
                g.fill(x + 25, y + oy, x + 28, y + oy + 2, light);
            }
        }
        if (tier >= 7) {
            int gold = locked ? dark : alpha(0xFFB5944C, opacity), goldLight = locked ? light : alpha(0xFFE2C473, opacity);
            g.fill(x + 2, y + 4, x + 5, y + 26, gold);
            g.fill(x + 25, y + 4, x + 28, y + 26, gold);
            g.fill(x + 2, y + 4, x + 3, y + 25, goldLight);
            g.fill(x + 27, y + 4, x + 28, y + 25, goldLight);
            g.fill(x + 4, y + 1, x + 26, y + 4, goldLight);
            g.fill(x + 12, y, x + 18, y + 5, dark);
            g.fill(x + 14, y + 1, x + 16, y + 3, locked ? light : alpha(0xFFFFEAC5, opacity));
            g.fill(x, y + 25, x + 6, y + 30, gold);
            g.fill(x + 24, y + 25, x + 30, y + 30, gold);
        }
        if (tier >= 3) {
            // Split ribbons flank the level plaque without expanding the badge.
            g.fill(x + 3, y + 23, x + 9, y + 29, color);
            g.fill(x + 21, y + 23, x + 27, y + 29, color);
            g.fill(x + 4, y + 24, x + 8, y + 27, light);
            g.fill(x + 22, y + 24, x + 26, y + 27, light);
        }
        if (lit) g.renderOutline(x - 1, y - 1, 32, 32, MasteryUi.ACCENT);
        // Reserve a separate footer: no geometry is drawn in the level plaque's area.
        if (locked) {
            g.fill(x + 6, y + 5, x + 24, y + 21, alpha(0xFFB6B4AB, opacity));
            g.renderOutline(x + 12, y + 9, 6, 7, dark);
            g.fill(x + 10, y + 13, x + 20, y + 20, dark);
            g.fill(x + 14, y + 15, x + 16, y + 18, light);
        } else visuals.head(g, view, x + 6, y + 3, 18, alpha(0xFFFFFFFF, opacity));
        g.flush();
        g.pose().pushPose();
        try {
            // Entity head rendering uses depth. The plaque must be in front of that geometry.
            g.pose().translate(0, 0, 250);
            String level = tier == 0 ? "·" : Integer.toString(tier);
            int tw = Minecraft.getInstance().font.width(level), pw = Math.max(12, tw + 6);
            int px = x + (30 - pw) / 2;
            g.fill(px - 1, y + 21, px + pw + 1, y + 30, dark);
            g.fill(px, y + 21, px + pw, y + 29, tier >= 4 ? color : alpha(0xFFE9D9B5, opacity));
            g.fill(px + 1, y + 21, px + pw - 1, y + 22, light);
            g.drawString(Minecraft.getInstance().font, level, x + (30 - tw) / 2, y + 21, alpha(0xFF30291F, opacity), false);
        } finally { g.pose().popPose(); }
    }
    private static int shade(int color, float amount) {
        int r = Math.min(255, (int) (((color >> 16) & 255) * amount));
        int g = Math.min(255, (int) (((color >> 8) & 255) * amount));
        int b = Math.min(255, (int) ((color & 255) * amount));
        return (color & 0xFF000000) | r << 16 | g << 8 | b;
    }
    private static int alpha(int color, float opacity) { return ((int) (255 * opacity) << 24) | (color & 0xFFFFFF); }
    private TrophyEmblem() {}
}
