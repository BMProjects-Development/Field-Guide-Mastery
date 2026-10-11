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
import org.bmp.fieldguidemastery.network.EntryView;
import org.joml.Vector3f;
import java.util.*;

public final class TrophyVisuals {
    private final Map<String, Entity> entities = new HashMap<>();
    private final Map<ResourceLocation, Integer> eyelids = new HashMap<>();

    private Entity entity(EntryView view, EntityType<?> type) {
        var level = Minecraft.getInstance().level;
        return level == null ? null : entities.computeIfAbsent(view.target(), key -> DummyEntities.create(type, level));
    }
    public void full(GuiGraphics g, EntryView v, int cx, int cy, int size) {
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
        renderHead(g, v, x, y, size, tint, false, 0, 0, false);
    }
    /** Medal-local coordinates: the caller supplies depth and rotation. */
    public void sculpture(GuiGraphics g, EntryView v, float swingX, float swingY, int tint, boolean animateEyes) {
        renderHead(g, v, -9, -11, 18, tint, true, swingX, swingY, animateEyes);
    }
    @SuppressWarnings({"rawtypes", "unchecked"})
    private void renderHead(GuiGraphics g, EntryView v, int x, int y, int size, int tint,
                            boolean sculpture, float swingX, float swingY, boolean animateEyes) {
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
            g.pose().translate(x + size / 2f, y + size / 2f, sculpture ? 8 : 150);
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
            if (animateEyes && blinking(v) && parts.size() == 1) {
                blink(g, parts.getFirst(), livingRenderer.getTextureLocation(living), tint);
            }
        } finally {
            g.pose().popPose();
            if (!sculpture) g.disableScissor();
            Lighting.setupFor3DItems();
        }
    }
    /** These vanilla heads share the standard 8x8 face layout; other/resource-pack layouts stay untouched. */
    private boolean blinking(EntryView v) {
        String target = v.target();
        boolean supported = target.equals("entity:minecraft/zombie") || target.equals("entity:minecraft/husk")
                || target.equals("entity:minecraft/drowned") || target.equals("entity:minecraft/creeper");
        var mc = Minecraft.getInstance();
        return supported && mc.level != null && (mc.level.getGameTime() + Math.floorMod(target.hashCode(), 87)) % 87 < 3;
    }
    private void blink(GuiGraphics g, ModelPart part, ResourceLocation texture, int tint) {
        int lid = eyelids.computeIfAbsent(texture, id -> {
            try {
                var resource = Minecraft.getInstance().getResourceManager().getResource(id).orElseThrow();
                // Do not paint guessed eyelids onto a replacement texture from a resource pack.
                if (!resource.sourcePackId().equals("vanilla")) return 0;
                try (var stream = resource.open(); var pixels = com.mojang.blaze3d.platform.NativeImage.read(stream)) {
                    if (pixels.getWidth() != 64) return 0;
                    int abgr = pixels.getPixelRGBA(10, id.getPath().endsWith("/creeper.png") ? 9 : 11);
                    return 0xFF000000 | (abgr & 255) << 16 | abgr & 0xFF00 | (abgr >> 16 & 255);
                }
            } catch (java.io.IOException | java.util.NoSuchElementException ignored) { return 0; }
        });
        if (lid == 0) return;
        g.pose().pushPose();
        try {
            part.translateAndRotate(g.pose());
            var out = g.bufferSource().getBuffer(net.minecraft.client.renderer.RenderType.debugQuads());
            boolean creeper = texture.getPath().endsWith("/creeper.png");
            float top = (creeper ? -6 : -4) / 16f, bottom = (creeper ? -4 : -3) / 16f;
            for (int side : new int[]{-1, 1}) {
                float left = (side < 0 ? -3 : 1) / 16f, right = left + 2 / 16f;
                int color = tint & 0xFF000000 | lid & 0xFFFFFF;
                out.addVertex(g.pose().last().pose(),left,top,-4.015f/16).setColor(color);
                out.addVertex(g.pose().last().pose(),right,top,-4.015f/16).setColor(color);
                out.addVertex(g.pose().last().pose(),right,bottom,-4.015f/16).setColor(color);
                out.addVertex(g.pose().last().pose(),left,bottom,-4.015f/16).setColor(color);
            }
            g.flush();
        } finally { g.pose().popPose(); }
    }
    private void fallback(GuiGraphics g, EntryView v, int x, int y, int size, int tint) {
        g.setColor(1, 1, 1, (tint >>> 24) / 255f);
        try { full(g, v, x + size / 2, y + size / 2, size); }
        finally { g.setColor(1, 1, 1, 1); }
    }
}

