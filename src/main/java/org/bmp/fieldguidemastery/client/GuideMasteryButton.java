package org.bmp.fieldguidemastery.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.network.chat.Component;
import org.bmp.fieldguidemastery.network.MasteryAction;

/** Contextual link on the entry page; stays in sync while research completes. */
public final class GuideMasteryButton extends InkButton {
    private final Object entry;
    private final int bookLeft, bookTop;
    private boolean trophy;

    public GuideMasteryButton(int left, int top, Object entry) {
        super(left + 157, top + 139, 118, 17, Component.translatable("mastery.continue"), () -> {
            var id = com.evandev.fieldguide.client.ClientFieldGuideManager.getEntryId(entry);
            if (id != null) MasteryClient.request(MasteryAction.Action.OPEN, id.toString());
        });
        this.entry = entry; bookLeft = left; bookTop = top;
        update();
    }
    public void update() {
        var v = MasteryClient.entry(entry);
        visible = v != null && (v.tier() > 0 || MasteryClient.researchMode());
        active = visible;
        trophy = v != null && v.tier() > 0;
        if (trophy) {
            setX(bookLeft + 122); setY(bookTop + 23); setWidth(28); setHeight(16);
            setMessage(Component.translatable("mastery.tier", MasteryScreen.roman(v.tier())));
            setTooltip(Tooltip.create(Component.translatable("mastery.view_trophy")));
        } else {
            setX(bookLeft + 157); setY(bookTop + 139); setWidth(118); setHeight(17);
            setMessage(Component.translatable("mastery.continue"));
            setTooltip(Tooltip.create(Component.translatable("mastery.hint.tab")));
        }
    }
    @Override protected void renderWidget(GuiGraphics g, int mx, int my, float partialTick) {
        if (!trophy) { super.renderWidget(g, mx, my, partialTick); return; }
        int x = getX() + 2, y = getY() + 3;
        int color = isHoveredOrFocused() ? 0xFFB98532 : MasteryUi.ACCENT;
        g.fill(x, y + 1, x + 10, y + 3, color);
        g.fill(x + 1, y + 3, x + 9, y + 5, color);
        g.fill(x + 3, y + 5, x + 7, y + 7, color);
        g.fill(x + 4, y + 7, x + 6, y + 9, color);
        g.fill(x + 1, y + 9, x + 9, y + 10, color);
        var v = MasteryClient.entry(entry);
        if (v != null) g.drawString(Minecraft.getInstance().font, MasteryScreen.roman(v.tier()), x + 13, y + 2, color, false);
        if (isHoveredOrFocused()) g.fill(getX(), getY() + height - 1, getX() + width, getY() + height, color);
    }
}

