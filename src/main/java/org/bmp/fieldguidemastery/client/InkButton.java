package org.bmp.fieldguidemastery.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.Tooltip;
import java.time.Duration;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;

/** Quiet paper-and-ink control, shared by the journal and trophy board. */
public class InkButton extends AbstractButton {
    private final Runnable action;
    public boolean selected;
    private boolean primary;
    private boolean clippedTooltip;
    public InkButton primary() { primary = true; return this; }
    @Override public void setMessage(Component message) {
        super.setMessage(message);
        if (clippedTooltip) { setTooltip(null); clippedTooltip = false; }
    }

    public InkButton(int x, int y, int width, int height, Component label, Runnable action) {
        super(x, y, width, height, label);
        this.action = action;
        setTooltipDelay(Duration.ofMillis(400));
    }
    @Override public void onPress() { action.run(); }
    @Override protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        boolean lit = isHoveredOrFocused();
        if (primary && active) g.fill(getX(), getY(), getX() + width, getY() + height, lit ? 0xFF53633E : MasteryUi.ACCENT);
        else {
            g.fill(getX(), getY(), getX() + width, getY() + height, selected || lit && active ? MasteryUi.HOVER : MasteryUi.SURFACE);
            g.renderOutline(getX(), getY(), width, height, active ? MasteryUi.EDGE : MasteryUi.TRACK);
        }
        int color = !active ? MasteryUi.MUTED : primary ? MasteryUi.PAPER : lit || selected ? MasteryUi.ACCENT : MasteryUi.INK;
        var font = Minecraft.getInstance().font;
        String label = MasteryUi.fit(font, getMessage().getString(), width - 8);
        if (font.width(getMessage()) > width - 8 && getTooltip() == null) { setTooltip(Tooltip.create(getMessage())); clippedTooltip = true; }
        g.drawString(Minecraft.getInstance().font, label, getX() + (width - Minecraft.getInstance().font.width(label)) / 2,
                getY() + (height - 8) / 2, color, false);
        if (selected) g.fill(getX() + 3, getY() + height - 2, getX() + width - 3, getY() + height, color);
        else if (lit && active) g.renderOutline(getX(), getY(), width, height, MasteryUi.EDGE);
    }
    @Override protected void updateWidgetNarration(NarrationElementOutput output) { defaultButtonNarrationText(output); }
    @Override public void playDownSound(SoundManager manager) {
        manager.play(SimpleSoundInstance.forUI(SoundEvents.BOOK_PAGE_TURN, 1));
    }
}

