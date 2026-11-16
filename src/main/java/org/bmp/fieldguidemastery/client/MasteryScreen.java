package org.bmp.fieldguidemastery.client;

import com.evandev.fieldguide.Constants;
import com.evandev.fieldguide.client.ClientConstants;
import com.evandev.fieldguide.client.gui.widget.PageTurnButton;
import com.evandev.fieldguide.client.ClientFieldGuideManager;
import com.evandev.fieldguide.client.gui.screens.*;
import net.minecraft.Util;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.ImageButton;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.bmp.fieldguidemastery.config.MasteryClientConfig;
import org.bmp.fieldguidemastery.network.*;
import org.bmp.fieldguidemastery.progress.*;
import org.lwjgl.glfw.GLFW;
import java.util.*;

/** Two native-sized Field Guide pages: a paged collection and the selected entry's research. */
public final class MasteryScreen extends JournalScreen {
    private enum Filter { ALL, OPEN, RESEARCH }
    private final UUID owner;
    private final Screen parent;
    private final TrophyVisuals visuals = new TrophyVisuals();
    private final Row[] rows = new Row[4];
    private final List<GuideCategoryButton> tabs = new ArrayList<>();
    private final Map<String, Motion> motion = new LinkedHashMap<>(32, .75f, true) {
        @Override protected boolean removeEldestEntry(Map.Entry<String, Motion> e) { return size() > 128; }
    };
    private List<EntryView> entries = List.of();
    private List<Component> detailTooltip = List.of();
    private List<MasteryCatalog.CategoryView> categories = List.of();
    private String selected, category = "", query = "", hoverKey = "";
    private Filter filter = Filter.ALL;
    private EditBox search;
    private InkButton hold, share, guide, filterButton, intro;
    private Button previous, next, categoryPrevious, categoryNext;
    private int x, y, page, categoryPage, pulses;
    private long revision = -1, opened, hoveredAt, holdSent;
    private boolean holding, keyboardHold, waitingForStart;
    private CollectionStats stats = new CollectionStats(0, 0, 0, 0, 0);
    private final AnimatedValue collectionProgress = new AnimatedValue(0), tooltipOpacity = new AnimatedValue(0);
    private List<Component> lastTooltip = List.of();
    private int tooltipX, tooltipY;

    public MasteryScreen(UUID owner, String ownerName, String selected, Screen parent) {
        super(Component.translatable("mastery.collection")); this.owner = owner; this.selected = selected; this.parent = parent;
    }
    public Screen parent() { return parent; }
    private EntryView selected() { return MasteryClient.entry(owner, selected); }
    @Override protected void init() {
        prepareJournal(); opened = Util.getMillis(); x = (width - 300) / 2; y = (height - 200) / 2;
        tabs.clear();
        search = new EditBox(font, x + 19, y + 43, 124, 12, Component.translatable("mastery.search"));
        search.setBordered(false); search.setTextColor(MasteryUi.INK); search.setTextShadow(false); search.setMaxLength(64);
        search.setHint(Component.translatable("mastery.search").withColor(MasteryUi.MUTED)); search.setValue(query);
        search.setResponder(value -> { query = value; page = 0; refresh(); }); addRenderableWidget(search);
        filterButton = addRenderableWidget(new InkButton(x + 16, y + 58, 128, 15, Component.empty(), () -> {
            filter = Filter.values()[(filter.ordinal() + 1) % Filter.values().length]; page = 0; refresh();
        }));
        for (int i = 0; i < rows.length; i++) rows[i] = addRenderableWidget(new Row(x + 16, y + 77 + i * 22));
        previous = addRenderableWidget(new PageTurnButton(x + 16, y + 168, 16, 16, ClientConstants.PREV_PAGE_SPRITES, b -> { page--; refresh(); }));
        next = addRenderableWidget(new PageTurnButton(x + 128, y + 168, 16, 16, ClientConstants.NEXT_PAGE_SPRITES, b -> { page++; refresh(); }));
        previous.setTooltip(Tooltip.create(Component.translatable("mastery.previous")));
        next.setTooltip(Tooltip.create(Component.translatable("mastery.next")));
        hold = addRenderableWidget(new InkButton(x + 164, y + 165, 120, 17, Component.translatable("mastery.hold"), () -> {}));
        share = addRenderableWidget(new InkButton(x + 164, y + 165, 60, 17, Component.translatable("mastery.share"),
                () -> MasteryClient.request(MasteryAction.Action.SHARE, selected)));
        guide = addRenderableWidget(new InkButton(x + 225, y + 165, 59, 17, Component.translatable("mastery.guide"), this::openGuide));
        var close = addRenderableWidget(new PageTurnButton(x + 286, y + 26, 24, 24, ClientConstants.BACK_SPRITES, b -> onClose()));
        close.setTooltip(Tooltip.create(Component.translatable("mastery.close")));
        categoryPrevious = addRenderableWidget(new ImageButton(x - 12, y + 12, 24, 20, ClientConstants.TAB_UP_SPRITES, b -> { categoryPage--; refreshTabs(); }));
        categoryNext = addRenderableWidget(new ImageButton(x - 12, y + 172, 24, 20, ClientConstants.TAB_DOWN_SPRITES, b -> { categoryPage++; refreshTabs(); }));
        for (int i = 0; i < 5; i++) {
            final int slot = i;
            tabs.add(addRenderableWidget(new GuideCategoryButton(x - 9, y + 37 + i * 25, () -> {
                int index = categoryPage * tabs.size() + slot;
                if (index < categories.size()) { category = categories.get(index).id(); page = 0; refresh(); }
            })));
        }
        intro = addRenderableWidget(new InkButton(x + 20, y + 144, 120, 17, Component.translatable("mastery.intro.dismiss"), () -> {
            MasteryClientConfig.INTRO_SEEN.set(true); MasteryClientConfig.INTRO_SEEN.save(); refresh();
        }));
        refresh();
    }
    private void refreshTabs() {
        categoryPage = Math.clamp(categoryPage, 0, Math.max(0, (categories.size() - 1) / tabs.size()));
        categoryPrevious.visible = categoryPage > 0;
        categoryNext.visible = (categoryPage + 1) * tabs.size() < categories.size();
        for (int i = 0; i < tabs.size(); i++) {
            int index = categoryPage * tabs.size() + i; var tab = tabs.get(i); tab.visible = index < categories.size();
            if (tab.visible) { var cat = categories.get(index); tab.category(cat, category.equals(cat.id())); }
        }
    }
    private void refresh() {
        if (search == null) return;
        revision = MasteryClient.revision();
        var cats = new ArrayList<MasteryCatalog.CategoryView>(); cats.add(new MasteryCatalog.CategoryView("", "mastery.category.all", -1));
        cats.addAll(MasteryClient.categories()); categories = List.copyOf(cats); refreshTabs();
        String needle = query.strip().toLowerCase(Locale.ROOT);
        entries = MasteryClient.collection(owner).stream().filter(v -> MasteryClient.inCategory(v.id(), category))
                .filter(v -> !com.evandev.fieldguide.config.ServerConfig.get().hideUndiscoveredFromSearch || v.discovered())
                .filter(v -> filter == Filter.ALL || filter == Filter.OPEN && v.tier() > 0 || filter == Filter.RESEARCH && v.discovered() && v.researchedAt() == 0 && v.milestone() == null)
                .filter(v -> v.displayName().getString().toLowerCase(Locale.ROOT).contains(needle))
                .sorted(Comparator.<EntryView>comparingInt(v -> v.tier() > 0 ? 0 : v.discovered() ? 1 : 2).thenComparing(v -> v.displayName().getString()).thenComparing(EntryView::id)).toList();
        page = Math.clamp(page, 0, Math.max(0, (entries.size() - 1) / rows.length));
        boolean onboarding = !MasteryClientConfig.INTRO_SEEN.get();
        for (int i = 0; i < rows.length; i++) {
            int index = page * rows.length + i; rows[i].view = index < entries.size() ? entries.get(index) : null;
            rows[i].visible = !onboarding && rows[i].view != null;
            if (rows[i].view != null) { rows[i].setMessage(rows[i].view.displayName()); animate(rows[i].view); }
        }
        intro.visible = onboarding;
        previous.visible = next.visible = !onboarding;
        previous.active = page > 0; next.active = (page + 1) * rows.length < entries.size();
        filterButton.setMessage(Component.translatable("mastery.filter." + filter.name().toLowerCase(Locale.ROOT)));
        if ((selected == null || selected.isBlank()) && !entries.isEmpty()) selected = entries.getFirst().id();
        var v = selected();
        if (v != null) { animate(v); detailTooltip = MasteryUi.tooltip(v); }
        else detailTooltip = List.of();
        hold.visible = v != null && v.discovered() && v.milestone() == null && v.researchedAt() == 0;
        hold.active = hold.visible && v.actions() >= v.required();
        share.visible = v != null && v.tier() > 0; guide.visible = v != null && v.discovered() && v.milestone() == null && !hold.visible;
        if (holding && (!hold.active || v == null)) stopHold();
        var rules = MasteryClient.rules();
        stats = CollectionStats.of(MasteryClient.catalog(), MasteryClient.entries(owner), rules == null ? 1 : rules.levels());
        collectionProgress.target(stats.total() == 0 ? 0 : stats.unlocked() / (double) stats.total(), Util.getMillis());
    }
    private Motion animate(EntryView v) {
        var state = motion.computeIfAbsent(v.id(), id -> new Motion(v)); state.accept(v); return state;
    }
    private void openGuide() {
        var v = selected(); if (v == null || !v.discovered() || v.milestone() != null) return;
        Object entry = ClientFieldGuideManager.getValidEntries().stream()
                .filter(e -> v.id().equals(ClientFieldGuideManager.getEntryId(e).toString())).findFirst().orElse(null);
        if (entry == null || !ClientFieldGuideManager.isUnlocked(entry)) return;
        var category = ClientFieldGuideManager.getInstance().getCategoryForEntry(entry);
        if (category != null) minecraft.setScreen(new FieldGuideEntryScreen(new FieldGuideCategoryScreen(category), entry));
    }
    @Override public void tick() {
        if (holding && !minecraft.isWindowActive()) stopHold();
        if (holding) {
            var v = selected(); if (v == null || !hold.active) { stopHold(); return; }
            boolean active = MasteryClient.activeResearch().equals(selected);
            if (active) waitingForStart = false;
            if (!active && !waitingForStart) { stopHold(); return; }
            if (waitingForStart && Util.getMillis() - holdSent > 3000) { stopHold(); return; }
            if (++pulses % 5 == 0) MasteryClient.request(MasteryAction.Action.KEEP_ALIVE, selected);
            if (active && MasteryClient.researchProgress() >= 1 && pulses % 5 == 0) MasteryClient.request(MasteryAction.Action.COMPLETE, selected);
        }
    }
    private void startHold(boolean keyboard) {
        if (!hold.visible || !hold.active || holding) return;
        holding = true; keyboardHold = keyboard; waitingForStart = true; pulses = 0; holdSent = Util.getMillis();
        MasteryClient.request(MasteryAction.Action.RESEARCH, selected);
    }
    private void stopHold() {
        if (holding) MasteryClient.request(MasteryAction.Action.CANCEL, selected);
        holding = keyboardHold = waitingForStart = false;
    }
    @Override protected boolean clickJournal(double mx, double my, int button) {
        if (button == 0 && hold.visible && hold.active && hold.isMouseOver(mx, my)) { startHold(false); setFocused(hold); return true; }
        return super.clickJournal(mx, my, button);
    }
    @Override protected boolean releaseJournal(double mx, double my, int button) {
        if (button == 0 && !keyboardHold) stopHold(); return super.releaseJournal(mx, my, button);
    }
    @Override public boolean keyPressed(int key, int scanCode, int modifiers) {
        if ((key == GLFW.GLFW_KEY_SPACE || key == GLFW.GLFW_KEY_ENTER) && getFocused() == hold) { startHold(true); return true; }
        return super.keyPressed(key, scanCode, modifiers);
    }
    @Override public boolean keyReleased(int key, int scanCode, int modifiers) {
        if (keyboardHold && (key == GLFW.GLFW_KEY_SPACE || key == GLFW.GLFW_KEY_ENTER)) { stopHold(); return true; }
        return super.keyReleased(key, scanCode, modifiers);
    }
    @Override protected boolean dragJournal(double mx, double my, int button, double dx, double dy) {
        if (holding && !keyboardHold && !hold.isMouseOver(mx, my)) stopHold(); return super.dragJournal(mx, my, button, dx, dy);
    }
    @Override public boolean isPauseScreen() { return false; }
    @Override public void onClose() { minecraft.setScreen(parent); }
    @Override public void removed() { stopHold(); visuals.clear(); motion.clear(); }
    @Override protected void renderJournal(GuiGraphics g, int mx, int my, float dt) {
        if (revision != MasteryClient.revision()) refresh();
        long now = Util.getMillis(); float alpha = AnimatedValue.fade(now - opened, 200);
        g.setColor(1, 1, 1, alpha); MasteryUi.opacity(alpha);
        try {
            MasteryUi.book(g, x, y);
            MasteryUi.text(g, title, x + 18, y + 21, 126, MasteryUi.INK);
            MasteryUi.text(g, Component.translatable("mastery.stats", stats.unlocked(), stats.total()), x + 18, y + 32, 126, MasteryUi.MUTED);
            MasteryUi.progress(g, x + 18, y + 185, 126, collectionProgress.value(now));
            var v = selected();
            if (v != null) renderDetail(g, v, now);
            if (intro.visible) {
                int ty = y + 80;
                for (var line : font.split(Component.translatable("mastery.intro"), 121)) { g.drawString(font, line, x + 20, ty, MasteryUi.alpha(MasteryUi.INK), false); ty += 10; }
            } else if (entries.isEmpty()) MasteryUi.text(g, Component.translatable("mastery.empty"), x + 18, y + 84, 126, MasteryUi.MUTED);
            if (!intro.visible) MasteryUi.text(g, Component.translatable("mastery.page", page + 1, Math.max(1, (entries.size() + rows.length - 1) / rows.length)), x + 53, y + 172, 72, MasteryUi.MUTED);
            super.renderJournal(g, mx, my, dt);
            if (holding && !keyboardHold && !hold.isMouseOver(mx, my)) stopHold();
        } finally { g.flush(); g.setColor(1, 1, 1, 1); MasteryUi.opacity(1); }
        renderTooltip(g, mx, my, now);
    }
    private void renderDetail(GuiGraphics g, EntryView v, long now) {
        var state = animate(v); state.tick(now);
        MasteryUi.text(g, v.displayName(), x + 165, y + 21, 118, MasteryUi.INK);
        if (!v.discovered()) {
            int ty = y + 65;
            for (var line : font.split(Component.translatable("mastery.scan_first"), 115)) { g.drawString(font, line, x + 166, ty, MasteryUi.alpha(MasteryUi.MUTED), false); ty += 10; }
            return;
        }
        float reveal = (float) (.65 + .35 * state.reveal.value(now));
        float opening = AnimatedValue.fade(now - opened, 200);
        g.setColor(reveal, reveal, reveal, opening);
        try { visuals.full(g, v, x + 224, y + 63, 50); } finally { g.setColor(1, 1, 1, opening); }
        MasteryUi.text(g, MasteryUi.status(v), x + 165, y + 95, 118, MasteryUi.MUTED);
        if (state.rank > 0) {
            MasteryUi.text(g, Component.translatable("mastery.rank", TrophyTier.label(state.rank)), x + 165, y + 107, 118, MasteryUi.ACCENT);
            float pulse = 1 - AnimatedValue.fade(now - state.highlighted, 650);
            if (pulse > 0) g.fill(x + 164, y + 104, x + 284, y + 118, MasteryUi.alpha((int) (pulse * 40) << 24 | 0x65764C));
        } else MasteryUi.text(g, MasteryUi.action(v), x + 165, y + 107, 118, MasteryUi.INK);
        MasteryUi.text(g, Component.translatable("mastery.progress.exact", Math.round(state.count.value(now)), state.threshold()), x + 165, y + 120, 118, MasteryUi.MUTED);
        MasteryUi.progress(g, x + 165, y + 132, 118, state.fraction(now));
        if (v.milestone() == null) {
            int ty = y + 140;
            if (v.attackBonus() > 0) { MasteryUi.text(g, Component.translatable("mastery.bonus.short.attack", MasteryUi.percent(v.attackBonus())), x + 165, ty, 118, MasteryUi.MUTED); ty += 10; }
            if (v.defenceBonus() > 0) { MasteryUi.text(g, Component.translatable("mastery.bonus.short.defence", MasteryUi.percent(v.defenceBonus())), x + 165, ty, 118, MasteryUi.MUTED); ty += 10; }
            if (v.harvestBonus() > 0) { MasteryUi.text(g, Component.translatable("mastery.bonus.short.harvest", MasteryUi.percent(v.harvestBonus())), x + 165, ty, 118, MasteryUi.MUTED); ty += 10; }
            if (ty == y + 140) MasteryUi.text(g, Component.translatable("mastery.bonus.short.none"), x + 165, ty, 118, MasteryUi.MUTED);
        } else MasteryUi.text(g, v.collectionRequirement(), x + 165, y + 142, 118, MasteryUi.MUTED);
        if (holding) MasteryUi.progress(g, hold.getX(), hold.getY() + hold.getHeight() - 2, hold.getWidth(), MasteryClient.researchProgress());
    }
    private void renderTooltip(GuiGraphics g, int mx, int my, long now) {
        String key = ""; List<Component> lines = List.of();
        for (var row : rows) if (row.visible && row.isMouseOver(mx, my)) { key = row.view.id(); lines = row.tooltip; break; }
        if (key.isEmpty() && mx >= x + 163 && mx <= x + 284 && my >= y + 20 && my <= y + 182 && selected() != null) { key = selected; lines = detailTooltip; }
        if (!key.equals(hoverKey)) { hoverKey = key; hoveredAt = now; }
        boolean show = !key.isEmpty() && now - hoveredAt >= 350;
        tooltipOpacity.target(show ? 1 : 0, now);
        if (show) { lastTooltip = lines; tooltipX = mx; tooltipY = my; }
        float alpha = (float) tooltipOpacity.value(now);
        if (alpha > .01f && !lastTooltip.isEmpty()) {
            journalTooltip(g, lastTooltip, tooltipX, tooltipY, alpha);
        }
    }
    private final class Row extends InkButton {
        EntryView view;
        EntryView tooltipView;
        List<Component> tooltip = List.of();
        Row(int x, int y) { super(x, y, 128, 21, Component.empty(), () -> {}); }
        @Override public void onPress() { stopHold(); MasteryScreen.this.selected = view.id(); refresh(); }
        @Override protected void renderWidget(GuiGraphics g, int mx, int my, float dt) {
            if (view == null) return;
            selected = view.id().equals(MasteryScreen.this.selected); renderHover(g);
            if (!view.equals(tooltipView)) { tooltipView = view; tooltip = MasteryUi.tooltip(view); }
            var state = animate(view); long now = Util.getMillis(); state.tick(now);
            MasteryUi.text(g, view.displayName(), getX() + 3, getY() + 2, view.tier() > 0 ? 100 : 121, view.discovered() ? MasteryUi.INK : MasteryUi.MUTED);
            if (view.tier() > 0) MasteryUi.text(g, Component.literal(TrophyTier.label(view.tier())), getX() + 106, getY() + 2, 20, MasteryUi.ACCENT);
            MasteryUi.progress(g, getX() + 3, getY() + 16, 121, state.fraction(now));
        }
    }
    private static final class Motion {
        EntryView target;
        int rank;
        final AnimatedValue count;
        final AnimatedValue reveal;
        long stage, highlighted;
        Motion(EntryView view) { target = view; rank = view.tier(); count = new AnimatedValue(view.actions()); reveal = new AnimatedValue(view.tier() > 0 ? 1 : 0); }
        void accept(EntryView v) {
            if (v.equals(target)) return;
            boolean advancing = target.tier() > rank && target.milestone() == null;
            long now = Util.getMillis(); boolean next = v.tier() > rank && v.milestone() == null;
            target = v; count.target(next ? Math.max(0, threshold()) : v.actions(), now); if (next && !advancing) stage = now;
            reveal.target(v.tier() > 0 ? 1 : 0, now);
            highlighted = now;
        }
        void tick(long now) {
            if (MasteryClientConfig.ANIMATIONS.get() == MasteryClientConfig.Motion.OFF) {
                rank = target.tier(); count.target(target.actions(), now); return;
            }
            while (rank < target.tier() && now - stage >= 220) {
                rank++; stage += 220; highlighted = stage;
                count.target(rank < target.tier() && target.milestone() == null ? threshold() : target.actions(), stage);
            }
        }
        long threshold() {
            if (target.milestone() != null) return target.required();
            if (target.boss()) return rank >= MasteryClient.rules().levels() ? Math.max(1, target.actions()) : BossRules.required(rank + 1);
            var rules = MasteryClient.rules();
            if (rank == 0) return target.required();
            return rules == null || rank >= rules.levels() ? Math.max(1, target.actions()) : rules.required(rank + 1);
        }
        double fraction(long now) {
            long lower = 0;
            var rules = MasteryClient.rules();
            if (rank > 0 && target.milestone() == null && rules != null) lower = target.boss() ? BossRules.required(rank) : rank == 1 ? target.required() : rules.required(rank);
            return target.nextThreshold() == 0 && rank >= target.tier() ? 1 : Math.clamp((count.value(now) - lower) / Math.max(1, threshold() - lower), 0, 1);
        }
    }
}
