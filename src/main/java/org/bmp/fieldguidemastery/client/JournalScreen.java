package org.bmp.fieldguidemastery.client;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipPositioner;
import net.minecraft.client.gui.screens.inventory.tooltip.DefaultTooltipPositioner;
import net.minecraft.util.FormattedCharSequence;
import java.util.List;

/** A compact, consistent journal canvas. Rendering and pointer input share the same GUI scale. */
abstract class JournalScreen extends Screen {
    protected static final int JOURNAL_WIDTH = 340, JOURNAL_HEIGHT = 240;
    private float journalScale = 1;
    protected JournalScreen(Component title) { super(title); }
    protected final void prepareJournal() {
        int realWidth = minecraft.getWindow().getGuiScaledWidth();
        int realHeight = minecraft.getWindow().getGuiScaledHeight();
        journalScale = Math.min(1, Math.min(realWidth / (float) (JOURNAL_WIDTH + 28), realHeight / (float) (JOURNAL_HEIGHT + 28)));
        width = (int) Math.ceil(realWidth / journalScale);
        height = (int) Math.ceil(realHeight / journalScale);
    }
    @Override public final void render(GuiGraphics g, int mx, int my, float dt) {
        super.renderBackground(g, mx, my, dt);
        g.pose().pushPose();
        g.pose().scale(journalScale, journalScale, 1);
        renderJournal(g, (int) (mx / journalScale), (int) (my / journalScale), dt);
        g.pose().popPose();
    }
    protected void renderJournal(GuiGraphics g, int mx, int my, float dt) { super.render(g, mx, my, dt); }
    protected final void journalScissor(GuiGraphics g, int left, int top, int right, int bottom) {
        g.flush();
        g.enableScissor(Math.round(left * journalScale), Math.round(top * journalScale), Math.round(right * journalScale), Math.round(bottom * journalScale));
    }
    protected final void endJournalScissor(GuiGraphics g) { g.flush(); g.disableScissor(); }
    protected final void journalTooltip(GuiGraphics g, List<Component> lines, int mx, int my) {
        g.pose().pushPose();
        g.pose().scale(1 / journalScale, 1 / journalScale, 1);
        g.renderComponentTooltip(font, lines, Math.round(mx * journalScale), Math.round(my * journalScale));
        g.pose().popPose();
    }
    @Override public void setTooltipForNextRenderPass(List<FormattedCharSequence> tooltip, ClientTooltipPositioner positioner, boolean override) {
        super.setTooltipForNextRenderPass(tooltip, journalScale < 1 ? DefaultTooltipPositioner.INSTANCE : positioner, override);
    }
    @Override public void renderBackground(GuiGraphics g, int mx, int my, float dt) {}
    @Override public final boolean mouseClicked(double mx, double my, int button) { return clickJournal(mx / journalScale, my / journalScale, button); }
    protected boolean clickJournal(double mx, double my, int button) { return super.mouseClicked(mx, my, button); }
    @Override public final boolean mouseReleased(double mx, double my, int button) { return releaseJournal(mx / journalScale, my / journalScale, button); }
    protected boolean releaseJournal(double mx, double my, int button) { return super.mouseReleased(mx, my, button); }
    @Override public final boolean mouseDragged(double mx, double my, int button, double dx, double dy) {
        return dragJournal(mx / journalScale, my / journalScale, button, dx / journalScale, dy / journalScale);
    }
    protected boolean dragJournal(double mx, double my, int button, double dx, double dy) { return super.mouseDragged(mx, my, button, dx, dy); }
    @Override public final boolean mouseScrolled(double mx, double my, double horizontal, double vertical) {
        return scrollJournal(mx / journalScale, my / journalScale, horizontal, vertical);
    }
    protected boolean scrollJournal(double mx, double my, double horizontal, double vertical) { return super.mouseScrolled(mx, my, horizontal, vertical); }
    @Override public void mouseMoved(double mx, double my) { super.mouseMoved(mx / journalScale, my / journalScale); }
}
