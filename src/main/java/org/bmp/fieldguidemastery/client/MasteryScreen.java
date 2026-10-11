package org.bmp.fieldguidemastery.client;

import com.evandev.fieldguide.client.ClientFieldGuideManager;
import com.evandev.fieldguide.client.gui.screens.*;
import com.evandev.fieldguide.client.gui.util.EntryRenderHelper;
import com.evandev.fieldguide.entry.EntryResolver;
import com.evandev.fieldguide.util.DummyEntities;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.*;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.block.Block;
import org.bmp.fieldguidemastery.network.*;
import java.util.*;

public final class MasteryScreen extends Screen {
    private final UUID owner;
    private final String ownerName;
    private final Screen parent;
    private String selected;
    private String query = "";
    private int page;
    private int x, y, panelWidth, panelHeight, listWidth, rows;
    private Button research, share, guide;
    private EditBox search;
    private final List<Button> rowButtons = new ArrayList<>();
    private final Map<String, Entity> previewCache = new HashMap<>();

    public MasteryScreen(UUID owner, String ownerName, String selected, Screen parent) {
        super(Component.translatable("mastery.collection"));
        this.owner = owner; this.ownerName = ownerName; this.selected = selected; this.parent = parent;
    }
    private boolean own() { return minecraft != null && minecraft.player != null && owner.equals(minecraft.player.getUUID()); }
    private List<EntryView> filtered() {
        String needle = query.toLowerCase(Locale.ROOT);
        return MasteryClient.entries(owner).values().stream()
                .filter(v -> Component.translatable(v.nameKey()).getString().toLowerCase(Locale.ROOT).contains(needle))
                .sorted(Comparator.comparing(v -> Component.translatable(v.nameKey()).getString())).toList();
    }
    private EntryView selected() { return MasteryClient.entries(owner).get(selected); }
    @Override protected void init() {
        panelWidth = Math.min(480, width - 12); panelHeight = Math.min(300, height - 12);
        x = (width - panelWidth) / 2; y = (height - panelHeight) / 2;
        listWidth = panelWidth * 2 / 5; rows = Math.max(1, (panelHeight - 106) / 24);
        search = new EditBox(font, x + 12, y + 32, listWidth - 20, 18, Component.translatable("mastery.search"));
        search.setMaxLength(64); search.setValue(query);
        search.setResponder(s -> { query = s; page = 0; });
        addRenderableWidget(search);
        rowButtons.clear();
        for (int i = 0; i < rows; i++) {
            final int row = i;
            Button button = Button.builder(Component.empty(), b -> {
                var entries = filtered(); int index = page * rows + row;
                if (index < entries.size()) selected = entries.get(index).id();
            }).bounds(x + 10, y + 58 + i * 24, listWidth - 16, 22).build();
            rowButtons.add(addRenderableWidget(button));
        }
        addRenderableWidget(Button.builder(Component.literal("<"), b -> page = Math.max(0, page - 1))
                .bounds(x + 10, y + panelHeight - 42, 24, 18).build());
        addRenderableWidget(Button.builder(Component.literal(">"), b -> {
            if ((page + 1) * rows < filtered().size()) page++;
        }).bounds(x + listWidth - 30, y + panelHeight - 42, 24, 18).build());
        int dx = x + listWidth + 12, dw = panelWidth - listWidth - 24;
        research = addRenderableWidget(Button.builder(Component.translatable("mastery.research"), b -> {
            if (MasteryClient.activeResearch().equals(selected))
                MasteryClient.request(MasteryAction.Action.CANCEL, "");
            else MasteryClient.request(MasteryAction.Action.RESEARCH, selected);
        }).bounds(dx, y + panelHeight - 75, dw, 20).build());
        share = addRenderableWidget(Button.builder(Component.translatable("mastery.share"),
                b -> MasteryClient.request(MasteryAction.Action.SHARE, selected))
                .bounds(dx, y + panelHeight - 51, dw, 20).build());
        guide = addRenderableWidget(Button.builder(Component.translatable("mastery.guide"), b -> openGuide())
                .bounds(dx, y + panelHeight - 27, dw, 20).build());
        addRenderableWidget(Button.builder(Component.translatable("gui.back"), b -> onClose())
                .bounds(x + 10, y + panelHeight - 21, listWidth - 16, 18).build());
    }
    @Override public void tick() {
        var entries = filtered();
        page = Math.min(page, Math.max(0, (entries.size() - 1) / rows));
        if (selected == null || selected.isBlank()) if (!entries.isEmpty()) selected = entries.get(0).id();
        for (int i = 0; i < rows; i++) {
            int index = page * rows + i; Button button = rowButtons.get(i);
            button.visible = index < entries.size();
            if (button.visible) {
                EntryView view = entries.get(index);
                String name = Component.translatable(view.nameKey()).getString();
                String suffix = view.tier() > 0 ? " " + roman(view.tier()) : " …";
                button.setMessage(Component.literal(font.plainSubstrByWidth(name, button.getWidth() - 35) + suffix));
                button.active = !view.id().equals(selected);
            }
        }
        EntryView view = selected();
        research.visible = own() && MasteryClient.researchMode() && view != null && view.researchedAt() == 0;
        research.active = research.visible && (MasteryClient.activeResearch().equals(selected)
                || (!MasteryClient.researching() && view.actions() >= view.required()));
        research.setMessage(Component.translatable(MasteryClient.activeResearch().equals(selected) ? "mastery.cancel" : "mastery.research"));
        share.visible = own() && view != null && view.researchedAt() > 0;
        guide.visible = own() && view != null && view.researchedAt() > 0;
    }
    @Override public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        renderBackground(g, mouseX, mouseY, partialTick);
        g.fill(x, y, x + panelWidth, y + panelHeight, 0xF0181C24);
        g.fill(x + listWidth, y + 27, x + listWidth + 1, y + panelHeight - 8, 0xFF424B5B);
        g.drawString(font, title, x + 12, y + 10, 0xFFE0C487);
        String ownerLabel = ownerName + " · " + MasteryClient.entries(owner).values().stream().filter(v -> v.tier() > 0).count();
        g.drawString(font, ownerLabel, x + panelWidth - font.width(ownerLabel) - 12, y + 10, 0xFF9FAABD);
        super.render(g, mouseX, mouseY, partialTick);
        EntryView view = selected();
        int dx = x + listWidth + 12, dw = panelWidth - listWidth - 24;
        if (view == null) {
            g.drawWordWrap(font, Component.translatable("mastery.empty"), dx, y + 55, dw, 0xFFCAD0DB);
            return;
        }
        g.drawString(font, font.plainSubstrByWidth(Component.translatable(view.nameKey()).getString(), dw),
                dx, y + 33, 0xFFF2E7D1);
        boolean compact = panelHeight < 280;
        renderPreview(g, view, dx + dw / 2, y + (compact ? 78 : 88), compact);
        int ty = y + (compact ? 108 : 135);
        g.drawString(font, Component.translatable(view.tier() > 0 ? "mastery.tier" : "mastery.practice",
                view.tier() > 0 ? roman(view.tier()) : view.actions(), view.required()), dx, ty, 0xFFE0C487);
        long threshold = view.nextThreshold();
        float amount = threshold == 0 ? 1 : Math.min(1, view.actions() / (float) threshold);
        boolean studying = own() && MasteryClient.activeResearch().equals(selected);
        if (studying) amount = MasteryClient.researchProgress();
        g.fill(dx, ty + 15, dx + dw, ty + 21, 0xFF343C4B);
        g.fill(dx, ty + 15, dx + (int) (dw * amount), ty + 21, studying ? 0xFF76BDB3 : 0xFFBDA164);
        Component progress = studying ? Component.translatable("mastery.studying") :
                threshold == 0 ? Component.translatable("mastery.maximum", view.actions()) :
                        Component.translatable("mastery.actions", view.actions(), threshold);
        g.drawString(font, progress, dx, ty + 27, 0xFFCAD0DB);
        if (!view.plant() && view.tier() > 0) {
            g.drawString(font, Component.translatable("mastery.attack", percent(view.attackBonus())), dx, ty + 42, 0xFFA8CFAB);
            g.drawString(font, Component.translatable("mastery.defence", percent(view.defenceBonus())), dx, ty + 54, 0xFFA8CFAB);
        }
        g.drawString(font, (page + 1) + "/" + Math.max(1, (filtered().size() + rows - 1) / rows),
                x + listWidth / 2 - 10, y + panelHeight - 37, 0xFF9FAABD);
    }
    private void renderPreview(GuiGraphics g, EntryView view, int cx, int cy, boolean compact) {
        Object core = EntryResolver.resolveRegistryObject(ResourceLocation.parse(view.target()));
        try {
            if (core instanceof EntityType<?> type && minecraft.level != null) {
                Entity entity = previewCache.computeIfAbsent(view.target(), key -> DummyEntities.create(type, minecraft.level));
                if (entity != null) EntryRenderHelper.renderEntityNormalized(g, entity, cx, cy, 85, compact ? 45 : 65, true, false, 1, false);
            } else if (core instanceof Block block) EntryRenderHelper.renderBlock(g, block, cx, cy, compact ? 18 : 24, true, false, 1);
        } catch (RuntimeException ignored) {
            g.drawCenteredString(font, "?", cx, cy, 0xFFE0C487);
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
    private static String percent(double value) { return String.format(Locale.ROOT, "%.1f", value * 100); }
    public static String roman(int tier) {
        String[] values = {"", "I", "II", "III", "IV", "V", "VI", "VII", "VIII", "IX", "X"};
        return tier < values.length ? values[Math.max(0, tier)] : Integer.toString(tier);
    }
    @Override public boolean isPauseScreen() { return false; }
    @Override public void onClose() { minecraft.setScreen(parent); }
}
