package org.bmp.fieldguidemastery.client;

import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.network.chat.Component;
import org.bmp.fieldguidemastery.network.EntryView;
import org.bmp.fieldguidemastery.progress.TrophyTier;
import org.joml.Vector3f;

/** One cast medal for the board, book, chat, inspection and award animation. */
public final class TrophyMedal {
    private static final int SIDES = 12;
    public static void draw(GuiGraphics g, TrophyVisuals visuals, EntryView entry, float cx, float cy, float size,
                            float yaw, float pitch, float swingX, float swingY, boolean locked, float opacity) {
        draw(g, visuals, entry, cx, cy, size, yaw, pitch, swingX, swingY, locked, opacity, localOwnerName());
    }
    public static void draw(GuiGraphics g, TrophyVisuals visuals, EntryView entry, float cx, float cy, float size,
                            float yaw, float pitch, float swingX, float swingY, boolean locked, float opacity, String ownerName) {
        draw(g, visuals, entry, cx, cy, size, yaw, pitch, swingX, swingY, locked, opacity, ownerName, 1);
    }
    public static void draw(GuiGraphics g, TrophyVisuals visuals, EntryView entry, float cx, float cy, float size,
                            float yaw, float pitch, float swingX, float swingY, boolean locked, float opacity, String ownerName, float headScale) {
        draw(g,visuals,entry,cx,cy,size,yaw,pitch,swingX,swingY,locked,opacity,ownerName,headScale,0);
    }
    public static void draw(GuiGraphics g, TrophyVisuals visuals, EntryView entry, float cx, float cy, float size,
                            float yaw, float pitch, float swingX, float swingY, boolean locked, float opacity, String ownerName, float headScale, float roll) {
        draw(g,visuals,entry,cx,cy,size,yaw,pitch,swingX,swingY,locked,opacity,ownerName,headScale,roll,0);
    }
    /** Optional moving highlights belong to inspection; ordinary medals keep their original finish. */
    public static void draw(GuiGraphics g, TrophyVisuals visuals, EntryView entry, float cx, float cy, float size,
                            float yaw, float pitch, float swingX, float swingY, boolean locked, float opacity, String ownerName,
                            float headScale, float roll, float shine) {
        g.flush(); g.pose().pushPose();
        try {
            g.pose().translate(cx, cy, 260);
            float scale = size / 32;
            g.pose().scale(scale, scale, scale);
            g.pose().mulPose(Axis.XP.rotationDegrees(pitch));
            g.pose().mulPose(Axis.YP.rotationDegrees(yaw));
            g.pose().mulPose(Axis.ZP.rotationDegrees(roll));
            var goal = entry.milestone();
            int tier = goal == null ? entry.tier() : goal.tier();
            int decoration = goal == null ? tier : goal.grade();
            int metal = color(locked ? 0x99978E : entry.color(), opacity);
            int gold = locked ? metal : color(goal == null && tier >= 7 ? 0xC9AB61 : entry.color(), opacity);
            float thickness = 1.3f + Math.min(7, Math.max(0, decoration)) * .42f;
            ring(g, 0, 0, 14.7f, 14.7f, 0, -thickness, 0, shade(metal, .63f));
            ring(g, 0, 0, 14.1f, 14.1f, 13.2f, -thickness-.2f, -thickness-.1f, shade(gold, 1.1f));
            ring(g, 0, -1, 14, 13.5f, 11.3f, 0, 2.2f, metal);
            ring(g, 0, -1, 13.7f, 13.2f, 12.9f, 2.2f, 2.7f, shade(metal, 1.3f));
            ring(g, 0, -1, 11.6f, 11.1f, 10.8f, .1f, 1.2f, shade(metal, .72f));
            ring(g, 0, -1, 10.9f, 10.5f, 0, 0, .15f, shade(metal, .38f));
            if (shine > 0) highlight(g, 13.7f, 13.2f, 12.9f, 2.72f, yaw, pitch, shine * opacity);
            if (decoration >= 2) for (int side : new int[]{-1, 1}) for (int i = 0; i < Math.min(5, decoration); i++) {
                g.pose().pushPose();
                g.pose().translate(side * (12.6f - i * .18f), 7 - i * 3.3f, 2.5f);
                g.pose().mulPose(Axis.ZP.rotationDegrees(side * (30 + i * 7)));
                box(g, -1, -2, 1, 2, 0, 1.3f, gold);
                box(g, -.6f, -1.8f, -.1f, 1.5f, 1.3f, 1.5f, shade(gold, 1.3f));
                g.pose().popPose();
            }
            if (decoration >= 3) for (int side : new int[]{-1, 1}) {
                box(g, side * 10 - 1, 8, side * 10 + 1, 13, 1, 3, shade(metal, .85f));
                box(g, side * 10 - .3f, 8, side * 10 + .3f, 12, 3, 3.2f, shade(metal, 1.4f));
            }
            if (decoration >= 4) {
                box(g, -7, -14, 7, -11, 1, 3.2f, gold);
                for (int i = -1; i <= 1; i++) box(g, i * 5 - 1, -15.5f, i * 5 + 1, -12.5f, 1.5f, 3.8f, shade(gold, 1.2f));
            }
            if (decoration >= 6) ring(g, 0, -12, 2.4f, 2.4f, 0, 3, 4.5f, shade(gold, .65f));
            if (decoration >= 7) {
                ring(g, 0, -12, 1.4f, 1.4f, 0, 4.5f, 5.4f, color(locked ? 0xC6C4BB : 0xFFE4B2, opacity));
                for (int side : new int[]{-1, 1}) box(g, side * 12 - .6f, -7, side * 12 + .6f, 6, 2, 3.5f, gold);
            }
            if (goal != null) {
                int enamel = color(locked ? 0x78766E : goal.enamelColor(), opacity);
                for (int side : new int[]{-1, 1}) {
                    box(g, side * 10 - 2, 8, side * 10 + 2, 16, 0, 1.7f, enamel);
                    box(g, side * 10 - .5f, 9, side * 10 + .5f, 15, 1.7f, 1.9f, shade(gold, 1.15f));
                }
            }
            // Collector medals engrave their goal count; species medals retain their rank.
            box(g, -7.6f, 7, 7.6f, 14.4f, 1.5f, 5.5f, shade(gold, .62f));
            box(g, -6.7f, 7.5f, 6.7f, 13.7f, 5.5f, 6, gold);
            box(g, -6, 7.6f, 6, 8.1f, 6, 6.1f, shade(gold, 1.45f));
            g.flush();
            if (goal == null) label(g, tier == 0 ? "·" : Integer.toString(tier), 0, 8.6f, 6.2f, .67f, color(0x25231F, opacity));
            else {
                float textScale = Math.min(.65f, 11f / Math.max(1, Minecraft.getInstance().font.width(Integer.toString(goal.count()))));
                label(g, Integer.toString(goal.count()), 0, 8.6f, 6.2f, textScale, color(0x25231F, opacity));
                label(g, TrophyTier.label(tier), 0, -12, 3.2f, .38f, shade(gold, 1.5f));
            }
            // Engraved reverse, visible when rotated through 180 degrees.
            g.pose().pushPose(); g.pose().mulPose(Axis.YP.rotationDegrees(180));
            if (shine > 0) highlight(g, 14.1f, 14.1f, 13.2f, thickness + .22f, -yaw, pitch, shine * opacity);
            String recipient = locked ? Component.translatable("mastery.medal.unclaimed").getString() : ownerName;
            fittedLabel(g, recipient, -5, thickness + .15f, .5f, shade(gold, 1.45f));
            fittedLabel(g, Component.translatable("mastery.medal.rank", TrophyTier.label(tier)).getString(),
                    3, thickness + .15f, .4f, shade(gold, 1.45f));
            if (goal != null) fittedLabel(g, entry.collectionScope().getString(), -1, thickness + .15f, .35f, shade(gold, 1.45f));
            g.pose().popPose();
            if (locked && goal == null) {
                box(g, -3, -5, 3, 2, 1, 3, shade(metal, 1.3f));
                box(g, -2, -8, 2, -5, 1, 2, metal);
                box(g, -.6f, -3, .6f, 0, 3, 3.1f, shade(metal, .45f));
            } else {
                g.pose().pushPose(); g.pose().translate(0,-2,6.5f);
                g.pose().scale(headScale,headScale,headScale); g.pose().translate(0,2,-6.5f);
                visuals.sculpture(g, entry, swingX, swingY, color(locked ? 0x898780 : 0xFFFFFF, opacity));
                g.pose().popPose();
            }
            g.flush();
        } finally { g.pose().popPose(); }
    }
    public static String localOwnerName() {
        var player = Minecraft.getInstance().player;
        return player == null ? "" : player.getGameProfile().getName();
    }
    /** A small cast cup, using the same geometry and lighting as the surrounding medal. */
    static void cup(GuiGraphics g, int tint) {
        int metal = color((tint & 0xFFFFFF) == 0xFFFFFF ? 0xE2C180 : 0x898780, (tint >>> 24) / 255f);
        box(g, -5, -8, 5, -3, 3, 7, metal);
        box(g, -4, -3, 4, -1, 3, 7, metal);
        box(g, -2, -1, 2, 3, 3, 7, shade(metal, .85f));
        box(g, -5, 3, 5, 5, 3, 7, metal);
        for (int side : new int[]{-1, 1}) {
            box(g, side * 7 - 1, -7, side * 7 + 1, -3, 3, 5, metal);
            box(g, side * 5 - 1, -8, side * 5 + 1, -6, 3, 5, metal);
            box(g, side * 5 - 1, -4, side * 5 + 1, -2, 3, 5, metal);
        }
        box(g, -4, -7.8f, 4, -7.2f, 7, 7.2f, shade(metal, 1.25f));
    }
    private static void fittedLabel(GuiGraphics g, String text, float y, float z, float maxScale, int color) {
        float scale = Math.min(maxScale, 22f / Math.max(1, Minecraft.getInstance().font.width(text)));
        label(g, text, 0, y, z, scale, color);
    }
    private static void highlight(GuiGraphics g, float rx, float ry, float inner, float z, float yaw, float pitch, float strength) {
        float ratio = inner / rx;
        double light = Math.toRadians(yaw * 1.7f + pitch * .7f - 125);
        for (int i = 0; i < SIDES; i++) {
            double a = (i + .5) * Math.PI * 2 / SIDES, b = (i + 1.5) * Math.PI * 2 / SIDES;
            float sparkle = (float)Math.pow(Math.max(0, Math.cos((a+b)/2 - light)), 10);
            if (sparkle < .025f) continue;
            float ax = (float)Math.cos(a)*rx, ay = (float)Math.sin(a)*ry;
            float bx = (float)Math.cos(b)*rx, by = (float)Math.sin(b)*ry;
            quad(g,color(0xFFF1CF,strength*sparkle*.85f),0,0,1,
                    ax,ay-1,z,bx,by-1,z,bx*ratio,by*ratio-1,z,ax*ratio,ay*ratio-1,z);
        }
    }
    private static void label(GuiGraphics g, String text, float x, float y, float z, float scale, int color) {
        g.pose().pushPose(); g.pose().translate(x, y, z); g.pose().scale(scale, scale, scale);
        g.drawString(Minecraft.getInstance().font, text, -Minecraft.getInstance().font.width(text) / 2f, 0, color, false);
        g.flush(); g.pose().popPose();
    }
    private static void ring(GuiGraphics g, float cx, float cy, float rx, float ry, float inner, float back, float front, int color) {
        float ratio = inner / rx;
        for (int i = 0; i < SIDES; i++) {
            double a = (i + .5) * Math.PI * 2 / SIDES, b = (i + 1.5) * Math.PI * 2 / SIDES;
            float ax = (float) Math.cos(a) * rx, ay = (float) Math.sin(a) * ry;
            float bx = (float) Math.cos(b) * rx, by = (float) Math.sin(b) * ry;
            quad(g,color,0,0,1,cx+ax,cy+ay,front,cx+bx,cy+by,front,cx+bx*ratio,cy+by*ratio,front,cx+ax*ratio,cy+ay*ratio,front);
            quad(g,color,0,0,-1,cx+ax,cy+ay,back,cx+ax*ratio,cy+ay*ratio,back,cx+bx*ratio,cy+by*ratio,back,cx+bx,cy+by,back);
            quad(g,color,(ax+bx)/rx/2,(ay+by)/ry/2,0,cx+ax,cy+ay,back,cx+bx,cy+by,back,cx+bx,cy+by,front,cx+ax,cy+ay,front);
            if (inner > 0) quad(g,color,-(ax+bx)/rx/2,-(ay+by)/ry/2,0,
                    cx+ax*ratio,cy+ay*ratio,back,cx+ax*ratio,cy+ay*ratio,front,cx+bx*ratio,cy+by*ratio,front,cx+bx*ratio,cy+by*ratio,back);
        }
    }
    private static void box(GuiGraphics g, float x, float y, float r, float b, float back, float front, int c) {
        quad(g,c,0,0,1,x,y,front,r,y,front,r,b,front,x,b,front);
        quad(g,c,0,0,-1,x,y,back,x,b,back,r,b,back,r,y,back);
        quad(g,c,0,-1,0,x,y,back,r,y,back,r,y,front,x,y,front);
        quad(g,c,0,1,0,x,b,back,x,b,front,r,b,front,r,b,back);
        quad(g,c,-1,0,0,x,y,back,x,y,front,x,b,front,x,b,back);
        quad(g,c,1,0,0,r,y,back,r,b,back,r,b,front,r,y,front);
    }
    private static void quad(GuiGraphics g, int color, float nx, float ny, float nz, float... xyz) {
        Vector3f normal = g.pose().last().normal().transform(new Vector3f(nx, ny, nz)).normalize();
        float light = .68f + .32f * Math.max(0, normal.dot(new Vector3f(-.35f, -.55f, .76f)));
        VertexConsumer v = g.bufferSource().getBuffer(RenderType.debugQuads());
        int lit = shade(color, light);
        for (int i = 0; i < 12; i += 3) v.addVertex(g.pose().last().pose(), xyz[i], xyz[i+1], xyz[i+2]).setColor(lit);
    }
    private static int color(int rgb, float alpha) { return Math.round(255 * Math.clamp(alpha, 0, 1)) << 24 | rgb & 0xFFFFFF; }
    private static int shade(int c, float f) {
        return c & 0xFF000000 | Math.min(255, Math.round((c>>16 & 255)*f))<<16
                | Math.min(255, Math.round((c>>8 & 255)*f))<<8 | Math.min(255, Math.round((c & 255)*f));
    }
    private TrophyMedal() {}
}
