package org.bmp.fieldguidemastery.client;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import org.bmp.fieldguidemastery.network.EntryView;
import java.util.function.Consumer;

public final class TrophyBadgeButton extends InkButton {
    private EntryView view;
    private final TrophyVisuals visuals;

    public TrophyBadgeButton(int x, int y, TrophyVisuals visuals, Consumer<EntryView> select) {
        super(x, y, 30, 30, Component.empty(), () -> {});
        this.visuals = visuals;
        this.select = select;
    }
    private final Consumer<EntryView> select;
    public void entry(EntryView entry) {
        view = entry; visible = entry != null; active = visible;
        if (entry != null) setMessage(Component.translatable("mastery.badge", Component.translatable(entry.nameKey()), entry.tier()));
    }
    public EntryView entry() { return view; }
    @Override public void onPress() { if (view != null) select.accept(view); }
    @Override protected void renderWidget(GuiGraphics g, int mx, int my, float partialTick) {
        if (view == null) return;
        if (view.tier() == 0) TrophyEmblem.drawLocked(g, visuals, view, getX(), getY(), isHoveredOrFocused());
        else TrophyEmblem.draw(g, visuals, view, getX(), getY(), isHoveredOrFocused());
    }
}

