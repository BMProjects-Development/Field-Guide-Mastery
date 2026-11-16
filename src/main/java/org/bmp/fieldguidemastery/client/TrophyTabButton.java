package org.bmp.fieldguidemastery.client;

import com.evandev.fieldguide.Constants;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.network.chat.Component;

/** A native Field Guide bookmark using its atlas and existing book icon directly. */
public final class TrophyTabButton extends InkButton {
    public static final int WIDTH = 24, HEIGHT = 24;
    public TrophyTabButton(int x, int y, Runnable action) {
        super(x, y, WIDTH, HEIGHT, Component.translatable("mastery.collection"), action);
        setTooltip(Tooltip.create(getMessage()));
    }
    @Override protected void renderWidget(GuiGraphics g, int mx, int my, float dt) {
        g.blit(Constants.WIDGETS_TEXTURE, getX(), getY(), 0, isHoveredOrFocused() ? 168 : 144, 24, 24, 256, 256);
        g.blit(Constants.DEFAULT_ICON, getX() + 3, getY() + 4, 0, 0, 16, 16, 16, 16);
    }
}
