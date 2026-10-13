package org.bmp.fieldguidemastery.client;

import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.renderer.entity.layers.*;
import net.minecraft.client.resources.PlayerSkin;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import org.joml.Quaternionf;
import java.util.*;

/** Own renderer/model instances: menu animation never changes the world's player model. */
public final class CharacterPreviewRenderer extends PlayerRenderer {
    private static final Map<PlayerSkin.Model,CharacterPreviewRenderer> RENDERERS=new EnumMap<>(PlayerSkin.Model.class);
    private final ArticulatedPlayerModel rig;
    private CharacterPreviewRenderer(EntityRendererProvider.Context context,boolean slim) {
        super(context,slim);rig=new ArticulatedPlayerModel(slim);model=rig;layers.clear();
        addLayer(new HumanoidArmorLayer<>(this,new ArticulatedPlayerModel.ArticulatedArmorModel(.5f),
                new ArticulatedPlayerModel.ArticulatedArmorModel(1),context.getModelManager()));
        addLayer(new CustomHeadLayer<>(this,context.getModelSet(),context.getItemInHandRenderer()));
        addLayer(new CapeLayer(this));addLayer(new ElytraLayer<>(this,context.getModelSet()));
        addLayer(new PlayerMedalLayer(this));
    }
    public static void register(EntityRenderersEvent.AddLayers event) {
        RENDERERS.clear();for(PlayerSkin.Model skin:PlayerSkin.Model.values()) RENDERERS.put(skin,new CharacterPreviewRenderer(event.getContext(),skin==PlayerSkin.Model.SLIM));
    }
    public static void draw(GuiGraphics g,AbstractClientPlayer player,float cx,float floor,float scale,Quaternionf rotation,CharacterAnimation.Frame frame) {
        var renderer=RENDERERS.get(player.getSkin().model()); if(renderer==null) return;
        renderer.rig.frame(frame);g.pose().pushPose();
        try {
            float normalized=scale/player.getScale();
            g.pose().translate(cx,floor,50);g.pose().scale(normalized,normalized,-normalized);g.pose().mulPose(rotation);
            Lighting.setupForEntityInInventory();
            RenderSystem.runAsFancy(()->renderer.render(player,0,1,g.pose(),g.bufferSource(),15728880));g.flush();
        } finally { g.pose().popPose();Lighting.setupFor3DItems(); }
    }
}
