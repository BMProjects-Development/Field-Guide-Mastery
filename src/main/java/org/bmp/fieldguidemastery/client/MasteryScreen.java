package org.bmp.fieldguidemastery.client;

import com.evandev.fieldguide.client.ClientFieldGuideManager;
import com.evandev.fieldguide.client.gui.screens.*;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.*;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.bmp.fieldguidemastery.network.*;
import org.bmp.fieldguidemastery.progress.CollectionStats;
import org.bmp.fieldguidemastery.progress.CollectionMilestones;
import java.util.*;

public final class MasteryScreen extends JournalScreen {
    private enum Filter { ALL, TROPHIES, RESEARCH, MEDALS }
    private final UUID owner;
    private final String ownerName;
    private final Screen parent;
    private final TrophyVisuals visuals = new TrophyVisuals();
    private final List<TrophyBadgeButton> badges = new ArrayList<>();
    private final List<InkButton> filters = new ArrayList<>(), socialButtons = new ArrayList<>(), statRows = new ArrayList<>();
    private final List<GuideCategoryButton> categoryButtons = new ArrayList<>();
    private boolean socialOpen, achievements;
    private String selected, query = "", category = "";
    private Filter filter = Filter.ALL;
    private List<EntryView> visibleEntries = List.of();
    private int page, categoryPage, x, y, w, h, bw, cols, rows, categorySlots, cellWidth;
    private EditBox search;
    private long revision = -1;
    private String hoveredId = "";
    private long hoverSince;
    private InkButton back, previous, next, research, share, guide, levels, inspect, trophiesTab, achievementsTab, categoryPrevious, categoryNext;

    public MasteryScreen(UUID owner, String ownerName, String selected, Screen parent) {
        super(Component.translatable("mastery.collection"));
        this.owner = owner; this.ownerName = ownerName; this.selected = selected; this.parent = parent;
    }
    private boolean own() { return minecraft != null && minecraft.player != null && owner.equals(minecraft.player.getUUID()); }
    private boolean board() { return selected == null || selected.isBlank(); }
    private EntryView selected() { return MasteryClient.entry(owner, selected); }
    private List<EntryView> filtered() {
        return visibleEntries;
    }
    private List<EntryView> buildEntries() {
        String needle = query.strip().toLowerCase(Locale.ROOT);
        return MasteryClient.collection(owner).stream().filter(v -> MasteryClient.inCategory(v.id(), category))
                .filter(v -> achievements || category.equals(CollectionMilestones.CATEGORY) || (filter == Filter.MEDALS ? v.milestone() != null : v.milestone() == null))
                .filter(v -> achievements || category.equals(CollectionMilestones.CATEGORY) || filter == Filter.ALL || filter == Filter.MEDALS || (filter == Filter.TROPHIES ? v.tier() > 0
                        : v.milestone() == null && v.tier() == 0 && MasteryClient.entries(owner).containsKey(v.id())))
                .filter(v -> v.displayName().getString().toLowerCase(Locale.ROOT).contains(needle))
                .sorted(Comparator.<EntryView>comparingInt(v -> v.tier() > 0 ? 0 : MasteryClient.entries(owner).containsKey(v.id()) ? 1 : 2)
                        .thenComparing(v -> v.milestone() == null ? "" : v.collectionScope().getString())
                        .thenComparingInt(v -> v.milestone() == null ? 0 : v.milestone().tier())
                        .thenComparingLong(v -> v.milestone() == null ? 0 : v.milestone().count())
                        .thenComparing(v -> v.displayName().getString())).toList();
    }
    private List<MasteryCatalog.CategoryView> categories() {
        List<MasteryCatalog.CategoryView> result = new ArrayList<>();
        result.add(new MasteryCatalog.CategoryView("", "mastery.category.all", -1));
        MasteryClient.categories().stream().filter(c -> c.id().equals(CollectionMilestones.CATEGORY)).forEach(result::add);
        MasteryClient.categories().stream().filter(c -> !c.id().equals(CollectionMilestones.CATEGORY)).forEach(result::add);
        return result;
    }
    private void selectTab(boolean stats) { achievements = stats; selected = ""; page = 0; refresh(); }
    private void selectEntry(EntryView v) { selected = v.id(); socialOpen = false; refresh(); setFocused(back); }
    @Override protected void init() {
        prepareJournal();
        w = JOURNAL_WIDTH; h = JOURNAL_HEIGHT;
        x = (width - w) / 2; y = (height - h) / 2;
        bw = w - 32;
        cols = Math.max(1, (bw - 24) / 68); rows = Math.max(1, (h - 126) / 50); cellWidth = (bw - 24) / cols;
        addRenderableWidget(new InkButton(x + w - 23, y + 6, 16, 16, Component.literal("×"), () -> minecraft.setScreen(parent)));
        trophiesTab = addRenderableWidget(new InkButton(x + 8, y + 30, 63, 17, Component.translatable("mastery.tab.trophies"), () -> selectTab(false)));
        achievementsTab = addRenderableWidget(new InkButton(x + 76, y + 30, 94, 17, Component.translatable("mastery.tab.achievements"), () -> selectTab(true)));
        filters.clear();
        int[] widths = {36, 62, 75, 59}; int tx = x + 12;
        for (Filter value : Filter.values()) {
            filters.add(addRenderableWidget(new InkButton(tx, y + 80, widths[value.ordinal()], 18,
                    Component.translatable("mastery.filter." + value.name().toLowerCase(Locale.ROOT)), () -> { filter = value; page = 0; refresh(); })));
            tx += widths[value.ordinal()] + 2;
        }
        search = new EditBox(font, x + 18, y + 59, bw - 36, 14, Component.translatable("mastery.search"));
        search.setBordered(false); search.setTextColor(MasteryUi.INK); search.setTextShadow(false);
        search.setHint(Component.translatable("mastery.search").withColor(MasteryUi.MUTED));
        search.setMaxLength(64); search.setValue(query); search.setResponder(text -> { query = text; page = 0; refresh(); });
        addRenderableWidget(search);
        badges.clear();
        for (int i = 0; i < cols * rows; i++) badges.add(addRenderableWidget(new TrophyBadgeButton(x + 12 + i % cols * cellWidth, y + 104 + i / cols * 50, cellWidth - 4, visuals, this::selectEntry)));
        statRows.clear();
        for (int i = 0; i < Math.max(1, (h - 174) / 22); i++) {
            final int index = i;
            statRows.add(addRenderableWidget(new InkButton(x + 12, y + 142 + i * 22, bw - 24, 20, Component.empty(), () -> {
                var list = filtered(); int n = page * statRows.size() + index; if (n < list.size()) selectEntry(list.get(n));
            }) {
                @Override protected void renderWidget(GuiGraphics g, int mx, int my, float dt) { renderStatRow(g, index, isHoveredOrFocused()); }
            }));
        }
        previous = addRenderableWidget(new InkButton(x + 12, y + h - 26, 20, 18, Component.literal("‹"), () -> { page = Math.max(0, page - 1); refresh(); }));
        next = addRenderableWidget(new InkButton(x + bw - 32, y + h - 26, 20, 18, Component.literal("›"), () -> { page++; refresh(); }));
        back = addRenderableWidget(new InkButton(x + 8, y + 30, 112, 16, Component.translatable("mastery.back_board"), () -> { selected = ""; refresh(); }));
        int dx = x + 118, dw = w - 130;
        research = addRenderableWidget(new InkButton(dx, y + h - 26, dw, 17, Component.translatable("mastery.research"), () ->
                MasteryClient.request(MasteryUi.studying(selected()) ? MasteryAction.Action.CANCEL : MasteryAction.Action.RESEARCH, selected)));
        research.primary();
        share = addRenderableWidget(new InkButton(dx, y + h - 26, dw / 2 - 2, 17, Component.translatable("mastery.share_short"), () -> { socialOpen = !socialOpen; refresh(); }));
        guide = addRenderableWidget(new InkButton(dx + dw / 2 + 2, y + h - 26, dw / 2 - 2, 17, Component.translatable("mastery.guide_short"), this::openGuide));
        levels = addRenderableWidget(new InkButton(x + 14, y + h - 26, 90, 17, Component.translatable("mastery.levels_short"), () -> minecraft.setScreen(new TrophyLevelsScreen(selected(), this, ownerName))));
        inspect = addRenderableWidget(new InkButton(x + 14, y + h - 49, 90, 18, Component.translatable("mastery.inspect"), () -> minecraft.setScreen(new TrophyInspectScreen(selected(), false, this, ownerName))));
        inspect.primary();
        socialButtons.clear();
        MasteryAction.Action[] actions = {MasteryAction.Action.SHARE, MasteryAction.Action.TELL, MasteryAction.Action.BOAST, MasteryAction.Action.COMPARE};
        String[] labels = {"show", "tell", "boast", "compare"};
        for (int i = 0; i < actions.length; i++) {
            final MasteryAction.Action action = actions[i];
            socialButtons.add(addRenderableWidget(new InkButton(dx, y + h - 103 + i * 18, dw, 17, Component.translatable("mastery.social.menu." + labels[i]), () -> {
                MasteryClient.request(action, selected); socialOpen = false; refresh();
            })));
        }
        categorySlots = Math.max(1, (h - 60) / 26); categoryButtons.clear();
        for (int i = 0; i < categorySlots; i++) {
            final int slot = i;
            categoryButtons.add(addRenderableWidget(new GuideCategoryButton(x + w - 27, y + 32 + i * 26, () -> {
                var list = categories(); int n = categoryPage * categorySlots + slot;
                if (n < list.size()) {
                    boolean medals = category.equals(CollectionMilestones.CATEGORY) || filter == Filter.MEDALS;
                    category = list.get(n).id(); page = 0;
                    filter = medals && !category.equals(CollectionMilestones.CATEGORY) ? Filter.MEDALS : Filter.ALL;
                    refresh();
                }
            })));
        }
        int cy = y + h - 22;
        categoryPrevious = addRenderableWidget(new InkButton(x + w - 28, cy, 12, 15, Component.literal("‹"), () -> { categoryPage--; refresh(); }));
        categoryNext = addRenderableWidget(new InkButton(x + w - 15, cy, 12, 15, Component.literal("›"), () -> { categoryPage++; refresh(); }));
        var cats = categories();
        for (int i = 0; i < cats.size(); i++) if (cats.get(i).id().equals(category)) { categoryPage = i / categorySlots; break; }
        refresh();
    }
    private void refresh() {
        if (search == null) return;
        revision = MasteryClient.revision();
        boolean board = board();
        search.visible = trophiesTab.visible = achievementsTab.visible = board;
        trophiesTab.selected = !achievements; achievementsTab.selected = achievements; back.visible = !board;
        for (Filter value : Filter.values()) { var b = filters.get(value.ordinal()); b.visible = board && !achievements && !category.equals(CollectionMilestones.CATEGORY); b.selected = value == filter; }
        var cats = categories();
        if (cats.stream().noneMatch(c -> c.id().equals(category))) category = "";
        categoryPage = Math.max(0, Math.min(categoryPage, (cats.size() - 1) / categorySlots));
        for (int i = 0; i < categoryButtons.size(); i++) {
            int n = categoryPage * categorySlots + i; var b = categoryButtons.get(i);
            b.visible = board && n < cats.size();
            if (n < cats.size()) b.category(cats.get(n), cats.get(n).id().equals(category));
        }
        categoryPrevious.visible = categoryNext.visible = board && cats.size() > categorySlots;
        categoryPrevious.active = categoryPage > 0; categoryNext.active = (categoryPage + 1) * categorySlots < cats.size();
        visibleEntries = buildEntries();
        var entries = filtered(); int slots = achievements ? statRows.size() : cols * rows;
        int pages = Math.max(1, (entries.size() + slots - 1) / slots); page = Math.max(0, Math.min(page, pages - 1));
        for (int i = 0; i < badges.size(); i++) { int n = page * slots + i; badges.get(i).entry(board && !achievements && n < entries.size() ? entries.get(n) : null); }
        for (int i = 0; i < statRows.size(); i++) {
            var row = statRows.get(i); int n = page * slots + i;
            row.visible = board && achievements && n < entries.size();
            if (row.visible) row.setMessage(entries.get(n).displayName());
        }
        previous.visible = next.visible = board && pages > 1;
        previous.active = page > 0; next.active = page + 1 < pages;
        EntryView v = selected(); boolean observed = v != null && MasteryClient.entries(owner).containsKey(v.id());
        boolean regular = v != null && v.milestone() == null;
        research.visible = !board && regular && !v.boss() && own() && MasteryClient.researchMode() && observed && v.tier() == 0;
        research.active = research.visible && (MasteryUi.studying(v) || (!MasteryClient.researching() && v.actions() >= v.required()));
        research.setMessage(Component.translatable(MasteryUi.studying(v) ? "mastery.cancel" : "mastery.research"));
        share.visible = !board && own() && v != null && v.tier() > 0;
        guide.visible = !board && regular && !research.visible && (v.tier() > 0 || observed);
        levels.visible = !board && regular && MasteryClient.rules() != null;
        inspect.visible = !board && v != null && v.tier() > 0;
        var footer = java.util.stream.Stream.of(inspect, levels, research, share, guide).filter(b -> b.visible).toList();
        int buttonWidth = footer.isEmpty() ? 0 : (w - 24 - (footer.size() - 1) * 4) / footer.size();
        for (int i = 0; i < footer.size(); i++) {
            var b = footer.get(i); b.setX(x + 12 + i * (buttonWidth + 4)); b.setY(y + h - 26); b.setWidth(buttonWidth); b.setHeight(18);
        }
        if (!share.visible) socialOpen = false;
        for (var b : socialButtons) b.visible = socialOpen;
    }
    @Override public void tick() { if (revision != MasteryClient.revision()) refresh(); }
    @Override protected void renderJournal(GuiGraphics g, int mx, int my, float dt) {
        super.renderBackground(g, mx, my, dt);
        MasteryUi.panel(g, x, y, w, h);
        if (board()) {
            g.fill(x + bw, y + 29, x + w - 4, y + h - 35, MasteryUi.SURFACE);
            g.fill(x + bw, y + 29, x + bw + 1, y + h - 35, MasteryUi.TRACK);
        } else g.fill(x + 110, y + 56, x + 111, y + h - 45, MasteryUi.TRACK);
        Component heading = board() || selected() == null ? category.isEmpty() ? title : Component.translatable(categories().stream().filter(c -> c.id().equals(category)).findFirst().orElse(categories().getFirst()).nameKey()) : selected().displayName();
        MasteryUi.text(g, heading, x + 12, y + 10, w - 132, MasteryUi.INK);
        String ownerText = font.plainSubstrByWidth(ownerName, 96);
        g.drawString(font, ownerText, x + w - 30 - font.width(ownerText), y + 10, MasteryUi.MUTED, false);
        if (board()) { if (achievements) renderAchievements(g); renderBoard(g); } else renderCard(g);
        if (socialOpen) { g.fill(x + 116, y + h - 106, x + w - 10, y + h - 29, MasteryUi.EDGE); g.fill(x + 117, y + h - 105, x + w - 11, y + h - 30, MasteryUi.PAPER); }
        super.renderJournal(g, mx, my, dt);
        if (board()) {
            EntryView hovered = null;
            if (!achievements) for (var badge : badges) if (badge.visible && badge.isMouseOver(mx, my)) { hovered = badge.entry(); break; }
            if (achievements) for (int i = 0; i < statRows.size(); i++) if (statRows.get(i).visible && statRows.get(i).isMouseOver(mx, my)) { hovered = filtered().get(page * statRows.size() + i); break; }
            String id = hovered == null ? "" : hovered.id();
            if (!id.equals(hoveredId)) { hoveredId = id; hoverSince = net.minecraft.Util.getMillis(); }
            if (hovered != null && (hasShiftDown() || net.minecraft.Util.getMillis() - hoverSince >= 350))
                journalTooltip(g, MasteryUi.tooltip(hovered), mx, my);
        }
    }
    private void renderBoard(GuiGraphics g) {
        g.fill(x + 12, y + 54, x + bw - 12, y + 75, MasteryUi.SURFACE);
        if (!achievements && category.equals(CollectionMilestones.CATEGORY)) MasteryUi.text(g, Component.translatable("mastery.medal.category_hint"), x + 14, y + 84, bw - 28, MasteryUi.MUTED);
        var entries = filtered();
        if (entries.isEmpty()) MasteryUi.paragraph(g, Component.translatable("mastery.no_results"), x + 30, y + (achievements ? 146 : 120), bw - 60, 3, MasteryUi.MUTED);
        int slots = achievements ? statRows.size() : cols * rows, pages = Math.max(1, (entries.size() + slots - 1) / slots);
        Component caption = Component.translatable("mastery.board_count", entries.size(), page + 1, pages);
        g.drawString(font, caption, x + (bw - font.width(caption)) / 2, y + h - 21, MasteryUi.MUTED, false);
    }
    private void renderAchievements(GuiGraphics g) {
        var rules = MasteryClient.rules(); if (rules == null) return;
        var defs = MasteryClient.catalog().stream().filter(d -> MasteryClient.inCategory(d.id(), category)).toList();
        var stats = CollectionStats.of(defs, MasteryClient.entries(owner), rules.levels());
        metric(g, 0, category.equals(CollectionMilestones.CATEGORY) ? "mastery.stats.medals" : "mastery.stats.unique", stats.unlocked(), stats.total());
        if (category.equals(CollectionMilestones.CATEGORY)) MasteryUi.paragraph(g, Component.translatable("mastery.medal.automatic"), x + 14 + (bw - 24) / 3, y + 87, (bw - 24) * 2 / 3 - 12, 3, MasteryUi.MUTED);
        else { metric(g, 1, "mastery.stats.levels", stats.levels(), stats.totalLevels()); metric(g, 2, "mastery.stats.mastered", stats.mastered(), stats.total()); }
        MasteryUi.text(g, Component.translatable(category.equals(CollectionMilestones.CATEGORY) ? "mastery.medal.goals" : "mastery.stats.list"), x + 14, y + 129, bw - 28, MasteryUi.MUTED);
    }
    private void metric(GuiGraphics g, int n, String key, long value, long max) {
        int left = x + 14 + n * (bw - 24) / 3, width = (bw - 24) / 3 - 10;
        MasteryUi.text(g, Component.translatable(key), left, y + 86, width, MasteryUi.MUTED);
        MasteryUi.text(g, Component.literal(value + " / " + max), left, y + 99, width, MasteryUi.INK);
        MasteryUi.progress(g, left, y + 114, width, max == 0 ? 0 : value / (float) max, MasteryUi.ACCENT);
    }
    private void renderStatRow(GuiGraphics g, int slot, boolean lit) {
        var list = filtered(); int index = page * statRows.size() + slot; if (index >= list.size()) return;
        EntryView v = list.get(index); int ry = y + 142 + slot * 22;
        if (lit) g.fill(x + 12, ry, x + bw - 12, ry + 20, MasteryUi.HOVER);
        int color = v.tier() == 0 ? MasteryUi.MUTED : MasteryUi.medalColor(v); g.fill(x + 13, ry + 5, x + 16, ry + 10, color);
        Component name = v.milestone() == null ? v.displayName() : Component.translatable("mastery.medal.short", v.milestone().count(), roman(v.milestone().tier()));
        if (v.milestone() != null && !v.milestone().category().isEmpty()) {
            visuals.head(g, v, x + 20, ry + 2, 16);
            name = Component.literal(v.milestone().count() + " · " + roman(v.milestone().tier()));
            MasteryUi.text(g, name, x + 40, ry + 5, bw - 203, MasteryUi.INK);
        } else MasteryUi.text(g, name, x + 21, ry + 5, bw - 184, MasteryUi.INK);
        long max = v.milestone() != null ? v.required() : MasteryClient.rules() == null ? 0 : MasteryClient.rules().levels();
        long value = v.milestone() != null ? Math.min(v.actions(), max) : v.tier();
        MasteryUi.text(g, Component.literal(value + " / " + max), x + bw - 151, ry + 4, 43, MasteryUi.INK);
        MasteryUi.progress(g, x + bw - 106, ry + 6, 91, max == 0 ? 0 : value / (float) max, color);
    }
    private void renderCard(GuiGraphics g) {
        EntryView v = selected(); if (v == null) return; int dx = x + 118, dw = w - 130;
        if (v.boss() && v.tier() == 0) {
            visuals.full(g, v, x + 59, y + 114, 80);
            MasteryUi.text(g, Component.translatable(v.researchedAt() > 0 ? "mastery.boss.studied" : "mastery.boss.unknown"), x + 14, y + 168, 90, MasteryUi.MUTED);
            MasteryUi.text(g, MasteryUi.stage(v), dx, y + 62, dw, MasteryUi.ACCENT);
            MasteryUi.paragraph(g, Component.translatable("mastery.boss.rules"), dx, y + 82, dw, 4, MasteryUi.INK);
            MasteryUi.progress(g, dx, y + 139, dw, Math.min(1, v.actions() / 3f), MasteryUi.ACCENT);
            MasteryUi.paragraph(g, MasteryUi.next(v), dx, y + 157, dw, 3, MasteryUi.MUTED);
            return;
        }
        if (v.milestone() != null) {
            TrophyMedal.draw(g, visuals, v, x + 59, y + 102, 87, -14, -6, 0, 0, v.tier() == 0, 1, ownerName);
            var goal = v.milestone();
            MasteryUi.text(g, Component.translatable("mastery.tier", roman(goal.tier())), x + 20, y + 154, 82, MasteryUi.tierColor(goal.tier()));
            MasteryUi.text(g, MasteryUi.stage(v), dx, y + 62, dw, MasteryUi.ACCENT);
            MasteryUi.paragraph(g, v.collectionRequirement(), dx, y + 82, dw, 4, MasteryUi.INK);
            MasteryUi.progress(g, dx, y + 134, dw, Math.min(1, v.actions() / (float) goal.count()), MasteryUi.ACCENT);
            MasteryUi.paragraph(g, MasteryUi.next(v), dx, y + 147, dw, 2, MasteryUi.MUTED);
            return;
        }
        if (!MasteryClient.entries(owner).containsKey(v.id())) {
            TrophyEmblem.drawLocked(g, visuals, v, x + 44, y + 82, false);
            g.drawWordWrap(font, Component.translatable(MasteryClient.researchMode() ? "mastery.hint.scan" : "mastery.hint.classic"), dx, y + 70, dw, MasteryUi.INK); return;
        }
        if (v.tier() > 0) {
            TrophyMedal.draw(g, visuals, v, x + 59, y + 102, 87, -14, -6, 0, 0, false, 1, ownerName);
        } else visuals.full(g, v, x + 59, y + 103, 88);
        Component tier = v.tier() == 0 ? Component.translatable("mastery.discovered_short") : Component.translatable("mastery.tier", roman(v.tier()));
        g.drawString(font, tier, x + 59 - font.width(tier) / 2, y + 154, MasteryUi.tierColor(v.tier()), false);
        MasteryUi.text(g, v.tier() > 0 ? Component.translatable("mastery.card.progress") : MasteryUi.stage(v), dx, y + 62, dw, MasteryUi.ACCENT);
        Component detail = v.tier() > 0 ? v.nextThreshold() == 0
                ? Component.translatable(v.plant() ? "mastery.total.plant" : "mastery.total.mob", v.actions())
                : Component.translatable(v.plant() ? "mastery.count.plant" : "mastery.count.mob", v.actions(), v.nextThreshold())
                : MasteryUi.studying(v) ? Component.translatable("mastery.card.studying") : v.actions() >= v.required() ? Component.translatable("mastery.card.ready") : MasteryUi.next(v);
        MasteryUi.paragraph(g, detail, dx, y + 82, dw, 3, MasteryUi.MUTED);
        long target = v.tier() == 0 ? v.required() : v.nextThreshold();
        float amount = target == 0 ? 1 : Math.min(1, v.actions() / (float) target); if (own() && MasteryUi.studying(v)) amount = MasteryClient.researchProgress();
        MasteryUi.progress(g, dx, y + 119, dw, amount, MasteryUi.ACCENT);
        Component progress = own() && MasteryUi.studying(v) ? Component.empty()
                : v.tier() > 0 ? v.nextThreshold() == 0 ? Component.translatable("mastery.card.mastered") : MasteryUi.next(v)
                : own() && MasteryClient.researching() ? Component.translatable("mastery.card.busy")
                : Component.translatable(v.actions() >= v.required() ? "mastery.card.start" : "mastery.card.practice");
        MasteryUi.paragraph(g, progress, dx, y + 132, dw, 2, MasteryUi.INK);
        if (!v.plant() && v.tier() > 0) {
            MasteryUi.text(g, Component.translatable("mastery.bonuses", MasteryUi.percent(v.attackBonus()), MasteryUi.percent(v.defenceBonus())), dx, y + 166, dw, MasteryUi.ACCENT);
        }
    }
    private void openGuide() {
        for (Object entry : ClientFieldGuideManager.getValidEntries()) { var id = ClientFieldGuideManager.getEntryId(entry);
            if (id != null && id.toString().equals(selected)) { minecraft.setScreen(new FieldGuideEntryScreen(new FieldGuideCategoryScreen(), entry)); return; } }
    }
    public static String roman(int tier) { return org.bmp.fieldguidemastery.progress.TrophyTier.label(tier); }
    @Override protected boolean clickJournal(double mx, double my, int button) {
        if (socialOpen && (mx < x + 116 || mx >= x + w - 10 || my < y + h - 106 || my >= y + h - 29)) {
            socialOpen = false; refresh(); return true;
        }
        if (button == 0 && !board() && selected() != null && selected().tier() > 0
                && mx >= x + 14 && mx < x + 104 && my >= y + 55 && my < y + 190) {
            minecraft.setScreen(new TrophyInspectScreen(selected(), false, this, ownerName)); return true;
        }
        return super.clickJournal(mx, my, button);
    }
    @Override protected boolean scrollJournal(double mx, double my, double horizontal, double vertical) {
        if (board() && vertical != 0 && mx >= x && mx < x + w && my >= y + 30 && my < y + h) {
            if (mx >= x + bw) categoryPage += vertical > 0 ? -1 : 1;
            else if (my >= y + 78) page += vertical > 0 ? -1 : 1;
            else return super.scrollJournal(mx, my, horizontal, vertical);
            refresh(); return true;
        }
        return super.scrollJournal(mx, my, horizontal, vertical);
    }
    @Override public boolean keyPressed(int key, int scan, int modifiers) {
        if (board() && hasControlDown() && key == org.lwjgl.glfw.GLFW.GLFW_KEY_F) {
            setFocused(search); search.setFocused(true); return true;
        }
        if (board() && !search.isFocused() && (key == org.lwjgl.glfw.GLFW.GLFW_KEY_PAGE_DOWN || key == org.lwjgl.glfw.GLFW.GLFW_KEY_PAGE_UP)) {
            int direction = key == org.lwjgl.glfw.GLFW.GLFW_KEY_PAGE_DOWN ? 1 : -1;
            page += direction;
            refresh(); return true;
        }
        return super.keyPressed(key, scan, modifiers);
    }
    @Override public boolean isPauseScreen() { return false; }
    @Override public void renderBackground(GuiGraphics g, int mx, int my, float dt) {}
    @Override public void onClose() {
        if (socialOpen) socialOpen = false; else if (!board()) selected = ""; else { minecraft.setScreen(parent); return; } refresh();
    }
}
