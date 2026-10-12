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

/** Cut parchment labels and olive bookcloth, shared by every journal control. */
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
        renderPaper(g, lit);
        int color = !active ? MasteryUi.MUTED : primary ? MasteryUi.PAPER : lit || selected ? MasteryUi.ACCENT : MasteryUi.INK;
        var font = Minecraft.getInstance().font;
        String label = MasteryUi.fit(font, getMessage().getString(), width - 8);
        if (font.width(getMessage()) > width - 8 && getTooltip() == null) { setTooltip(Tooltip.create(getMessage())); clippedTooltip = true; }
        g.drawString(Minecraft.getInstance().font, label, getX() + (width - Minecraft.getInstance().font.width(label)) / 2,
                getY() + (height - 8) / 2, color, false);
    }
    protected void renderPaper(GuiGraphics g, boolean lit) {
        int x = getX(), y = getY(), r = x + width, b = y + height;
        boolean cloth = active && primary, marked = active && (selected || lit);
        int edge = !active ? MasteryUi.TRACK : cloth ? 0xFF66533A : marked ? 0xFF65764C : 0xFF9D8762;
        int face = !active ? 0xFFE9E1CE : cloth ? lit ? 0xFF60734A : 0xFF4F613D
                : selected ? 0xFFE1E6CC : lit ? 0xFFFFF9E7 : 0xFFF0E4C8;
        int light = cloth ? 0xFF93A16D : active ? 0xFFFFFBEF : 0xFFF3ECDC;
        // The clipped corners and cast lower edge remain inside the clickable rectangle.
        g.fill(x + 2, b - 2, r - 1, b, active ? 0xFFB5A17B : MasteryUi.TRACK);
        g.fill(x + 1, y, r - 1, b - 1, edge);
        g.fill(x, y + 2, r, b - 3, edge);
        g.fill(x + 2, y + 1, r - 2, b - 2, face);
        g.fill(x + 1, y + 2, r - 1, b - 3, face);
        g.fill(x + 2, y + 1, r - 2, y + 2, light);
        g.fill(x + 1, y + 2, x + 2, b - 3, light);
        g.fill(x + 2, b - 3, r - 2, b - 2, cloth ? 0xFF3F5030 : 0xFFD8C6A2);
        if (width >= 38 && height >= 16 && Minecraft.getInstance().font.width(getMessage()) <= width - 12) {
            int stitch = cloth ? 0xFFA5AF7D : selected ? MasteryUi.ACCENT : 0xFFB6A17B;
            for (int end : new int[]{x + 3, r - 4}) {
                g.fill(end, y + 4, end + 1, y + 6, stitch);
                g.fill(end, b - 7, end + 1, b - 5, stitch);
            }
        }
        if (selected && active) {
            g.fill(x + 3, y + 1, x + 5, y + 3, MasteryUi.ACCENT);
            g.fill(x + 3, y + 3, x + 4, y + 4, MasteryUi.ACCENT);
        }
        if (isFocused() && active) corners(g, x + 2, y + 2, width - 4, height - 5, cloth ? MasteryUi.PAPER : MasteryUi.ACCENT);
    }
    static void corners(GuiGraphics g, int x, int y, int w, int h, int color) {
        for (int dx : new int[]{0, w - 3}) for (int dy : new int[]{0, h - 3}) {
            g.fill(x + dx, y + dy + (dy == 0 ? 0 : 2), x + dx + 3, y + dy + (dy == 0 ? 1 : 3), color);
            g.fill(x + dx + (dx == 0 ? 0 : 2), y + dy, x + dx + (dx == 0 ? 1 : 3), y + dy + 3, color);
        }
    }
    @Override protected void updateWidgetNarration(NarrationElementOutput output) { defaultButtonNarrationText(output); }
    @Override public void playDownSound(SoundManager manager) {
        manager.play(SimpleSoundInstance.forUI(SoundEvents.BOOK_PAGE_TURN, 1));
    }
}

