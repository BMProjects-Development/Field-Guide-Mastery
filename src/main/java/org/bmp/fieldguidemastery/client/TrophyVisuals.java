package org.bmp.fieldguidemastery.client;

import com.evandev.fieldguide.client.gui.util.EntryRenderHelper;
import com.evandev.fieldguide.entry.EntryResolver;
import com.evandev.fieldguide.util.DummyEntities;
import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.model.*;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.block.Block;
import org.bmp.fieldguidemastery.mixin.client.AgeableModelAccessor;
import org.bmp.fieldguidemastery.mixin.client.RabbitModelAccessor;
import org.bmp.fieldguidemastery.mixin.client.MobSoundAccessor;
import org.bmp.fieldguidemastery.mixin.client.LivingSoundAccessor;
import org.bmp.fieldguidemastery.network.EntryView;
import org.joml.Vector3f;
import java.util.*;

public final class TrophyVisuals {
    private final Map<String, Entity> entities = new HashMap<>();

    private Entity entity(EntryView view, EntityType<?> type) {
        var level = Minecraft.getInstance().level;
        return level == null ? null : entities.computeIfAbsent(view.target(), key -> DummyEntities.create(type, level));
    }
    /** Resolve the actual mob voice (including overrides) without spawning or hurting anything. */
    public net.minecraft.sounds.SoundEvent sound(EntryView view) {
        if (view.milestone() != null) return net.minecraft.sounds.SoundEvents.AMETHYST_BLOCK_CHIME;
        Object core = EntryResolver.resolveRegistryObject(ResourceLocation.parse(view.target()));
        if (core instanceof Block block) return block.defaultBlockState().getSoundType().getHitSound();
        if (!(core instanceof EntityType<?> type) || !(entity(view,type) instanceof LivingEntity living))
            return net.minecraft.sounds.SoundEvents.AMETHYST_BLOCK_CHIME;
        if (living instanceof MobSoundAccessor mob) {
            var ambient = mob.mastery$ambientSound(); if (ambient != null) return ambient;
        }
        if (type == EntityType.CREEPER) return net.minecraft.sounds.SoundEvents.CREEPER_PRIMED;
        if (type == EntityType.BEE) return net.minecraft.sounds.SoundEvents.BEE_POLLINATE;
        var hurt = ((LivingSoundAccessor)living).mastery$hurtSound(living.damageSources().generic());
        return hurt == null ? net.minecraft.sounds.SoundEvents.AMETHYST_BLOCK_CHIME : hurt;
    }
    public void full(GuiGraphics g, EntryView v, int cx, int cy, int size) {
        if (v.milestone() != null) {
            TrophyEmblem.drawLocked(g, this, v, cx - 15, cy - 15, false); return;
        }
        Object core = EntryResolver.resolveRegistryObject(ResourceLocation.parse(v.target()));
        if (core instanceof EntityType<?> type) {
            Entity entity = entity(v, type);
            // Field Guide's cached image is square: unequal dimensions distort the model.
            if (entity != null) EntryRenderHelper.renderEntityNormalized(g, entity, cx, cy, size, size, true, true, 1, false);
        } else if (core instanceof Block block) EntryRenderHelper.renderBlock(g, block, cx, cy, size * 0.5f, true, false, 1);
    }
    @SuppressWarnings({"rawtypes", "unchecked"})
    public void head(GuiGraphics g, EntryView v, int x, int y, int size) {
        head(g, v, x, y, size, 0xFFFFFFFF);
    }
    @SuppressWarnings({"rawtypes", "unchecked"})
    public void head(GuiGraphics g, EntryView v, int x, int y, int size, int tint) {
        renderHead(g, v, x, y, size, tint, false, 0, 0);
    }
    /** Medal-local coordinates: the caller supplies depth and rotation. */
    public void sculpture(GuiGraphics g, EntryView v, float swingX, float swingY, int tint) {
        renderHead(g, v, -7, -9, 14, tint, true, swingX, swingY);
    }
    @SuppressWarnings({"rawtypes", "unchecked"})
    private void renderHead(GuiGraphics g, EntryView v, int x, int y, int size, int tint,
                            boolean sculpture, float swingX, float swingY) {
        if (v.milestone() != null) {
            if (v.milestone().category().isEmpty() && sculpture) {
                g.pose().pushPose();
                g.pose().translate(0, -2, 6.5f);
                g.pose().mulPose(Axis.XP.rotationDegrees(swingX)); g.pose().mulPose(Axis.YP.rotationDegrees(swingY));
                g.pose().translate(0, 2, -6.5f);
                TrophyMedal.cup(g, tint);
                g.pose().popPose();
            }
            else {
                var icon = v.milestone().category().isEmpty() ? ResourceLocation.parse("fieldguidemastery:textures/gui/icons/trophy.png") : ResourceLocation.tryParse(v.target());
                if (icon == null) icon = ResourceLocation.parse("fieldguidemastery:textures/gui/icons/trophy.png");
                g.pose().pushPose();
                try {
                    if (sculpture) {
                        g.pose().translate(0, -2, 6.5f);
                        g.pose().mulPose(Axis.XP.rotationDegrees(swingX)); g.pose().mulPose(Axis.YP.rotationDegrees(swingY));
                        g.pose().translate(0, 2, -6.5f);
                        g.pose().translate(0, 0, 7.5f);
                    }
                    g.setColor((tint >> 16 & 255) / 255f, (tint >> 8 & 255) / 255f, (tint & 255) / 255f, (tint >>> 24) / 255f);
                    g.blit(icon, x, y, size, size, 0, 0, 16, 16, 16, 16); g.flush();
                } finally { g.pose().popPose(); g.setColor(1, 1, 1, 1); }
            }
            return;
        }
        Object core = EntryResolver.resolveRegistryObject(ResourceLocation.parse(v.target()));
        if (core instanceof Block block && block.asItem() != net.minecraft.world.item.Items.AIR) {
            g.pose().pushPose();
            try {
                if (sculpture) {
                    g.pose().translate(0, -2, 6);
                    g.pose().mulPose(Axis.XP.rotationDegrees(swingX));
                    g.pose().mulPose(Axis.YP.rotationDegrees(swingY));
                    g.pose().scale(16, -16, 16);
                    Minecraft.getInstance().getItemRenderer().renderStatic(new net.minecraft.world.item.ItemStack(block.asItem()),
                            net.minecraft.world.item.ItemDisplayContext.FIXED, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY,
                            g.pose(), g.bufferSource(), Minecraft.getInstance().level, 0);
                    g.flush(); return;
                }
                g.setColor(1, 1, 1, (tint >>> 24) / 255f);
                g.pose().translate(x, y, 0);
                g.pose().scale(size / 16f, size / 16f, 1);
                g.renderItem(new net.minecraft.world.item.ItemStack(block.asItem()), 0, 0);
            } finally { g.pose().popPose(); g.setColor(1, 1, 1, 1); }
            return;
        }
        if (!(core instanceof EntityType<?> type)) { if (!sculpture) fallback(g, v, x, y, size, tint); return; }
        Entity entity = entity(v, type);
        if (!(entity instanceof LivingEntity living)) return;
        var renderer = Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(entity);
        if (!(renderer instanceof LivingEntityRenderer livingRenderer)) { if (!sculpture) fallback(g, v, x, y, size, tint); return; }
        EntityModel model = livingRenderer.getModel();
        model.young = false;
        model.prepareMobModel(living, 0, 0, 0);
        model.setupAnim(living, 0, 0, 0, 0, 0);
        List<ModelPart> parts = new ArrayList<>();
        if (model instanceof RabbitModelAccessor rabbit) parts.addAll(List.of(rabbit.mastery$head(), rabbit.mastery$leftEar(), rabbit.mastery$rightEar(), rabbit.mastery$nose()));
        else if (model instanceof AgeableModelAccessor ageable) ageable.mastery$headParts().forEach(parts::add);
        else if (model instanceof HeadedModel headed) parts.add(headed.getHead());
        else if (model instanceof HierarchicalModel<?> hierarchy) hierarchy.getAnyDescendantWithName("head").ifPresent(parts::add);
        if (sculpture && parts.isEmpty() && model instanceof HierarchicalModel<?> hierarchy) parts.add(hierarchy.root());
        if (parts.isEmpty()) { if (!sculpture) fallback(g, v, x, y, size, tint); return; }

        // Measure the existing head geometry, including ears/noses, then use a uniform scale.
        float[] bounds = {Float.POSITIVE_INFINITY, Float.POSITIVE_INFINITY, Float.POSITIVE_INFINITY,
                Float.NEGATIVE_INFINITY, Float.NEGATIVE_INFINITY, Float.NEGATIVE_INFINITY};
        PoseStack measure = new PoseStack();
        for (ModelPart part : parts) part.visit(measure, (pose, path, index, cube) -> {
            for (int i = 0; i < 8; i++) {
                Vector3f p = new Vector3f((i % 2 == 0 ? cube.minX : cube.maxX) / 16,
                        ((i & 2) == 0 ? cube.minY : cube.maxY) / 16,
                        ((i & 4) == 0 ? cube.minZ : cube.maxZ) / 16);
                pose.pose().transformPosition(p);
                bounds[0] = Math.min(bounds[0], p.x); bounds[3] = Math.max(bounds[3], p.x);
                bounds[1] = Math.min(bounds[1], p.y); bounds[4] = Math.max(bounds[4], p.y);
                bounds[2] = Math.min(bounds[2], p.z); bounds[5] = Math.max(bounds[5], p.z);
            }
        });
        float span = Math.max(bounds[3] - bounds[0], Math.max(bounds[4] - bounds[1], bounds[5] - bounds[2]));
        if (!Float.isFinite(span) || span <= 0) { if (!sculpture) fallback(g, v, x, y, size, tint); return; }
        g.flush();
        // Scissors use screen coordinates; the chat applies its own scale and translation.
        Vector3f topLeft = g.pose().last().pose().transformPosition(new Vector3f(x, y, 0));
        Vector3f bottomRight = g.pose().last().pose().transformPosition(new Vector3f(x + size, y + size, 0));
        if (!sculpture) g.enableScissor((int) Math.floor(topLeft.x), (int) Math.floor(topLeft.y),
                (int) Math.ceil(bottomRight.x), (int) Math.ceil(bottomRight.y));
        g.pose().pushPose();
        try {
            g.pose().translate(x + size / 2f, y + size / 2f, sculpture ? 6.5f : 150);
            float scale = (size - 3) / (span * 1.15f);
            g.pose().scale(scale, scale, -scale);
            g.pose().mulPose(Axis.XP.rotationDegrees((sculpture ? 0 : -8) + swingX));
            g.pose().mulPose(Axis.YP.rotationDegrees((sculpture ? 0 : 15) + swingY));
            g.pose().translate(-(bounds[0] + bounds[3]) / 2, -(bounds[1] + bounds[4]) / 2, -(bounds[2] + bounds[5]) / 2);
            Lighting.setupForEntityInInventory();
            RenderSystem.enableDepthTest();
            var buffer = g.bufferSource().getBuffer(model.renderType(livingRenderer.getTextureLocation(living)));
            for (ModelPart part : parts) part.render(g.pose(), buffer, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, tint);
            g.flush();
        } finally {
            g.pose().popPose();
            if (!sculpture) g.disableScissor();
            Lighting.setupFor3DItems();
        }
    }
    private void fallback(GuiGraphics g, EntryView v, int x, int y, int size, int tint) {
        g.setColor(1, 1, 1, (tint >>> 24) / 255f);
        try { full(g, v, x + size / 2, y + size / 2, size); }
        finally { g.setColor(1, 1, 1, 1); }
    }
}

