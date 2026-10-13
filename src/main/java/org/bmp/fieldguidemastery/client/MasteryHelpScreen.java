package org.bmp.fieldguidemastery.client;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import org.bmp.fieldguidemastery.network.EntryView;
import org.bmp.fieldguidemastery.progress.BuildRules;
import org.lwjgl.glfw.GLFW;
import java.util.*;

/** Deliberate, scrollable reading instead of instruction tooltips over the showcase. */
public final class MasteryHelpScreen extends JournalScreen {
    private final Screen parent;
    private final EntryView medal;
    private int x, y, tab, scroll, maxScroll;
    private record Line(FormattedCharSequence text, int color) {}
    private final List<Line> lines = new ArrayList<>();
    public MasteryHelpScreen(Screen parent, EntryView medal) { super(Component.translatable("mastery.help.title")); this.parent = parent; this.medal = medal; }
    @Override protected void init() {
        prepareJournal(); x = (width - JOURNAL_WIDTH) / 2; y = (height - JOURNAL_HEIGHT) / 2;
        addRenderableWidget(new InkButton(x + 312, y + 6, 16, 16, Component.literal("×"), this::onClose));
        String[] sections = {"controls", "medals", "balance"};
        for (int i = 0; i < sections.length; i++) {
            final int index = i;
            var b = addRenderableWidget(new InkButton(x + 12 + i * 105, y + 32, 102, 18, Component.translatable("mastery.help.tab." + sections[i]), () -> { tab = index; scroll = 0; rebuildWidgets(); })); b.selected = tab == i;
        }
        addRenderableWidget(new InkButton(x + 12, y + 214, 94, 18, Component.translatable("mastery.inspect.back"), this::onClose));
        addRenderableWidget(new InkButton(x + 286, y + 214, 18, 18, Component.literal("↑"), () -> scroll = Math.max(0, scroll - 44)));
        addRenderableWidget(new InkButton(x + 310, y + 214, 18, 18, Component.literal("↓"), () -> scroll = Math.min(maxScroll, scroll + 44)));
        lines.clear();
        if (tab == 0) { paragraph(Component.translatable("mastery.help.controls"), MasteryUi.INK); paragraph(Component.translatable("mastery.help.inspect"), MasteryUi.INK); }
        else if (tab == 1) {
            if (medal != null) {
                paragraph(medal.displayName(), MasteryUi.ACCENT);
                for (var effect : BuildRules.effects(BuildClient.medal(medal))) paragraph(Component.translatable(effect.stat().key()).append(": " + BuildScreen.amount(effect.stat(), effect.value())), MasteryUi.INK);
                if (medal.milestone() == null && !medal.plant()) {
                    paragraph(Component.translatable("mastery.build.affinity", MasteryUi.percent(BuildRules.affinity(BuildClient.medal(medal), medal.target())), medal.displayName()), MasteryUi.INK);
                    paragraph(Component.translatable("mastery.build.passive", MasteryUi.percent(medal.attackBonus()), MasteryUi.percent(medal.defenceBonus())), MasteryUi.INK);
                } else if (medal.milestone() == null) paragraph(Component.translatable("mastery.build.harvest_affinity", MasteryUi.percent(BuildRules.harvestAffinity(BuildClient.medal(medal), medal.target())), medal.displayName()), MasteryUi.INK);
            }
            paragraph(Component.translatable("mastery.build.family_hint"), MasteryUi.INK);
            paragraph(Component.translatable("mastery.help.rewards"), MasteryUi.INK);
        } else {
            paragraph(Component.translatable("mastery.help.balance"), MasteryUi.INK);
            for (BuildRules.Stat stat : BuildRules.Stat.values()) paragraph(Component.translatable(stat.key()).append(": " + BuildScreen.amount(stat, stat.cap)), MasteryUi.ACCENT);
            paragraph(Component.translatable("mastery.help.special"), MasteryUi.INK);
        }
        maxScroll = Math.max(0, lines.size() * 11 - 142); scroll = Math.clamp(scroll, 0, maxScroll);
    }
    private void paragraph(Component text, int color) { for (var line : font.split(text, 286)) lines.add(new Line(line, color)); lines.add(new Line(Component.empty().getVisualOrderText(), color)); }
    @Override protected void renderJournal(GuiGraphics g, int mx, int my, float dt) {
        MasteryUi.panel(g, x, y, 340, 240); MasteryUi.text(g, title, x + 12, y + 10, 280, MasteryUi.INK);
        MasteryUi.card(g, x + 12, y + 56, 316, 147);
        journalScissor(g, x + 17, y + 59, x + 317, y + 201);
        for (int i = 0; i < lines.size(); i++) { int py = y + 59 + i * 11 - scroll; if (py >= y + 48 && py < y + 201) g.drawString(font, lines.get(i).text(), x + 19, py, lines.get(i).color(), false); }
        endJournalScissor(g);
        if (maxScroll > 0) { int thumb = Math.max(16, 142 * 142 / (142 + maxScroll)), top = y + 59 + (142 - thumb) * scroll / maxScroll; g.fill(x + 321, y + 59, x + 324, y + 201, MasteryUi.TRACK); g.fill(x + 321, top, x + 324, top + thumb, MasteryUi.ACCENT); }
        super.renderJournal(g, mx, my, dt);
    }
    @Override protected boolean scrollJournal(double mx, double my, double horizontal, double vertical) { scroll = Math.clamp(scroll - (int)(vertical * 33), 0, maxScroll); return true; }
    @Override public boolean keyPressed(int key, int scan, int modifiers) {
        int change = switch (key) { case GLFW.GLFW_KEY_DOWN -> 22; case GLFW.GLFW_KEY_UP -> -22; case GLFW.GLFW_KEY_PAGE_DOWN -> 132; case GLFW.GLFW_KEY_PAGE_UP -> -132; case GLFW.GLFW_KEY_HOME -> -maxScroll; case GLFW.GLFW_KEY_END -> maxScroll; default -> 0; };
        if (change != 0) { scroll = Math.clamp(scroll + change, 0, maxScroll); return true; } return super.keyPressed(key, scan, modifiers);
    }
    @Override public boolean isPauseScreen() { return false; }
    @Override public void onClose() { minecraft.setScreen(parent); }
}
