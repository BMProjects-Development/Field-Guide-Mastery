package org.bmp.fieldguidemastery.client;

import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import org.bmp.fieldguidemastery.config.MasteryClientConfig;
import org.bmp.fieldguidemastery.network.*;
import java.util.*;

/** Bounded, deduplicated notices; no state survives disconnects and no rendering thread is created. */
public final class MasteryNotifications {
    private enum Kind { TROPHY, LEVEL, READY }
    private static final class Notice {
        final EntryView entry;
        final Kind kind;
        final boolean bonus;
        final Component title, name, detail;
        long start;
        Notice(EntryView entry, Kind kind, boolean bonus) {
            this.entry = entry; this.kind = kind; this.bonus = bonus;
            title = Component.translatable("mastery.notice." + kind.name().toLowerCase(Locale.ROOT));
            name = entry.displayName();
            detail = kind == Kind.READY ? Component.translatable("mastery.notice.open")
                    : bonus ? Component.translatable("mastery.notice.rank_bonus", entry.tier())
                    : kind == Kind.LEVEL ? Component.translatable("mastery.notice.rank", entry.tier())
                    : entry.tier() == 0 ? Component.translatable("mastery.notice.boss_next", org.bmp.fieldguidemastery.progress.BossRules.required(1))
                    : Component.translatable("mastery.notice.trophy_rank", entry.tier());
        }
    }
    private static final Deque<Notice> PENDING = new ArrayDeque<>();
    private static final List<Notice> ACTIVE = new ArrayList<>(4);
    private static final TrophyVisuals VISUALS = new TrophyVisuals();
    public static void earned(TrophyEarnedPacket packet) {
        enqueue(packet.entry(), packet.firstUnlock() ? Kind.TROPHY : Kind.LEVEL, packet.bonusUnlocked());
    }
    public static void ready(EntryView entry) { enqueue(entry, Kind.READY, false); }
    private static boolean enabled(Kind kind) {
        return switch (kind) {
            case TROPHY -> MasteryClientConfig.TROPHIES.get(); case LEVEL -> MasteryClientConfig.LEVELS.get(); case READY -> MasteryClientConfig.READY.get();
        };
    }
    private static void enqueue(EntryView entry, Kind kind, boolean bonus) {
        if (!enabled(kind)) return;
        for (var pending : PENDING) if (pending.entry.id().equals(entry.id()) && pending.kind == kind) bonus |= pending.bonus;
        PENDING.removeIf(n -> n.entry.id().equals(entry.id()) && (n.kind == kind || n.kind == Kind.READY));
        for (int i = 0; i < ACTIVE.size(); i++) {
            var n = ACTIVE.get(i);
            if (n.entry.id().equals(entry.id()) && n.kind == kind) {
                if (n.entry.tier() < entry.tier()) { var merged = new Notice(entry, kind, bonus || n.bonus); merged.start = n.start; ACTIVE.set(i, merged); }
                return;
            }
        }
        while (PENDING.size() >= 24) PENDING.removeFirst();
        PENDING.addLast(new Notice(entry, kind, bonus));
    }
    public static void tick() {
        long now = Util.getMillis();
        ACTIVE.removeIf(n -> !enabled(n.kind) || now - n.start >= MasteryClientConfig.NOTICE_MS.get());
        while (ACTIVE.size() > MasteryClientConfig.VISIBLE_NOTICES.get()) ACTIVE.removeLast();
        while (ACTIVE.size() < MasteryClientConfig.VISIBLE_NOTICES.get() && !PENDING.isEmpty()) {
            var n = PENDING.removeFirst(); if (!enabled(n.kind)) continue; n.start = now; ACTIVE.add(n);
        }
        if (ACTIVE.isEmpty() && PENDING.isEmpty()) VISUALS.clear();
    }
    public static void render(GuiGraphics g) {
        var mc = Minecraft.getInstance(); if (mc.player == null || mc.options.hideGui) return;
        long now = Util.getMillis();
        int index = 0, screenWidth = mc.getWindow().getGuiScaledWidth(), screenHeight = mc.getWindow().getGuiScaledHeight();
        float scale = Math.min(1, screenWidth / 208f);
        for (var notice : ACTIVE) {
            int age = (int) (now - notice.start), life = MasteryClientConfig.NOTICE_MS.get();
            float alpha = AnimatedValue.fade(age, 200) * AnimatedValue.fade(life - age, 250);
            float slide = MasteryClientConfig.ANIMATIONS.get() == MasteryClientConfig.Motion.FULL ? (1 - alpha) * 6 : 0;
            if ((index + 1) * 46 * scale > screenHeight) break;
            g.pose().pushPose();
            try {
                g.pose().translate(screenWidth - 196 * scale + slide, 6 + index * 46 * scale, 500);
                g.pose().scale(scale, scale, 1); g.setColor(1, 1, 1, alpha);
                MasteryUi.panel(g, 0, 0, 192, 42);
                MasteryUi.opacity(alpha);
                MasteryUi.text(g, notice.title, 32, 6, 154, MasteryUi.ACCENT);
                MasteryUi.text(g, notice.name, 32, 17, 154, MasteryUi.INK);
                MasteryUi.text(g, notice.detail, 32, 28, 154, MasteryUi.MUTED);
                VISUALS.full(g, notice.entry, 15, 20, 24);
            } finally { g.flush(); g.setColor(1, 1, 1, 1); MasteryUi.opacity(1); g.pose().popPose(); }
            index++;
        }
    }
    public static void clear() { PENDING.clear(); ACTIVE.clear(); VISUALS.clear(); }
    private MasteryNotifications() {}
}
