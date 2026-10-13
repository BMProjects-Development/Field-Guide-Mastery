package org.bmp.fieldguidemastery.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import org.joml.Vector3f;

/** Uses the same cast medals as inspection, attached to the actual torso model. */
public final class PlayerMedalLayer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
    private final TrophyVisuals visuals = new TrophyVisuals();
    private static boolean preview;
    private static float guiScale = 1;
    private static final Vector3f[] POINTS = new Vector3f[6];
    public PlayerMedalLayer(PlayerRenderer renderer) { super(renderer); }
    public static void register(EntityRenderersEvent.AddLayers event) {
        for (var skin : event.getSkins()) {
            PlayerRenderer renderer = event.getSkin(skin);
            if (renderer != null) renderer.addLayer(new PlayerMedalLayer(renderer));
        }
    }
    public static void begin(float scale) { preview = true; guiScale = scale; java.util.Arrays.fill(POINTS, null); }
    public static void end() { preview = false; }
    public static int hit(double mx, double my) {
        int best = -1; double distance = 16;
        for (int i = 0; i < POINTS.length; i++) if (POINTS[i] != null) {
            double d = Math.pow(mx - POINTS[i].x, 2) + Math.pow(my - POINTS[i].y, 2);
            if (d < distance) { distance = d; best = i; }
        }
        return best;
    }
    @Override public void render(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer player,
                                 float limbSwing, float limbAmount, float partial, float age, float headYaw, float headPitch) {
        var mc = Minecraft.getInstance();
        if (!preview || player != mc.player || BuildClient.state() == null) return;
        // Entity layers require depth testing, including while the shared GUI medal flushes.
        GuiGraphics g = new GuiGraphics(mc, mc.renderBuffers().bufferSource()) {
            @Override public void flush() { bufferSource().endBatch(); }
        };
        g.pose().mulPose(pose.last().pose());
        getParentModel().body.translateAndRotate(g.pose());
        for (int i = 0; i < 6; i++) {
            var v = BuildClient.entry(BuildClient.state().equipped().get(i)); if (v == null || v.tier() < 1) continue;
            g.pose().pushPose();
            try {
                g.pose().translate(.045 + (i % 3) * .075, .13 + (i / 3) * .095, -.205);
                Vector3f normal = g.pose().last().pose().transformDirection(new Vector3f(0, 0, -1));
                if (normal.z > 0) POINTS[i] = g.pose().last().pose().transformPosition(new Vector3f()).div(guiScale);
                g.pose().scale(-.00185f, .00185f, -.00185f);
                g.pose().translate(0, 0, -260);
                TrophyMedal.draw(g, visuals, v, 0, 0, 32, 0, 0, 0, 0, false, 1, player.getGameProfile().getName());
            } finally { g.pose().popPose(); }
        }
    }
}
