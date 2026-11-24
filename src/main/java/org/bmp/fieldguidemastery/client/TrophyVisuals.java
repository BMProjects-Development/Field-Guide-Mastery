package org.bmp.fieldguidemastery.client;

import com.evandev.fieldguide.Constants;
import com.evandev.fieldguide.api.GuideEntry;
import com.evandev.fieldguide.api.EntryVariantData;
import com.evandev.fieldguide.client.ClientFieldGuideManager;
import com.evandev.fieldguide.client.gui.util.EntryRenderHelper;
import com.evandev.fieldguide.entry.EntryResolver;
import com.evandev.fieldguide.util.DummyEntities;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.item.Item;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import com.evandev.fieldguide.client.FieldGuideClient;
import org.bmp.fieldguidemastery.network.EntryView;
import java.util.*;

public final class TrophyVisuals {
    private final Map<String, Entity> entities = new LinkedHashMap<>(32, .75f, true) {
        @Override protected boolean removeEldestEntry(Map.Entry<String, Entity> e) { return size() > 32; }
    };
    private final Map<String, Optional<Object>> nativeEntries = new LinkedHashMap<>(32, .75f, true) {
        @Override protected boolean removeEldestEntry(Map.Entry<String, Optional<Object>> e) { return size() > 64; }
    };
    private final Set<String> unavailable = new HashSet<>();
    private Level level;
    public void full(GuiGraphics g, EntryView v, int cx, int cy, int size) {
        full(g, v, cx, cy, size, false);
    }
    public void full(GuiGraphics g, EntryView v, int cx, int cy, int size, boolean detail) {
        if (v.milestone() != null) {
            g.blit(Constants.DEFAULT_ICON, cx - size / 2, cy - size / 2, 0, 0, size, size, size, size); return;
        }
        var current = Minecraft.getInstance().level;
        if (current != level) { clear(); level = current; }
        if (unavailable.contains(v.target())) return;
        try {
            Object nativeEntry = nativeEntries.computeIfAbsent(v.id(), id -> ClientFieldGuideManager.getValidEntries().stream()
                    .filter(e -> id.equals(ClientFieldGuideManager.getEntryId(e).toString())).findFirst()).orElse(null);
            if (nativeEntry instanceof GuideEntry ge && ge.hasVisualVariants()) {
                var visual = ge.visualVariants().getFirst();
                String selected = com.evandev.fieldguide.client.progress.ProgressManager.getInstance().getSelectedVariant(ge.id());
                for (var variant : ge.visualVariants()) if (variant.variantId().equals(selected)) { visual = variant; break; }
                Entity dummy = null;
                if (visual.displayType() == EntryVariantData.DisplayType.ENTITY && current != null) {
                    var variant = visual;
                    dummy = entities.computeIfAbsent(v.id() + "/" + visual.variantId(), key -> EntryRenderHelper.createVariantEntity(current, variant.displayId(), variant.nbt()));
                }
                EntryRenderHelper.renderVisualVariant(g, ge, visual, dummy, cx, cy, size, v.discovered(), detail, 1);
                return;
            }
            Object core = EntryResolver.resolveRegistryObject(net.minecraft.resources.ResourceLocation.parse(v.target()));
            if (core instanceof EntityType<?> type && current != null) {
                Entity entity = entities.computeIfAbsent(v.target(), key -> DummyEntities.create(type, current));
                if (entity != null) EntryRenderHelper.renderEntityNormalized(g, entity, cx, cy, size, size, v.discovered(), detail, 1, true);
            } else if (core instanceof Block block) EntryRenderHelper.renderBlock(g, block, cx, cy, size * .5f, v.discovered(), detail, 1);
            else if (core instanceof Item item) EntryRenderHelper.renderItem(g, item, cx, cy, size * .625f, v.discovered(), detail, 1);
        } catch (RuntimeException e) {
            unavailable.add(v.target());
            com.mojang.logging.LogUtils.getLogger().warn("Cannot render Field Guide entry {}", v.id(), e);
        }
    }
    /** Use the same sound priority as the original entry: custom sound, mob cry, block, item. */
    public void interact(EntryView view) {
        if (!view.discovered()) return;
        var mc = Minecraft.getInstance();
        if (view.milestone() != null) { play(SoundEvents.BOOK_PAGE_TURN); return; }
        Object entry = nativeEntries.computeIfAbsent(view.id(), id -> ClientFieldGuideManager.getValidEntries().stream()
                .filter(e -> id.equals(ClientFieldGuideManager.getEntryId(e).toString())).findFirst()).orElse(null);
        var visual = entry == null ? null : ClientFieldGuideManager.getInstance().getEntryVisual(entry);
        if (visual != null && visual.customSound != null) { play(SoundEvent.createVariableRangeEvent(visual.customSound)); return; }
        Object core = entry == null ? EntryResolver.resolveRegistryObject(net.minecraft.resources.ResourceLocation.parse(view.target()))
                : EntryResolver.resolveCoreEntry(entry);
        if (core instanceof EntityType<?> type && mc.level != null) {
            Entity entity = entities.computeIfAbsent(view.target(), key -> DummyEntities.create(type, mc.level));
            if (entity != null) FieldGuideClient.playMobCry(entity);
        } else if (core instanceof Block block && mc.player != null && mc.level != null) {
            play(block.defaultBlockState().getSoundType(mc.level, mc.player.blockPosition(), mc.player).getBreakSound());
        }
        else if (core instanceof Item) play(SoundEvents.ITEM_PICKUP);
    }
    private static void play(SoundEvent sound) {
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(sound, 1, 1));
    }
    public void clear() { entities.clear(); nativeEntries.clear(); unavailable.clear(); level = null; }
}
