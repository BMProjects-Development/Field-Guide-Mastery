package org.bmp.fieldguidemastery.client;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import org.bmp.fieldguidemastery.network.MasteryAction;
import org.bmp.fieldguidemastery.progress.TrophyTier;

/** A text-only progress label on the book's upper margin, outside native page controls. */
public final class GuideMasteryButton extends InkButton {
    private final Object entry;
    private final AnimatedValue progress = new AnimatedValue(0);
    private long revision = -1;
    public GuideMasteryButton(int x, int y, Object entry) {
        super(x + 164, y + 5, 116, 17, Component.empty(), () -> {
            var id = com.evandev.fieldguide.client.ClientFieldGuideManager.getEntryId(entry);
            if (id != null) MasteryClient.request(MasteryAction.Action.OPEN, id.toString());
        });
        this.entry = entry; update();
    }
    public void update() {
        if (revision == MasteryClient.revision()) return;
        revision = MasteryClient.revision(); var v = MasteryClient.entry(entry); visible = v != null;
        if (!visible) return;
        setMessage(v.tier() > 0 ? Component.translatable("mastery.rank", TrophyTier.label(v.tier())) : MasteryUi.status(v));
        var tooltip = Component.empty();
        for (var line : MasteryUi.tooltip(v)) { if (!tooltip.getSiblings().isEmpty()) tooltip.append("\n"); tooltip.append(line); }
        setTooltip(net.minecraft.client.gui.components.Tooltip.create(tooltip));
        progress.target(v.nextThreshold() <= 0 ? 1 : Math.min(1, v.actions() / (double) v.nextThreshold()), net.minecraft.Util.getMillis());
    }
    @Override protected void renderWidget(GuiGraphics g, int mx, int my, float dt) {
        update(); renderHover(g);
        MasteryUi.text(g, getMessage(), getX() + 3, getY(), width - 6, MasteryUi.textColor());
        MasteryUi.progress(g, getX() + 3, getY() + 11, width - 6, progress.value());
    }
}
