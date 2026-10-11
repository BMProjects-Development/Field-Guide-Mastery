package org.bmp.fieldguidemastery.client;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;

/** Small book-edge bookmark; all artwork is drawn directly, without texture assets. */
public final class TrophyTabButton extends AbstractButton {
    public static final int WIDTH = 22;
    public static final int HEIGHT = 24;
    private final Runnable action;

    public TrophyTabButton(int x, int y, Runnable action) {
        super(x, y, WIDTH, HEIGHT, Component.translatable("mastery.collection"));
        this.action = action;
        setTooltip(Tooltip.create(getMessage()));
    }

    @Override public void onPress() { action.run(); }

    @Override protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        var player = net.minecraft.client.Minecraft.getInstance().player;
        long pending = 0, ready = 0;
        if (player != null) for (var v : MasteryClient.entries(player.getUUID()).values()) {
            if (v.tier() == 0) { pending++; if (v.actions() >= v.required()) ready++; }
        }
        setTooltip(Tooltip.create(getMessage().copy().append("\n")
                .append(Component.translatable("mastery.tab.pending", pending, ready))));
        int x = getX(), y = getY();
        boolean highlighted = isHoveredOrFocused();
        int edge = highlighted ? 0xFFE4C887 : 0xFF80603B;
        int leather = highlighted ? 0xFF725637 : 0xFF513E2B;
        int gold = active ? 0xFFE6BA51 : 0xFF93866B;
        int shade = active ? 0xFFAD752F : 0xFF6C6252;

        // Stepped corners and stitching give the tab the shape of a leather bookmark.
        g.fill(x + 1, y + 1, x + WIDTH, y + HEIGHT + 1, 0x55000000);
        g.fill(x, y + 1, x + WIDTH, y + HEIGHT - 1, edge);
        g.fill(x, y, x + WIDTH - 2, y + HEIGHT, edge);
        g.fill(x + 1, y + 2, x + WIDTH - 1, y + HEIGHT - 2, leather);
        g.fill(x + 1, y + 1, x + WIDTH - 3, y + HEIGHT - 1, leather);
        g.fill(x + 2, y + 3, x + 3, y + HEIGHT - 3, 0xFF96734A);

        // Cup handles, bowl, stem and pedestal; integer pixels stay crisp at GUI scales.
        int cx = x + 5, cy = y + 5;
        g.fill(cx - 2, cy + 1, cx + 14, cy + 3, shade);
        g.fill(cx - 2, cy + 3, cx, cy + 6, gold);
        g.fill(cx + 12, cy + 3, cx + 14, cy + 6, gold);
        g.fill(cx - 1, cy + 6, cx + 3, cy + 8, shade);
        g.fill(cx + 9, cy + 6, cx + 13, cy + 8, shade);
        g.fill(cx + 1, cy, cx + 11, cy + 6, gold);
        g.fill(cx + 2, cy + 6, cx + 10, cy + 8, gold);
        g.fill(cx + 4, cy + 8, cx + 8, cy + 9, shade);
        g.fill(cx + 5, cy + 9, cx + 7, cy + 12, gold);
        g.fill(cx + 3, cy + 12, cx + 9, cy + 13, gold);
        g.fill(cx + 1, cy + 13, cx + 11, cy + 15, shade);
        g.fill(cx + 2, cy + 1, cx + 10, cy + 2, 0xFFFFE6A0);
        g.fill(cx + 2, cy + 2, cx + 3, cy + 5, 0xFFFFD775);
        if (highlighted) g.fill(cx + 8, cy + 3, cx + 9, cy + 4, 0xFFFFF4CE);
        if (pending > 0) g.fill(x + WIDTH - 5, y + 2, x + WIDTH - 2, y + 5,
                ready > 0 ? 0xFF8FBE91 : 0xFFE6BA51);
    }

    @Override protected void updateWidgetNarration(NarrationElementOutput output) {
        defaultButtonNarrationText(output);
    }

    @Override public void playDownSound(SoundManager manager) {
        manager.play(SimpleSoundInstance.forUI(SoundEvents.BOOK_PAGE_TURN, 1.0F));
    }
}
