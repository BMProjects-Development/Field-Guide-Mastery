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
    private int page, categoryPage, x, y, w, h, cols, rows, categorySlots;
    private EditBox search;
    private InkButton back, previous, next, research, share, guide, levels, trophiesTab, achievementsTab, categoryButton, categoryPrevious, categoryNext;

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
        String needle = query.toLowerCase(Locale.ROOT);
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
    private void selectEntry(EntryView v) { selected = v.id(); categoryOpen = false; refresh(); }
    @Override protected void init() {
        w = Math.min(360, width - 12); h = Math.min(228, height - 12);
        x = (width - w) / 2; y = (height - h) / 2;
        cols = Math.max(1, (w - 20) / 34); rows = Math.max(1, (h - 100) / 34);
        addRenderableWidget(new InkButton(x + w - 23, y + 6, 16, 16, Component.literal("×"), () -> minecraft.setScreen(parent)));
        trophiesTab = addRenderableWidget(new InkButton(x + 8, y + 30, 63, 17, Component.translatable("mastery.tab.trophies"), () -> selectTab(false)));
        achievementsTab = addRenderableWidget(new InkButton(x + 76, y + 30, 94, 17, Component.translatable("mastery.tab.achievements"), () -> selectTab(true)));
        filters.clear();
        int[] widths = {32, 55, 60}; int tx = x + 8;
        for (Filter value : Filter.values()) {
            filters.add(addRenderableWidget(new InkButton(tx, y + 50, widths[value.ordinal()], 16,
                    Component.translatable("mastery.filter." + value.name().toLowerCase(Locale.ROOT)), () -> { filter = value; page = 0; refresh(); })));
            tx += widths[value.ordinal()] + 2;
        }
        search = new EditBox(font, x + w - 117, y + 35, 104, 12, Component.translatable("mastery.search"));
        search.setBordered(false); search.setTextColor(MasteryUi.INK); search.setTextShadow(false);
        search.setHint(Component.translatable("mastery.search").withColor(MasteryUi.MUTED));
        search.setMaxLength(64); search.setValue(query); search.setResponder(text -> { query = text; page = 0; refresh(); });
        addRenderableWidget(search);
        int categoryWidth = Math.min(146, w - 184);
        categoryButton = addRenderableWidget(new InkButton(x + w - categoryWidth - 11, y + 50, categoryWidth, 17, Component.empty(), () -> { categoryOpen = !categoryOpen; refresh(); }));
        badges.clear(); int gridX = x + (w - cols * 34 + 4) / 2;
        for (int i = 0; i < cols * rows; i++) badges.add(addRenderableWidget(new TrophyBadgeButton(gridX + i % cols * 34, y + 76 + i / cols * 34, visuals, this::selectEntry)));
        statRows.clear();
        for (int i = 0; i < Math.max(1, (h - 158) / 17); i++) {
            final int index = i;
            statRows.add(addRenderableWidget(new InkButton(x + 10, y + 132 + i * 17, w - 20, 16, Component.empty(), () -> {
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
        share = addRenderableWidget(new InkButton(dx, y + h - 26, dw / 2 - 2, 17, Component.translatable("mastery.share_short"), () -> { socialOpen = !socialOpen; refresh(); }));
        guide = addRenderableWidget(new InkButton(dx + dw / 2 + 2, y + h - 26, dw / 2 - 2, 17, Component.literal("Field Guide"), this::openGuide));
        levels = addRenderableWidget(new InkButton(x + 14, y + h - 26, 90, 17, Component.translatable("mastery.levels"), () -> minecraft.setScreen(new TrophyLevelsScreen(selected(), this, ownerName))));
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
            categoryButtons.add(addRenderableWidget(new InkButton(x + w - 155, y + 72 + i * 17, 142, 16, Component.empty(), () -> {
                var list = categories(); int n = categoryPage * categorySlots + slot;
                if (n < list.size()) { category = list.get(n).id(); page = 0; categoryOpen = false; refresh(); }
            })));
        }
        int cy = y + 73 + categorySlots * 17;
        categoryPrevious = addRenderableWidget(new InkButton(x + w - 154, cy, 22, 15, Component.literal("‹"), () -> { categoryPage--; refresh(); }));
        categoryNext = addRenderableWidget(new InkButton(x + w - 36, cy, 22, 15, Component.literal("›"), () -> { categoryPage++; refresh(); }));
        refresh();
    }
    private void refresh() {
        if (search == null) return;
        boolean board = board();
        search.visible = trophiesTab.visible = achievementsTab.visible = categoryButton.visible = board;
        trophiesTab.selected = !achievements; achievementsTab.selected = achievements; back.visible = !board;
        for (Filter value : Filter.values()) { var b = filters.get(value.ordinal()); b.visible = board && !achievements; b.selected = value == filter; }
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
        for (int i = 0; i < statRows.size(); i++) statRows.get(i).visible = board && achievements && !categoryOpen && page * slots + i < entries.size();
        previous.visible = next.visible = board && !categoryOpen && pages > 1;
        previous.active = page > 0; next.active = page + 1 < pages;
        EntryView v = selected(); boolean observed = v != null && MasteryClient.entries(owner).containsKey(v.id());
        research.visible = !board && own() && MasteryClient.researchMode() && observed && v.tier() == 0;
        research.active = research.visible && (MasteryUi.studying(v) || (!MasteryClient.researching() && v.actions() >= v.required()));
        research.setMessage(Component.translatable(MasteryUi.studying(v) ? "mastery.cancel" : "mastery.research"));
        share.visible = !board && own() && v != null && v.tier() > 0;
        guide.visible = !board && !research.visible && v != null && (v.tier() > 0 || observed);
        levels.visible = !board && v != null && MasteryClient.rules() != null;
        if (!share.visible) socialOpen = false;
        for (var b : socialButtons) b.visible = socialOpen;
    }
    @Override public void tick() { refresh(); }
    @Override public void render(GuiGraphics g, int mx, int my, float dt) {
        super.renderBackground(g, mx, my, dt);
        g.fill(x + 2, y + 3, x + w + 2, y + h + 3, 0x55000000);
        g.fill(x, y, x + w, y + h, MasteryUi.EDGE); g.fill(x + 1, y + 1, x + w - 1, y + h - 1, MasteryUi.PAPER);
        g.fill(x + 7, y + 25, x + w - 7, y + 26, 0x665F442B);
        Component heading = board() || selected() == null ? title : Component.translatable(selected().nameKey());
        g.drawString(font, font.plainSubstrByWidth(heading.getString(), w - 135), x + 11, y + 10, MasteryUi.INK, false);
        long count = MasteryClient.collection(owner).stream().filter(v -> v.tier() > 0).count();
        String ownerText = font.plainSubstrByWidth(ownerName, 72) + " · " + count;
        g.drawString(font, ownerText, x + w - 30 - font.width(ownerText), y + 10, MasteryUi.MUTED, false);
        if (board()) { if (achievements) renderAchievements(g); renderBoard(g); } else renderCard(g);
        if (socialOpen) { g.fill(x + 116, y + h - 106, x + w - 10, y + h - 29, MasteryUi.EDGE); g.fill(x + 117, y + h - 105, x + w - 11, y + h - 30, MasteryUi.PAPER); }
        if (categoryOpen) { int usedSlots = Math.min(categorySlots, categories().size());
            int bottom = y + 74 + usedSlots * 17 + (categories().size() > categorySlots ? 16 : 0);
            g.fill(x + w - 158, y + 70, x + w - 10, bottom, MasteryUi.EDGE); g.fill(x + w - 157, y + 71, x + w - 11, bottom - 1, MasteryUi.PAPER); }
        super.render(g, mx, my, dt);
        if (board() && !categoryOpen) {
            EntryView hovered = null;
            if (!achievements) for (var badge : badges) if (badge.visible && badge.isMouseOver(mx, my)) { hovered = badge.entry(); break; }
            if (achievements) for (int i = 0; i < statRows.size(); i++) if (statRows.get(i).visible && statRows.get(i).isMouseOver(mx, my)) { hovered = filtered().get(page * statRows.size() + i); break; }
            if (hovered != null) g.renderComponentTooltip(font, MasteryUi.tooltip(hovered), mx, my);
        }
    }
    private void renderBoard(GuiGraphics g) {
        g.fill(x + w - 117, y + 47, x + w - 13, y + 48, 0x668A785D);
        var entries = filtered();
        if (entries.isEmpty()) g.drawWordWrap(font, Component.translatable("mastery.no_results"), x + 30, y + 84, w - 60, MasteryUi.MUTED);
        int slots = achievements ? statRows.size() : cols * rows, pages = Math.max(1, (entries.size() + slots - 1) / slots);
        Component caption = Component.translatable("mastery.board_count", entries.size(), page + 1, pages);
        g.drawString(font, caption, x + (w - font.width(caption)) / 2, y + h - 16, MasteryUi.MUTED, false);
        if (!achievements) g.drawString(font, Component.translatable("mastery.shift_hint"), x + 12, y + h - 37, MasteryUi.MUTED, false);
    }
    private void renderAchievements(GuiGraphics g) {
        var rules = MasteryClient.rules(); if (rules == null) return;
        var defs = MasteryClient.catalog().stream().filter(d -> MasteryClient.inCategory(d.id(), category)).toList();
        var stats = CollectionStats.of(defs, MasteryClient.entries(owner), rules.levels());
        metric(g, 0, "mastery.stats.unique", stats.unlocked(), stats.total()); metric(g, 1, "mastery.stats.levels", stats.levels(), stats.totalLevels()); metric(g, 2, "mastery.stats.mastered", stats.mastered(), stats.total());
        g.drawString(font, Component.translatable("mastery.stats.list"), x + 14, y + 118, MasteryUi.MUTED, false);
        g.drawString(font, Component.translatable("mastery.stats.level_count", rules.levels()), x + w - 137, y + 118, MasteryUi.MUTED, false);
    }
    private void metric(GuiGraphics g, int n, String key, long value, long max) {
        int left = x + 14 + n * (w - 24) / 3, width = (w - 24) / 3 - 10;
        g.drawString(font, Component.translatable(key), left, y + 76, MasteryUi.MUTED, false);
        g.drawString(font, value + " / " + max, left, y + 89, MasteryUi.INK, false);
        g.fill(left, y + 104, left + width, y + 107, 0xFFCEBE9D);
        g.fill(left, y + 104, left + (int) (width * (max == 0 ? 0 : Math.min(1, value / (double) max))), y + 107, 0xFF899579);
    }
    private void renderStatRow(GuiGraphics g, int slot, boolean lit) {
        var list = filtered(); int index = page * statRows.size() + slot; if (index >= list.size()) return;
        EntryView v = list.get(index); int ry = y + 132 + slot * 17;
        if (lit) g.fill(x + 10, ry, x + w - 10, ry + 16, 0x226E4B2A);
        int color = MasteryUi.tierColor(v.tier()); g.fill(x + 13, ry + 5, x + 16, ry + 10, color);
        g.drawString(font, font.plainSubstrByWidth(Component.translatable(v.nameKey()).getString(), w - 184), x + 21, ry + 4, color, false);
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
            g.drawCenteredString(font, Component.translatable("mastery.inspect.hint"), x + 59, y + 178, MasteryUi.MUTED);
        } else visuals.full(g, v, x + 59, y + 103, 88);
        Component tier = v.tier() == 0 ? Component.translatable("mastery.discovered_short") : Component.translatable("mastery.tier", roman(v.tier()));
        g.drawString(font, tier, x + 59 - font.width(tier) / 2, y + 154, MasteryUi.tierColor(v.tier()), false);
        int stage = v.tier() > 0 ? 3 : v.actions() >= v.required() ? 2 : 1;
        for (int i = 0; i < 3; i++) { int sx = dx + i * 29, color = i <= stage ? MasteryUi.ACCENT : MasteryUi.MUTED;
            g.drawString(font, Integer.toString(i + 1), sx, y + 49, color, false); if (i < 2) g.fill(sx + 9, y + 53, sx + 23, y + 54, color); }
        g.drawString(font, MasteryUi.stage(v), dx, y + 66, MasteryUi.tierColor(v.tier()), false);
        Component detail = v.tier() > 0 ? Component.translatable(v.plant() ? "mastery.count.plant" : "mastery.count.mob", v.actions(), v.nextThreshold() == 0 ? "∞" : v.nextThreshold())
                : MasteryUi.studying(v) ? Component.translatable("mastery.card.studying") : v.actions() >= v.required() ? Component.translatable("mastery.card.ready") : MasteryUi.next(v);
        g.drawWordWrap(font, detail, dx, y + 82, dw, MasteryUi.MUTED);
        float amount = v.nextThreshold() == 0 ? 1 : Math.min(1, v.actions() / (float) v.nextThreshold()); if (own() && MasteryUi.studying(v)) amount = MasteryClient.researchProgress();
        g.fill(dx, y + 116, dx + dw, y + 119, 0xFFCEBE9D); g.fill(dx, y + 116, dx + (int) (dw * amount), y + 119, MasteryUi.tierColor(v.tier()));
        Component progress = own() && MasteryUi.studying(v) ? Component.translatable("mastery.research_percent", Math.round(amount * 100)) : MasteryUi.next(v);
        g.drawWordWrap(font, progress, dx, y + 127, dw, MasteryUi.INK);
        if (!v.plant() && v.tier() > 0) {
            g.drawString(font, Component.translatable("mastery.attack", MasteryUi.percent(v.attackBonus())), dx, y + 157, MasteryUi.INK, false);
            g.drawString(font, Component.translatable("mastery.defence", MasteryUi.percent(v.defenceBonus())), dx, y + 169, MasteryUi.INK, false);
        }
    }
    private void openGuide() {
        for (Object entry : ClientFieldGuideManager.getValidEntries()) { var id = ClientFieldGuideManager.getEntryId(entry);
            if (id != null && id.toString().equals(selected)) { minecraft.setScreen(new FieldGuideEntryScreen(new FieldGuideCategoryScreen(), entry)); return; } }
    }
    public static String roman(int tier) { return org.bmp.fieldguidemastery.progress.TrophyTier.label(tier); }
    @Override public boolean mouseClicked(double mx, double my, int button) {
        if (button == 0 && !board() && selected() != null && selected().tier() > 0
                && mx >= x + 14 && mx < x + 104 && my >= y + 55 && my < y + 190) {
            minecraft.setScreen(new TrophyInspectScreen(selected(), false, this, ownerName)); return true;
        }
        if (categoryOpen && (mx < x + w - 158 || mx > x + w - 10 || my < y + 50 || my > y + 90 + categorySlots * 17)) { categoryOpen = false; refresh(); return true; }
        return super.mouseClicked(mx, my, button);
    }
    @Override public boolean isPauseScreen() { return false; }
    @Override public void renderBackground(GuiGraphics g, int mx, int my, float dt) {}
    @Override public void onClose() {
        if (categoryOpen) categoryOpen = false; else if (socialOpen) socialOpen = false; else if (!board()) selected = ""; else { minecraft.setScreen(parent); return; } refresh();
    }
}
