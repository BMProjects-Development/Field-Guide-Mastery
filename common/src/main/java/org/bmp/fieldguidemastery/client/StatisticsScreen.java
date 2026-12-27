package org.bmp.fieldguidemastery.client;

import com.evandev.fieldguide.Constants;
import com.evandev.fieldguide.client.ClientConstants;
import com.evandev.fieldguide.client.gui.widget.PageTurnButton;
import com.evandev.fieldguide.config.ServerConfig;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.network.chat.Component;
import org.bmp.fieldguidemastery.config.MasteryClientConfig;
import org.bmp.fieldguidemastery.network.StatisticsPacket.Row;
import java.util.*;

final class StatisticsScreen extends JournalScreen {
    private final MasteryScreen parent;
    private final InkButton[] labels = new InkButton[4];
    private List<Row> rows = List.of();
    private Row overall;
    private int x, y, page;
    private boolean mods, byProgress;
    private long revision;
    private InkButton categories, namespaces, sort;
    private Button previous, next;

    StatisticsScreen(MasteryScreen parent) {
        super(Component.translatable("mastery.stats.overall"));
        this.parent = parent;
    }
    @Override protected void init() {
        prepareJournal();
        x = (width - 300) / 2;
        y = (height - 200) / 2;
        categories = button(23, 124, "mastery.stats.categories", () -> select(false));
        namespaces = button(23, 139, "mastery.stats.mods", () -> select(true));
        sort = button(23, 154, "mastery.stats.sort_name", () -> { byProgress = !byProgress; page = 0; refresh(); });
        for (int i = 0; i < labels.length; i++) {
            int index = i;
            labels[i] = addRenderableWidget(new InkButton(x + 154, y + 37 + i * 31, 124, 13, Component.empty(), () -> {
                var row = rows.get(page * 4 + index);
                String id = row.scope().substring("category/".length());
                if (MasteryClient.categories().stream().anyMatch(c -> c.id().equals(id))) {
                    minecraft.setScreen(parent);
                    parent.selectCategory(id);
                }
            }) {
                @Override protected void renderWidget(GuiGraphics g, int mx, int my, float dt) {
                    if (active) renderHover(g);
                    MasteryUi.text(g, getMessage(), getX() + 3, getY() + 2, getWidth() - 6, MasteryUi.titleColor());
                }
            });
        }
        previous = addRenderableWidget(new PageTurnButton(x + 156, y + 168, 16, 16, ClientConstants.PREV_PAGE_SPRITES, b -> { page--; refresh(); }));
        next = addRenderableWidget(new PageTurnButton(x + 266, y + 168, 16, 16, ClientConstants.NEXT_PAGE_SPRITES, b -> { page++; refresh(); }));
        addRenderableWidget(new PageTurnButton(x + 287, y + 26, 24, 24, ClientConstants.BACK_SPRITES, b -> onClose()));
        refresh();
    }
    private InkButton button(int dx, int dy, String key, Runnable action) {
        return addRenderableWidget(new InkButton(x + dx, y + dy, 124, 13, Component.translatable(key), action));
    }
    private void select(boolean showMods) { mods = showMods; page = 0; refresh(); }
    private static Component name(Row row) {
        return row.scope().startsWith("mod/") ? Component.literal(row.name()) : Component.translatable(row.name());
    }
    private void refresh() {
        revision = MasteryClient.revision();
        categories.selected = !mods;
        namespaces.selected = mods;
        sort.setMessage(Component.translatable(byProgress ? "mastery.stats.sort_progress" : "mastery.stats.sort_name"));
        var stats = MasteryClient.statistics();
        overall = stats.stream().filter(r -> r.scope().equals("overall")).findFirst().orElse(null);
        Comparator<Row> order = Comparator.comparing(r -> name(r).getString(), String.CASE_INSENSITIVE_ORDER);
        if (byProgress) order = Comparator.comparingDouble((Row r) -> r.progress().fraction()).reversed().thenComparing(order);
        rows = stats.stream().filter(r -> !r.scope().equals("overall") && r.scope().startsWith("mod/") == mods)
                .filter(r -> !ServerConfig.get().hideTabsUntilUnlocked || r.progress().known() > 0).sorted(order).toList();
        page = Math.clamp(page, 0, Math.max(0, (rows.size() - 1) / 4));
        previous.visible = page > 0;
        next.visible = (page + 1) * 4 < rows.size();
        for (int i = 0; i < 4; i++) {
            int index = page * 4 + i;
            var button = labels[i];
            button.visible = index < rows.size();
            if (!button.visible) continue;
            var row = rows.get(index);
            button.setMessage(name(row));
            button.active = row.scope().startsWith("category/") && MasteryClient.categories().stream()
                    .anyMatch(c -> row.scope().equals("category/" + c.id()));
            button.setTooltip(Tooltip.create(name(row).copy().append("\n").append(stages(row))));
        }
    }
    private Component stages(Row row) {
        var p = row.progress();
        return Component.translatable("mastery.stats.stages", p.current(), p.next() == 0 ? Component.translatable("mastery.stats.none")
                : Component.translatable("mastery.stats.percent", p.next()));
    }
    private void draw(GuiGraphics g, Row row, int dx, int dy) {
        var p = row.progress();
        String percent = MasteryUi.percent(p.fraction());
        Component display = p.known() > 0 && percent.equals("0.0") ? Component.translatable("mastery.stats.less")
                : p.remaining() > 0 && percent.equals("100.0") ? Component.translatable("mastery.stats.almost") : Component.literal(percent);
        MasteryUi.text(g, Component.translatable("mastery.stats.count", p.known(), p.total(), display),
                x + dx, y + dy, 120, MasteryUi.textColor());
        if (MasteryClientConfig.INDICATORS.get()) MasteryUi.progress(g, x + dx, y + dy + 10, 118, p.fraction());
    }
    @Override protected void renderJournal(GuiGraphics g, int mx, int my, float dt) {
        MasteryUi.book(g, x, y, Constants.LIST_PAGE_TEXTURE);
        MasteryUi.text(g, title, x + 26, y + 26, 118, MasteryUi.titleColor());
        if (overall != null) {
            draw(g, overall, 26, 48);
            MasteryUi.text(g, Component.translatable("mastery.stats.remaining", overall.progress().remaining()), x + 26, y + 74, 118, MasteryUi.textColor());
            MasteryUi.text(g, stages(overall), x + 26, y + 91, 118, MasteryUi.mutedColor());
        }
        MasteryUi.text(g, (mods ? namespaces : categories).getMessage(), x + 157, y + 26, 118, MasteryUi.titleColor());
        for (int i = 0; i < 4; i++) if (labels[i].visible) draw(g, rows.get(page * 4 + i), 157, 49 + i * 31);
        if (rows.isEmpty()) MasteryUi.text(g, Component.translatable("mastery.empty"), x + 157, y + 65, 118, MasteryUi.mutedColor());
        MasteryUi.text(g, Component.translatable("mastery.stats.page", page + 1, Math.max(1, (rows.size() + 3) / 4)), x + 200, y + 172, 60, MasteryUi.mutedColor());
        super.renderJournal(g, mx, my, dt);
    }
    @Override public void tick() { if (revision != MasteryClient.revision()) refresh(); }
    @Override public void onClose() { minecraft.setScreen(parent); }
    @Override public boolean isPauseScreen() { return false; }
    @Override protected boolean scrollJournal(double mx, double my, double horizontal, double vertical) {
        if (vertical > 0 && previous.visible) page--;
        else if (vertical < 0 && next.visible) page++;
        else return false;
        refresh();
        return true;
    }
}
