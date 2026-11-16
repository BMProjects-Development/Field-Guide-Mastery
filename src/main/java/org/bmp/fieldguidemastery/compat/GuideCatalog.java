package org.bmp.fieldguidemastery.compat;

import com.evandev.fieldguide.api.GuideEntry;
import com.evandev.fieldguide.entry.EntryResolver;
import com.evandev.fieldguide.server.ServerFieldGuideManager;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.block.Block;
import java.util.*;

public final class GuideCatalog {
    public record Definition(ResourceLocation id, ResourceLocation target, String nameKey, boolean plant, List<String> categories, boolean boss) {}
    private static final Map<ResourceLocation, Definition> DEFINITIONS = new LinkedHashMap<>();
    private static final Map<ResourceLocation, Set<ResourceLocation>> TARGETS = new HashMap<>();
    private static final Map<ResourceLocation, ResourceLocation> ALIASES = new HashMap<>();
    private static final ResourceLocation BOSSES = ResourceLocation.parse("fieldguide:bosses");
    public static void rebuild() {
        clear();
        var manager = ServerFieldGuideManager.getInstance();
        for (var category : manager.getResolvedEntries().entrySet()) for (Object entry : category.getValue()) {
            ResourceLocation id = EntryResolver.getEntryId(entry);
            if (id == null) continue;
            // Virtual/structure/NBT entries have no unambiguous species-level interaction.
            if (entry instanceof GuideEntry ge && (ge.virtual() || ge.structureData() != null || ge.targetEntityType() != null)) continue;
            Object core = EntryResolver.resolveCoreEntry(entry);
            Definition definition = null;
            boolean boss = manager.isKillToUnlock(id) || category.getKey().equals(BOSSES);
            if (core instanceof EntityType<?> type) {
                definition = new Definition(id, EntryResolver.getEntryId(type), type.getDescriptionId(), false, List.of(category.getKey().toString()), boss);
            } else if (core instanceof Block block) {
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
                if (entry instanceof GuideEntry ge) ALIASES.put(ge.id(), id);
                TARGETS.computeIfAbsent(definition.target(), k -> new LinkedHashSet<>()).add(id);
                if (entry instanceof GuideEntry ge && ge.childEntries() != null) for (var child : ge.childEntries()) {
                    var raw = EntryResolver.getRawId(child);
                    if (raw == null) continue;
                    var target = ResourceLocation.fromNamespaceAndPath(definition.plant() ? "block" : "entity", raw.getNamespace() + "/" + raw.getPath());
                    Object resolved = EntryResolver.resolveRegistryObject(target);
                    if (definition.plant() ? resolved instanceof Block : resolved instanceof EntityType<?>)
                        TARGETS.computeIfAbsent(target, k -> new LinkedHashSet<>()).add(id);
                }
            }
        }
    }
    public static Definition find(ResourceLocation id) {
        if (id == null) return null;
        Definition direct = DEFINITIONS.get(id);
        if (direct != null) return direct;
        ResourceLocation alias = ALIASES.get(id);
        if (alias != null) return DEFINITIONS.get(alias);
        ResourceLocation canonical = ServerFieldGuideManager.getInstance().resolveCanonicalEntryId(id);
        return DEFINITIONS.get(ALIASES.getOrDefault(canonical, canonical));
    }
    public static Collection<Definition> all() { return DEFINITIONS.values(); }
    public static Set<ResourceLocation> forTarget(ResourceLocation target) { return TARGETS.getOrDefault(target, Set.of()); }
    public static void clear() { DEFINITIONS.clear(); TARGETS.clear(); ALIASES.clear(); }
    private GuideCatalog() {}
}
