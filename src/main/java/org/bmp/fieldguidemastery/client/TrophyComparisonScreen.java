package org.bmp.fieldguidemastery.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.bmp.fieldguidemastery.network.*;

public final class TrophyComparisonScreen extends JournalScreen {
    private final TrophyComparePacket comparison;
    private final Screen parent;
    private final TrophyVisuals visuals = new TrophyVisuals();
    private int x, y, w, h;

    public static void open(TrophyComparePacket packet) {
        var mc = Minecraft.getInstance();
        if (mc.player != null) mc.setScreen(new TrophyComparisonScreen(packet, mc.screen));
    }
    public TrophyComparisonScreen(TrophyComparePacket packet, Screen parent) {
        super(Component.translatable("mastery.compare.title"));
        this.comparison = packet; this.parent = parent;
    }
    @Override protected void init() {
        prepareJournal();
        w = JOURNAL_WIDTH; h = JOURNAL_HEIGHT;
        x = (width - w) / 2; y = (height - h) / 2;
        addRenderableWidget(new InkButton(x + w - 28, y + 6, 16, 16, Component.literal("×"), this::onClose));
    }
    @Override protected void renderJournal(GuiGraphics g, int mx, int my, float dt) {
        super.renderBackground(g, mx, my, dt);
        MasteryUi.panel(g, x, y, w, h);
        MasteryUi.text(g, title, x + 12, y + 10, w - 48, MasteryUi.INK);
        MasteryUi.text(g, comparison.other().displayName(), x + 12, y + 34, w - 24, MasteryUi.MUTED);
        int columnWidth = (w - 30) / 2;
        column(g, comparison.own(), Component.translatable("mastery.compare.you"), x + 12, columnWidth);
        column(g, comparison.other(), Component.literal(comparison.ownerName()), x + 18 + columnWidth, columnWidth);
        EntryView own = comparison.own(), other = comparison.other();
        int result = Integer.compare(own == null ? 0 : own.tier(), other.tier());
        if (result == 0) result = Long.compare(own == null ? 0 : own.actions(), other.actions());
        Component verdict = Component.translatable(result == 0 ? "mastery.compare.tie" : result > 0 ? "mastery.compare.ahead" : "mastery.compare.behind");
        String resultText = MasteryUi.fit(font, verdict.getString(), w - 24);
        g.drawString(font, resultText, x + (w - font.width(resultText)) / 2, y + h - 21, MasteryUi.ACCENT, false);
        super.renderJournal(g, mx, my, dt);
    }
    private void column(GuiGraphics g, EntryView v, Component name, int left, int cw) {
        MasteryUi.card(g, left, y + 47, cw, h - 85);
        left += 6; cw -= 12;
        MasteryUi.divider(g, left, y + 64, cw);
        g.drawString(font, font.plainSubstrByWidth(name.getString(), cw), left, y + 51, MasteryUi.INK, false);
        if (v == null || v.tier() == 0) {
            g.drawWordWrap(font, Component.translatable("mastery.compare.unearned"), left, y + 78, cw, MasteryUi.MUTED);
            if (v != null) g.drawWordWrap(font, MasteryUi.next(v), left, y + 112, cw, MasteryUi.INK);
            return;
        }
        TrophyEmblem.draw(g, visuals, v, left + (cw - 30) / 2, y + 70, false);
        int color = MasteryUi.medalColor(v);
        g.drawString(font, Component.translatable("mastery.tier", MasteryScreen.roman(v.tier())), left, y + 110, color, false);
        MasteryUi.text(g, Component.translatable(v.milestone() != null ? "mastery.medal.collected" : v.plant() ? "mastery.total.plant" : "mastery.total.mob", v.actions()), left, y + 128, cw, MasteryUi.INK);
        if (!v.plant() && v.milestone() == null) {
            MasteryUi.bonuses(g, left, y + 153, cw, v.attackBonus(), v.defenceBonus());
        }
    }
    @Override public void renderBackground(GuiGraphics g, int mx, int my, float dt) {}
    @Override public boolean isPauseScreen() { return false; }
    @Override public void onClose() { minecraft.setScreen(parent); }
}
