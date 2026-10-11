package org.bmp.fieldguidemastery.client;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.bmp.fieldguidemastery.network.EntryView;
import org.bmp.fieldguidemastery.progress.TrophyRules;
import java.util.*;

/** Every preview is derived from the server rules; visiting a tier never changes progress. */
public final class TrophyLevelsScreen extends Screen {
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
                tier, r.practice(), r.required(tier), r.bonus(tier, entry.plant(), false), r.bonus(tier, entry.plant(), true));
    }
    @Override protected void init() {
        w = Math.min(420, width - 12); h = Math.min(260, height - 12); x = (width - w) / 2; y = (height - h) / 2;
        slots = Math.max(1, Math.min(rules() == null ? 7 : rules().levels(), (w - 60) / 34)); page = (selected - 1) / slots;
        addRenderableWidget(new InkButton(x + 8, y + 30, w - 24, 19, Component.translatable("mastery.back_card"), this::onClose));
        addRenderableWidget(new InkButton(x + w - 23, y + 6, 16, 16, Component.literal("×"), this::onClose));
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
        previous = addRenderableWidget(new InkButton(x + 5, y + 60, 18, 17, Component.literal("‹"), () -> { page--; refresh(); }));
        next = addRenderableWidget(new InkButton(x + w - 23, y + 60, 18, 17, Component.literal("›"), () -> { page++; refresh(); }));
        refresh();
        var inspect = addRenderableWidget(new InkButton(x + 24, y + h - 30, 84, 20, Component.translatable("mastery.inspect"),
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
    @Override public void render(GuiGraphics g, int mx, int my, float dt) {
        super.renderBackground(g, mx, my, dt);
        MasteryUi.panel(g, x, y, w, h);
        MasteryUi.text(g, Component.translatable(entry.nameKey()), x + 12, y + 10, w - 48, MasteryUi.INK);
        if (rules() != null) {
            EntryView v = preview(selected); boolean locked = selected > entry.tier();
            int color = locked ? MasteryUi.MUTED : MasteryUi.tierColor(selected);
            g.drawString(font, Component.translatable("mastery.tier", MasteryScreen.roman(selected)), x + 122, y + 108, color, false);
            g.drawString(font, Component.translatable(locked ? "mastery.level.locked" : "mastery.level.unlocked"), x + 122, y + 123, MasteryUi.MUTED, false);
            // Enlarge the same emblem, keeping the texture hidden for unearned tiers.
            g.pose().pushPose(); g.pose().translate(x + 34, y + 111, 0); g.pose().scale(2, 2, 1);
            if (locked) TrophyEmblem.drawLocked(g, visuals, v, 0, 0, false); else TrophyEmblem.draw(g, visuals, v, 0, 0, false);
            g.pose().popPose();
            Component requirement = selected == 1 && !MasteryClient.researchMode() ? Component.translatable("mastery.level.classic")
                    : Component.translatable(entry.plant() ? "mastery.level.require.plant" : "mastery.level.require.mob", rules().required(selected));
            MasteryUi.paragraph(g, requirement, x + 122, y + 141, w - 136, 2, MasteryUi.INK);
            if (selected == 1 && MasteryClient.researchMode()) MasteryUi.text(g, Component.translatable("mastery.level.research"), x + 122, y + 165, w - 136, MasteryUi.MUTED);
            if (!entry.plant()) {
                MasteryUi.text(g, Component.translatable("mastery.bonuses", MasteryUi.percent(v.attackBonus()), MasteryUi.percent(v.defenceBonus())), x + 122, y + 185, w - 136, MasteryUi.ACCENT);
            } else MasteryUi.text(g, Component.translatable("mastery.level.collectible"), x + 122, y + 185, w - 136, MasteryUi.MUTED);
        }
        super.render(g, mx, my, dt);
    }
    @Override public boolean isPauseScreen() { return false; }
    @Override public boolean mouseScrolled(double mx, double my, double horizontal, double vertical) {
        if (vertical != 0 && mx >= x && mx < x + w && my >= y + 50 && my < y + 95) {
            page += vertical > 0 ? -1 : 1; refresh(); return true;
        }
        return super.mouseScrolled(mx, my, horizontal, vertical);
    }
    @Override public void renderBackground(GuiGraphics g, int mx, int my, float dt) {}
    @Override public void onClose() { minecraft.setScreen(parent); }
}
