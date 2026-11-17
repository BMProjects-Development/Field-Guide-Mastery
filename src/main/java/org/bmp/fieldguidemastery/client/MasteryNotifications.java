package org.bmp.fieldguidemastery.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.toasts.Toast;
import net.minecraft.client.gui.components.toasts.ToastComponent;
import net.minecraft.network.chat.Component;
import org.bmp.fieldguidemastery.config.MasteryClientConfig;
import org.bmp.fieldguidemastery.network.*;
import java.util.*;

/** Bounded, deduplicated notices sharing native toast slots with Field Guide and Minecraft. */
public final class MasteryNotifications {
    private enum Kind { TROPHY, LEVEL }
    private static final class Notice implements Toast {
        EntryView entry;
        final Kind kind;
        boolean bonus, dismissed, expiring;
        final Component title;
        Component name, detail;
        Notice(EntryView entry, Kind kind, boolean bonus) {
            this.kind = kind;
            title = Component.translatable("mastery.notice." + kind.name().toLowerCase(Locale.ROOT));
            update(entry, bonus);
        }
        void update(EntryView entry, boolean bonus) {
            this.entry = entry; this.bonus |= bonus;
            name = entry.displayName();
            detail = this.bonus ? Component.translatable("mastery.notice.rank_bonus", entry.tier())
                    : kind == Kind.LEVEL ? Component.translatable("mastery.notice.rank", entry.tier())
                    : entry.tier() == 0 ? Component.translatable("mastery.notice.boss_next", org.bmp.fieldguidemastery.progress.BossRules.required(1))
                    : Component.translatable("mastery.notice.trophy_rank", entry.tier());
        }
        @Override public Object getToken() { return this; }
        @Override public int width() { return 192; }
        // Reserve two native slots: the three text rows need more than one 32-pixel slot.
        @Override public int height() { return 48; }
        @Override public Visibility render(GuiGraphics g, ToastComponent toasts, long visibleFor) {
            if (dismissed || !enabled(kind) || Minecraft.getInstance().player == null) return Visibility.HIDE;
            expiring = visibleFor >= MasteryClientConfig.NOTICE_MS.get() * toasts.getNotificationDisplayTimeMultiplier();
            g.pose().pushPose();
            try {
                g.pose().translate(0, 2, 0);
                g.setColor(1, 1, 1, 1); MasteryUi.opacity(1);
                MasteryUi.panel(g, 0, 0, width(), 42);
                MasteryUi.text(g, title, 32, 6, 154, MasteryUi.ACCENT);
                MasteryUi.text(g, name, 32, 17, 154, MasteryUi.INK);
                MasteryUi.text(g, detail, 32, 28, 154, MasteryUi.MUTED);
                VISUALS.full(g, entry, 15, 20, 24);
            } finally { g.flush(); g.setColor(1, 1, 1, 1); MasteryUi.opacity(1); g.pose().popPose(); }
            return expiring ? Visibility.HIDE : Visibility.SHOW;
        }
    }
    private static final Deque<Notice> PENDING = new ArrayDeque<>();
    private static final List<Notice> ACTIVE = new ArrayList<>(4);
    private static final TrophyVisuals VISUALS = new TrophyVisuals();
    public static void earned(TrophyEarnedPacket packet) {
        enqueue(packet.entry(), packet.firstUnlock() ? Kind.TROPHY : Kind.LEVEL, packet.bonusUnlocked());
    }
    private static boolean enabled(Kind kind) {
        return switch (kind) {
            case TROPHY -> MasteryClientConfig.TROPHIES.get(); case LEVEL -> MasteryClientConfig.LEVELS.get();
        };
    }
    private static void enqueue(EntryView entry, Kind kind, boolean bonus) {
        if (!enabled(kind)) return;
        for (var pending : PENDING) if (pending.entry.id().equals(entry.id()) && pending.kind == kind) bonus |= pending.bonus;
        PENDING.removeIf(n -> n.entry.id().equals(entry.id()) && n.kind == kind);
        for (var notice : ACTIVE) if (!notice.dismissed && !notice.expiring && notice.entry.id().equals(entry.id()) && notice.kind == kind) {
            if (notice.entry.tier() <= entry.tier()) notice.update(entry, bonus);
            return;
        }
        while (PENDING.size() >= 24) PENDING.removeFirst();
        PENDING.addLast(new Notice(entry, kind, bonus));
    }
    public static void tick() {
        var toasts = Minecraft.getInstance().getToasts();
        ACTIVE.removeIf(notice -> {
            if (!enabled(notice.kind)) notice.dismissed = true;
            return notice.dismissed || toasts.getToast(Notice.class, notice) != notice;
        });
        while (ACTIVE.size() > MasteryClientConfig.VISIBLE_NOTICES.get()) ACTIVE.removeLast().dismissed = true;
        while (ACTIVE.size() < MasteryClientConfig.VISIBLE_NOTICES.get() && !PENDING.isEmpty()) {
            var notice = PENDING.removeFirst(); if (!enabled(notice.kind)) continue;
            toasts.addToast(notice); ACTIVE.add(notice);
        }
        if (ACTIVE.isEmpty() && PENDING.isEmpty()) VISUALS.clear();
    }
    public static void clear() {
        PENDING.clear(); ACTIVE.forEach(notice -> notice.dismissed = true); ACTIVE.clear(); VISUALS.clear();
    }
    private MasteryNotifications() {}
}
