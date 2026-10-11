package org.bmp.fieldguidemastery.client;

import net.minecraft.client.*;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.*;
import org.bmp.fieldguidemastery.network.TrophyChatPacket;
import java.util.*;

/** Inline cards occupy real chat lines, so scrolling, wrapping and deletion stay native. */
public final class TrophyChat {
    private static final String PREFIX = "fieldguidemastery:picture:";
    private static final Map<String, TrophyChatPacket> POSTS = new LinkedHashMap<>();
    private static TrophyVisuals visuals = new TrophyVisuals();
    public static void accept(TrophyChatPacket packet) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;
        String key = PREFIX + packet.postId();
        POSTS.put(key, packet);
        while (POSTS.size() > 100) POSTS.remove(POSTS.keySet().iterator().next());
        Style link = link(packet);
        var message = Component.literal("◆ ").append(Component.translatable("mastery.social.show", packet.ownerName(),
                packet.entry().displayName(), MasteryScreen.roman(packet.entry().tier()))).withStyle(link);
        message.append("\n").append(Component.literal(" ").withStyle(link.withInsertion(key))).append("\n \n \n ");
        mc.gui.getChat().addMessage(message);
    }
    private static Style link(TrophyChatPacket p) {
        return Style.EMPTY.withColor(MasteryUi.tierColor(p.entry().tier()) & 0xFFFFFF)
                .withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, "/mastery view " + p.owner() + " " + p.entry().id()))
                .withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, Component.translatable("mastery.view_hint")));
    }
    private static TrophyChatPacket post(GuiMessage.Line line) {
        String[] marker = {null};
        line.content().accept((index, style, codepoint) -> {
            if (style.getInsertion() != null && style.getInsertion().startsWith(PREFIX)) {
                marker[0] = style.getInsertion(); return false;
            }
            return true;
        });
        return POSTS.get(marker[0]);
    }
    public static void render(GuiGraphics g, List<GuiMessage.Line> lines, int scroll, int pageLines,
                              int lineHeight, double scale, int chatWidth, int ticks, boolean focused) {
        if (scale <= 0 || lines.isEmpty()) return;
        Minecraft mc = Minecraft.getInstance();
        int base = (int) Math.floor((g.guiHeight() - 40) / scale);
        int cw = Math.min(238, Math.max(30, (int) Math.ceil(chatWidth / scale) - 8));
        g.enableScissor(0, Math.max(0, (int) Math.floor((base - pageLines * lineHeight) * scale)),
                chatWidth + 12, (int) Math.floor(base * scale));
        g.pose().pushPose();
        try {
            g.pose().scale((float) scale, (float) scale, 1);
            g.pose().translate(4, 0, 0);
            for (int row = Math.max(-4, -scroll); row < pageLines + 4 && row + scroll < lines.size(); row++) {
                var line = lines.get(row + scroll);
                TrophyChatPacket p = post(line);
                if (p == null) continue;
                int age = ticks - line.addedTime();
                if (!focused && age >= 200) continue;
                double fade = focused ? 1 : Math.pow(Math.min(1, Math.max(0, (1 - age / 200.0) * 10)), 2);
                float alpha = (float) (fade * (mc.options.chatOpacity().get() * 0.9 + 0.1));
                if (alpha < 0.02) continue;
                int top = base - row * lineHeight - lineHeight + 1;
                g.fill(0, top, cw, top + 32, ((int) (alpha * 190) << 24) | 0x211D18);
                TrophyEmblem.draw(g, visuals, p.entry(), 1, top + 1, false, alpha);
                if (cw > 70) {
                    int color = ((int) (alpha * 255) << 24) | (MasteryUi.tierColor(p.entry().tier()) & 0xFFFFFF);
                    String name = p.entry().displayName().getString() + (p.entry().milestone() == null ? " · " + MasteryScreen.roman(p.entry().tier()) : "");
                    g.drawString(mc.font, mc.font.plainSubstrByWidth(name, cw - 40), 37, top + 4, color, false);
                    Component count = Component.translatable(p.entry().milestone() != null ? "mastery.medal.collected" : p.entry().plant() ? "mastery.total.plant" : "mastery.total.mob", p.entry().actions());
                    g.drawString(mc.font, mc.font.plainSubstrByWidth(count.getString(), cw - 40), 37, top + 17, color, false);
                }
            }
        } finally { g.pose().popPose(); g.disableScissor(); g.setColor(1, 1, 1, 1); }
    }
    public static Style styleAt(double mx, double my, List<GuiMessage.Line> lines, int scroll, int pageLines,
                                int lh, double scale, int chatWidth) {
        if (scale <= 0) return null;
        int base = (int) Math.floor((Minecraft.getInstance().getWindow().getGuiScaledHeight() - 40) / scale);
        double x = mx / scale - 4, y = my / scale;
        int cw = Math.min(238, Math.max(30, (int) Math.ceil(chatWidth / scale) - 8));
        if (x < 0 || x >= cw || y < base - pageLines * lh || y >= base) return null;
        for (int row = Math.max(-4, -scroll); row < pageLines + 4 && row + scroll < lines.size(); row++) {
            TrophyChatPacket p = post(lines.get(row + scroll));
            int top = base - row * lh - lh + 1;
            if (p != null && y >= top && y < top + 32) return link(p);
        }
        return null;
    }
    public static void clear() { POSTS.clear(); visuals = new TrophyVisuals(); }
    private TrophyChat() {}
}
