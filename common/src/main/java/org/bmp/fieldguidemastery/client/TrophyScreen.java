package org.bmp.fieldguidemastery.client;

import com.evandev.fieldguide.Constants;
import com.evandev.fieldguide.api.attribute.GuideAttribute;
import com.evandev.fieldguide.client.ClientConstants;
import com.evandev.fieldguide.client.ClientFieldGuideManager;
import com.evandev.fieldguide.client.FieldGuideClient;
import com.evandev.fieldguide.client.gui.screens.FieldGuideCategoryScreen;
import com.evandev.fieldguide.client.gui.screens.FieldGuideEntryScreen;
import com.evandev.fieldguide.client.gui.util.EntryAttributesRenderer;
import com.evandev.fieldguide.client.gui.widget.BookTextAreaWidget;
import com.evandev.fieldguide.client.gui.widget.PaginatedGridWidget;
import com.evandev.fieldguide.client.gui.widget.PageTurnButton;
import com.evandev.fieldguide.config.ClientConfig;
import com.evandev.fieldguide.config.ServerConfig;
import net.minecraft.Util;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import org.bmp.fieldguidemastery.config.MasteryClientConfig;
import org.bmp.fieldguidemastery.network.*;
import org.bmp.fieldguidemastery.progress.*;

import java.text.DateFormat;
import java.util.*;
import java.util.stream.IntStream;

public final class TrophyScreen extends JournalScreen {
    private final String id;
    private final MasteryScreen parent;
    private final TrophyVisuals visuals = new TrophyVisuals();
    private EntryView view;
    private Object nativeEntry;
    private BookTextAreaWidget notes;
    private InkButton preview;
    private PageTurnButton share;
    private TrophyTabButton guide;
    private String draft = "", saved = "";
    private boolean notesLoaded;
    private int x, y, selectedLevel, hoveredLevel;
    private List<Integer> ranks = List.of();
    private long revision = -1, editedAt, interactedAt = -1;
    private Component awardDate = Component.empty();
    private Component title = Component.empty();
    private Component action = Component.empty();
    private List<List<GuideAttribute>> rankBonuses = List.of();
    private MasteryProfile profile;
    private static final ResourceLocation MINING_ICON = ResourceLocation.parse("fieldguide:textures/gui/icons/ore.png");

    public TrophyScreen(String id, MasteryScreen parent) {
        super(Component.translatable("mastery.collection"));
        this.id = id; this.parent = parent;
    }
    public MasteryScreen collection() { return parent; }
    @Override protected void init() {
        prepareJournal(); x = (width - 300) / 2; y = (height - 200) / 2;
        view = MasteryClient.entry(id);
        profile = MasteryClient.profile(id);
        initCategoryTabs(x, y, parent.category(), category -> {
            parent.selectCategory(category); minecraft.setScreen(parent);
        });
        addRenderableWidget(new PageTurnButton(x + 287, y + 26, 24, 24, ClientConstants.BACK_SPRITES, b -> onClose()))
                .setTooltip(Tooltip.create(Component.translatable("mastery.previous")));
        if (view == null) return;
        nativeEntry = ClientFieldGuideManager.getValidEntries().stream()
                .filter(e -> id.equals(ClientFieldGuideManager.getEntryId(e).toString())).findFirst().orElse(null);
        if (view.discovered()) {
            if (!notesLoaded && nativeEntry != null) {
                String text = com.evandev.fieldguide.client.progress.ProgressManager.getInstance().getCustomDescription(nativeEntry);
                saved = draft = text == null ? "" : text; notesLoaded = true;
            }
            notes = addRenderableWidget(new BookTextAreaWidget(font, x + 157, y + 54, 118, 76, 8, 9,
                    MasteryUi.textColor(), true, 1024, draft, text -> { draft = text; editedAt = Util.getMillis(); }));
            notes.setMessage(Component.translatable("mastery.notes"));
            notes.setEditable(!ServerConfig.get().disableEditingDescriptions && (nativeEntry != null || notesLoaded));
            if (view.milestone() != null && !notesLoaded) MasteryClient.requestMedalNotes(id);
        }
        preview = addRenderableWidget(new InkButton(x + 24, y + 28, 118, 90, view.displayName(), this::interactPreview) {
            @Override protected void renderWidget(GuiGraphics g, int mx, int my, float dt) {}
            @Override public void playDownSound(SoundManager sounds) {}
        });
        share = addRenderableWidget(new PageTurnButton(x + 287, y + 144, 24, 24, ClientConstants.COPY_SPRITES,
                b -> MasteryClient.request(MasteryAction.Action.SHARE, id)));
        share.setTooltip(Tooltip.create(Component.translatable("mastery.share")));
        guide = addRenderableWidget(new TrophyTabButton(x + 287, y + 65, Constants.DEFAULT_ICON,
                Component.translatable("mastery.guide"), this::openGuide));
        ranks = availableRanks();
        if (!ranks.contains(selectedLevel)) selectedLevel = displayedRank();
        addRenderableWidget(new PaginatedGridWidget<>(x + 153, y + 150, 130, 20, 5, 20, 0,
                ranks, this::renderLevel, rank -> selectedLevel = rank));
        refresh();
    }
    private List<Integer> availableRanks() {
        if (profile != null) return IntStream.rangeClosed(1, profile.levels()).boxed().toList();
        var milestone = view.milestone();
        if (milestone == null) return List.of(1);
        List<Integer> available = new ArrayList<>();
        for (int rank = 1; rank <= MasteryClient.collectionLevels(); rank++) {
            if (levelEntry(rank) != null) available.add(rank);
        }
        if (milestone.tier() > MasteryClient.collectionLevels()) available.add(milestone.tier());
        return List.copyOf(available);
    }
    private int displayedRank() {
        return view.milestone() == null ? Math.max(1, view.tier()) : view.milestone().tier();
    }
    private void refresh() {
        revision = MasteryClient.revision(); var previousView = view; view = MasteryClient.entry(id);
        profile = MasteryClient.profile(id);
        if (view == null) {
            onClose();
            return;
        }
        if (share == null) return;
        if (previousView.discovered() != view.discovered() || !ranks.equals(availableRanks())) { rebuildWidgets(); return; }
        if (previousView.tier() != view.tier()) selectedLevel = displayedRank();
        share.visible = view.tier() > 0;
        guide.visible = nativeEntry != null && view.discovered();
        preview.active = view.discovered();
        awardDate = formatAwardDate();
        title = nativeEntry != null && view.discovered() ? ClientFieldGuideManager.getEntryName(nativeEntry) : view.displayName();
        action = view.milestone() == null ? MasteryUi.action(view) : view.collectionRequirement();
        rankBonuses = profile == null ? List.of() : ranks.stream().map(this::bonuses).toList();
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
    @Override public void tick() {
        if (revision != MasteryClient.revision()) refresh();
        if (Util.getMillis() - editedAt >= 500) saveNotes();
    }
    @Override public boolean isPauseScreen() { return false; }
    @Override public void onClose() { minecraft.setScreen(parent); }
    @Override public void removed() { saveNotes(); visuals.clear(); }
    @Override protected boolean clickJournal(double mx, double my, int button) {
        if (notes != null) notes.setFocused(notes.isMouseOver(mx, my));
        if (button == 1 && preview != null && preview.active && preview.isMouseOver(mx, my)) {
            interactPreview(); return true;
        }
        return super.clickJournal(mx, my, button);
    }
    private void interactPreview() {
        if (view == null || !view.discovered()) return;
        visuals.interact(view); interactedAt = Util.getMillis();
    }
    private void openGuide() {
        if (nativeEntry == null || !FieldGuideClient.canOpenGuide() || !ClientFieldGuideManager.isUnlocked(nativeEntry)) return;
        var category = ClientFieldGuideManager.getInstance().getCategoryForEntry(nativeEntry);
        if (category != null) minecraft.setScreen(new FieldGuideEntryScreen(new FieldGuideCategoryScreen(category), nativeEntry));
    }
    private Component formatAwardDate() {
        if (view.lastTrophyAt() <= 0) {
            if (view.researchedAt() <= 0) return Component.translatable("mastery.date.unknown");
            Locale locale = Locale.forLanguageTag(minecraft.options.languageCode.replace('_', '-'));
            String researchDate = DateFormat.getDateInstance(DateFormat.SHORT, locale).format(new Date(view.researchedAt()));
            return Component.translatable("mastery.date.research", researchDate);
        }
        if (ClientConfig.get().useRealWorldDate) {
            Locale locale = Locale.forLanguageTag(minecraft.options.languageCode.replace('_', '-'));
            return Component.literal(DateFormat.getDateInstance(DateFormat.MEDIUM, locale).format(new Date(view.lastTrophyAt())));
        }
        long time = view.lastTrophyGameTime() % 24000;
        String period = time >= 4500 && time < 7500 ? "fieldguide.time.noon"
                : time >= 16500 && time < 19500 ? "fieldguide.time.midnight"
                : time >= 13000 && time < 23000 ? "fieldguide.time.night" : "fieldguide.time.day";
        return Component.translatable("fieldguide.date.in_game", view.lastTrophyGameTime() / 24000 + 1, Component.translatable(period));
    }
    @Override protected void renderJournal(GuiGraphics g, int mx, int my, float dt) {
        renderPages(g);
        hoveredLevel = 0;
        boolean showDate = view != null && view.tier() > 0 && ClientConfig.get().showUnlockDate;
        if (view != null) {
            long elapsed = interactedAt < 0 ? 150 : Util.getMillis() - interactedAt;
            float bounce = elapsed < 150 && MasteryClientConfig.ANIMATIONS.get() == MasteryClientConfig.Motion.FULL
                    ? 1 - .05f * (float) Math.sin(elapsed / 150d * Math.PI) : 1;
            g.pose().pushPose();
            try {
                g.pose().translate(x + 83, y + 73, 0); g.pose().scale(bounce, bounce, 1); g.pose().translate(-x - 83, -y - 73, 0);
                visuals.full(g, view, x + 83, y + 73, 78, true);
            } finally { g.pose().popPose(); }
            MasteryUi.text(g, title, x + 157, y + 27, showDate ? 109 : 122, MasteryUi.titleColor());
            if (view.discovered()) MasteryUi.text(g, Component.translatable("mastery.notes"), x + 157, y + 45, 122, MasteryUi.mutedColor());
            if (showDate) {
                g.blit(Constants.QUILL_ICON, x + 270, y + 24, 0, 0, 11, 11, 11, 11);
            }
            if (!view.discovered()) {
                int iy = y + 64;
                for (var line : font.split(Component.translatable("mastery.scan_first"), 118)) {
                    g.drawString(font, line, x + 157, iy, MasteryUi.mutedColor(), false); iy += 9;
                }
            }
        }
        super.renderJournal(g, mx, my, dt);
        if (view != null && view.discovered()) {
            renderLevelDetails(g, hoveredLevel > 0 ? hoveredLevel : selectedLevel);
            MasteryUi.text(g, action, x + 157, y + 135, 122, MasteryUi.textColor());
            if (mx >= x + 157 && mx < x + 279 && my >= y + 134 && my < y + 145) {
                setTooltipForNextRenderPass(action);
            }
        }
        if (showDate && mx >= x + 270 && mx < x + 281 && my >= y + 24 && my < y + 35)
            setTooltipForNextRenderPass(awardDate);
    }
    private void renderPages(GuiGraphics g) {
        g.blit(Constants.BOOK_TEXTURE, x, y, 0, 0, 300, 200, 300, 200);
        // Reuse the native ruled right page and shorten only the original preview frame.
        g.blit(Constants.DETAILS_PAGE_TEXTURE, x + 150, y, 150, 0, 150, 200, 300, 200);
        g.blit(Constants.DETAILS_PAGE_TEXTURE, x + 24, y + 28, 24, 28, 118, 3, 300, 200);
        g.blit(Constants.DETAILS_PAGE_TEXTURE, x + 24, y + 31, 118, 84, 24, 31, 118, 112, 300, 200);
        g.blit(Constants.DETAILS_PAGE_TEXTURE, x + 24, y + 115, 24, 143, 118, 3, 300, 200);
    }
    private EntryView levelEntry(int rank) {
        var medal = view.milestone();
        return medal == null ? view : MasteryClient.entry(new CollectionMilestones.Milestone(medal.category(), rank, medal.count()).id());
    }
    private boolean unlocked(int rank) {
        var entry = levelEntry(rank);
        return entry != null && (view.milestone() == null ? view.tier() >= rank : entry.tier() > 0);
    }
    private void renderLevelDetails(GuiGraphics g, int rank) {
        var entry = levelEntry(rank);
        boolean unlocked = unlocked(rank);
        int detailsY = y + 124;
        MasteryUi.text(g, Component.translatable(unlocked ? "mastery.rank" : "mastery.level.preview", TrophyTier.label(rank)),
                x + 24, detailsY, 118, MasteryUi.titleColor());
        long required = profile == null ? view.required() : profile.required(rank);
        var bonuses = profile == null ? List.<GuideAttribute>of() : rankBonuses.get(rank - 1);
        int bonusRows = Math.max(1, bonuses.size());
        if (bonuses.isEmpty()) MasteryUi.text(g, Component.translatable("mastery.bonus.short.none"), x + 24, detailsY + 12, 118, MasteryUi.mutedColor());
        for (int i = 0; i < bonuses.size(); i++) {
            EntryAttributesRenderer.renderAttributes(g, font, bonuses.subList(i, i + 1), detailsY + 8 + i * 14, x + 20, 0, 0, null);
        }
        long count = entry == null ? view.actions() : entry.actions();
        int countY = detailsY + 10 + bonusRows * 14;
        MasteryUi.text(g, Component.translatable("mastery.progress.exact", count, required), x + 24, countY, 118, MasteryUi.textColor());
        if (MasteryClientConfig.INDICATORS.get()) {
            MasteryUi.progress(g, x + 41, countY + 11, 83, unlocked ? 1 : count / (double) Math.max(1, required));
        }
    }

    private List<GuideAttribute> bonuses(int rank) {
        if (profile == null) return List.of();
        List<GuideAttribute> bonuses = new ArrayList<>(2);
        double attack = profile.bonus(profile.attack(), rank);
        double defence = profile.bonus(profile.defence(), rank);
        double mining = profile.bonus(profile.mining(), rank);
        if (attack > 0) bonuses.add(attribute(Constants.HOSTILE_ICON, "mastery.bonus.short.attack", attack));
        if (defence > 0) bonuses.add(attribute(Constants.ARMOR_ICON, "mastery.bonus.short.defence", defence));
        if (mining > 0) bonuses.add(attribute(MINING_ICON, "mastery.bonus.attribute.harvest", mining));
        return List.copyOf(bonuses);
    }
    private GuideAttribute attribute(ResourceLocation icon, String key, double value) {
        String text = Component.translatable(key, MasteryUi.percent(value)).getString();
        int size = icon.equals(Constants.HOSTILE_ICON) || icon.equals(Constants.ARMOR_ICON) ? 9 : 16;
        return GuideAttribute.of(icon, 0, 0, size, size, size, size, text, Component.literal(text));
    }
    private void renderLevel(GuiGraphics g, Integer rank, int lx, int ly, int mx, int my) {
        boolean unlocked = unlocked(rank);
        boolean hovered = mx >= lx && mx < lx + 20 && my >= ly && my < ly + 20;
        if (hovered) hoveredLevel = rank;
        g.blit(Constants.WIDGETS_TEXTURE, lx, ly, 20, hovered || selectedLevel == rank ? 84 : 64, 20, 20, 256, 256);
        String label = TrophyTier.label(rank);
        g.drawString(font, label, lx + 10 - font.width(label) / 2, ly + 4,
                unlocked ? MasteryUi.titleColor() : MasteryUi.mutedColor(), false);
    }
}
