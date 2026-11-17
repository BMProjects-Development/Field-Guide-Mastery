package org.bmp.fieldguidemastery.client;

import com.evandev.fieldguide.Constants;
import com.evandev.fieldguide.client.ClientConstants;
import com.evandev.fieldguide.client.ClientFieldGuideManager;
import com.evandev.fieldguide.client.gui.screens.FieldGuideCategoryScreen;
import com.evandev.fieldguide.client.gui.screens.FieldGuideEntryScreen;
import com.evandev.fieldguide.client.gui.widget.BookTextAreaWidget;
import com.evandev.fieldguide.client.gui.widget.PaginatedGridWidget;
import com.evandev.fieldguide.client.gui.widget.PageTurnButton;
import com.evandev.fieldguide.config.ServerConfig;
import net.minecraft.Util;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import org.bmp.fieldguidemastery.network.*;
import org.bmp.fieldguidemastery.progress.*;

import java.util.*;
import java.util.stream.IntStream;

/** Native detail paper, native note editor and the original five-icon biome strip repurposed for ranks. */
public final class TrophyScreen extends JournalScreen {
    private final UUID owner;
    private final String id;
    private final MasteryScreen parent;
    private final TrophyVisuals visuals = new TrophyVisuals();
    private final AnimatedValue progress = new AnimatedValue(0);
    private EntryView view;
    private Object nativeEntry;
    private BookTextAreaWidget notes;
    private InkButton share, guide;
    private List<Component> hoveredLevel = List.of();
    private String draft = "", saved = "";
    private boolean notesLoaded;
    private int x, y;
    private long revision = -1, editedAt;
    private int levelCount;

    public TrophyScreen(UUID owner, String id, MasteryScreen parent) {
        super(Component.translatable("mastery.collection"));
        this.owner = owner; this.id = id; this.parent = parent;
    }
    public MasteryScreen collection() { return parent; }
    @Override protected void init() {
        prepareJournal(); x = (width - 300) / 2; y = (height - 200) / 2;
        view = MasteryClient.entry(owner, id);
        initCategoryTabs(x, y, parent.category(), category -> {
            parent.selectCategory(category); minecraft.setScreen(parent);
        });
        addRenderableWidget(new PageTurnButton(x + 287, y + 26, 24, 24, ClientConstants.BACK_SPRITES, b -> onClose()));
        if (view == null) return;
        nativeEntry = ClientFieldGuideManager.getValidEntries().stream()
                .filter(e -> id.equals(ClientFieldGuideManager.getEntryId(e).toString())).findFirst().orElse(null);
        if (view.discovered()) {
            if (!notesLoaded && nativeEntry != null) {
                String text = com.evandev.fieldguide.client.progress.ProgressManager.getInstance().getCustomDescription(nativeEntry);
                saved = draft = text == null ? "" : text; notesLoaded = true;
            }
            notes = addRenderableWidget(new BookTextAreaWidget(font, x + 157, y + 82, 118, 63, 7, 9,
                    MasteryUi.textColor(), true, 1024, draft, text -> { draft = text; editedAt = Util.getMillis(); }));
            notes.setMessage(Component.translatable("mastery.notes"));
            notes.setEditable(!ServerConfig.get().disableEditingDescriptions && (nativeEntry != null || notesLoaded));
            if (view.milestone() != null && !notesLoaded) MasteryClient.requestMedalNotes(id);
        }
        share = addRenderableWidget(new InkButton(x + 27, y + 170, 54, 14, Component.translatable("mastery.share"),
                () -> MasteryClient.request(MasteryAction.Action.SHARE, id)));
        guide = addRenderableWidget(new InkButton(x + 85, y + 170, 54, 14, Component.translatable("mastery.guide"), this::openGuide));
        levelCount = levels();
        addRenderableWidget(new PaginatedGridWidget<>(x + 153, y + 150, 130, 20, 5, 20, 0,
                IntStream.rangeClosed(1, levelCount).boxed().toList(), this::renderLevel, null));
        refresh();
    }
    private int levels() {
        return Math.max(view.milestone() == null ? view.tier() : view.milestone().tier(), MasteryClient.rules() == null ? 1 : MasteryClient.rules().levels());
    }
    private void refresh() {
        revision = MasteryClient.revision(); var previousView = view; view = MasteryClient.entry(owner, id);
        if (view == null || share == null) return;
        if (previousView.discovered() != view.discovered() || levelCount != levels()) { rebuildWidgets(); return; }
        share.visible = view.tier() > 0;
        guide.visible = nativeEntry != null && view.discovered();
        progress.target(view.nextThreshold() == 0 && view.tier() > 0 ? 1
                : view.actions() / (double) Math.max(1, view.nextThreshold() > 0 ? view.nextThreshold() : view.required()), Util.getMillis());
        updateCategoryTabs(parent.category());
    }
    void acceptMedalNotes(String entry, String text) {
        if (!id.equals(entry) || notesLoaded || notes == null) return;
        notesLoaded = true; saved = draft = text; notes.setText(text);
        notes.setEditable(!ServerConfig.get().disableEditingDescriptions);
    }
    private void saveNotes() {
        if (draft.equals(saved) || notes == null || !notes.isEditable()) return;
        if (nativeEntry != null) ClientFieldGuideManager.setCustomDescription(nativeEntry, draft);
        else if (view.milestone() != null && notesLoaded) MasteryClient.saveMedalNotes(id, draft);
        saved = draft;
    }
    @Override public void tick() { if (Util.getMillis() - editedAt >= 500) saveNotes(); }
    @Override public boolean isPauseScreen() { return false; }
    @Override public void onClose() { minecraft.setScreen(parent); }
    @Override public void removed() { saveNotes(); visuals.clear(); }
    @Override protected boolean clickJournal(double mx, double my, int button) {
        if (notes != null) notes.setFocused(notes.isMouseOver(mx, my));
        return super.clickJournal(mx, my, button);
    }
    private void openGuide() {
        if (nativeEntry == null || !ClientFieldGuideManager.isUnlocked(nativeEntry)) return;
        var category = ClientFieldGuideManager.getInstance().getCategoryForEntry(nativeEntry);
        if (category != null) minecraft.setScreen(new FieldGuideEntryScreen(new FieldGuideCategoryScreen(category), nativeEntry));
    }
    @Override protected void renderJournal(GuiGraphics g, int mx, int my, float dt) {
        if (revision != MasteryClient.revision()) refresh();
        MasteryUi.book(g, x, y, Constants.DETAILS_PAGE_A_TEXTURE);
        hoveredLevel = List.of();
        if (view != null) {
            visuals.full(g, view, x + 83, y + 86, 100);
            MasteryUi.text(g, view.displayName(), x + 157, y + 27, 122, MasteryUi.titleColor());
            MasteryUi.text(g, MasteryUi.status(view), x + 157, y + 45, 122, MasteryUi.textColor());
            if (view.discovered()) {
                Component count = Component.translatable("mastery.page", view.actions(), view.nextThreshold() > 0 ? view.nextThreshold() : Math.max(view.actions(), view.required()));
                MasteryUi.text(g, count, x + 157, y + 55, 122, MasteryUi.textColor());
                MasteryUi.progress(g, x + 157, y + 65, 122, progress.value(Util.getMillis()));
                MasteryUi.text(g, Component.translatable("mastery.notes"), x + 157, y + 73, 122, MasteryUi.mutedColor());
            }
            Component action = !view.discovered() ? Component.translatable("mastery.scan_first")
                    : view.milestone() != null ? view.collectionRequirement() : MasteryUi.action(view);
            int ty = y + 150;
            for (var line : font.split(action, 118)) {
                if (ty > y + 159) break;
                g.drawString(font, line, x + 24, ty, MasteryUi.textColor(), false); ty += 9;
            }
            if (!view.discovered()) {
                int iy = y + 64;
                for (var line : font.split(Component.translatable("mastery.scan_first"), 118)) {
                    g.drawString(font, line, x + 157, iy, MasteryUi.mutedColor(), false); iy += 9;
                }
            }
        }
        super.renderJournal(g, mx, my, dt);
        if (!hoveredLevel.isEmpty()) journalTooltip(g, hoveredLevel, mx, my, 1);
        else if (view != null && mx >= x + 24 && mx < x + 142 && my >= y + 28 && my < y + 146)
            journalTooltip(g, MasteryUi.tooltip(view), mx, my, 1);
    }
    private EntryView levelEntry(int rank) {
        var medal = view.milestone();
        return medal == null ? view : MasteryClient.entry(owner, new CollectionMilestones.Milestone(medal.category(), rank, medal.count()).id());
    }
    private void renderLevel(GuiGraphics g, Integer rank, int lx, int ly, int mx, int my) {
        var entry = levelEntry(rank);
        boolean unlocked = entry != null && (view.milestone() == null ? view.tier() >= rank : entry.tier() > 0);
        boolean hovered = mx >= lx && mx < lx + 20 && my >= ly && my < ly + 20;
        g.blit(Constants.WIDGETS_TEXTURE, lx, ly, 20, hovered ? 84 : 64, 20, 20, 256, 256);
        String label = TrophyTier.label(rank);
        g.drawString(font, label, lx + 10 - font.width(label) / 2, ly + 4,
                unlocked ? MasteryUi.titleColor() : MasteryUi.mutedColor(), false);
        if (!unlocked) {
            // A small closed padlock, kept inside the native biome slot.
            int color = MasteryUi.mutedColor();
            g.fill(lx + 13, ly + 14, lx + 18, ly + 18, color);
            g.fill(lx + 14, ly + 12, lx + 17, ly + 13, color);
            g.fill(lx + 14, ly + 13, lx + 15, ly + 14, color);
            g.fill(lx + 16, ly + 13, lx + 17, ly + 14, color);
        }
        if (!hovered) return;
        var lines = new ArrayList<Component>();
        lines.add(Component.translatable("mastery.rank", label));
        lines.add(Component.translatable(unlocked ? "mastery.level.unlocked" : "mastery.level.locked"));
        var rules = MasteryClient.rules();
        if (view.milestone() != null) {
            if (entry != null) lines.add(entry.collectionRequirement());
        } else {
            long required = view.boss() ? BossRules.required(rank) : rank == 1 ? view.required() : rules == null ? view.required() : rules.required(rank);
            lines.add(MasteryUi.action(view));
            lines.add(Component.translatable("mastery.level.requirement", required));
            if (!unlocked) lines.add(Component.translatable("mastery.remaining", Math.max(0, required - view.actions())));
            if (rules != null) {
                double attack = rules.bonus(rank, view.plant(), false), defence = rules.bonus(rank, view.plant(), true);
                double harvest = view.plant() ? rules.harvestBonus(rank) : 0;
                if (attack > 0) lines.add(Component.translatable("mastery.bonus.attack", MasteryUi.percent(attack)));
                if (defence > 0) lines.add(Component.translatable("mastery.bonus.defence", MasteryUi.percent(defence)));
                if (harvest > 0) lines.add(Component.translatable("mastery.bonus.harvest", MasteryUi.percent(harvest)));
                if (attack == 0 && defence == 0 && harvest == 0) lines.add(Component.translatable("mastery.bonus.none"));
            }
        }
        hoveredLevel = List.copyOf(lines);
    }
}
