package org.bmp.fieldguidemastery.client;

import com.evandev.fieldguide.Constants;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundEvents;

/** A native Field Guide bookmark using its atlas and existing book icon directly. */
public final class TrophyTabButton extends InkButton {
    public static final int WIDTH = 24, HEIGHT = 24;
    private final ResourceLocation icon;
    public TrophyTabButton(int x, int y, Runnable action) {
        this(x, y, ResourceLocation.parse("fieldguide:textures/gui/icons/info.png"), Component.translatable("mastery.collection"), action);
    }
    public TrophyTabButton(int x, int y, ResourceLocation icon, Component label, Runnable action) {
        super(x, y, WIDTH, HEIGHT, label, action);
        this.icon = icon;
        setTooltip(Tooltip.create(getMessage()));
    }
    @Override protected void renderWidget(GuiGraphics g, int mx, int my, float dt) {
        g.blit(Constants.WIDGETS_TEXTURE, getX(), getY(), 0, isHoveredOrFocused() ? 168 : 144, 24, 24, 256, 256);
        g.blit(icon, getX() + 3, getY() + 4, 0, 0, 16, 16, 16, 16);
    }
    @Override public void playDownSound(SoundManager sounds) { sounds.play(SimpleSoundInstance.forUI(SoundEvents.BOOK_PAGE_TURN, 1)); }
}
