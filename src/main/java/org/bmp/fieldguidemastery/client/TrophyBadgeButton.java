package org.bmp.fieldguidemastery.client;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import org.bmp.fieldguidemastery.network.EntryView;
import java.util.function.Consumer;

public final class TrophyBadgeButton extends InkButton {
    private EntryView view;
    private final TrophyVisuals visuals;

    public TrophyBadgeButton(int x, int y, int width, TrophyVisuals visuals, Consumer<EntryView> select) {
        super(x, y, width, 46, Component.empty(), () -> {});
        this.visuals = visuals;
        this.select = select;
    }
    private final Consumer<EntryView> select;
    public void entry(EntryView entry) {
        view = entry; visible = entry != null; active = visible;
        if (entry != null) setMessage(Component.translatable("mastery.badge", entry.displayName(), entry.tier()));
    }
    public EntryView entry() { return view; }
    @Override public void onPress() { if (view != null) select.accept(view); }
    @Override protected void renderWidget(GuiGraphics g, int mx, int my, float partialTick) {
        if (view == null) return;
        boolean lit = isHoveredOrFocused();
        g.fill(getX(), getY(), getX() + width, getY() + height, lit ? MasteryUi.HOVER : 0x148A785D);
        int iconX = getX() + (width - 30) / 2;
        if (view.tier() == 0) TrophyEmblem.drawLocked(g, visuals, view, iconX, getY() + 1, false);
        else TrophyEmblem.draw(g, visuals, view, iconX, getY() + 1, false);
        var font = Minecraft.getInstance().font;
        String label = MasteryUi.fit(font, view.milestone() == null ? view.displayName().getString()
                : view.milestone().count() + " · " + MasteryScreen.roman(view.milestone().tier()), width - 6);
        g.drawString(font, label, getX() + (width - font.width(label)) / 2, getY() + 34, MasteryUi.INK, false);
        if (lit) g.renderOutline(getX(), getY(), width, height, MasteryUi.EDGE);
    }
}

