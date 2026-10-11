package org.bmp.fieldguidemastery.client;

import com.evandev.fieldguide.client.ClientFieldGuideManager;
import com.evandev.fieldguide.client.gui.screens.FieldGuideCategoryScreen;
import com.evandev.fieldguide.client.gui.screens.FieldGuideEntryScreen;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.bmp.fieldguidemastery.network.*;
import java.util.*;

public final class MasteryScreen extends Screen {
    private enum Filter { ALL, TROPHIES, RESEARCH }
    private final UUID owner;
    private final String ownerName;
    private final Screen parent;
    private final TrophyVisuals visuals = new TrophyVisuals();
    private final List<TrophyBadgeButton> badges = new ArrayList<>();
    private final List<InkButton> filters = new ArrayList<>();
    private final List<InkButton> socialButtons = new ArrayList<>();
    private boolean socialOpen;
    private String selected, query = "";
    private Filter filter = Filter.ALL;
    private int page, x, y, w, h, cols, rows;
    private EditBox search;
    private InkButton back, previous, next, research, share, guide;

    public MasteryScreen(UUID owner, String ownerName, String selected, Screen parent) {
        super(Component.translatable("mastery.collection"));
        this.owner = owner; this.ownerName = ownerName; this.selected = selected; this.parent = parent;
    }
    private boolean own() { return minecraft != null && minecraft.player != null && owner.equals(minecraft.player.getUUID()); }
    private boolean board() { return selected == null || selected.isBlank(); }
    private EntryView selected() { return MasteryClient.entries(owner).get(selected); }
    private List<EntryView> filtered() {
        String needle = query.toLowerCase(Locale.ROOT);
        return MasteryClient.entries(owner).values().stream()
                .filter(v -> filter == Filter.ALL || (filter == Filter.TROPHIES ? v.tier() > 0 : v.tier() == 0))
                .filter(v -> Component.translatable(v.nameKey()).getString().toLowerCase(Locale.ROOT).contains(needle))
                .sorted(Comparator.comparing(v -> Component.translatable(v.nameKey()).getString())).toList();
    }
    @Override protected void init() {
        w = Math.min(330, width - 12); h = Math.min(220, height - 12);
        x = (width - w) / 2; y = (height - h) / 2;
        cols = Math.max(1, (w - 20) / 34); rows = Math.max(1, (h - 80) / 34);
        addRenderableWidget(new InkButton(x + w - 23, y + 6, 16, 16, Component.literal("×"),
                () -> minecraft.setScreen(parent)));
        filters.clear();
        int[] widths = {32, 55, 60};
        int tx = x + 8;
        for (Filter value : Filter.values()) {
            final Filter choice = value;
            filters.add(addRenderableWidget(new InkButton(tx, y + 31, widths[value.ordinal()], 16,
                    Component.translatable("mastery.filter." + value.name().toLowerCase(Locale.ROOT)), () -> {
                filter = choice; page = 0; refresh();
            })));
            tx += widths[value.ordinal()] + 2;
        }
        search = new EditBox(font, x + w - 117, y + 35, 104, 12, Component.translatable("mastery.search"));
        search.setBordered(false); search.setTextColor(MasteryUi.INK);
        search.setHint(Component.translatable("mastery.search")); search.setMaxLength(64); search.setValue(query);
        search.setResponder(text -> { query = text; page = 0; refresh(); });
        addRenderableWidget(search);
        badges.clear();
        int gridX = x + (w - cols * 34 + 4) / 2;
        for (int i = 0; i < cols * rows; i++) {
            badges.add(addRenderableWidget(new TrophyBadgeButton(gridX + i % cols * 34, y + 56 + i / cols * 34,
                    visuals, v -> { selected = v.id(); refresh(); })));
        }
        previous = addRenderableWidget(new InkButton(x + 9, y + h - 20, 20, 15, Component.literal("‹"),
                () -> { page = Math.max(0, page - 1); refresh(); }));
        next = addRenderableWidget(new InkButton(x + w - 29, y + h - 20, 20, 15, Component.literal("›"),
                () -> { page++; refresh(); }));
        back = addRenderableWidget(new InkButton(x + 8, y + 30, 102, 16, Component.translatable("mastery.back_board"),
                () -> { selected = ""; refresh(); }));
        int dx = x + 118, dw = w - 130;
        research = addRenderableWidget(new InkButton(dx, y + h - 26, dw, 17, Component.translatable("mastery.research"), () -> {
            MasteryClient.request(MasteryUi.studying(selected()) ? MasteryAction.Action.CANCEL : MasteryAction.Action.RESEARCH,
                    selected);
        }));
        share = addRenderableWidget(new InkButton(dx, y + h - 26, dw / 2 - 2, 17,
                Component.translatable("mastery.share_short"), () -> { socialOpen = !socialOpen; refresh(); }));
        guide = addRenderableWidget(new InkButton(dx + dw / 2 + 2, y + h - 26, dw / 2 - 2, 17,
                Component.literal("Field Guide"), this::openGuide));
        socialButtons.clear();
        MasteryAction.Action[] actions = {MasteryAction.Action.SHARE, MasteryAction.Action.TELL,
                MasteryAction.Action.BOAST, MasteryAction.Action.COMPARE};
        String[] labels = {"show", "tell", "boast", "compare"};
        for (int i = 0; i < actions.length; i++) {
            final MasteryAction.Action action = actions[i];
            socialButtons.add(addRenderableWidget(new InkButton(dx, y + h - 103 + i * 18, dw, 17,
                    Component.translatable("mastery.social.menu." + labels[i]), () -> {
                        MasteryClient.request(action, selected); socialOpen = false; refresh();
                    })));
        }
        refresh();
    }
    private void refresh() {
        if (search == null) return;
        boolean board = board();
        search.visible = board; back.visible = !board;
        for (Filter value : Filter.values()) {
            InkButton button = filters.get(value.ordinal()); button.visible = board; button.selected = value == filter;
        }
        var entries = filtered();
        int slots = cols * rows, pages = Math.max(1, (entries.size() + slots - 1) / slots);
        page = Math.max(0, Math.min(page, pages - 1));
        for (int i = 0; i < badges.size(); i++) {
            int index = page * slots + i;
            badges.get(i).entry(board && index < entries.size() ? entries.get(index) : null);
        }
        previous.visible = next.visible = board && pages > 1;
        previous.active = page > 0; next.active = page + 1 < pages;
        EntryView v = selected();
        research.visible = !board && own() && MasteryClient.researchMode() && v != null && v.tier() == 0;
        research.active = research.visible && (MasteryUi.studying(v) || (!MasteryClient.researching() && v.actions() >= v.required()));
        research.setMessage(Component.translatable(MasteryUi.studying(v) ? "mastery.cancel" : "mastery.research"));
        share.visible = guide.visible = !board && own() && v != null && v.tier() > 0;
        if (!share.visible) socialOpen = false;
        for (InkButton button : socialButtons) button.visible = socialOpen;
    }
    @Override public void tick() { refresh(); }
    @Override public void render(GuiGraphics g, int mx, int my, float partialTick) {
        super.renderBackground(g, mx, my, partialTick);
        g.fill(x + 2, y + 3, x + w + 2, y + h + 3, 0x55000000);
        g.fill(x, y, x + w, y + h, MasteryUi.EDGE);
        g.fill(x + 1, y + 1, x + w - 1, y + h - 1, MasteryUi.PAPER);
        g.fill(x + 7, y + 25, x + w - 7, y + 26, 0x665F442B);
        Component heading = board() || selected() == null ? title : Component.translatable(selected().nameKey());
        g.drawString(font, font.plainSubstrByWidth(heading.getString(), w - 135), x + 11, y + 10, MasteryUi.INK, false);
        long trophies = MasteryClient.entries(owner).values().stream().filter(v -> v.tier() > 0).count();
        String ownerText = font.plainSubstrByWidth(ownerName, 72) + " · " + trophies;
        g.drawString(font, ownerText, x + w - 30 - font.width(ownerText), y + 10, MasteryUi.MUTED, false);
        if (board()) renderBoard(g);
        else renderCard(g);
        if (socialOpen) {
            g.fill(x + 116, y + h - 106, x + w - 10, y + h - 29, MasteryUi.EDGE);
            g.fill(x + 117, y + h - 105, x + w - 11, y + h - 30, MasteryUi.PAPER);
        }
        super.render(g, mx, my, partialTick);
        if (board()) for (TrophyBadgeButton badge : badges) {
            if (badge.visible && badge.isMouseOver(mx, my) && badge.entry() != null) {
                g.renderComponentTooltip(font, MasteryUi.tooltip(badge.entry()), mx, my); break;
            }
        }
    }
    private void renderBoard(GuiGraphics g) {
        g.fill(x + w - 117, y + 47, x + w - 13, y + 48, 0x668A785D);
        var entries = filtered();
        if (entries.isEmpty()) g.drawWordWrap(font, Component.translatable(MasteryClient.entries(owner).isEmpty()
                ? "mastery.empty" : "mastery.no_results"), x + 30, y + 84, w - 60, MasteryUi.MUTED);
        int pages = Math.max(1, (entries.size() + cols * rows - 1) / (cols * rows));
        Component caption = Component.translatable("mastery.board_count", entries.size(), page + 1, pages);
        g.drawString(font, caption, x + (w - font.width(caption)) / 2, y + h - 16, MasteryUi.MUTED, false);
    }
    private void renderCard(GuiGraphics g) {
        EntryView v = selected();
        if (v == null) {
            g.drawWordWrap(font, Component.translatable("mastery.hint.scan"), x + 30, y + 85, w - 60, MasteryUi.INK);
            return;
        }
        int dx = x + 118, dw = w - 130;
        visuals.full(g, v, x + 59, y + 103, 88);
        Component tier = v.tier() == 0 ? Component.translatable("mastery.discovered_short")
                : Component.translatable("mastery.tier", roman(v.tier()));
        g.drawString(font, tier, x + 59 - font.width(tier) / 2, y + 154, MasteryUi.ACCENT, false);
        int stage = v.tier() > 0 ? 3 : v.actions() >= v.required() ? 2 : 1;
        for (int i = 0; i < 3; i++) {
            int sx = dx + i * 29;
            int color = i <= stage ? MasteryUi.ACCENT : MasteryUi.MUTED;
            g.drawString(font, Integer.toString(i + 1), sx, y + 49, color, false);
            if (i < 2) g.fill(sx + 9, y + 53, sx + 23, y + 54, color);
        }
        g.drawString(font, MasteryUi.stage(v), dx, y + 66, MasteryUi.INK, false);
        Component detail = v.tier() > 0 ? Component.translatable(v.plant() ? "mastery.count.plant" : "mastery.count.mob", v.actions(),
                v.nextThreshold() == 0 ? "∞" : v.nextThreshold())
                : MasteryUi.studying(v) ? Component.translatable("mastery.card.studying")
                : v.actions() >= v.required() ? Component.translatable("mastery.card.ready") : MasteryUi.next(v);
        g.drawWordWrap(font, detail, dx, y + 82, dw, MasteryUi.MUTED);
        float amount = v.nextThreshold() == 0 ? 1 : Math.min(1, v.actions() / (float) v.nextThreshold());
        if (own() && MasteryUi.studying(v)) amount = MasteryClient.researchProgress();
        g.fill(dx, y + 116, dx + dw, y + 119, 0xFFCEBE9D);
        g.fill(dx, y + 116, dx + (int) (dw * amount), y + 119, MasteryUi.tierColor(v.tier()));
        Component progress = own() && MasteryUi.studying(v)
                ? Component.translatable("mastery.research_percent", Math.round(amount * 100)) : MasteryUi.next(v);
        g.drawWordWrap(font, progress, dx, y + 127, dw, MasteryUi.INK);
        if (!v.plant() && v.tier() > 0) {
            g.drawString(font, Component.translatable("mastery.attack", MasteryUi.percent(v.attackBonus())), dx, y + 151, MasteryUi.INK, false);
            g.drawString(font, Component.translatable("mastery.defence", MasteryUi.percent(v.defenceBonus())), dx, y + 163, MasteryUi.INK, false);
        }
    }
    private void openGuide() {
        for (Object entry : ClientFieldGuideManager.getValidEntries()) {
            var id = ClientFieldGuideManager.getEntryId(entry);
            if (id != null && id.toString().equals(selected)) {
                minecraft.setScreen(new FieldGuideEntryScreen(new FieldGuideCategoryScreen(), entry)); return;
            }
        }
    }
    public static String roman(int tier) {
        String[] values = {"", "I", "II", "III", "IV", "V", "VI", "VII", "VIII", "IX", "X"};
        return tier < values.length ? values[Math.max(0, tier)] : Integer.toString(tier);
    }
    @Override public boolean isPauseScreen() { return false; }
    // Screen.render invokes renderBackground again before its widgets. Blur only the world once.
    @Override public void renderBackground(GuiGraphics g, int mx, int my, float partialTick) {}
    @Override public void onClose() {
        if (socialOpen) { socialOpen = false; refresh(); }
        else if (!board()) { selected = ""; refresh(); }
        else minecraft.setScreen(parent);
    }
}
