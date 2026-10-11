package org.bmp.fieldguidemastery.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import org.bmp.fieldguidemastery.network.EntryView;
import org.bmp.fieldguidemastery.network.TrophyEarnedPacket;
import java.util.ArrayDeque;

/** A short HUD animation; does not replace the real totem animation or capture input. */
public final class TrophyCelebration {
    private static final ArrayDeque<TrophyEarnedPacket> QUEUE = new ArrayDeque<>();
    private static TrophyVisuals visuals = new TrophyVisuals();
    private static EntryView active;
    private static int age;
    private static boolean first;
    public static void accept(TrophyEarnedPacket award) {
        if (award.entry().tier() <= 0) return;
        if (QUEUE.size() == 4) QUEUE.removeFirst();
        QUEUE.addLast(award);
    }
    public static void tick() {
        var mc = Minecraft.getInstance();
        if (mc.player == null || mc.isPaused()) return;
        if (active != null && ++age >= 44) active = null;
        if (active == null && !QUEUE.isEmpty()) {
            var award = QUEUE.removeFirst(); active = award.entry(); first = award.firstUnlock(); age = 0;
            mc.player.playSound(SoundEvents.AMETHYST_BLOCK_CHIME, .65f, 1.15f);
        }
    }
    public static void render(GuiGraphics g, float partial) {
        if (active == null || Minecraft.getInstance().options.hideGui) return;
        float time = age + partial;
        float fade = Math.min(1, Math.min(time/4, (44-time)/8));
        if (fade <= 0) return;
        int cx = g.guiWidth()/2, cy = g.guiHeight()/2-17;
        int color = MasteryUi.medalColor(active);
        g.pose().pushPose(); g.pose().translate(0,0,500);
        try {
            // Soft halo and outward sparks use the trophy's metal color.
            for (int i=8;i>0;i--) {
                int r=25+i*4; g.fill(cx-r,cy-r,cx+r,cy+r,(int)(fade*3)<<24 | color & 0xFFFFFF);
            }
            for (int i=0;i<18;i++) {
                double angle=i*Math.PI*2/18+time*.018;
                float radius=22+time*1.05f+(i%3)*6;
                int px=cx+(int)(Math.cos(angle)*radius), py=cy+(int)(Math.sin(angle)*radius*.7);
                g.fill(px,py,px+1+(i%2),py+1+(i%2),(int)(fade*180)<<24 | color & 0xFFFFFF);
            }
            float arrival = Math.min(1,time/13), ease = 1-(float)Math.pow(1-arrival,3);
            TrophyMedal.draw(g,visuals,active,cx,cy,76*ease,300*(1-ease)-8,-8+10*(1-ease),0,0,false,fade);
            g.pose().pushPose(); g.pose().translate(0,0,450);
            var font = Minecraft.getInstance().font;
            Component heading=Component.translatable(first ? "mastery.award.first" : "mastery.award.upgrade");
            Component name=active.milestone() == null ? active.displayName().append(" · ").append(MasteryScreen.roman(active.tier())) : active.displayName();
            g.drawCenteredString(font,heading,cx,cy+47,(int)(fade*255)<<24 | 0xF0E3C5);
            g.drawCenteredString(font,MasteryUi.fit(font,name.getString(),g.guiWidth()-24),cx,cy+60,(int)(fade*255)<<24 | color & 0xFFFFFF);
            g.pose().popPose();
        } finally { g.pose().popPose(); }
    }
    public static void clear() { QUEUE.clear(); active=null; age=0; visuals=new TrophyVisuals(); }
    private TrophyCelebration() {}
}
