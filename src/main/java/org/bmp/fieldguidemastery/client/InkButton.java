package org.bmp.fieldguidemastery.client;

import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.network.chat.Component;
import java.time.Duration;

/** Plain book text with a soft rectangular hover, without generated button artwork. */
public class InkButton extends AbstractButton {
    private final Runnable action;
    private final AnimatedValue hover = new AnimatedValue(0);
    public boolean selected;
    public InkButton(int x, int y, int width, int height, Component label, Runnable action) {
        super(x, y, width, height, label); this.action = action; setTooltipDelay(Duration.ofMillis(350));
    }
    @Override public void onPress() { action.run(); }
    @Override protected void renderWidget(GuiGraphics g, int mx, int my, float dt) {
        renderHover(g);
        MasteryUi.text(g, getMessage(), getX() + 3, getY() + (height - 8) / 2, width - 6, active ? MasteryUi.INK : MasteryUi.MUTED);
    }
    protected final void renderHover(GuiGraphics g) {
        long now = Util.getMillis(); hover.target(isHoveredOrFocused() || selected ? 1 : 0, now);
        int a = (int) (hover.value(now) * 36);
        if (a > 0) g.fill(getX(), getY(), getX() + width, getY() + height, MasteryUi.alpha(a << 24 | 0x65764C));
    }
    @Override protected void updateWidgetNarration(NarrationElementOutput output) { defaultButtonNarrationText(output); }
}
