package org.bmp.fieldguidemastery.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;

/** Quiet paper-and-ink control, shared by the journal and trophy board. */
public class InkButton extends AbstractButton {
    private final Runnable action;
    public boolean selected;

    public InkButton(int x, int y, int width, int height, Component label, Runnable action) {
        super(x, y, width, height, label);
        this.action = action;
    }
    @Override public void onPress() { action.run(); }
    @Override protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        boolean lit = isHoveredOrFocused();
        if (lit && active) g.fill(getX(), getY(), getX() + width, getY() + height, 0x226E4B2A);
        int color = !active ? MasteryUi.MUTED : lit || selected ? MasteryUi.ACCENT : MasteryUi.INK;
        String label = Minecraft.getInstance().font.plainSubstrByWidth(getMessage().getString(), width - 6);
        g.drawString(Minecraft.getInstance().font, label, getX() + (width - Minecraft.getInstance().font.width(label)) / 2,
                getY() + (height - 8) / 2, color, false);
        if (selected || (lit && active)) g.fill(getX() + 3, getY() + height - 1, getX() + width - 3, getY() + height, color);
    }
    @Override protected void updateWidgetNarration(NarrationElementOutput output) { defaultButtonNarrationText(output); }
    @Override public void playDownSound(SoundManager manager) {
        manager.play(SimpleSoundInstance.forUI(SoundEvents.BOOK_PAGE_TURN, 1));
    }
}

