package org.bmp.fieldguidemastery.server;

import com.google.gson.*;
import com.mojang.logging.LogUtils;
import net.minecraft.core.registries.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.block.Block;
import org.bmp.fieldguidemastery.compat.GuideCatalog;
import java.util.*;

record PackCategories(String scope, String name, Set<ResourceLocation> entries, List<Integer> stages) {
    private static final String DIRECTORY = "mastery/categories";

    static List<PackCategories> load(ResourceManager resources, Map<ResourceLocation, String> candidates, List<Integer> defaults) {
        List<PackCategories> categories = new ArrayList<>();
        resources.listResources(DIRECTORY, id -> id.getPath().endsWith(".json")).forEach((path, resource) -> {
            try (var reader = resource.openAsReader()) {
                var json = JsonParser.parseReader(reader).getAsJsonObject();
                String id = path.getNamespace() + ":" + path.getPath().substring(DIRECTORY.length() + 1, path.getPath().length() - 5);
                String name = json.has("translation") ? json.get("translation").getAsString() : id;
                if (name.length() > 256 || id.length() > 256 || name.isBlank()) throw new IllegalArgumentException("Invalid id or name");
                Set<ResourceLocation> entries = new LinkedHashSet<>();
                for (var element : json.getAsJsonArray("entries")) {
                    String selector = element.getAsString();
                    if (selector.endsWith(":*")) {
                        String mod = selector.substring(0, selector.length() - 2);
                        candidates.forEach((key, owner) -> { if (mod.equals(owner)) entries.add(key); });
                    } else if (selector.startsWith("#entity:") || selector.startsWith("#block:")) {
                        var tag = ResourceLocation.parse(selector.substring(selector.indexOf(':') + 1));
                        for (var def : GuideCatalog.all()) {
                            if (!candidates.containsKey(def.id())) continue;
                            if (selector.startsWith("#entity:") && def.core() instanceof EntityType<?> type
                                    && type.is(TagKey.create(Registries.ENTITY_TYPE, tag))) entries.add(def.id());
                            if (selector.startsWith("#block:") && def.core() instanceof Block block
                                    && BuiltInRegistries.BLOCK.wrapAsHolder(block).is(TagKey.create(Registries.BLOCK, tag))) entries.add(def.id());
                        }
                    } else {
                        var key = ResourceLocation.parse(selector);
                        if (candidates.containsKey(key)) entries.add(key);
                    }
                }
                List<Integer> stages = defaults;
                if (json.has("thresholds")) {
                    stages = new ArrayList<>();
                    for (var value : json.getAsJsonArray("thresholds")) {
                        int n = Integer.parseInt(value.getAsString());
                        if (n < 1 || n > 100) throw new IllegalArgumentException("Invalid threshold");
                        stages.add(n);
                    }
                }
                if (!entries.isEmpty()) categories.add(new PackCategories("category/" + id, name, entries, stages));
            } catch (Exception ex) {
                LogUtils.getLogger().warn("Ignoring invalid mastery category {}: {}", path, ex.getMessage());
            }
        });
        return categories;
    }
}
