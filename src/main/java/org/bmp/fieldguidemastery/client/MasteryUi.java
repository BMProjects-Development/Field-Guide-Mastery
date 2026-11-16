package org.bmp.fieldguidemastery.client;

import com.evandev.fieldguide.Constants;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import org.bmp.fieldguidemastery.network.EntryView;
import org.bmp.fieldguidemastery.progress.TrophyTier;
import java.util.*;

public final class MasteryUi {
    public static final int INK = 0xFF493B2D, MUTED = 0xFF776A56, ACCENT = 0xFF65764C, TRACK = 0xFFD6CBAF;
    private static float opacity = 1;
    public static void opacity(float alpha) { opacity = alpha; }
    public static int alpha(int color) { return (color & 0xFFFFFF) | (Math.max(4, Math.round((color >>> 24) * opacity)) << 24); }
    public static String fit(Font font, String text, int width) {
        return font.width(text) <= width ? text : font.plainSubstrByWidth(text, Math.max(0, width - font.width("..."))) + "...";
    }
    public static void text(GuiGraphics g, Component value, int x, int y, int width, int color) {
        var font = Minecraft.getInstance().font;
        g.drawString(font, fit(font, value.getString(), width), x, y, alpha(color), false);
    }
    public static void book(GuiGraphics g, int x, int y) {
        g.blit(Constants.BOOK_TEXTURE, x, y, 0, 0, 300, 200, 300, 200);
        g.blit(Constants.JOURNAL_PAGE_TEXTURE, x, y, 0, 0, 300, 200, 300, 200);
    }
    /** Reuse nine regions of the original toast, preserving its existing border at any panel size. */
    public static void panel(GuiGraphics g, int x, int y, int width, int height) {
        for (int row = 0; row < 3; row++) for (int col = 0; col < 3; col++) {
            int u = col == 0 ? 0 : col == 1 ? 6 : 154;
            int v = row == 0 ? 0 : row == 1 ? 6 : 26;
            int sw = col == 1 ? 148 : 6, sh = row == 1 ? 20 : 6;
            int dx = col == 0 ? 0 : col == 1 ? 6 : width - 6;
            int dy = row == 0 ? 0 : row == 1 ? 6 : height - 6;
            int dw = col == 1 ? width - 12 : 6, dh = row == 1 ? height - 12 : 6;
            g.blit(Constants.TOAST_TEXTURE, x + dx, y + dy, dw, dh, (float) u, (float) v, sw, sh, 160, 32);
        }
    }
    public static void progress(GuiGraphics g, int x, int y, int width, double fraction) {
        g.fill(x, y, x + width, y + 3, alpha(TRACK));
        g.fill(x, y, x + (int) Math.round(width * Math.clamp(fraction, 0, 1)), y + 3, alpha(ACCENT));
    }
    public static Component status(EntryView v) {
        return Component.translatable(!v.discovered() ? "mastery.status.unknown" : v.researchedAt() > 0 ? "mastery.status.researched"
                : v.actions() >= v.required() ? "mastery.status.ready" : "mastery.status.practicing");
    }
    public static Component action(EntryView v) { return Component.translatable("mastery.action." + v.interaction()); }
    public static List<Component> tooltip(EntryView v) {
        var lines = new ArrayList<Component>(); lines.add(v.displayName()); lines.add(status(v));
        if (!v.discovered()) { lines.add(Component.translatable("mastery.scan_first")); return lines; }
        if (v.milestone() != null) lines.add(v.collectionRequirement());
        else lines.add(action(v));
        if (v.interaction().equals("care")) lines.add(Component.translatable("mastery.action.care.details"));
        lines.add(Component.translatable("mastery.progress.exact", v.actions(), v.nextThreshold() > 0 ? v.nextThreshold() : v.actions()));
        if (v.tier() > 0) lines.add(Component.translatable("mastery.rank", TrophyTier.label(v.tier())));
        if (v.tier() > 1 && v.milestone() == null) lines.add(Component.translatable("mastery.earned_levels", TrophyTier.label(v.tier())));
        if (v.nextThreshold() > 0) {
            lines.add(Component.translatable("mastery.remaining", Math.max(0, v.nextThreshold() - v.actions())));
            if (v.researchedAt() > 0 && v.milestone() == null)
                lines.add(Component.translatable("mastery.next_rank", TrophyTier.label(v.tier() + 1), v.nextThreshold()));
        } else lines.add(Component.translatable("mastery.maximum"));
        if (v.milestone() == null && v.researchedAt() == 0) {
            var rules = MasteryClient.rules();
            if (rules != null) lines.add(Component.translatable("mastery.hold_hint", rules.researchSeconds()));
        }
        appendBonuses(lines, v);
        return lines;
    }
    public static void appendBonuses(List<Component> lines, EntryView v) {
        if (v.attackBonus() > 0) lines.add(Component.translatable("mastery.bonus.attack", percent(v.attackBonus())));
        if (v.defenceBonus() > 0) lines.add(Component.translatable("mastery.bonus.defence", percent(v.defenceBonus())));
        if (v.harvestBonus() > 0) lines.add(Component.translatable("mastery.bonus.harvest", percent(v.harvestBonus())));
        if (v.attackBonus() == 0 && v.defenceBonus() == 0 && v.harvestBonus() == 0) lines.add(Component.translatable("mastery.bonus.none"));
    }
    public static String percent(double value) { return String.format(Locale.ROOT, "%.1f", value * 100); }
    private MasteryUi() {}
}
