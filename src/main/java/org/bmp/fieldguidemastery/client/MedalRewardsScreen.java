package org.bmp.fieldguidemastery.client;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import org.bmp.fieldguidemastery.network.*;
import org.bmp.fieldguidemastery.progress.*;
import java.util.*;

/** A medal's own reward ledger; build equipment never contains claim controls. */
public final class MedalRewardsScreen extends JournalScreen {
    private final EntryView original;
    private final Screen parent;
    private final TrophyVisuals visuals = new TrophyVisuals();
    private final List<InkButton> rows = new ArrayList<>();
    private int x, y, page;
    private long revision = -1, catalogRevision = -1;
    private InkButton previous, next, claim;
    public MedalRewardsScreen(EntryView entry, Screen parent) { this(entry, parent, 1); }
    public MedalRewardsScreen(EntryView entry, Screen parent, int rank) {
        super(Component.translatable("mastery.reward.title")); original = entry; this.parent = parent; page = Math.max(0, (rank - 1) / 5);
    }
    private EntryView entry() { var v = BuildClient.entry(original.id()); return v == null ? original : v; }
    private int nextReward() { return BuildClient.claimed(original.id()) < 0 ? 0 : RewardRules.next(entry().tier(), BuildClient.claimed(original.id()), original.milestone() != null); }
    private int rank(int row) { return original.milestone() == null ? page * 5 + row + 1 : original.milestone().tier(); }
    private RewardRules.Reward reward(int rank) { var v = entry(); return RewardRules.reward(rank, MasteryClient.rules().levels(), v.plant(), v.boss(), v.milestone() != null); }
    @Override protected void init() {
        prepareJournal(); x = (width - JOURNAL_WIDTH) / 2; y = (height - JOURNAL_HEIGHT) / 2;
        addRenderableWidget(new InkButton(x + 312, y + 6, 16, 16, Component.literal("×"), this::onClose));
        addRenderableWidget(new InkButton(x + 286, y + 6, 22, 16, Component.literal("?"), () -> minecraft.setScreen(new MasteryHelpScreen(this, entry()))));
        addRenderableWidget(new InkButton(x + 12, y + 214, 94, 18, Component.translatable("mastery.inspect.back"), this::onClose));
        claim = addRenderableWidget(new InkButton(x + 118, y + 214, 210, 18, Component.empty(), () -> BuildClient.request(BuildAction.Action.CLAIM, original.id(), 0))).primary();
        previous = addRenderableWidget(new InkButton(x + 286, y + 30, 18, 18, Component.literal("‹"), () -> { page--; refresh(); }));
        next = addRenderableWidget(new InkButton(x + 310, y + 30, 18, 18, Component.literal("›"), () -> { page++; refresh(); }));
        rows.clear();
        for (int i = 0; i < 5; i++) {
            final int index = i;
            rows.add(addRenderableWidget(new InkButton(x + 118, y + 57 + i * 29, 204, 26, Component.empty(), () -> activate(rank(index))) {
                @Override protected void renderWidget(GuiGraphics g, int mx, int my, float dt) {
                    renderPaper(g, isHoveredOrFocused()); int rank = rank(index);
                    MasteryUi.text(g, Component.translatable("mastery.tier", TrophyTier.label(rank)), getX() + 5, getY() + 3, 66, MasteryUi.INK);
                    String status = Component.translatable(rank > entry().tier() ? "mastery.level.locked" : rank <= BuildClient.claimed(original.id()) ? "mastery.build.claimed" : rank == nextReward() ? "mastery.reward.available" : "mastery.reward.in_order").getString();
                    MasteryUi.text(g, Component.literal(status), getX() + 76, getY() + 3, 123, MasteryUi.MUTED);
                    String label = label(reward(rank)).getString();
                    float scale = Math.max(.8f, Math.min(1, 194f / Math.max(1, font.width(label))));
                    g.pose().pushPose(); g.pose().translate(getX() + 5, getY() + 15, 0); g.pose().scale(scale, scale, 1);
                    g.drawString(font, MasteryUi.fit(font, label, (int)(194 / scale)), 0, 0, MasteryUi.ACCENT, false); g.pose().popPose();
                }
            }));
        }
        BuildClient.request(BuildAction.Action.SELECT, original.id(), 0); refresh();
    }
    private Component label(RewardRules.Reward r) {
        if (r.cosmetic() != RewardRules.Cosmetic.NONE) return Component.translatable("mastery.reward.cosmetic." + r.cosmetic().name().toLowerCase(Locale.ROOT), entry().displayName());
        return Component.literal(r.experience() + " XP · " + r.count() + "× ").append(BuiltInRegistries.ITEM.get(ResourceLocation.parse(r.item())).getDescription());
    }
    private void activate(int rank) {
        if (rank == nextReward()) BuildClient.request(BuildAction.Action.CLAIM, original.id(), rank);
        else if (rank <= BuildClient.claimed(original.id()) && reward(rank).cosmetic() != RewardRules.Cosmetic.NONE)
            BuildClient.request(BuildAction.Action.COSMETIC, original.id(), rank);
    }
    private void refresh() {
        revision = BuildClient.revision(); catalogRevision = MasteryClient.revision();
        int levels = MasteryClient.rules() == null ? 0 : MasteryClient.rules().levels();
        page = Math.clamp(page, 0, Math.max(0, (levels - 1) / 5));
        for (int i = 0; i < rows.size(); i++) {
            var b = rows.get(i); int rank = rank(i);
            b.visible = rank <= levels && (original.milestone() == null || i == 0);
            if (b.visible) {
                b.setMessage(Component.translatable("mastery.tier", TrophyTier.label(rank)));
                b.active = rank == nextReward() || rank <= BuildClient.claimed(original.id()) && reward(rank).cosmetic() != RewardRules.Cosmetic.NONE;
                String key = RewardRules.cosmeticKey(original.id(), rank); var state = BuildClient.state();
                b.selected = state != null && (state.title().equals(key) || state.prefix().equals(key));
            }
        }
        previous.visible = next.visible = original.milestone() == null && levels > 5;
        previous.active = page > 0; next.active = (page + 1) * 5 < levels;
        int rank = nextReward(); claim.active = rank > 0;
        claim.setMessage(BuildClient.claimed(original.id()) < 0 ? Component.translatable("mastery.reward.loading") : rank > 0
                ? Component.translatable("mastery.reward.claim_rank", TrophyTier.label(rank)) : Component.translatable("mastery.build.claimed"));
    }
    @Override public void tick() {
        if (minecraft.player != null && minecraft.player.tickCount % 8 == 0 && (BuildClient.state() == null || !BuildClient.state().entry().equals(original.id()))) BuildClient.request(BuildAction.Action.SELECT, original.id(), 0);
        if (revision != BuildClient.revision() || catalogRevision != MasteryClient.revision()) refresh();
    }
    @Override protected void renderJournal(GuiGraphics g, int mx, int my, float dt) {
        MasteryUi.panel(g, x, y, 340, 240); MasteryUi.text(g, title, x + 12, y + 10, 267, MasteryUi.INK);
        MasteryUi.text(g, entry().displayName(), x + 118, y + 35, 162, MasteryUi.INK);
        MasteryUi.medalMount(g, x + 12, y + 34, 94, 107); MasteryUi.card(g, x + 12, y + 146, 94, 57);
        MasteryUi.card(g, x + 112, y + 52, 216, 151);
        var v = entry(); TrophyMedal.draw(g, visuals, v, x + 59, y + 85, 72, -14, -6, 0, 0, v.tier() < 1, 1);
        int ty = y + 151;
        for (var effect : BuildRules.effects(BuildClient.medal(v))) {
            MasteryUi.text(g, Component.translatable(effect.stat().key()), x + 18, ty, 82, MasteryUi.INK);
            MasteryUi.text(g, Component.literal(BuildScreen.amount(effect.stat(), effect.value())), x + 18, ty + 10, 82, MasteryUi.ACCENT); ty += 24;
        }
        if (original.milestone() != null) MasteryUi.paragraph(g, Component.translatable("mastery.build.collection_reward"), x + 120, y + 94, 200, 8, MasteryUi.MUTED);
        if (BuildClient.state() != null && BuildClient.state().entry().equals(original.id()) && !BuildClient.notice().isEmpty())
            MasteryUi.text(g, Component.translatable(BuildClient.notice()), x + 12, y + 204, 316, MasteryUi.INK);
        super.renderJournal(g, mx, my, dt);
    }
    @Override protected boolean clickJournal(double mx, double my, int button) {
        if (button == 0 && mx >= x + 12 && mx < x + 106 && my >= y + 34 && my < y + 141) { minecraft.setScreen(new TrophyInspectScreen(entry(), entry().tier() < 1, this)); return true; }
        return super.clickJournal(mx, my, button);
    }
    @Override protected boolean scrollJournal(double mx, double my, double horizontal, double vertical) {
        if (mx >= x + 112 && mx < x + 328 && original.milestone() == null && vertical != 0) { page += vertical > 0 ? -1 : 1; refresh(); return true; }
        return super.scrollJournal(mx, my, horizontal, vertical);
    }
    @Override public boolean isPauseScreen() { return false; }
    @Override public void onClose() { minecraft.setScreen(parent); }
}
