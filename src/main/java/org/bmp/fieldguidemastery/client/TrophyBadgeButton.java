package org.bmp.fieldguidemastery.client;

import net.minecraft.client.Minecraft;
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
        int x = getX(), y = getY(), color = MasteryUi.tierColor(view.tier());
        boolean lit = isHoveredOrFocused();
        g.fill(x + 1, y + 1, x + 29, y + 29, lit ? 0xFFE5D2AA : 0xFFE9DABC);
        g.renderOutline(x, y, 30, 30, color);
        if (lit) g.renderOutline(x - 1, y - 1, 32, 32, MasteryUi.ACCENT);
        visuals.head(g, view, x + 3, y + 2, 24);
        // The level is also written, so identifying a tier never depends on color alone.
        String level = view.tier() == 0 ? "·" : Integer.toString(view.tier());
        int tw = Minecraft.getInstance().font.width(level);
        g.fill(x + 27 - tw, y + 20, x + 29, y + 29, color);
        g.drawString(Minecraft.getInstance().font, level, x + 28 - tw, y + 21, 0xFF30291F, false);
    }
}

