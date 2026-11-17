package org.bmp.fieldguidemastery.client;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipPositioner;
import net.minecraft.client.gui.screens.inventory.tooltip.DefaultTooltipPositioner;
import net.minecraft.util.FormattedCharSequence;
import java.util.List;
import java.util.ArrayList;
import java.util.function.Consumer;
import com.evandev.fieldguide.client.ClientConstants;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.ImageButton;
import org.bmp.fieldguidemastery.network.MasteryCatalog;

/** A compact, consistent journal canvas. Rendering and pointer input share the same GUI scale. */
abstract class JournalScreen extends Screen {
    protected static final int JOURNAL_WIDTH = 300, JOURNAL_HEIGHT = 200;
    private float journalScale = 1;
    private List<Component> tooltipSource;
    private List<FormattedCharSequence> tooltipLines = List.of();
    private int tooltipWidth;
    private final List<GuideCategoryButton> categoryButtons = new ArrayList<>();
    private Button tabsUp, tabsDown;
    private int tabStart;
    private String selectedCategory = "";
    protected JournalScreen(Component title) { super(title); }
    protected final void prepareJournal() {
        int realWidth = minecraft.getWindow().getGuiScaledWidth();
        int realHeight = minecraft.getWindow().getGuiScaledHeight();
        journalScale = Math.min(1, Math.min(realWidth / (float) (JOURNAL_WIDTH + 56), realHeight / (float) (JOURNAL_HEIGHT + 60)));
        width = (int) Math.ceil(realWidth / journalScale);
        height = (int) Math.ceil(realHeight / journalScale);
    }
    protected final void initCategoryTabs(int x, int y, String selected, Consumer<String> onSelect) {
        selectedCategory = selected;
        categoryButtons.clear();
        tabsUp = addRenderableWidget(new ImageButton(x - 24, y + 10, 24, 20, ClientConstants.TAB_UP_SPRITES,
                b -> { tabStart--; updateCategoryTabs(selectedCategory); }));
        tabsDown = addRenderableWidget(new ImageButton(x - 24, y + 170, 24, 20, ClientConstants.TAB_DOWN_SPRITES,
                b -> { tabStart++; updateCategoryTabs(selectedCategory); }));
        for (int i = 0; i < 6; i++) {
            final int slot = i;
            categoryButtons.add(addRenderableWidget(new GuideCategoryButton(x - 8, y + 32 + i * 23,
                    () -> onSelect.accept(bookCategories().get(tabStart + slot).id()))));
        }
        var categories = bookCategories();
        for (int i = 0; i < categories.size(); i++) if (categories.get(i).id().equals(selected)) {
            if (i < tabStart || i >= tabStart + 6) tabStart = i;
            break;
        }
        updateCategoryTabs(selected);
    }
    protected final List<MasteryCatalog.CategoryView> bookCategories() {
        var categories = new ArrayList<MasteryCatalog.CategoryView>();
        categories.add(new MasteryCatalog.CategoryView("", "mastery.category.all", -1));
        categories.addAll(MasteryClient.categories());
        return categories;
    }
    protected final void updateCategoryTabs(String selected) {
        selectedCategory = selected;
        var categories = bookCategories();
        tabStart = Math.clamp(tabStart, 0, Math.max(0, categories.size() - 6));
        tabsUp.visible = tabStart > 0;
        tabsDown.visible = tabStart + 6 < categories.size();
        for (int i = 0; i < categoryButtons.size(); i++) {
            var button = categoryButtons.get(i);
            button.visible = tabStart + i < categories.size();
            if (button.visible) { var cat = categories.get(tabStart + i); button.category(cat, cat.id().equals(selected)); }
        }
    }
    @Override public final void render(GuiGraphics g, int mx, int my, float dt) {
        super.renderBackground(g, mx, my, dt);
        g.pose().pushPose();
        g.pose().scale(journalScale, journalScale, 1);
        renderJournal(g, (int) (mx / journalScale), (int) (my / journalScale), dt);
        g.pose().popPose();
    }
    protected void renderJournal(GuiGraphics g, int mx, int my, float dt) { super.render(g, mx, my, dt); }
    protected final void journalScissor(GuiGraphics g, int left, int top, int right, int bottom) {
        g.flush();
        g.enableScissor(Math.round(left * journalScale), Math.round(top * journalScale), Math.round(right * journalScale), Math.round(bottom * journalScale));
    }
    protected final void endJournalScissor(GuiGraphics g) { g.flush(); g.disableScissor(); }
    protected final void journalTooltip(GuiGraphics g, List<Component> lines, int mx, int my, float alpha) {
        int realWidth = minecraft.getWindow().getGuiScaledWidth(), realHeight = minecraft.getWindow().getGuiScaledHeight();
        int available = Math.min(220, realWidth - 16);
        if (tooltipSource != lines || tooltipWidth != available) {
            tooltipSource = lines; tooltipWidth = available;
            var wrapped = new java.util.ArrayList<FormattedCharSequence>();
            for (var line : lines) wrapped.addAll(font.split(line, available - 16));
            tooltipLines = List.copyOf(wrapped);
        }
        int count = Math.min(tooltipLines.size(), Math.max(1, (realHeight - 20) / 10));
        int panelHeight = count * 10 + 14;
        int px = Math.round(mx * journalScale), py = Math.round(my * journalScale);
        int left = px + 12 + available > realWidth ? Math.max(4, px - available - 12) : px + 12;
        int top = Math.clamp(py - 8, 4, Math.max(4, realHeight - panelHeight - 4));
        g.flush();
        g.pose().pushPose();
        try {
            g.pose().scale(1 / journalScale, 1 / journalScale, 1); g.pose().translate(left, top, 600);
            g.setColor(1, 1, 1, alpha);
            MasteryUi.panel(g, 0, 0, available, panelHeight);
            g.flush(); g.setColor(1, 1, 1, 1);
            int color = MasteryUi.INK & 0xFFFFFF | Math.max(4, Math.round(alpha * 255)) << 24;
            for (int i = 0; i < count; i++) g.drawString(font, tooltipLines.get(i), 8, 7 + i * 10, color, false);
            g.flush();
        } finally { g.setColor(1, 1, 1, 1); g.pose().popPose(); }
    }
    @Override public void setTooltipForNextRenderPass(List<FormattedCharSequence> tooltip, ClientTooltipPositioner positioner, boolean override) {
        super.setTooltipForNextRenderPass(tooltip, journalScale < 1 ? DefaultTooltipPositioner.INSTANCE : positioner, override);
    }
    @Override public void renderBackground(GuiGraphics g, int mx, int my, float dt) {}
    @Override public final boolean mouseClicked(double mx, double my, int button) { return clickJournal(mx / journalScale, my / journalScale, button); }
    protected boolean clickJournal(double mx, double my, int button) { return super.mouseClicked(mx, my, button); }
    @Override public final boolean mouseReleased(double mx, double my, int button) { return releaseJournal(mx / journalScale, my / journalScale, button); }
    protected boolean releaseJournal(double mx, double my, int button) { return super.mouseReleased(mx, my, button); }
    @Override public final boolean mouseDragged(double mx, double my, int button, double dx, double dy) {
        return dragJournal(mx / journalScale, my / journalScale, button, dx / journalScale, dy / journalScale);
    }
    protected boolean dragJournal(double mx, double my, int button, double dx, double dy) { return super.mouseDragged(mx, my, button, dx, dy); }
    @Override public final boolean mouseScrolled(double mx, double my, double horizontal, double vertical) {
        return scrollJournal(mx / journalScale, my / journalScale, horizontal, vertical);
    }
    protected boolean scrollJournal(double mx, double my, double horizontal, double vertical) { return super.mouseScrolled(mx, my, horizontal, vertical); }
    @Override public void mouseMoved(double mx, double my) { super.mouseMoved(mx / journalScale, my / journalScale); }
}
