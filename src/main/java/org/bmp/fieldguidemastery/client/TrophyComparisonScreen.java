package org.bmp.fieldguidemastery.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.bmp.fieldguidemastery.network.*;

public final class TrophyComparisonScreen extends Screen {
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
        w = Math.min(330, width - 12); h = Math.min(216, height - 12);
        x = (width - w) / 2; y = (height - h) / 2;
        addRenderableWidget(new InkButton(x + w - 23, y + 5, 16, 16, Component.literal("×"), this::onClose));
    }
    @Override public void render(GuiGraphics g, int mx, int my, float dt) {
        super.renderBackground(g, mx, my, dt);
        g.fill(x, y, x + w, y + h, MasteryUi.EDGE);
        g.fill(x + 1, y + 1, x + w - 1, y + h - 1, MasteryUi.PAPER);
        g.drawString(font, title, x + 12, y + 10, MasteryUi.INK, false);
        g.drawString(font, Component.translatable(comparison.other().nameKey()), x + 12, y + 29, MasteryUi.MUTED, false);
        g.fill(x + w / 2, y + 48, x + w / 2 + 1, y + h - 34, 0x558A785D);
        column(g, comparison.own(), Component.translatable("mastery.compare.you"), x + 9, w / 2 - 18);
        column(g, comparison.other(), Component.literal(comparison.ownerName()), x + w / 2 + 9, w / 2 - 18);
        EntryView own = comparison.own(), other = comparison.other();
        int result = Integer.compare(own == null ? 0 : own.tier(), other.tier());
        if (result == 0) result = Long.compare(own == null ? 0 : own.actions(), other.actions());
        Component verdict = Component.translatable(result == 0 ? "mastery.compare.tie" : result > 0 ? "mastery.compare.ahead" : "mastery.compare.behind");
        g.drawString(font, verdict, x + (w - font.width(verdict)) / 2, y + h - 21, MasteryUi.ACCENT, false);
        super.render(g, mx, my, dt);
    }
    private void column(GuiGraphics g, EntryView v, Component name, int left, int cw) {
        g.drawString(font, font.plainSubstrByWidth(name.getString(), cw), left, y + 51, MasteryUi.INK, false);
        if (v == null || v.tier() == 0) {
            g.drawWordWrap(font, Component.translatable("mastery.compare.unearned"), left, y + 78, cw, MasteryUi.MUTED);
            if (v != null) g.drawWordWrap(font, MasteryUi.next(v), left, y + 112, cw, MasteryUi.INK);
            return;
        }
        TrophyEmblem.draw(g, visuals, v, left + (cw - 30) / 2, y + 70, false);
        int color = MasteryUi.tierColor(v.tier());
        g.drawString(font, Component.translatable("mastery.tier", MasteryScreen.roman(v.tier())), left, y + 110, color, false);
        g.drawString(font, Component.translatable(v.plant() ? "mastery.total.plant" : "mastery.total.mob", v.actions()), left, y + 124, MasteryUi.INK, false);
        if (!v.plant()) {
            g.drawString(font, Component.translatable("mastery.attack", MasteryUi.percent(v.attackBonus())), left, y + 140, MasteryUi.INK, false);
            g.drawString(font, Component.translatable("mastery.defence", MasteryUi.percent(v.defenceBonus())), left, y + 152, MasteryUi.INK, false);
        }
    }
    @Override public void renderBackground(GuiGraphics g, int mx, int my, float dt) {}
    @Override public boolean isPauseScreen() { return false; }
    @Override public void onClose() { minecraft.setScreen(parent); }
}
