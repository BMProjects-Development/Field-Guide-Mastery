package org.bmp.fieldguidemastery.compat;

import com.evandev.fieldguide.ModTags;
import com.evandev.fieldguide.api.GuideEntry;
import com.evandev.fieldguide.entry.EntryResolver;
import com.evandev.fieldguide.server.ServerFieldGuideManager;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.BushBlock;
import java.util.*;

public final class GuideCatalog {
    public record Definition(ResourceLocation id, ResourceLocation target, String nameKey, boolean plant, List<String> categories, boolean boss) {}
    private static final Map<ResourceLocation, Definition> DEFINITIONS = new LinkedHashMap<>();
    private static final Map<ResourceLocation, Set<ResourceLocation>> TARGETS = new HashMap<>();
    private static final ResourceLocation BOSSES = ResourceLocation.parse("fieldguide:bosses");
    public static void rebuild() {
        clear();
        var manager = ServerFieldGuideManager.getInstance();
        for (var category : manager.getResolvedEntries().entrySet()) for (Object entry : category.getValue()) {
            ResourceLocation id = manager.resolveCanonicalEntryId(EntryResolver.getEntryId(entry));
            if (id == null || manager.getUnlockData(id).unlockedByDefault()) continue;
            // Composite and virtual entries need their own practice rules in a later version.
            if (entry instanceof GuideEntry ge && (ge.virtual() || ge.structureData() != null
                    || ge.hasVisualVariants() || ge.targetEntityType() != null)) continue;
            Object core = EntryResolver.resolveCoreEntry(entry);
            Definition definition = null;
            boolean boss = manager.isKillToUnlock(id) || category.getKey().equals(BOSSES);
            if (core instanceof EntityType<?> type && (type.getCategory() != MobCategory.MISC || boss)) {
                definition = new Definition(id, EntryResolver.getEntryId(type), type.getDescriptionId(), false, List.of(category.getKey().toString()), boss);
            } else if (core instanceof Block block && (block instanceof BushBlock
                    || block.defaultBlockState().is(ModTags.Blocks.PLANTS))) {
                definition = new Definition(id, EntryResolver.getEntryId(block), block.getDescriptionId(), true, List.of(category.getKey().toString()), false);
            }
            if (definition != null) {
                Definition previous = DEFINITIONS.get(id);
                if (previous != null) {
                    Set<String> categories = new LinkedHashSet<>(previous.categories());
                    categories.addAll(definition.categories());
                    definition = new Definition(id, definition.target(), definition.nameKey(), definition.plant(), List.copyOf(categories), previous.boss() || definition.boss());
                }
                DEFINITIONS.put(id, definition);
                TARGETS.computeIfAbsent(definition.target(), k -> new LinkedHashSet<>()).add(id);
            }
        }
    }
    public static Definition find(ResourceLocation id) {
        return DEFINITIONS.get(ServerFieldGuideManager.getInstance().resolveCanonicalEntryId(id));
    }
    public static Collection<Definition> all() { return DEFINITIONS.values(); }
    public static Set<ResourceLocation> forTarget(ResourceLocation target) { return TARGETS.getOrDefault(target, Set.of()); }
    public static boolean matches(Definition definition, Object target) {
        return definition.target().equals(EntryResolver.getEntryId(target));
    }
    public static void clear() { DEFINITIONS.clear(); TARGETS.clear(); }
    private GuideCatalog() {}
}
