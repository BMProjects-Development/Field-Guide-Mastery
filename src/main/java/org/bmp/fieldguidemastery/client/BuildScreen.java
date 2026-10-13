package org.bmp.fieldguidemastery.client;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.*;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import org.bmp.fieldguidemastery.network.*;
import org.bmp.fieldguidemastery.progress.*;
import java.util.*;

/** Dressing room: equipment and build stats. Rewards belong to individual medals. */
public final class BuildScreen extends JournalScreen {
    private enum Tab { MEDALS, BONUSES }
    private final Screen parent;
    private final TrophyVisuals visuals = new TrophyVisuals();
    private final CharacterView motion = new CharacterView();
    private final TrophyToyEffects effects = new TrophyToyEffects();
    private final List<InkButton> slots = new ArrayList<>(), rows = new ArrayList<>(), tabs = new ArrayList<>();
    private Tab tab = Tab.MEDALS;
    private String selected, query = "", pressedEntry = "", lastEntry = "";
    private int slot, page, x, y, sourceSlot = -1, lastSource = -2;
    private boolean all, turning, panning, dragged;
    private float arrival, reaction = -1;
    private double pressX, pressY;
    private long frame, dragTime, revision = -1, catalogRevision = -1, tap, lastClick;
    private int lastCombat = -1;
    private EditBox search;
    private InkButton previous, next, filter, equip, inspect, remove, clearTitle, clearPrefix, rack;
    private List<EntryView> visible = List.of();
    public BuildScreen(Screen parent, String selected) {
        super(Component.translatable("mastery.build.title")); this.parent = parent; this.selected = selected;
    }
    private EntryView selected() { return BuildClient.entry(selected); }
    private EntryView worn(int index) { return BuildClient.state() == null ? null : BuildClient.entry(BuildClient.state().equipped().get(index)); }
    private void select(EntryView v) { if (v != null) { selected = v.id(); refresh(); } }
    private void inspect(EntryView v) { if (v != null) minecraft.setScreen(new TrophyInspectScreen(v, v.tier() < 1, this)); }
    @Override protected void init() {
        prepareJournal(); x = (width - JOURNAL_WIDTH) / 2; y = (height - JOURNAL_HEIGHT) / 2;
        frame = System.nanoTime(); arrival = 0; reaction = -1; cancelGesture();
        rack=addRenderableWidget(new InkButton(x+104,y+7,66,18,Component.translatable("mastery.rack.open"),
                ()->minecraft.setScreen(new MedalRackScreen(this))));
        addRenderableWidget(new InkButton(x + 312, y + 6, 16, 16, Component.literal("×"), this::onClose));
        addRenderableWidget(new InkButton(x + 286, y + 6, 22, 16, Component.literal("?"),
                () -> minecraft.setScreen(new MasteryHelpScreen(this, selected()))));
        tabs.clear();
        for (Tab value : Tab.values()) {
            var b = addRenderableWidget(new InkButton(x + 180 + value.ordinal() * 76, y + 32, 72, 18,
                    Component.translatable("mastery.build.tab." + value.name().toLowerCase(Locale.ROOT)), () -> { tab = value; cancelGesture(); refresh(); }));
            tabs.add(b);
        }
        slots.clear();
        for (int i = 0; i < BuildRules.SLOTS; i++) {
            final int index = i;
            slots.add(addRenderableWidget(new InkButton(x + 19 + i * 24, y + 175, 22, 23, Component.empty(), () -> { slot = index; refresh(); }) {
                @Override protected void renderWidget(GuiGraphics g, int mx, int my, float dt) {
                    renderPaper(g, isHoveredOrFocused()); var v = worn(index);
                    if (v != null) TrophyMedal.draw(g, visuals, v, getX() + 11, getY() + 11, 17, -8, -5, 0, 0, false, 1);
                    else g.drawCenteredString(font, Integer.toString(index + 1), getX() + 11, getY() + 8, MasteryUi.MUTED);
                }
            }));
        }
        search = new EditBox(font, x + 201, y + 59, 83, 12, Component.translatable("mastery.search"));
        search.setBordered(false); search.setTextColor(MasteryUi.INK); search.setTextShadow(false);
        search.setMaxLength(64); search.setHint(Component.translatable("mastery.search").withColor(MasteryUi.MUTED));
        search.setValue(query); search.setResponder(value -> { query = value; page = 0; refresh(); }); addRenderableWidget(search);
        filter = addRenderableWidget(new InkButton(x + 289, y + 55, 39, 19, Component.empty(), () -> { all = !all; page = 0; refresh(); }));
        rows.clear();
        for (int i = 0; i < 3; i++) {
            final int index = i;
            rows.add(addRenderableWidget(new InkButton(x + 180, y + 79 + i * 33, 148, 30, Component.empty(), () -> {
                int n = page * 3 + index; if (n < visible.size()) select(visible.get(n));
            }) {
                @Override protected void renderWidget(GuiGraphics g, int mx, int my, float dt) {
                    renderPaper(g, isHoveredOrFocused()); int n = page * 3 + index; if (n >= BuildScreen.this.visible.size()) return;
                    var v = BuildScreen.this.visible.get(n);
                    TrophyMedal.draw(g, visuals, v, getX() + 16, getY() + 14, 23, -10, -5, 0, 0, v.tier() == 0, 1);
                    MasteryUi.text(g, v.displayName(), getX() + 33, getY() + 5, 110, MasteryUi.INK);
                    var effect = BuildRules.effects(BuildClient.medal(v)).getFirst();
                    MasteryUi.text(g, Component.translatable(effect.stat().key()).append(" " + amount(effect.stat(), effect.value())),
                            getX() + 33, getY() + 17, 110, v.tier() == 0 ? MasteryUi.MUTED : MasteryUi.ACCENT);
                }
            }));
        }
        previous = addRenderableWidget(new InkButton(x + 180, y + 183, 18, 18, Component.literal("‹"), () -> { page--; refresh(); }));
        next = addRenderableWidget(new InkButton(x + 310, y + 183, 18, 18, Component.literal("›"), () -> { page++; refresh(); }));
        addRenderableWidget(new InkButton(x + 12, y + 214, 43, 18, Component.translatable("mastery.build.pose"), () -> { motion.reset(); effects.clear(); }));
        remove = addRenderableWidget(new InkButton(x + 58, y + 214, 48, 18, Component.translatable("mastery.build.remove"), () -> remove(slot)));
        inspect = addRenderableWidget(new InkButton(x + 109, y + 214, 61, 18, Component.translatable("mastery.build.inspect"), () -> inspect(selected())));
        equip = addRenderableWidget(new InkButton(x + 180, y + 214, 148, 18, Component.translatable("mastery.build.equip"), () -> equip(selected(), slot))).primary();
        clearTitle = addRenderableWidget(new InkButton(x + 180, y + 214, 72, 18, Component.translatable("mastery.build.clear_title"), () -> BuildClient.request(BuildAction.Action.CLEAR_TITLE, selected, 0)));
        clearPrefix = addRenderableWidget(new InkButton(x + 256, y + 214, 72, 18, Component.translatable("mastery.build.clear_prefix"), () -> BuildClient.request(BuildAction.Action.CLEAR_PREFIX, selected, 0)));
        refresh();
    }
    private void refresh() {
        if (search == null || minecraft.player == null) return;
        revision = BuildClient.revision(); catalogRevision = MasteryClient.revision(); lastCombat = BuildClient.combatSeconds();
        visible = MasteryClient.collection(minecraft.player.getUUID()).stream().filter(v -> all || v.tier() > 0)
                .filter(v -> v.displayName().getString().toLowerCase(Locale.ROOT).contains(query.toLowerCase(Locale.ROOT)))
                .sorted(Comparator.<EntryView>comparingInt(v -> v.tier() == 0 ? 1 : 0).thenComparing(v -> v.displayName().getString())).toList();
        if (selected.isEmpty() && !visible.isEmpty()) selected = visible.getFirst().id();
        page = Math.clamp(page, 0, Math.max(0, (visible.size() - 1) / 3));
        for (Tab value : Tab.values()) tabs.get(value.ordinal()).selected = tab == value;
        search.visible = filter.visible = tab == Tab.MEDALS;
        filter.setMessage(Component.translatable(all ? "mastery.build.all" : "mastery.build.earned"));
        for (int i = 0; i < slots.size(); i++) { var b = slots.get(i); b.selected = i == slot; b.setMessage(Component.translatable("mastery.build.slot", i + 1)); }
        for (int i = 0; i < rows.size(); i++) {
            var b = rows.get(i); int n = page * 3 + i; b.visible = tab == Tab.MEDALS && n < visible.size();
            if (b.visible) { var v = visible.get(n); b.selected = v.id().equals(selected); b.setMessage(v.displayName()); }
        }
        previous.visible = next.visible = tab == Tab.MEDALS && visible.size() > 3;
        previous.active = page > 0; next.active = (page + 1) * 3 < visible.size();
        var v = selected(); equip.visible = tab == Tab.MEDALS; equip.active = v != null && v.tier() > 0 && lastCombat == 0;
        equip.setMessage(Component.translatable(lastCombat > 0 ? "mastery.build.wait" : "mastery.build.equip", lastCombat));
        remove.active = worn(slot) != null && lastCombat == 0; inspect.active = v != null;
        clearTitle.visible = clearPrefix.visible = tab == Tab.BONUSES;
        clearTitle.active = BuildClient.state() != null && !BuildClient.state().title().isEmpty();
        clearPrefix.active = BuildClient.state() != null && !BuildClient.state().prefix().isEmpty();
        rack.active=BuildClient.state()!=null && BuildClient.state().equipped().stream().map(BuildClient::entry).anyMatch(Objects::nonNull);
    }
    private void equip(EntryView v, int target) {
        if (v == null || v.tier() < 1 || BuildClient.combatSeconds() > 0) return;
        slot = target; selected = v.id();
        for (int i = 0; i < 6; i++) if (worn(i) != null && worn(i).id().equals(v.id())) {
            if (i != target) BuildClient.request(BuildAction.Action.SWAP, v.id(), i * 6 + target);
            refresh(); return;
        }
        BuildClient.request(BuildAction.Action.EQUIP, v.id(), target); refresh();
    }
    private void remove(int index) {
        if (worn(index) != null && BuildClient.combatSeconds() == 0) BuildClient.request(BuildAction.Action.REMOVE, selected, index);
    }
    private int quickSlot(EntryView v) {
        for (int i = 0; i < 6; i++) if (worn(i) != null && BuildClient.medal(worn(i)).family().equals(BuildClient.medal(v).family())) return i;
        for (int i = 0; i < 6; i++) if (worn(i) == null) return i;
        return slot;
    }
    public static String amount(BuildRules.Stat stat, double value) {
        return "+" + String.format(Locale.ROOT, "%.1f", stat == BuildRules.Stat.LUCK ? value : value * 100) + (stat == BuildRules.Stat.LUCK ? "" : "%");
    }
    @Override public void tick() { if (revision != BuildClient.revision() || catalogRevision != MasteryClient.revision() || lastCombat != BuildClient.combatSeconds()) refresh(); }
    @Override protected void renderJournal(GuiGraphics g, int mx, int my, float dt) {
        long now = System.nanoTime(); float seconds = Math.clamp((now - frame) / 1_000_000_000f, 0, .05f); frame = now; arrival += seconds;
        if (reaction >= 0) reaction += seconds;
        motion.advance(seconds, (mx - x - 91) / 65f, (my - y - 96) / 75f, canvas(mx, my) && !turning && !panning);
        effects.advance(seconds);
        MasteryUi.panel(g, x, y, 340, 240);
        MasteryUi.text(g, title, x + 12, y + 10, 86, MasteryUi.INK);
        Component slotLabel=Component.translatable("mastery.build.slot",slot+1);
        if(Math.abs(motion.zoom()-1)>.05f)slotLabel=slotLabel.copy().append(" · "+String.format(Locale.ROOT,"%.1f×",motion.zoom()));
        MasteryUi.text(g,slotLabel,x+180,y+10,100,MasteryUi.MUTED);
        MasteryUi.displayCase(g, x + 12, y + 32, 158, 171); MasteryUi.card(g, x + 177, y + 53, 154, 150);
        renderPlayer(g);
        g.fill(x + 17, y + 159, x + 165, y + 173, 0xFF302D29);
        String name = minecraft.player == null ? "" : minecraft.player.getName().getString();
        if (BuildClient.state() != null && !BuildClient.state().title().isEmpty()) name += " · " + BuildClient.cosmeticLabel(BuildClient.state().title()).getString();
        centered(g, name, y + 162, 0xFFE2D3AF);
        if (tab == Tab.MEDALS) {
            MasteryUi.searchField(g, x + 180, y + 55, 107, 19, search.isFocused());
            if (visible.isEmpty()) MasteryUi.paragraph(g, Component.translatable("mastery.build.no_medals"), x + 188, y + 85, 132, 6, MasteryUi.MUTED);
            else MasteryUi.text(g, Component.translatable("mastery.build.pages", page + 1, Math.max(1, (visible.size() + 2) / 3)), x + 205, y + 188, 101, MasteryUi.MUTED);
        } else renderBonuses(g);
        super.renderJournal(g, mx, my, dt);
        if (dragged && !pressedEntry.isEmpty()) {
            int target = dropSlot(mx, my);
            if (target >= 0) { var b = slots.get(target); g.renderOutline(b.getX() - 1, b.getY() - 1, b.getWidth() + 2, b.getHeight() + 2, MasteryUi.ACCENT); }
            var v = BuildClient.entry(pressedEntry);
            if (v != null) { g.pose().pushPose(); g.pose().translate(0, 0, 400); TrophyMedal.draw(g, visuals, v, mx, my, 26, -10, -5, 0, 0, v.tier() < 1, .9f); g.pose().popPose(); }
        }
        if (!BuildClient.notice().isEmpty()) {
            MasteryUi.card(g, x + 12, y + 202, 316, 11);
            MasteryUi.text(g, Component.translatable(BuildClient.notice()), x + 16, y + 203, 308, MasteryUi.INK);
        }
    }
    private void centered(GuiGraphics g, String text, int py, int color) {
        String fitted = MasteryUi.fit(font, text, 138); g.drawString(font, fitted, x + 91 - font.width(fitted) / 2, py, color, false);
    }
    private void renderBonuses(GuiGraphics g) {
        var totals = BuildRules.total(BuildClient.medals()); int ty = y + 60;
        for (BuildRules.Stat stat : BuildRules.Stat.values()) {
            double value = totals.getOrDefault(stat, 0d);
            MasteryUi.text(g, Component.translatable(stat.key()), x + 185, ty, 89, MasteryUi.INK);
            String text = amount(stat, value); g.drawString(font, text, x + 323 - font.width(text), ty, value > 0 ? MasteryUi.ACCENT : MasteryUi.MUTED, false);
            g.fill(x + 185, ty + 10, x + 323, ty + 13, MasteryUi.TRACK);
            int filled = (int)Math.round(136 * value / stat.cap); if (filled > 0) g.fill(x + 186, ty + 11, x + 186 + filled, ty + 12, MasteryUi.ACCENT);
            ty += 14;
        }
        MasteryUi.text(g, Component.translatable("mastery.help.open"), x + 185, y + 193, 138, MasteryUi.MUTED);
    }
    private void renderPlayer(GuiGraphics g) {
        var p = minecraft.player; if (p == null) return;
        float body = p.yBodyRot, head = p.yHeadRot, oldHead = p.yHeadRotO, yaw = p.getYRot(), pitch = p.getXRot();
        var animation = CharacterAnimation.sample(arrival, reaction, motion.turnSpeed());
        journalScissor(g, x + 17, y + 37, x + 165, y + 157);
        try {
            if (motion.zoom() < 1.4f) {
                int cx = x + 91 + Math.round(motion.panX()), fy = y + 97 + Math.round(motion.focusHeight() * 52 * motion.zoom() + motion.panY());
                for (int i = 0; i < 6; i++) g.fill(cx - 23 + i * 3, fy + 2 + i / 2, cx + 23 - i * 3, fy + 6 - i / 2, 0x1220211E);
            }
            // Rotate the preview frame, not the entity's oppositely signed body yaw.
            p.yBodyRot = 180; p.setYRot(180 - motion.lookY()); p.yHeadRot = p.yHeadRotO = p.getYRot(); p.setXRot(-motion.lookX());
            float scale = 52 * motion.zoom();
            var transform=motion.transform(x+91+motion.panX(),y+97+motion.panY(),scale,motion.focusHeight()+animation.lowering());
            CharacterPreviewRenderer.draw(g, p, transform, animation);
            effects.render(g);
        } finally {
            p.yBodyRot = body; p.yHeadRot = head; p.yHeadRotO = oldHead; p.setYRot(yaw); p.setXRot(pitch); endJournalScissor(g);
        }
    }
    private boolean canvas(double mx, double my) { return mx >= x + 17 && mx < x + 165 && my >= y + 37 && my < y + 157; }
    private int slotAt(double mx, double my) { for (int i = 0; i < 6; i++) if (slots.get(i).isMouseOver(mx, my)) return i; return -1; }
    private EntryView rowAt(double mx, double my) {
        if (tab != Tab.MEDALS) return null;
        for (int i = 0; i < rows.size(); i++) if (rows.get(i).visible && rows.get(i).isMouseOver(mx, my)) return visible.get(page * 3 + i);
        return null;
    }
    private int dropSlot(double mx, double my) {
        return slotAt(mx, my);
    }
    private void pressMedal(EntryView v, int origin, double mx, double my) {
        sourceSlot = origin; pressedEntry = v == null ? "" : v.id(); pressX = mx; pressY = my; dragged = false;
    }
    private void cancelGesture() { pressedEntry = ""; sourceSlot = -1; dragged = turning = panning = false; motion.release(false); }
    @Override protected boolean clickJournal(double mx, double my, int button) {
        int target = slotAt(mx, my); EntryView row = rowAt(mx, my);
        if (button == 1) {
            if (canvas(mx, my)) { panning = true; return true; }
            EntryView v = target >= 0 ? worn(target) : row;
            if (v != null) { inspect(v); return true; }
        }
        if (button == 0) {
            if (target >= 0) { slot = target; pressMedal(worn(target), target, mx, my); refresh(); return true; }
            if (row != null) { pressMedal(row, -1, mx, my); select(row); return true; }
            if (canvas(mx, my)) { turning = true; dragged = false; pressX = mx; pressY = my; dragTime = System.nanoTime(); motion.grab(); return true; }
        }
        return super.clickJournal(mx, my, button);
    }
    @Override protected boolean dragJournal(double mx, double my, int button, double dx, double dy) {
        if (button == 1 && panning) { motion.pan((float)dx, (float)dy); return true; }
        if (button == 0 && !pressedEntry.isEmpty()) { dragged |= Math.hypot(mx - pressX, my - pressY) > 4; return true; }
        if (button == 0 && turning) {
            dragged |= Math.hypot(mx - pressX, my - pressY) > 3;
            if (dragged) { long now = System.nanoTime(); motion.drag((float)dx, (float)dy, (now - dragTime) / 1_000_000_000f); dragTime = now; }
            return true;
        }
        return super.dragJournal(mx, my, button, dx, dy);
    }
    @Override protected boolean releaseJournal(double mx, double my, int button) {
        if (button == 1 && panning) { panning = false; return true; }
        if (button == 0 && (!pressedEntry.isEmpty() || sourceSlot >= 0)) {
            if (dragged && BuildClient.combatSeconds() == 0) {
                int target = dropSlot(mx, my);
                if (target >= 0) {
                    if (sourceSlot >= 0 && target != sourceSlot) { slot = target; BuildClient.request(BuildAction.Action.SWAP, pressedEntry, sourceSlot * 6 + target); }
                    else if (sourceSlot < 0) equip(BuildClient.entry(pressedEntry), target);
                } else if (sourceSlot >= 0 && mx >= x + 177 && mx < x + 331 && my >= y + 53 && my < y + 203) remove(sourceSlot);
                lastClick = 0;
            } else if (!dragged && Math.hypot(mx - pressX, my - pressY) <= 4) {
                long now = System.nanoTime();
                boolean twice = now - lastClick < 300_000_000L && lastSource == sourceSlot && lastEntry.equals(pressedEntry);
                if (twice) { if (sourceSlot >= 0) remove(sourceSlot); else { var v = BuildClient.entry(pressedEntry); if (v != null) equip(v, quickSlot(v)); } lastClick = 0; }
                else { lastClick = now; lastEntry = pressedEntry; lastSource = sourceSlot; }
            }
            cancelGesture(); refresh(); return true;
        }
        if (button == 0 && turning) {
            turning = false; motion.release(dragged && System.nanoTime() - dragTime < 100_000_000L);
            if (!dragged && canvas(mx, my)) {
                long now = System.nanoTime();
                if (now - tap < 300_000_000L) { motion.reset(); tap = 0; }
                else { tap = now; reaction = 0; effects.ring((float)mx, (float)my, 0xD1A340, 5, false); minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.WOOL_HIT, .9f, .12f)); }
            }
            return true;
        }
        return super.releaseJournal(mx, my, button);
    }
    @Override protected boolean scrollJournal(double mx, double my, double horizontal, double vertical) {
        if (!pressedEntry.isEmpty() || turning || panning) return true;
        if (canvas(mx, my)) { motion.scroll((float)vertical); return true; }
        if (tab == Tab.MEDALS && mx >= x + 177 && mx < x + 331 && my >= y + 75 && my < y + 203 && vertical != 0) { page += vertical > 0 ? -1 : 1; refresh(); return true; }
        return super.scrollJournal(mx, my, horizontal, vertical);
    }
    @Override public boolean isPauseScreen() { return false; }
    @Override public void removed() { cancelGesture(); super.removed(); }
    @Override public void onClose() { minecraft.setScreen(parent); }
}
