package org.bmp.fieldguidemastery.client;

import com.evandev.fieldguide.client.ClientFieldGuideManager;
import com.evandev.fieldguide.client.gui.screens.*;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.*;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.bmp.fieldguidemastery.network.*;
import org.bmp.fieldguidemastery.progress.CollectionStats;
import java.util.*;

public final class MasteryScreen extends Screen {
    private enum Filter { ALL, TROPHIES, RESEARCH }
    private final UUID owner;
    private final String ownerName;
    private final Screen parent;
    private final TrophyVisuals visuals = new TrophyVisuals();
    private final List<TrophyBadgeButton> badges = new ArrayList<>();
    private final List<InkButton> filters = new ArrayList<>(), socialButtons = new ArrayList<>(), categoryButtons = new ArrayList<>(), statRows = new ArrayList<>();
    private boolean socialOpen, categoryOpen, achievements;
    private String selected, query = "", category = "";
    private Filter filter = Filter.ALL;
    private List<EntryView> visibleEntries = List.of();
    private int page, categoryPage, x, y, w, h, cols, rows, categorySlots, cellWidth;
    private EditBox search;
    private long revision = -1;
    private String hoveredId = "";
    private long hoverSince;
    private InkButton back, previous, next, research, share, guide, levels, inspect, trophiesTab, achievementsTab, categoryButton, categoryPrevious, categoryNext;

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
                .filter(v -> achievements || filter == Filter.ALL || (filter == Filter.TROPHIES ? v.tier() > 0
                        : v.tier() == 0 && MasteryClient.entries(owner).containsKey(v.id())))
                .filter(v -> Component.translatable(v.nameKey()).getString().toLowerCase(Locale.ROOT).contains(needle))
                .sorted(Comparator.<EntryView>comparingInt(v -> v.tier() > 0 ? 0 : MasteryClient.entries(owner).containsKey(v.id()) ? 1 : 2)
                        .thenComparing(v -> Component.translatable(v.nameKey()).getString())).toList();
    }
    private List<MasteryCatalog.CategoryView> categories() {
        List<MasteryCatalog.CategoryView> result = new ArrayList<>();
        result.add(new MasteryCatalog.CategoryView("", "mastery.category.all", -1)); result.addAll(MasteryClient.categories());
        return result;
    }
    private void selectTab(boolean stats) { achievements = stats; selected = ""; page = 0; categoryOpen = false; refresh(); }
    private void selectEntry(EntryView v) { selected = v.id(); categoryOpen = socialOpen = false; refresh(); setFocused(back); }
    @Override protected void init() {
        w = Math.min(420, width - 12); h = Math.min(280, height - 12);
        x = (width - w) / 2; y = (height - h) / 2;
        cols = Math.max(1, (w - 24) / 68); rows = Math.max(1, (h - 126) / 50); cellWidth = (w - 24) / cols;
        addRenderableWidget(new InkButton(x + w - 23, y + 6, 16, 16, Component.literal("×"), () -> minecraft.setScreen(parent)));
        trophiesTab = addRenderableWidget(new InkButton(x + 8, y + 30, 63, 17, Component.translatable("mastery.tab.trophies"), () -> selectTab(false)));
        achievementsTab = addRenderableWidget(new InkButton(x + 76, y + 30, 94, 17, Component.translatable("mastery.tab.achievements"), () -> selectTab(true)));
        filters.clear();
        int[] widths = {40, 64, 68}; int tx = x + 12;
        for (Filter value : Filter.values()) {
            filters.add(addRenderableWidget(new InkButton(tx, y + 80, widths[value.ordinal()], 18,
                    Component.translatable("mastery.filter." + value.name().toLowerCase(Locale.ROOT)), () -> { filter = value; page = 0; refresh(); })));
            tx += widths[value.ordinal()] + 2;
        }
        int searchWidth = (w - 32) / 2;
        search = new EditBox(font, x + 18, y + 59, searchWidth - 12, 14, Component.translatable("mastery.search"));
        search.setBordered(false); search.setTextColor(MasteryUi.INK); search.setTextShadow(false);
        search.setHint(Component.translatable("mastery.search").withColor(MasteryUi.MUTED));
        search.setMaxLength(64); search.setValue(query); search.setResponder(text -> { query = text; page = 0; refresh(); });
        addRenderableWidget(search);
        int categoryWidth = w - searchWidth - 32;
        categoryButton = addRenderableWidget(new InkButton(x + searchWidth + 20, y + 54, categoryWidth, 21, Component.empty(), () -> { categoryOpen = !categoryOpen; refresh(); }));
        badges.clear();
        for (int i = 0; i < cols * rows; i++) badges.add(addRenderableWidget(new TrophyBadgeButton(x + 12 + i % cols * cellWidth, y + 104 + i / cols * 50, cellWidth - 4, visuals, this::selectEntry)));
        statRows.clear();
        for (int i = 0; i < Math.max(1, (h - 154) / 22); i++) {
            final int index = i;
            statRows.add(addRenderableWidget(new InkButton(x + 12, y + 142 + i * 22, w - 24, 20, Component.empty(), () -> {
                var list = filtered(); int n = page * statRows.size() + index; if (n < list.size()) selectEntry(list.get(n));
            }) {
                @Override protected void renderWidget(GuiGraphics g, int mx, int my, float dt) { renderStatRow(g, index, isHoveredOrFocused()); }
            }));
        }
        previous = addRenderableWidget(new InkButton(x + 9, y + h - 20, 20, 15, Component.literal("‹"), () -> { page = Math.max(0, page - 1); refresh(); }));
        next = addRenderableWidget(new InkButton(x + w - 29, y + h - 20, 20, 15, Component.literal("›"), () -> { page++; refresh(); }));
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
        categorySlots = Math.max(1, Math.min(6, (h - 95) / 17)); categoryButtons.clear();
        for (int i = 0; i < categorySlots; i++) {
            final int slot = i;
            categoryButtons.add(addRenderableWidget(new InkButton(x + w - 155, y + 80 + i * 17, 142, 16, Component.empty(), () -> {
                var list = categories(); int n = categoryPage * categorySlots + slot;
                if (n < list.size()) { category = list.get(n).id(); page = 0; categoryOpen = false; refresh(); }
            })));
        }
        int cy = y + 81 + categorySlots * 17;
        categoryPrevious = addRenderableWidget(new InkButton(x + w - 154, cy, 22, 15, Component.literal("‹"), () -> { categoryPage--; refresh(); }));
        categoryNext = addRenderableWidget(new InkButton(x + w - 36, cy, 22, 15, Component.literal("›"), () -> { categoryPage++; refresh(); }));
        refresh();
    }
    private void refresh() {
        if (search == null) return;
        revision = MasteryClient.revision();
        boolean board = board();
        search.visible = trophiesTab.visible = achievementsTab.visible = categoryButton.visible = board;
        trophiesTab.selected = !achievements; achievementsTab.selected = achievements; back.visible = !board;
        for (Filter value : Filter.values()) { var b = filters.get(value.ordinal()); b.visible = board && !achievements && !categoryOpen; b.selected = value == filter; }
        var cats = categories();
        if (cats.stream().noneMatch(c -> c.id().equals(category))) category = "";
        var cat = cats.stream().filter(c -> c.id().equals(category)).findFirst().orElse(cats.getFirst());
        categoryButton.setMessage(Component.translatable(cat.nameKey()).append(" ▾"));
        categoryButton.setTooltip(Tooltip.create(Component.translatable(cat.nameKey())));
        categoryOpen &= board;
        categoryPage = Math.max(0, Math.min(categoryPage, (cats.size() - 1) / categorySlots));
        for (int i = 0; i < categoryButtons.size(); i++) {
            int n = categoryPage * categorySlots + i; var b = categoryButtons.get(i);
            b.visible = categoryOpen && n < cats.size();
            if (n < cats.size()) { b.setMessage(Component.translatable(cats.get(n).nameKey())); b.selected = cats.get(n).id().equals(category); b.setTooltip(Tooltip.create(b.getMessage())); }
        }
        categoryPrevious.visible = categoryNext.visible = categoryOpen && cats.size() > categorySlots;
        categoryPrevious.active = categoryPage > 0; categoryNext.active = (categoryPage + 1) * categorySlots < cats.size();
        visibleEntries = buildEntries();
        var entries = filtered(); int slots = achievements ? statRows.size() : cols * rows;
        int pages = Math.max(1, (entries.size() + slots - 1) / slots); page = Math.max(0, Math.min(page, pages - 1));
        for (int i = 0; i < badges.size(); i++) { int n = page * slots + i; badges.get(i).entry(board && !achievements && !categoryOpen && n < entries.size() ? entries.get(n) : null); }
        for (int i = 0; i < statRows.size(); i++) {
            var row = statRows.get(i); int n = page * slots + i;
            row.visible = board && achievements && !categoryOpen && n < entries.size();
            if (row.visible) row.setMessage(Component.translatable(entries.get(n).nameKey()));
        }
        previous.visible = next.visible = board && !categoryOpen && pages > 1;
        previous.active = page > 0; next.active = page + 1 < pages;
        EntryView v = selected(); boolean observed = v != null && MasteryClient.entries(owner).containsKey(v.id());
        research.visible = !board && own() && MasteryClient.researchMode() && observed && v.tier() == 0;
        research.active = research.visible && (MasteryUi.studying(v) || (!MasteryClient.researching() && v.actions() >= v.required()));
        research.setMessage(Component.translatable(MasteryUi.studying(v) ? "mastery.cancel" : "mastery.research"));
        share.visible = !board && own() && v != null && v.tier() > 0;
        guide.visible = !board && !research.visible && v != null && (v.tier() > 0 || observed);
        levels.visible = !board && v != null && MasteryClient.rules() != null;
        inspect.visible = !board && v != null && v.tier() > 0;
        if (!share.visible) socialOpen = false;
        for (var b : socialButtons) b.visible = socialOpen;
    }
    @Override public void tick() { if (revision != MasteryClient.revision()) refresh(); }
    @Override public void render(GuiGraphics g, int mx, int my, float dt) {
        super.renderBackground(g, mx, my, dt);
        MasteryUi.panel(g, x, y, w, h);
        Component heading = board() || selected() == null ? title : Component.translatable(selected().nameKey());
        MasteryUi.text(g, heading, x + 12, y + 10, w - 132, MasteryUi.INK);
        long count = MasteryClient.collection(owner).stream().filter(v -> v.tier() > 0).count();
        String ownerText = font.plainSubstrByWidth(ownerName, 72) + " · " + count;
        g.drawString(font, ownerText, x + w - 30 - font.width(ownerText), y + 10, MasteryUi.MUTED, false);
        if (board()) { if (achievements) renderAchievements(g); renderBoard(g); } else renderCard(g);
        if (socialOpen) { g.fill(x + 116, y + h - 106, x + w - 10, y + h - 29, MasteryUi.EDGE); g.fill(x + 117, y + h - 105, x + w - 11, y + h - 30, MasteryUi.PAPER); }
        if (categoryOpen) { int usedSlots = Math.min(categorySlots, categories().size());
            int bottom = y + 82 + usedSlots * 17 + (categories().size() > categorySlots ? 16 : 0);
            g.fill(x + w - 158, y + 78, x + w - 10, bottom, MasteryUi.EDGE); g.fill(x + w - 157, y + 79, x + w - 11, bottom - 1, MasteryUi.PAPER); }
        super.render(g, mx, my, dt);
        if (board() && !categoryOpen) {
            EntryView hovered = null;
            if (!achievements) for (var badge : badges) if (badge.visible && badge.isMouseOver(mx, my)) { hovered = badge.entry(); break; }
            if (achievements) for (int i = 0; i < statRows.size(); i++) if (statRows.get(i).visible && statRows.get(i).isMouseOver(mx, my)) { hovered = filtered().get(page * statRows.size() + i); break; }
            String id = hovered == null ? "" : hovered.id();
            if (!id.equals(hoveredId)) { hoveredId = id; hoverSince = net.minecraft.Util.getMillis(); }
            if (hovered != null && (hasShiftDown() || net.minecraft.Util.getMillis() - hoverSince >= 350))
                g.renderComponentTooltip(font, MasteryUi.tooltip(hovered), mx, my);
        }
    }
    private void renderBoard(GuiGraphics g) {
        g.fill(x + 12, y + 54, x + 12 + (w - 32) / 2, y + 75, MasteryUi.SURFACE);
        var entries = filtered();
        if (entries.isEmpty()) MasteryUi.paragraph(g, Component.translatable("mastery.no_results"), x + 30, y + (achievements ? 146 : 120), w - 60, 3, MasteryUi.MUTED);
        int slots = achievements ? statRows.size() : cols * rows, pages = Math.max(1, (entries.size() + slots - 1) / slots);
        Component caption = Component.translatable("mastery.board_count", entries.size(), page + 1, pages);
        g.drawString(font, caption, x + (w - font.width(caption)) / 2, y + h - 16, MasteryUi.MUTED, false);
    }
    private void renderAchievements(GuiGraphics g) {
        var rules = MasteryClient.rules(); if (rules == null) return;
        var defs = MasteryClient.catalog().stream().filter(d -> MasteryClient.inCategory(d.id(), category)).toList();
        var stats = CollectionStats.of(defs, MasteryClient.entries(owner), rules.levels());
        metric(g, 0, "mastery.stats.unique", stats.unlocked(), stats.total()); metric(g, 1, "mastery.stats.levels", stats.levels(), stats.totalLevels()); metric(g, 2, "mastery.stats.mastered", stats.mastered(), stats.total());
        MasteryUi.text(g, Component.translatable("mastery.stats.list"), x + 14, y + 129, w - 28, MasteryUi.MUTED);
    }
    private void metric(GuiGraphics g, int n, String key, long value, long max) {
        int left = x + 14 + n * (w - 24) / 3, width = (w - 24) / 3 - 10;
        MasteryUi.text(g, Component.translatable(key), left, y + 86, width, MasteryUi.MUTED);
        MasteryUi.text(g, Component.literal(value + " / " + max), left, y + 99, width, MasteryUi.INK);
        MasteryUi.progress(g, left, y + 114, width, max == 0 ? 0 : value / (float) max, MasteryUi.ACCENT);
    }
    private void renderStatRow(GuiGraphics g, int slot, boolean lit) {
        var list = filtered(); int index = page * statRows.size() + slot; if (index >= list.size()) return;
        EntryView v = list.get(index); int ry = y + 142 + slot * 22;
        if (lit) g.fill(x + 12, ry, x + w - 12, ry + 20, MasteryUi.HOVER);
        int color = MasteryUi.tierColor(v.tier()); g.fill(x + 13, ry + 5, x + 16, ry + 10, color);
        MasteryUi.text(g, Component.translatable(v.nameKey()), x + 21, ry + 5, w - 184, MasteryUi.INK);
        int max = MasteryClient.rules() == null ? 0 : MasteryClient.rules().levels();
        g.drawString(font, v.tier() + " / " + max, x + w - 151, ry + 4, MasteryUi.INK, false);
        int filled = max == 0 ? 0 : (int) (91 * Math.min(1, v.tier() / (double) max));
        g.fill(x + w - 106, ry + 6, x + w - 15, ry + 10, 0xFFCEBE9D); g.fill(x + w - 106, ry + 6, x + w - 106 + filled, ry + 10, color);
    }
    private void renderCard(GuiGraphics g) {
        EntryView v = selected(); if (v == null) return; int dx = x + 118, dw = w - 130;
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
        Component progress = own() && MasteryUi.studying(v) ? Component.translatable("mastery.research_percent", Math.round(amount * 100))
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
    @Override public boolean mouseClicked(double mx, double my, int button) {
        if (socialOpen && (mx < x + 116 || mx >= x + w - 10 || my < y + h - 106 || my >= y + h - 29)) {
            socialOpen = false; refresh(); return true;
        }
        if (button == 0 && !board() && selected() != null && selected().tier() > 0
                && mx >= x + 14 && mx < x + 104 && my >= y + 55 && my < y + 190) {
            minecraft.setScreen(new TrophyInspectScreen(selected(), false, this, ownerName)); return true;
        }
        if (categoryOpen && (mx < x + w - 158 || mx > x + w - 10 || my < y + 54 || my > y + 98 + categorySlots * 17)) { categoryOpen = false; refresh(); return true; }
        return super.mouseClicked(mx, my, button);
    }
    @Override public boolean mouseScrolled(double mx, double my, double horizontal, double vertical) {
        if (board() && vertical != 0 && mx >= x && mx < x + w && my >= y + 78 && my < y + h) {
            if (categoryOpen) categoryPage += vertical > 0 ? -1 : 1;
            else page += vertical > 0 ? -1 : 1;
            refresh(); return true;
        }
        return super.mouseScrolled(mx, my, horizontal, vertical);
    }
    @Override public boolean keyPressed(int key, int scan, int modifiers) {
        if (board() && hasControlDown() && key == org.lwjgl.glfw.GLFW.GLFW_KEY_F) {
            setFocused(search); search.setFocused(true); return true;
        }
        if (board() && !search.isFocused() && (key == org.lwjgl.glfw.GLFW.GLFW_KEY_PAGE_DOWN || key == org.lwjgl.glfw.GLFW.GLFW_KEY_PAGE_UP)) {
            int direction = key == org.lwjgl.glfw.GLFW.GLFW_KEY_PAGE_DOWN ? 1 : -1;
            if (categoryOpen) categoryPage += direction; else page += direction;
            refresh(); return true;
        }
        return super.keyPressed(key, scan, modifiers);
    }
    @Override public boolean isPauseScreen() { return false; }
    @Override public void renderBackground(GuiGraphics g, int mx, int my, float dt) {}
    @Override public void onClose() {
        if (categoryOpen) categoryOpen = false; else if (socialOpen) socialOpen = false; else if (!board()) selected = ""; else { minecraft.setScreen(parent); return; } refresh();
    }
}
