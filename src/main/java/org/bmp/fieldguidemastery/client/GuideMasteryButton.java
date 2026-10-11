package org.bmp.fieldguidemastery.client;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.network.chat.Component;
import org.bmp.fieldguidemastery.network.MasteryAction;

/** Contextual link on the entry page; stays in sync while research completes. */
public final class GuideMasteryButton extends InkButton {
    private final Object entry;
    private final int bookLeft, bookTop;
    private boolean trophy;
    private final TrophyVisuals visuals = new TrophyVisuals();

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
            setX(bookLeft + 126); setY(bookTop + 23); setWidth(21); setHeight(21);
            setMessage(Component.translatable("mastery.tier", MasteryScreen.roman(v.tier())));
            setTooltip(null);
        } else {
            setX(bookLeft + 157); setY(bookTop + 139); setWidth(118); setHeight(17);
            setMessage(Component.translatable("mastery.continue"));
            setTooltip(Tooltip.create(Component.translatable("mastery.hint.tab")));
        }
    }
    @Override protected void renderWidget(GuiGraphics g, int mx, int my, float partialTick) {
        if (!trophy) { super.renderWidget(g, mx, my, partialTick); return; }
        var v = MasteryClient.entry(entry);
        if (v != null) {
            g.pose().pushPose(); g.pose().translate(getX(), getY(), 0); g.pose().scale(.7f, .7f, 1);
            TrophyEmblem.draw(g, visuals, v, 0, 0, isHoveredOrFocused()); g.pose().popPose();
        }
    }
}

