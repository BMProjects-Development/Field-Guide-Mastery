package org.bmp.fieldguidemastery.client;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.bmp.fieldguidemastery.network.EntryView;
import org.bmp.fieldguidemastery.progress.TrophyRules;
import java.util.*;

/** Every preview is derived from the server rules; visiting a tier never changes progress. */
public final class TrophyLevelsScreen extends JournalScreen {
    private final EntryView entry;
    private final Screen parent;
    private final String ownerName;
    private final TrophyVisuals visuals = new TrophyVisuals();
    private final List<InkButton> levels = new ArrayList<>();
    private int selected, page, x, y, w, h, slots;
    private InkButton previous, next;
    public TrophyLevelsScreen(EntryView entry, Screen parent) {
        this(entry, parent, TrophyMedal.localOwnerName());
    }
    public TrophyLevelsScreen(EntryView entry, Screen parent, String ownerName) {
        super(Component.translatable("mastery.levels")); this.entry = entry; this.parent = parent;
        this.ownerName = ownerName;
        selected = Math.max(1, entry.tier());
    }
    private TrophyRules rules() { return MasteryClient.rules(); }
    private EntryView preview(int tier) {
        var r = rules();
        return new EntryView(entry.id(), entry.target(), entry.nameKey(), entry.plant(), entry.actions(), entry.researchedAt(),
                tier, entry.boss() ? 1 : r.practice(), entry.boss() ? org.bmp.fieldguidemastery.progress.BossRules.required(tier) : r.required(tier),
                r.bonus(tier, entry.plant(), false), r.bonus(tier, entry.plant(), true), true, entry.boss());
    }
    @Override protected void init() {
        prepareJournal();
        w = JOURNAL_WIDTH; h = JOURNAL_HEIGHT; x = (width - w) / 2; y = (height - h) / 2;
        slots = Math.max(1, Math.min(rules() == null ? 7 : rules().levels(), (w - 60) / 34)); page = (selected - 1) / slots;
        addRenderableWidget(new InkButton(x + 12, y + h - 26, 100, 18, Component.translatable("mastery.back_card"), this::onClose));
        if (ownerName.equals(TrophyMedal.localOwnerName())) addRenderableWidget(new InkButton(x + 116, y + h - 26, 100, 18,
                Component.translatable("mastery.build.tab.rewards"), () -> minecraft.setScreen(new MedalRewardsScreen(entry, this, selected))));
        addRenderableWidget(new InkButton(x + w - 28, y + 6, 16, 16, Component.literal("×"), this::onClose));
        levels.clear();
        for (int i = 0; i < slots; i++) {
            final int slot = i;
            int bx = x + (w - slots * 34 + 4) / 2 + i * 34;
            levels.add(addRenderableWidget(new InkButton(bx, y + 55, 30, 30, Component.empty(), () -> { selected = page * slots + slot + 1; refresh(); }) {
                @Override protected void renderWidget(GuiGraphics g, int mx, int my, float dt) {
                    int tier = page * slots + slot + 1; boolean lit = tier == TrophyLevelsScreen.this.selected || isHoveredOrFocused();
                    if (rules() == null) return;
                    if (tier > entry.tier()) TrophyEmblem.drawLocked(g, visuals, preview(tier), getX(), getY(), lit);
                    else TrophyEmblem.draw(g, visuals, preview(tier), getX(), getY(), lit);
                    if (tier == TrophyLevelsScreen.this.selected) g.fill(getX() + 3, getY() + 32, getX() + 27, getY() + 34, MasteryUi.ACCENT);
                }
            }));
        }
        previous = addRenderableWidget(new InkButton(x + 12, y + 60, 18, 18, Component.literal("‹"), () -> { page--; refresh(); }));
        next = addRenderableWidget(new InkButton(x + w - 30, y + 60, 18, 18, Component.literal("›"), () -> { page++; refresh(); }));
        refresh();
        var inspect = addRenderableWidget(new InkButton(x + 220, y + h - 26, 108, 18, Component.translatable("mastery.inspect"),
                () -> minecraft.setScreen(new TrophyInspectScreen(preview(selected), selected > entry.tier(), this, ownerName))));
        inspect.active = rules() != null;
    }
    private void refresh() {
        if (rules() == null) return;
        int max = rules().levels(); page = Math.max(0, Math.min(page, (max - 1) / slots)); selected = Math.min(selected, max);
        for (int i = 0; i < levels.size(); i++) {
            int tier = page * slots + i + 1; var button = levels.get(i); button.visible = tier <= max;
            button.setMessage(Component.translatable("mastery.tier", MasteryScreen.roman(tier)));
            button.setTooltip(net.minecraft.client.gui.components.Tooltip.create(button.getMessage()));
        }
        previous.visible = next.visible = max > slots; previous.active = page > 0; next.active = (page + 1) * slots < max;
    }
    @Override public void tick() { refresh(); }
    @Override protected void renderJournal(GuiGraphics g, int mx, int my, float dt) {
        super.renderBackground(g, mx, my, dt);
        MasteryUi.panel(g, x, y, w, h);
        MasteryUi.text(g, entry.displayName(), x + 12, y + 10, w - 48, MasteryUi.INK);
        MasteryUi.card(g, x + 34, y + 48, w - 68, 46);
        MasteryUi.medalMount(g, x + 12, y + 101, 94, 104);
        MasteryUi.card(g, x + 112, y + 101, w - 124, 104);
        MasteryUi.divider(g, x + 118, y + 135, w - 136);
        if (rules() != null) {
            EntryView v = preview(selected); boolean locked = selected > entry.tier();
            int color = locked ? MasteryUi.MUTED : MasteryUi.tierColor(selected);
            g.drawString(font, Component.translatable("mastery.tier", MasteryScreen.roman(selected)), x + 118, y + 108, color, false);
            g.drawString(font, Component.translatable(locked ? "mastery.level.locked" : "mastery.level.unlocked"), x + 118, y + 123, MasteryUi.MUTED, false);
            // Enlarge the same emblem, keeping the texture hidden for unearned tiers.
            g.pose().pushPose(); g.pose().translate(x + 29, y + 111, 0); g.pose().scale(2, 2, 1);
            if (locked) TrophyEmblem.drawLocked(g, visuals, v, 0, 0, false); else TrophyEmblem.draw(g, visuals, v, 0, 0, false);
            g.pose().popPose();
            Component requirement = entry.boss() ? Component.translatable("mastery.boss.require", org.bmp.fieldguidemastery.progress.BossRules.required(selected))
                    : selected == 1 && !MasteryClient.researchMode() ? Component.translatable("mastery.level.classic")
                    : Component.translatable(entry.plant() ? "mastery.level.require.plant" : "mastery.level.require.mob", rules().required(selected));
            boolean research = selected == 1 && MasteryClient.researchMode() && !entry.boss();
            MasteryUi.paragraph(g, requirement, x + 118, y + 141, w - 136, research ? 1 : 2, MasteryUi.INK);
            if (research) MasteryUi.text(g, Component.translatable("mastery.level.research"), x + 118, y + 154, w - 136, MasteryUi.MUTED);
            if (!entry.plant()) {
                MasteryUi.bonuses(g, x + 118, y + 169, w - 136, v.attackBonus(), v.defenceBonus());
            } else MasteryUi.text(g, Component.translatable("mastery.level.collectible"), x + 118, y + 185, w - 136, MasteryUi.MUTED);
        }
        super.renderJournal(g, mx, my, dt);
    }
    @Override public boolean isPauseScreen() { return false; }
    @Override protected boolean scrollJournal(double mx, double my, double horizontal, double vertical) {
        if (vertical != 0 && mx >= x && mx < x + w && my >= y + 50 && my < y + 95) {
            page += vertical > 0 ? -1 : 1; refresh(); return true;
        }
        return super.scrollJournal(mx, my, horizontal, vertical);
    }
    @Override public void renderBackground(GuiGraphics g, int mx, int my, float dt) {}
    @Override public void onClose() { minecraft.setScreen(parent); }
}
