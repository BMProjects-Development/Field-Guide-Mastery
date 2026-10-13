package org.bmp.fieldguidemastery.client;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.*;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import org.bmp.fieldguidemastery.network.*;
import org.bmp.fieldguidemastery.progress.*;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import java.util.*;

/** A dressing room and build ledger, using the journal's shared scaling and controls. */
public final class BuildScreen extends JournalScreen {
    private enum Tab { MEDALS, BONUSES, REWARDS }
    private final Screen parent;
    private final TrophyVisuals visuals = new TrophyVisuals();
    private final MedalMotion motion = new MedalMotion();
    private final TrophyToyEffects effects = new TrophyToyEffects();
    private final List<InkButton> slots = new ArrayList<>(), rows = new ArrayList<>(), rewards = new ArrayList<>();
    private final List<InkButton> tabs = new ArrayList<>();
    private Tab tab = Tab.MEDALS;
    private String selected, query = "";
    private int slot, page, x, y, rankPage;
    private boolean all, turning, dragged;
    private float zoom = 1;
    private double pressX, pressY;
    private long frame, dragTime, revision = -1, catalogRevision = -1, tap;
    private int lastCombat = -1;
    private EditBox search;
    private InkButton previous, next, filter, equip, inspect, remove, claim, clearTitle, clearPrefix;
    private List<EntryView> visible = List.of();
    public BuildScreen(Screen parent, String selected) {
        super(Component.translatable("mastery.build.title")); this.parent = parent; this.selected = selected;
    }
    private EntryView selected() { return BuildClient.entry(selected); }
    private EntryView worn(int index) {
        return BuildClient.state() == null ? null : BuildClient.entry(BuildClient.state().equipped().get(index));
    }
    private void select(EntryView v) {
        if (v == null) return;
        selected = v.id(); rankPage = v.milestone() == null ? 0 : (v.milestone().tier() - 1) / 7;
        BuildClient.request(BuildAction.Action.SELECT, selected, 0); refresh();
    }
    @Override protected void init() {
        prepareJournal(); x = (width - JOURNAL_WIDTH) / 2; y = (height - JOURNAL_HEIGHT) / 2;
        frame = System.nanoTime(); turning = false;
        addRenderableWidget(new InkButton(x + 312, y + 6, 16, 16, Component.literal("×"), this::onClose));
        tabs.clear();
        for (Tab value : Tab.values()) {
            var b = addRenderableWidget(new InkButton(x + 180 + value.ordinal() * 50, y + 32, 48, 18,
                    Component.translatable("mastery.build.tab." + value.name().toLowerCase(Locale.ROOT)), () -> { tab = value; refresh(); }) {
                @Override protected void renderWidget(GuiGraphics g, int mx, int my, float dt) {
                    renderPaper(g, isHoveredOrFocused());
                    float scale = Math.min(1, 40f / Math.max(1, font.width(getMessage())));
                    g.pose().pushPose(); g.pose().translate(getX() + 24, getY() + 9, 0); g.pose().scale(scale, scale, 1);
                    g.drawString(font, getMessage(), -font.width(getMessage()) / 2, -4, selected || isHoveredOrFocused() ? MasteryUi.ACCENT : MasteryUi.INK, false);
                    g.pose().popPose();
                }
            });
            tabs.add(b);
        }
        slots.clear();
        for (int i = 0; i < BuildRules.SLOTS; i++) {
            final int index = i;
            var b = addRenderableWidget(new InkButton(x + (i < 3 ? 18 : 138), y + 75 + i % 3 * 37, 25, 28, Component.empty(), () -> {
                slot = index; var v = worn(index); if (v != null) select(v); refresh();
            }) {
                @Override protected void renderWidget(GuiGraphics g, int mx, int my, float dt) {
                    renderPaper(g, isHoveredOrFocused()); var v = worn(index);
                    if (v != null) TrophyMedal.draw(g, visuals, v, getX() + 12, getY() + 13, 20, -8, -5, 0, 0, false, 1);
                    else g.drawCenteredString(font, "+", getX() + 12, getY() + 9, MasteryUi.MUTED);
                }
            });
            slots.add(b);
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
                    var effects = BuildRules.effects(BuildClient.medal(v));
                    MasteryUi.text(g, Component.translatable(effects.getFirst().stat().key()).append(" " + amount(effects.getFirst().stat(), effects.getFirst().value())),
                            getX() + 33, getY() + 17, 110, v.tier() == 0 ? MasteryUi.MUTED : MasteryUi.ACCENT);
                }
            }));
        }
        previous = addRenderableWidget(new InkButton(x + 180, y + 183, 18, 18, Component.literal("‹"), () -> { if (tab == Tab.REWARDS) rankPage--; else page--; refresh(); }));
        next = addRenderableWidget(new InkButton(x + 310, y + 183, 18, 18, Component.literal("›"), () -> { if (tab == Tab.REWARDS) rankPage++; else page++; refresh(); }));
        rewards.clear();
        for (int i = 0; i < 7; i++) {
            final int index = i;
            rewards.add(addRenderableWidget(new InkButton(x + 180, y + 69 + i * 18, 148, 17, Component.empty(), () -> rewardClick(rankPage * 7 + index + 1))));
        }
        var pose = addRenderableWidget(new InkButton(x + 12, y + 214, 43, 18, Component.translatable("mastery.build.pose"), () -> { motion.reset(); zoom = 1; effects.clear(); }));
        pose.setTooltip(Tooltip.create(Component.translatable("mastery.build.controls")));
        remove = addRenderableWidget(new InkButton(x + 58, y + 214, 48, 18, Component.translatable("mastery.build.remove"), () -> BuildClient.request(BuildAction.Action.REMOVE, selected, slot)));
        inspect = addRenderableWidget(new InkButton(x + 109, y + 214, 61, 18, Component.translatable("mastery.build.inspect"), () -> {
            var v = selected(); if (v != null) minecraft.setScreen(new TrophyInspectScreen(v, v.tier() < 1, this));
        }));
        equip = addRenderableWidget(new InkButton(x + 180, y + 214, 148, 18, Component.translatable("mastery.build.equip"), () -> BuildClient.request(BuildAction.Action.EQUIP, selected, slot))).primary();
        claim = addRenderableWidget(new InkButton(x + 180, y + 214, 148, 18, Component.translatable("mastery.build.claim"), () -> BuildClient.request(BuildAction.Action.CLAIM, selected, 0))).primary();
        clearTitle = addRenderableWidget(new InkButton(x + 180, y + 214, 72, 18, Component.translatable("mastery.build.clear_title"), () -> BuildClient.request(BuildAction.Action.CLEAR_TITLE, selected, 0)));
        clearPrefix = addRenderableWidget(new InkButton(x + 256, y + 214, 72, 18, Component.translatable("mastery.build.clear_prefix"), () -> BuildClient.request(BuildAction.Action.CLEAR_PREFIX, selected, 0)));
        refresh();
    }
    private int claimed() {
        var s = BuildClient.state(); return s != null && s.entry().equals(selected) ? s.claimed() : -1;
    }
    private RewardRules.Reward reward(int rank) {
        var v = selected(); return RewardRules.reward(rank, MasteryClient.rules().levels(), v.plant(), v.boss(), v.milestone() != null);
    }
    private void rewardClick(int rank) {
        var v = selected(); if (v == null || claimed() < 0) return;
        if (rank <= claimed() && reward(rank).cosmetic() != RewardRules.Cosmetic.NONE)
            BuildClient.request(BuildAction.Action.COSMETIC, selected, rank);
        else if (rank == RewardRules.next(v.tier(), claimed(), v.milestone() != null))
            BuildClient.request(BuildAction.Action.CLAIM, selected, rank);
    }
    private void refresh() {
        if (search == null || minecraft.player == null) return;
        revision = BuildClient.revision(); catalogRevision = MasteryClient.revision(); lastCombat = BuildClient.combatSeconds();
        visible = MasteryClient.collection(minecraft.player.getUUID()).stream()
                .filter(v -> all || v.tier() > 0)
                .filter(v -> v.displayName().getString().toLowerCase(Locale.ROOT).contains(query.toLowerCase(Locale.ROOT)))
                .sorted(Comparator.<EntryView>comparingInt(v -> v.tier() == 0 ? 1 : 0).thenComparing(v -> v.displayName().getString())).toList();
        if (selected.isEmpty() && !visible.isEmpty()) select(visible.getFirst());
        page = Math.clamp(page, 0, Math.max(0, (visible.size() - 1) / 3));
        int max = MasteryClient.rules() == null ? 0 : MasteryClient.rules().levels(); rankPage = Math.clamp(rankPage, 0, Math.max(0, (max - 1) / 7));
        for (Tab value : Tab.values()) tabs.get(value.ordinal()).selected = tab == value;
        search.visible = filter.visible = tab == Tab.MEDALS;
        filter.setMessage(Component.translatable(all ? "mastery.build.all" : "mastery.build.earned"));
        filter.setTooltip(Tooltip.create(Component.translatable("mastery.build.filter_hint")));
        for (int i = 0; i < slots.size(); i++) {
            var b = slots.get(i); b.selected = i == slot;
            b.setMessage(Component.translatable("mastery.build.slot", i + 1));
            b.setTooltip(Tooltip.create(worn(i) == null ? b.getMessage().copy().append("\n").append(Component.translatable("mastery.build.empty"))
                    : tooltip(worn(i))));
        }
        for (int i = 0; i < rows.size(); i++) {
            var b = rows.get(i); int n = page * 3 + i; b.visible = tab == Tab.MEDALS && n < visible.size();
            if (b.visible) { var v = visible.get(n); b.selected = v.id().equals(selected); b.setMessage(v.displayName()); b.setTooltip(Tooltip.create(tooltip(v))); }
        }
        var v = selected();
        boolean ready = v != null && claimed() >= 0 && MasteryClient.rules() != null;
        int nextReward = ready ? RewardRules.next(v.tier(), claimed(), v.milestone() != null) : 0;
        for (int i = 0; i < rewards.size(); i++) {
            var b = rewards.get(i); int rank = rankPage * 7 + i + 1;
            b.visible = tab == Tab.REWARDS && ready && rank <= max && (v.milestone() == null || rank == v.milestone().tier());
            if (b.visible) {
                var reward = reward(rank);
                b.setMessage(Component.literal(TrophyTier.label(rank) + " · ").append(rewardLabel(reward)));
                b.active = rank == nextReward || rank <= claimed() && reward.cosmetic() != RewardRules.Cosmetic.NONE;
                var state = BuildClient.state(); String key = RewardRules.cosmeticKey(v.id(), rank);
                b.selected = state.title().equals(key) || state.prefix().equals(key);
                b.setTooltip(Tooltip.create(Component.translatable(rank > v.tier() ? "mastery.level.locked" : rank <= claimed() ? "mastery.build.claimed" : "mastery.build.claim")
                        .append("\n").append(rewardLabel(reward))));
                b.setY(v.milestone() == null ? y + 69 + i * 18 : y + 79);
            }
        }
        previous.visible = next.visible = tab == Tab.MEDALS && visible.size() > 3 || tab == Tab.REWARDS && max > 7;
        previous.active = tab == Tab.REWARDS ? rankPage > 0 : page > 0;
        next.active = tab == Tab.REWARDS ? (rankPage + 1) * 7 < max : (page + 1) * 3 < visible.size();
        equip.visible = tab == Tab.MEDALS; equip.active = v != null && v.tier() > 0 && lastCombat == 0;
        equip.setMessage(Component.translatable(lastCombat > 0 ? "mastery.build.wait" : "mastery.build.equip", lastCombat, slot + 1));
        if (v != null) equip.setTooltip(Tooltip.create(tooltip(v).copy().append("\n").append(Component.translatable("mastery.build.replace", slot + 1))));
        remove.active = worn(slot) != null && lastCombat == 0; inspect.active = v != null;
        claim.visible = tab == Tab.REWARDS; claim.active = nextReward > 0;
        clearTitle.visible = clearPrefix.visible = tab == Tab.BONUSES;
        clearTitle.active = BuildClient.state() != null && !BuildClient.state().title().isEmpty();
        clearPrefix.active = BuildClient.state() != null && !BuildClient.state().prefix().isEmpty();
        if (BuildClient.state() != null) {
            clearTitle.setTooltip(Tooltip.create(cosmeticLabel(BuildClient.state().title())));
            clearPrefix.setTooltip(Tooltip.create(cosmeticLabel(BuildClient.state().prefix())));
        }
    }
    private Component rewardLabel(RewardRules.Reward reward) {
        if (reward.cosmetic() != RewardRules.Cosmetic.NONE)
            return Component.translatable("mastery.reward.cosmetic." + reward.cosmetic().name().toLowerCase(Locale.ROOT), selected().displayName());
        return Component.literal(reward.experience() + " XP · " + reward.count() + "× ")
                .append(BuiltInRegistries.ITEM.get(ResourceLocation.parse(reward.item())).getDescription());
    }
    private Component cosmeticLabel(String key) {
        int split = key.lastIndexOf('|'); if (split < 0 || MasteryClient.rules() == null) return Component.translatable("mastery.build.no_cosmetic");
        try {
            var v = BuildClient.entry(key.substring(0, split)); if (v == null) return Component.empty();
            var r = RewardRules.reward(Integer.parseInt(key.substring(split + 1)), MasteryClient.rules().levels(), v.plant(), v.boss(), v.milestone() != null);
            return Component.translatable("mastery.reward.cosmetic." + r.cosmetic().name().toLowerCase(Locale.ROOT), v.displayName());
        } catch (IllegalArgumentException e) { return Component.empty(); }
    }
    private Component tooltip(EntryView v) {
        var text = v.displayName().copy().append("\n").append(Component.translatable("mastery.tier", TrophyTier.label(v.tier())));
        for (var effect : BuildRules.effects(BuildClient.medal(v)))
            text.append("\n").append(Component.translatable(effect.stat().key())).append(": " + amount(effect.stat(), effect.value()));
        if (v.milestone() == null && !v.plant()) {
            text.append("\n").append(Component.translatable("mastery.build.affinity", MasteryUi.percent(BuildRules.affinity(BuildClient.medal(v), v.target())), v.displayName()));
            text.append("\n").append(Component.translatable("mastery.build.passive", MasteryUi.percent(v.attackBonus()), MasteryUi.percent(v.defenceBonus())));
        }
        if (v.milestone() == null && v.plant()) text.append("\n").append(Component.translatable("mastery.build.harvest_affinity",
                MasteryUi.percent(BuildRules.harvestAffinity(BuildClient.medal(v), v.target())), v.displayName()));
        return text.append("\n").append(Component.translatable("mastery.build.family_hint"));
    }
    public static String amount(BuildRules.Stat stat, double value) {
        return "+" + String.format(Locale.ROOT, "%.1f", stat == BuildRules.Stat.LUCK ? value : value * 100) + (stat == BuildRules.Stat.LUCK ? "" : "%");
    }
    @Override public void tick() {
        if (minecraft.player != null && minecraft.player.tickCount % 8 == 0 && BuildClient.state() != null
                && !selected.equals(BuildClient.state().entry())) BuildClient.request(BuildAction.Action.SELECT, selected, 0);
        if (revision != BuildClient.revision() || catalogRevision != MasteryClient.revision() || lastCombat != BuildClient.combatSeconds()) refresh();
    }
    @Override protected void renderJournal(GuiGraphics g, int mx, int my, float dt) {
        long now = System.nanoTime(); float seconds = Math.clamp((now - frame) / 1_000_000_000f, 0, .05f); frame = now;
        motion.lookAt((mx - x - 90) / 65f, (my - y - 96) / 75f, canvas(mx, my) && !turning);
        motion.advance(seconds, turning); effects.advance(seconds);
        MasteryUi.panel(g, x, y, 340, 240);
        MasteryUi.text(g, title, x + 12, y + 10, 160, MasteryUi.INK);
        g.drawString(font, Component.translatable("mastery.build.slot", slot + 1), x + 180, y + 10, MasteryUi.MUTED, false);
        MasteryUi.displayCase(g, x + 12, y + 32, 158, 171);
        MasteryUi.card(g, x + 177, y + 53, 154, 150);
        renderPlayer(g, mx, my);
        MasteryUi.text(g, minecraft.player == null ? Component.empty() : minecraft.player.getName(), x + 49, y + 41, 83, 0xFFE2D3AF);
        if (BuildClient.state() != null && !BuildClient.state().title().isEmpty())
            MasteryUi.text(g, cosmeticLabel(BuildClient.state().title()), x + 22, y + 53, 138, 0xFFD8BA77);
        var v = selected();
        if (BuildClient.state() != null && !BuildClient.state().notice().isEmpty()) {
            g.fill(x + 18, y + 188, x + 164, y + 201, 0xFF302D29);
            MasteryUi.text(g, Component.translatable(BuildClient.state().notice()), x + 22, y + 190, 138, 0xFFFFD282);
        } else if (v != null) MasteryUi.text(g, v.displayName(), x + 22, y + 190, 138, 0xFFE2D3AF);
        if (tab == Tab.MEDALS) {
            MasteryUi.searchField(g, x + 180, y + 55, 107, 19, search.isFocused());
            if (visible.isEmpty()) MasteryUi.paragraph(g, Component.translatable("mastery.build.no_medals"), x + 188, y + 85, 132, 6, MasteryUi.MUTED);
            else MasteryUi.text(g, Component.translatable("mastery.build.pages", page + 1, Math.max(1, (visible.size() + 2) / 3)), x + 205, y + 188, 101, MasteryUi.MUTED);
        } else if (tab == Tab.BONUSES) renderBonuses(g);
        else {
            MasteryUi.text(g, v == null ? Component.translatable("mastery.build.choose") : v.displayName(), x + 184, y + 58, 140, MasteryUi.INK);
            if (v == null) MasteryUi.paragraph(g, Component.translatable("mastery.build.choose"), x + 188, y + 83, 132, 5, MasteryUi.MUTED);
            if (v != null && v.milestone() != null) MasteryUi.paragraph(g, Component.translatable("mastery.build.collection_reward"), x + 188, y + 107, 132, 6, MasteryUi.MUTED);
        }
        super.renderJournal(g, mx, my, dt);
        int hit = PlayerMedalLayer.hit(mx, my);
        if (canvas(mx, my) && hit >= 0 && worn(hit) != null) journalTooltip(g, List.of(tooltip(worn(hit)), Component.translatable("mastery.build.inspect_hint")), mx, my);
        if (BuildClient.state() != null && !BuildClient.state().notice().isEmpty() && mx >= x + 12 && mx < x + 170 && my >= y + 187 && my < y + 203)
            journalTooltip(g, List.of(Component.translatable(BuildClient.state().notice())), mx, my);
        if (tab == Tab.BONUSES && mx >= x + 177 && mx < x + 331 && my >= y + 191 && my < y + 203)
            journalTooltip(g, List.of(Component.translatable("mastery.build.cap_details")), mx, my);
        if (BuildClient.state() != null && mx >= x + 49 && mx < x + 132 && my >= y + 39 && my < y + 63)
            journalTooltip(g, List.of(cosmeticLabel(BuildClient.state().title()), cosmeticLabel(BuildClient.state().prefix())), mx, my);
    }
    private void renderBonuses(GuiGraphics g) {
        var totals = BuildRules.total(BuildClient.medals());
        int ty = y + 60;
        for (BuildRules.Stat stat : BuildRules.Stat.values()) {
            double value = totals.getOrDefault(stat, 0d);
            MasteryUi.text(g, Component.translatable(stat.key()), x + 185, ty, 89, MasteryUi.INK);
            String amount = amount(stat, value);
            g.drawString(font, amount, x + 323 - font.width(amount), ty, value > 0 ? MasteryUi.ACCENT : MasteryUi.MUTED, false);
            g.fill(x + 185, ty + 10, x + 323, ty + 13, MasteryUi.TRACK);
            int filled = (int)Math.round(136 * value / stat.cap);
            if (filled > 0) g.fill(x + 186, ty + 11, x + 186 + filled, ty + 12, MasteryUi.ACCENT);
            ty += 14;
        }
        MasteryUi.text(g, Component.translatable("mastery.build.caps"), x + 185, y + 193, 138, MasteryUi.MUTED);
    }
    private void renderPlayer(GuiGraphics g, int mx, int my) {
        var p = minecraft.player; if (p == null) return;
        float body = p.yBodyRot, head = p.yHeadRot, oldHead = p.yHeadRotO, yaw = p.getYRot(), pitch = p.getXRot();
        journalScissor(g, x + 45, y + 54, x + 136, y + 188);
        try {
            p.yBodyRot = 180 + motion.yaw(); p.setYRot(p.yBodyRot + motion.headY() * 2);
            p.yHeadRot = p.yHeadRotO = p.getYRot(); p.setXRot(motion.headX() * 2);
            var rotation = new Quaternionf().rotateZ((float)Math.PI).rotateX((float)Math.toRadians(Math.clamp(motion.pitch(), -25, 25)))
                    .rotateZ((float)Math.toRadians(motion.roll() * .3f));
            PlayerMedalLayer.begin(g.pose().last().pose().m00());
            InventoryScreen.renderEntityInInventory(g, x + 91, y + 183 + motion.bob() * 2, 65 * zoom, new Vector3f(), rotation, new Quaternionf(), p);
            effects.render(g);
        } finally {
            PlayerMedalLayer.end(); p.yBodyRot = body; p.yHeadRot = head; p.yHeadRotO = oldHead; p.setYRot(yaw); p.setXRot(pitch);
            endJournalScissor(g);
        }
    }
    private boolean canvas(double mx, double my) { return mx >= x + 45 && mx < x + 136 && my >= y + 54 && my < y + 188; }
    @Override protected boolean clickJournal(double mx, double my, int button) {
        if (button == 1) {
            int hit = PlayerMedalLayer.hit(mx, my);
            for (int i = 0; i < slots.size(); i++) if (slots.get(i).isMouseOver(mx, my)) hit = i;
            if (hit >= 0 && worn(hit) != null) { minecraft.setScreen(new TrophyInspectScreen(worn(hit), false, this)); return true; }
        }
        if (button == 0 && canvas(mx, my)) {
            int hit = PlayerMedalLayer.hit(mx, my);
            if (hit >= 0 && worn(hit) != null) { slot = hit; select(worn(hit)); }
            turning = true; dragged = false; pressX = mx; pressY = my; dragTime = System.nanoTime(); motion.grab(); return true;
        }
        return super.clickJournal(mx, my, button);
    }
    @Override protected boolean dragJournal(double mx, double my, int button, double dx, double dy) {
        if (button == 0 && turning) {
            dragged |= Math.hypot(mx - pressX, my - pressY) > 3;
            if (dragged) { long now = System.nanoTime(); motion.drag((float)dx, (float)dy * .5f, (now - dragTime) / 1_000_000_000f); dragTime = now; }
            return true;
        }
        return super.dragJournal(mx, my, button, dx, dy);
    }
    @Override protected boolean releaseJournal(double mx, double my, int button) {
        if (button == 0 && turning) {
            turning = false; motion.release(dragged && System.nanoTime() - dragTime < 100_000_000L);
            if (!dragged && canvas(mx, my)) {
                long now = System.nanoTime();
                if (now - tap < 300_000_000L) { motion.reset(); zoom = 1; tap = 0; }
                else {
                    tap = now; motion.poke((float)(mx - x - 91) / 35, -.6f, true);
                    effects.ring((float)mx, (float)my, 0xD1A340, 5, false);
                    minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.CHAIN_HIT, 1.1f, .18f));
                }
            }
            return true;
        }
        return super.releaseJournal(mx, my, button);
    }
    @Override protected boolean scrollJournal(double mx, double my, double horizontal, double vertical) {
        if (canvas(mx, my)) { zoom = Math.clamp(zoom + (float)vertical * .06f, .8f, 1.12f); return true; }
        if (mx >= x + 177 && mx < x + 331 && my >= y + 75 && my < y + 203) {
            if (tab == Tab.MEDALS) page += vertical > 0 ? -1 : 1;
            else if (tab == Tab.REWARDS) rankPage += vertical > 0 ? -1 : 1;
            refresh(); return true;
        }
        return super.scrollJournal(mx, my, horizontal, vertical);
    }
    @Override public boolean isPauseScreen() { return false; }
    @Override public void onClose() { minecraft.setScreen(parent); }
}
