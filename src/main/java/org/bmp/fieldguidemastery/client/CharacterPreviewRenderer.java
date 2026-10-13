package org.bmp.fieldguidemastery.client;

import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.renderer.entity.layers.*;
import net.minecraft.client.resources.PlayerSkin;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import org.joml.Matrix4f;
import java.util.*;

/** Own renderer/model instances: menu animation never changes the world's player model. */
public final class CharacterPreviewRenderer extends PlayerRenderer {
    private static final Map<PlayerSkin.Model,CharacterPreviewRenderer> RENDERERS=new EnumMap<>(PlayerSkin.Model.class);
    private final ArticulatedPlayerModel rig;
    private final PlayerMedalLayer medals;
    private CharacterPreviewRenderer(EntityRendererProvider.Context context,boolean slim) {
        super(context,slim);rig=new ArticulatedPlayerModel(slim);model=rig;layers.clear();
        addLayer(new HumanoidArmorLayer<>(this,new ArticulatedPlayerModel.ArticulatedArmorModel(.5f),
                new ArticulatedPlayerModel.ArticulatedArmorModel(1),context.getModelManager()));
        addLayer(new CustomHeadLayer<>(this,context.getModelSet(),context.getItemInHandRenderer()));
        addLayer(new CapeLayer(this));addLayer(new ElytraLayer<>(this,context.getModelSet()));
        medals=new PlayerMedalLayer(this);addLayer(medals);
    }
    public static void register(EntityRenderersEvent.AddLayers event) {
        RENDERERS.clear();for(PlayerSkin.Model skin:PlayerSkin.Model.values()) RENDERERS.put(skin,new CharacterPreviewRenderer(event.getContext(),skin==PlayerSkin.Model.SLIM));
    }
    public static void draw(GuiGraphics g,AbstractClientPlayer player,Matrix4f transform,CharacterAnimation.Frame frame) {
        var renderer=RENDERERS.get(player.getSkin().model()); if(renderer==null) return;
        draw(g,player,renderer,transform,frame,null);
    }
    public static void drawRack(GuiGraphics g,AbstractClientPlayer player,float cx,float cy,float scale,
                                CharacterAnimation.Frame frame,MedalRackInteraction interaction) {
        var renderer=RENDERERS.get(player.getSkin().model());if(renderer==null)return;
        renderer.rig.frame(frame);renderer.rig.applyFrame();
        var chest=new PoseStack();chest.scale(-.9375f,-.9375f,.9375f);chest.translate(0,-1.501f,0);
        renderer.rig.body.translateAndRotate(chest);
        // Track the garment itself. Compress only camera depth so extreme magnification stays inside the GUI projection.
        long count=BuildClient.state()==null?0:BuildClient.state().equipped().stream().map(BuildClient::entry).filter(Objects::nonNull).filter(v->v.tier()>0).count();
        float focusX=.0565f+(Math.min(3,count)-1)*.034f,focusY=.135f+(count>3?.039f:0);
        var transform=new Matrix4f().translation(cx,cy,500).scale(scale,scale,-120)
                .translate(-focusX,-focusY,0).mul(new Matrix4f(chest.last().pose()).invert());
        draw(g,player,renderer,transform,frame,interaction);
    }
    private static void draw(GuiGraphics g,AbstractClientPlayer player,CharacterPreviewRenderer renderer,
                             Matrix4f transform,CharacterAnimation.Frame frame,MedalRackInteraction interaction) {
        if(interaction!=null)interaction.beginFrame(g.pose().last().pose());
        renderer.medals.interaction(interaction);
        renderer.rig.frame(frame);g.pose().pushPose();
        try {
            g.pose().mulPose(transform);
            float inverse=1/player.getScale();g.pose().scale(inverse,inverse,inverse);
            Lighting.setupForEntityInInventory();
            RenderSystem.runAsFancy(()->renderer.render(player,0,1,g.pose(),g.bufferSource(),15728880));g.flush();
        } finally { if(interaction!=null)interaction.endFrame();renderer.medals.interaction(null);g.pose().popPose();Lighting.setupFor3DItems(); }
    }
}
