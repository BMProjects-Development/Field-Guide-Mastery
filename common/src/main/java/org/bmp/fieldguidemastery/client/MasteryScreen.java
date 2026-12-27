package org.bmp.fieldguidemastery.client;

import com.evandev.fieldguide.Constants;
import com.evandev.fieldguide.client.ClientConstants;
import com.evandev.fieldguide.client.gui.widget.FieldGuideSearchBox;
import com.evandev.fieldguide.client.gui.widget.PageTurnButton;
import net.minecraft.Util;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.bmp.fieldguidemastery.config.MasteryClientConfig;
import org.bmp.fieldguidemastery.network.EntryView;
import org.bmp.fieldguidemastery.progress.TrophyTier;

import java.util.*;

public final class MasteryScreen extends JournalScreen {
    private enum Filter { ALL, OPEN, RESEARCH, MISSING }
    private final Screen parent;
    private final TrophyVisuals visuals = new TrophyVisuals();
    private final Cell[] cells = new Cell[18];
    private List<EntryView> entries = List.of(), recent = List.of();
    private String initialEntry, category = "", query = "";
    private Filter filter = Filter.ALL;
    private FieldGuideSearchBox search;
    private InkButton filterButton, intro;
    private Button previous, next;
    private int x, y, page, total, unlocked;
    private long revision = -1;
    private Component categoryTitle = Component.empty();
    private List<net.minecraft.util.FormattedCharSequence> coverTitle = List.of(), introLines = List.of();
    private final AnimatedValue collectionProgress = new AnimatedValue(0);

    public MasteryScreen(String selected, Screen parent) {
        super(Component.translatable("mastery.collection"));
        this.initialEntry = selected; this.parent = parent;
    }
    public Screen parent() { return parent; }
    String category() { return category; }
    void selectCategory(String id) { category = id; page = 0; refresh(); }
    @Override protected void init() {
        prepareJournal(); x = (width - 300) / 2; y = (height - 200) / 2;
        addRenderableWidget(new TrophyTabButton(x + 287, y + 54,
                net.minecraft.resources.ResourceLocation.parse("fieldguide:textures/gui/icons/book.png"),
                Component.translatable("mastery.stats.overall"), () -> minecraft.setScreen(new StatisticsScreen(this))));
        initCategoryTabs(x, y, category, this::selectCategory);
        search = addRenderableWidget(new FieldGuideSearchBox(font, x + 80, y + 205, 140, 20, query,
                value -> { query = value; page = query.isBlank() ? 0 : 1; refresh(); }));
        filterButton = addRenderableWidget(new InkButton(x + 157, y + 25, 122, 13, Component.empty(), () -> {
            filter = Filter.values()[(filter.ordinal() + 1) % Filter.values().length];
            if (filter == Filter.MISSING && com.evandev.fieldguide.config.ServerConfig.get().hideUndiscoveredFromSearch) filter = Filter.ALL;
            page = filter == Filter.ALL && query.isBlank() ? 0 : 1; refresh();
        }) {
            @Override protected void renderWidget(GuiGraphics g, int mx, int my, float dt) {
                String text = MasteryUi.fit(font, getMessage().getString(), width);
                g.drawString(font, text, getX() + (width - font.width(text)) / 2, getY() + 2, MasteryUi.mutedColor(), false);
            }
        });
        for (int i = 0; i < cells.length; i++) cells[i] = addRenderableWidget(new Cell());
        previous = addRenderableWidget(new PageTurnButton(x + 15, y + 168, 16, 16, ClientConstants.PREV_PAGE_SPRITES,
                b -> { page--; refresh(); }));
        next = addRenderableWidget(new PageTurnButton(x + 270, y + 168, 16, 16, ClientConstants.NEXT_PAGE_SPRITES,
                b -> { page++; refresh(); }));
        previous.setTooltip(Tooltip.create(Component.translatable("mastery.previous")));
        next.setTooltip(Tooltip.create(Component.translatable("mastery.next")));
        var close = addRenderableWidget(new PageTurnButton(x + 287, y + 26, 24, 24, ClientConstants.BACK_SPRITES, b -> onClose()));
        close.setTooltip(Tooltip.create(Component.translatable("mastery.close")));
        intro = addRenderableWidget(new InkButton(x + 43, y + 124, 80, 14, Component.translatable("mastery.intro.dismiss"), () -> {
            MasteryClientConfig.INTRO_SEEN.set(true); MasteryClientConfig.INTRO_SEEN.save(); refresh();
        }));
        refresh();
        if (initialEntry != null && !initialEntry.isBlank()) {
            String id = initialEntry; initialEntry = null;
            if (MasteryClient.entry(id) != null) openEntry(id);
        }
    }
    private void openEntry(String id) { minecraft.setScreen(new TrophyScreen(id, this)); }
    private int spreads() { return 1 + (entries.size() + 17) / 18; }
    private void refresh() {
        if (search == null) return;
        revision = MasteryClient.revision();
        var activeCategory = bookCategories().stream().filter(c -> c.id().equals(category)).findFirst();
        if (activeCategory.isEmpty()) category = "";
        updateCategoryTabs(category);
        categoryTitle = activeCategory.map(c -> Component.translatable(c.nameKey())).orElse(Component.translatable("mastery.collection"));
        coverTitle = font.split(categoryTitle, 70);
        introLines = font.split(Component.translatable("mastery.intro"), 118);
        var collection = MasteryClient.collection().stream().filter(v -> MasteryClient.inCategory(v.id(), category)).toList();
        total = collection.size(); unlocked = (int) collection.stream().filter(v -> v.tier() > 0).count();
        String needle = query.strip().toLowerCase(Locale.ROOT);
        entries = collection.stream()
                .filter(v -> !com.evandev.fieldguide.config.ServerConfig.get().hideUndiscoveredFromSearch || v.discovered())
                .filter(v -> filter == Filter.ALL || filter == Filter.OPEN && v.tier() > 0
                        || filter == Filter.MISSING && !v.discovered() && v.milestone() == null
                        || filter == Filter.RESEARCH && v.discovered() && v.researchedAt() == 0 && v.milestone() == null)
                .filter(v -> v.displayName().getString().toLowerCase(Locale.ROOT).contains(needle))
                .sorted(Comparator.comparingInt((EntryView v) -> v.milestone() == null ? 0 : 1)
                        .thenComparing(v -> v.displayName().getString()).thenComparing(EntryView::id)).toList();
        recent = collection.stream().filter(v -> v.tier() > 0)
                .sorted(Comparator.comparingLong((EntryView v) -> Math.max(v.lastTrophyAt(), v.researchedAt())).reversed().thenComparing(EntryView::id)).limit(9).toList();
        int firstPage = query.isBlank() && filter == Filter.ALL ? 0 : 1;
        page = Math.clamp(page, firstPage, Math.max(firstPage, spreads() - 1));
        for (int i = 0; i < cells.length; i++) {
            var cell = cells[i]; int index = page == 0 ? i - 9 : (page - 1) * 18 + i;
            var source = page == 0 ? recent : entries;
            cell.view = index >= 0 && index < source.size() ? source.get(index) : null;
            cell.visible = cell.view != null;
            cell.setX(x + (i < 9 ? 22 : 157) + i % 9 % 3 * 41);
            cell.setY(y + 43 + i % 9 / 3 * 41);
            if (cell.view != null) cell.setMessage(cell.view.displayName());
        }
        previous.visible = page > firstPage; next.visible = page + 1 < spreads();
        intro.visible = page == 0 && !MasteryClientConfig.INTRO_SEEN.get();
        intro.setTooltip(Tooltip.create(Component.translatable("mastery.intro")));
        filterButton.setMessage(Component.translatable(page == 0 ? "mastery.recent" : "mastery.filter." + filter.name().toLowerCase(Locale.ROOT)));
        filterButton.setTooltip(Tooltip.create(Component.translatable("mastery.filter.hint")));
        collectionProgress.target(total == 0 ? 0 : unlocked / (double) total, Util.getMillis());
    }
    @Override public boolean isPauseScreen() { return false; }
    @Override public void onClose() { minecraft.setScreen(parent); }
    @Override public void removed() { visuals.clear(); }
    @Override protected boolean clickJournal(double mx, double my, int button) {
        search.setFocused(search.isMouseOver(mx, my));
        return super.clickJournal(mx, my, button);
    }
    @Override protected boolean scrollJournal(double mx, double my, double horizontal, double vertical) {
        if (super.scrollJournal(mx, my, horizontal, vertical)) return true;
        if (vertical > 0 && previous.visible) { page--; refresh(); return true; }
        if (vertical < 0 && next.visible) { page++; refresh(); return true; }
        return false;
    }
    @Override public void tick() {
        if (revision != MasteryClient.revision()) refresh();
    }
    @Override protected void renderJournal(GuiGraphics g, int mx, int my, float dt) {
        MasteryUi.book(g, x, y, page == 0 ? Constants.TITLE_PAGE_TEXTURE : Constants.LIST_PAGE_TEXTURE);
        if (page == 0) {
            int ty = y + 55 - (coverTitle.size() > 2 ? 9 : 0);
            for (var line : coverTitle) {
                if (ty > y + 75) break;
                g.drawString(font, line, x + 83 - font.width(line) / 2, ty, MasteryUi.titleColor(), false);
                ty += 9;
            }
            String count = String.valueOf(unlocked), all = String.valueOf(total);
            g.drawString(font, count, x + 69 - font.width(count) / 2, y + 145, MasteryUi.textColor(), false);
            g.drawString(font, all, x + 97 - font.width(all) / 2, y + 145, MasteryUi.textColor(), false);
            if (MasteryClientConfig.INDICATORS.get()) MasteryUi.progress(g, x + 41, y + 160, 83, collectionProgress.value(Util.getMillis()));
            if (intro.visible) {
                int iy = y + 89;
                for (var line : introLines) {
                    if (iy > y + 116) break;
                    g.drawString(font, line, x + 24, iy, MasteryUi.textColor(), false); iy += 9;
                }
            }
        } else {
            MasteryUi.text(g, categoryTitle, x + 22, y + 27, 122, MasteryUi.mutedColor());
            drawPage(g, String.valueOf(page * 2 - 1), x + 83);
            if (entries.size() > (page - 1) * 18 + 9) drawPage(g, String.valueOf(page * 2), x + 218);
            if (entries.isEmpty()) MasteryUi.text(g, Component.translatable("mastery.empty"), x + 22, y + 90, 122, MasteryUi.mutedColor());
        }
        super.renderJournal(g, mx, my, dt);
    }
    private void drawPage(GuiGraphics g, String number, int cx) {
        g.drawString(font, number, cx - font.width(number) / 2, y + 172, MasteryUi.mutedColor(), false);
    }
    private final class Cell extends InkButton {
        private EntryView view;
        Cell() { super(0, 0, 40, 40, Component.empty(), () -> {}); }
        @Override public void onPress() { openEntry(view.id()); }
        @Override protected void renderWidget(GuiGraphics g, int mx, int my, float dt) {
            if (view == null) return;
            g.blit(Constants.LIST_ENTRY_BACKGROUND_TEXTURE, getX(), getY(), 0, isHoveredOrFocused() ? 40 : 0, 40, 40, 40, 80);
            var medal = view.milestone();
            visuals.full(g, view, getX() + 20, getY() + (medal == null ? 20 : 16), medal == null ? 32 : 24);
            if (MasteryClientConfig.INDICATORS.get() && (view.tier() > 0 || medal != null)) {
                String rank = medal == null ? TrophyTier.label(view.tier()) : medal.count() + " " + TrophyTier.label(medal.tier());
                MasteryUi.text(g, Component.literal(rank), getX() + 2, getY() + 30, 36,
                        view.tier() > 0 ? MasteryUi.titleColor() : MasteryUi.mutedColor());
            }
        }
    }
}
