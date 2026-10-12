package org.bmp.fieldguidemastery.client;

import com.evandev.fieldguide.api.GuideEntry;
import com.evandev.fieldguide.ModTags;
import com.evandev.fieldguide.client.ClientFieldGuideManager;
import com.evandev.fieldguide.entry.EntryResolver;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.BushBlock;
import org.bmp.fieldguidemastery.network.EntryView;
import java.util.*;

public final class MasteryUi {
    public static final int INK = 0xFF493B2D, MUTED = 0xFF776A56, ACCENT = 0xFF65764C;
    public static final int PAPER = 0xFFFFF8E8, EDGE = 0xFFAB9875, SURFACE = 0xFFF1E8D2;
    public static final int TRACK = 0xFFD6CBAF, HOVER = 0x2465764C;
    /** Raised paper with a closed frame; its visible edges match the supplied bounds. */
    public static void card(GuiGraphics g, int x, int y, int w, int h) {
        g.fill(x, y, x + w, y + h - 1, EDGE);
        g.fill(x + 1, y + 1, x + w - 1, y + h - 2, 0xFFF8F0DE);
        g.fill(x + 1, y + 1, x + w - 1, y + 2, 0xFFFFFDF4);
        g.fill(x + 1, y + 2, x + 2, y + h - 2, PAPER);
        g.fill(x + 1, y + h - 1, x + w, y + h, 0xFFCCBC9A);
    }
    public static void section(GuiGraphics g, Component title, int x, int y, int w) {
        g.fill(x - 3, y - 4, x + w + 3, y + 12, SURFACE);
        g.fill(x - 3, y + 12, x + w + 3, y + 13, TRACK);
        text(g, title, x + 2, y, w - 6, ACCENT);
    }
    public static void divider(GuiGraphics g, int x, int y, int w) {
        g.fill(x, y, x + w, y + 1, TRACK);
        g.fill(x, y + 1, x + w, y + 2, PAPER);
    }
    public static void searchField(GuiGraphics g, int x, int y, int w, int h, boolean focused) {
        g.fill(x, y, x + w, y + h, focused ? ACCENT : EDGE);
        g.fill(x + 1, y + 1, x + w - 1, y + h - 1, 0xFFE9DFC7);
        g.fill(x + 2, y + 2, x + w - 2, y + 3, TRACK);
        g.fill(x + 1, y + h - 2, x + w - 1, y + h - 1, PAPER);
        int ix = x + 6, iy = y + (h - 9) / 2;
        g.renderOutline(ix, iy, 6, 6, focused ? ACCENT : MUTED);
        g.fill(ix + 5, iy + 5, ix + 7, iy + 7, MUTED);
        g.fill(ix + 7, iy + 7, ix + 9, iy + 9, MUTED);
        g.fill(x + 19, y + 4, x + 20, y + h - 4, TRACK);
    }
    public static void displayCase(GuiGraphics g, int x, int y, int w, int h) {
        g.fill(x, y, x + w, y + h, 0xFF9D8762);
        g.fill(x + 1, y + 1, x + w - 1, y + h - 1, 0xFF534836);
        g.fill(x + 3, y + 3, x + w - 3, y + h - 3, 0xFF302D29);
        g.fill(x + 3, y + 3, x + w - 3, y + 5, 0xFF24231F);
        g.fill(x + 4, y + h - 5, x + w - 4, y + h - 3, 0xFF66563D);
        InkButton.corners(g, x + 5, y + 5, w - 10, h - 10, 0xFF827357);
    }
    public static void medalMount(GuiGraphics g, int x, int y, int w, int h) {
        card(g, x, y, w, h);
        g.fill(x + 5, y + 5, x + w - 6, y + h - 6, SURFACE);
        InkButton.corners(g, x + 7, y + 7, w - 15, h - 15, EDGE);
        g.fill(x + 13, y + h - 17, x + w - 14, y + h - 15, 0x28A18A61);
    }
    public static void bonuses(GuiGraphics g, int x, int y, int w, double attack, double defence) {
        int gap = 4 + (w & 1), half = (w - gap) / 2;
        bonus(g, x, y, half, "mastery.stat.attack", attack, false);
        bonus(g, x + half + gap, y, half, "mastery.stat.defence", defence, true);
    }
    private static void bonus(GuiGraphics g, int x, int y, int w, String key, double value, boolean shield) {
        card(g, x, y, w, 29);
        bonusIcon(g, x + 5, y + 7, shield);
        text(g, Component.translatable(key), x + 23, y + 4, w - 27, MUTED);
        text(g, Component.literal("+" + percent(value) + "%"), x + 23, y + 15, w - 27, ACCENT);
    }
    private static final String[] SWORD = {
            "..........OO..", ".........OHHO.", "........OHHMO.", ".......OHHMO..",
            "......OHHMO...", ".....OHHMO....", "....OHHMO.....", "...BOHMO......",
            "..BGGMO.......", "...BGGB.......", "..OLBBGB......", ".OLLO.BB......",
            "OLLO..........", ".OO..........."
    };
    private static final String[] SHIELD = {
            "..OOOOOOOOOO..", ".OBGGGGGGGGBO.", ".OGHSSSSSSMGO.", ".OGHSSSSSSMGO.",
            ".OGHSSHHSSMGO.", ".OGHSHGGHSMGO.", ".OGHSHGGHSMGO.", ".OGHSSHHSSMGO.",
            "..OGSSSSSMGO..", "..OGHSSSSMGO..", "...OGHSSMGO...", "....OGHMGO....",
            ".....OGGO.....", "......OO......"
    };
    private static void bonusIcon(GuiGraphics g, int x, int y, boolean shield) {
        String[] sprite = shield ? SHIELD : SWORD;
        for (int row = 0; row < sprite.length; row++) for (int col = 0; col < sprite[row].length(); col++) {
            int color = switch (sprite[row].charAt(col)) {
                case 'O' -> 0xFF554B38;
                case 'H' -> shield ? 0xFFAEB98A : 0xFFFFFDF0;
                case 'S' -> 0xFF78865D;
                case 'M' -> shield ? 0xFF536441 : 0xFF8B9B98;
                case 'B' -> 0xFF936A38;
                case 'G' -> 0xFFD2B66B;
                case 'L' -> 0xFF806144;
                default -> 0;
            };
            if (color != 0) g.fill(x + col, y + row, x + col + 1, y + row + 1, color);
        }
    }
    public static void panel(GuiGraphics g, int x, int y, int w, int h) {
        g.fill(x + 3, y + 4, x + w + 3, y + h + 4, 0x55000000);
        g.blit(net.minecraft.resources.ResourceLocation.parse("fieldguide:textures/gui/book.png"), x - 7, y - 8, w + 14, h + 16, 4, 14, 292, 178, 300, 200);
        g.fill(x + 3, y + 3, x + w - 3, y + h - 3, PAPER);
        g.fill(x + 3, y + 3, x + w - 3, y + 26, SURFACE);
        g.fill(x + 10, y + 26, x + w - 10, y + 27, TRACK);
        g.fill(x + 3, y + h - 34, x + w - 3, y + h - 3, SURFACE);
        g.fill(x + 10, y + h - 34, x + w - 10, y + h - 33, TRACK);
    }
    public static String fit(Font font, String text, int width) {
        if (font.width(text) <= width) return text;
        return font.plainSubstrByWidth(text, Math.max(0, width - font.width("…"))) + "…";
    }
    public static void text(GuiGraphics g, Component text, int x, int y, int width, int color) {
        var font = Minecraft.getInstance().font;
        g.drawString(font, fit(font, text.getString(), width), x, y, color, false);
    }
    /** Reserve a fixed text region so translations cannot collide with the next control. */
    public static void paragraph(GuiGraphics g, Component text, int x, int y, int width, int lines, int color) {
        var font = Minecraft.getInstance().font;
        var wrapped = font.split(text, Math.max(1, width));
        for (int i = 0; i < Math.min(lines, wrapped.size()); i++) {
            if (i == lines - 1 && wrapped.size() > lines) g.drawString(font, "…", x, y + i * 11, color, false);
            else g.drawString(font, wrapped.get(i), x, y + i * 11, color, false);
        }
    }
    public static void progress(GuiGraphics g, int x, int y, int width, float amount, int color) {
        var font = Minecraft.getInstance().font;
        float normalized = Float.isNaN(amount) ? 0 : Math.clamp(amount, 0, 1);
        int percentage = normalized >= 1 ? 100 : (int) (normalized * 100);
        String label = percentage + "%";
        // A fixed label slot keeps the bar still as the number of digits changes.
        int barWidth = Math.max(0, width - font.width("100%") - 6);
        bar(g, x, y, barWidth, normalized, color);
        g.drawString(font, label, x + width - font.width(label), y - 2, INK, false);
    }
    public static void bar(GuiGraphics g, int x, int y, int w, float amount, int color) {
        if (w < 3) return;
        float normalized = Float.isNaN(amount) ? 0 : Math.clamp(amount, 0, 1);
        g.fill(x, y - 1, x + w, y + 5, EDGE);
        g.fill(x + 1, y, x + w - 1, y + 4, TRACK);
        g.fill(x + 1, y, x + w - 1, y + 1, 0xFFC0B28F);
        int end = x + 1 + Math.round((w - 2) * normalized);
        if (end > x + 1) {
            g.fill(x + 1, y, end, y + 4, color);
            g.fill(x + 1, y, end, y + 1, 0x40FFFFFF);
            g.fill(x + 1, y + 3, end, y + 4, 0x26000000);
            if (normalized < 1) g.fill(end - 1, y, end, y + 4, 0x70FFF5D0);
        }
        if (w >= 64) for (int i = 1; i < 4; i++) g.fill(x + w * i / 4, y + 2, x + w * i / 4 + 1, y + 4, 0x33816D4A);
        g.fill(x, y + 5, x + w, y + 6, PAPER);
    }
    public static int tierColor(int tier) { return 0xFF000000 | org.bmp.fieldguidemastery.progress.TrophyTier.color(tier); }
    public static int medalColor(EntryView entry) { return 0xFF000000 | entry.color(); }
    public static String percent(double amount) { return String.format(Locale.ROOT, "%.1f", amount * 100); }
    public static boolean studying(EntryView v) { return v != null && v.id().equals(MasteryClient.activeResearch()); }
    public static Component stage(EntryView v) {
        if (v != null && v.milestone() != null) return Component.translatable(v.tier() > 0 ? "mastery.medal.earned" : "mastery.medal.locked");
        if (v != null && v.boss() && v.tier() == 0) return Component.translatable(v.researchedAt() > 0 ? "mastery.boss.studied" : "mastery.boss.unknown");
        if (v == null || !v.discovered()) return Component.translatable("mastery.stage.scan");
        if (v.tier() > 0) return Component.translatable("mastery.tier", MasteryScreen.roman(v.tier()));
        if (studying(v)) return Component.translatable("mastery.stage.studying");
        return Component.translatable(v.actions() >= v.required() ? "mastery.stage.ready" : "mastery.stage.practice");
    }
    public static Component next(EntryView v) {
        if (v.milestone() != null) return Component.translatable("mastery.medal.progress", Math.min(v.actions(), v.required()), v.required());
        if (v.boss()) return Component.translatable(v.nextThreshold() == 0 ? "mastery.boss.maximum" : v.researchedAt() == 0 ? "mastery.boss.first" : "mastery.boss.progress", v.actions(), v.nextThreshold());
        if (v.tier() == 0 && !MasteryClient.researchMode()) return Component.translatable("mastery.level.classic");
        if (v.tier() == 0) return Component.translatable(v.plant() ? "mastery.practice.plant" : "mastery.practice.mob",
                v.actions(), v.required());
        if (v.nextThreshold() == 0) return Component.translatable(v.plant() ? "mastery.maximum.plant" : "mastery.maximum.mob", v.actions());
        return Component.translatable(v.plant() ? "mastery.remaining.plant" : "mastery.remaining.mob", Math.max(0, v.nextThreshold() - v.actions()),
                MasteryScreen.roman(v.tier() + 1));
    }
    public static List<Component> tooltip(EntryView v) {
        return tooltip(v, net.minecraft.client.gui.screens.Screen.hasShiftDown());
    }
    public static List<Component> tooltip(EntryView v, boolean expanded) {
        List<Component> lines = new ArrayList<>();
        lines.add(v.displayName().withStyle(s -> s.withColor(medalColor(v) & 0xFFFFFF)));
        lines.add(stage(v));
        if (v.milestone() != null) {
            lines.add(v.collectionRequirement());
            lines.add(next(v));
            if (expanded) lines.add(Component.translatable("mastery.medal.design_hint").withStyle(ChatFormatting.GRAY));
            lines.add(Component.translatable("mastery.open_card").withStyle(ChatFormatting.DARK_GRAY));
            return lines;
        }
        if (!expanded) {
            lines.add(Component.translatable("mastery.tooltip.more").withStyle(ChatFormatting.DARK_GRAY));
            return lines;
        }
        lines.add(next(v));
        if (v.boss()) lines.add(Component.translatable("mastery.boss.rules").withStyle(ChatFormatting.GRAY));
        if (MasteryClient.rules() != null) lines.add(Component.translatable("mastery.levels.progress", v.tier(), MasteryClient.rules().levels()).withStyle(ChatFormatting.GRAY));
        if (!v.plant() && v.tier() > 0) {
            lines.add(Component.translatable("mastery.attack", percent(v.attackBonus())).withStyle(ChatFormatting.GREEN));
            lines.add(Component.translatable("mastery.defence", percent(v.defenceBonus())).withStyle(ChatFormatting.GREEN));
        }
        lines.add(Component.translatable("mastery.open_card").withStyle(ChatFormatting.DARK_GRAY));
        return lines;
    }
    public static boolean supports(Object entry) {
        if (!MasteryClient.researchMode()) return false;
        if (MasteryClient.entry(entry) != null) return true;
        if (entry instanceof GuideEntry ge && (ge.virtual() || ge.structureData() != null
                || ge.hasVisualVariants() || ge.targetEntityType() != null)) return false;
        Object core = EntryResolver.resolveCoreEntry(entry);
        var id = ClientFieldGuideManager.getEntryId(entry);
        if (id == null || ClientFieldGuideManager.getInstance().isKillToUnlock(id)) return false;
        return core instanceof EntityType<?> type && type.getCategory() != MobCategory.MISC
                || core instanceof Block block && (block instanceof BushBlock || block.defaultBlockState().is(ModTags.Blocks.PLANTS));
    }
    public static FormattedText guideHint(Object entry, FormattedText original) {
        if (!supports(entry)) return original;
        EntryView v = MasteryClient.entry(entry);
        if (v != null && v.boss()) return original;
        if (v != null && v.tier() > 0) return original;
        Component body = v == null ? Component.translatable("mastery.hint.scan")
                : studying(v) ? Component.translatable("mastery.hint.studying", Math.round(MasteryClient.researchProgress() * 100))
                : v.actions() >= v.required() ? Component.translatable("mastery.hint.ready")
                : Component.translatable("mastery.hint.practice", next(v));
        return stage(v).copy().append("\n\n").append(body);
    }
    private MasteryUi() {}
}

