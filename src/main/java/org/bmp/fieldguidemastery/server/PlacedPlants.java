package org.bmp.fieldguidemastery.server;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;
import java.util.*;

/** Persistent player-placement markers prevent place/break loops across server restarts. */
public final class PlacedPlants extends SavedData {
    private final Map<String, Set<Long>> positions = new HashMap<>();
    public static PlacedPlants get(ServerLevel level) {
        return level.getServer().overworld().getDataStorage().computeIfAbsent(
                new SavedData.Factory<>(PlacedPlants::new, PlacedPlants::load), "fieldguidemastery_placements");
    }
    private static PlacedPlants load(CompoundTag tag, HolderLookup.Provider registries) {
        PlacedPlants data = new PlacedPlants();
        CompoundTag worlds = tag.getCompound("worlds");
        for (String key : worlds.getAllKeys()) {
            Set<Long> set = new HashSet<>();
            for (long value : worlds.getLongArray(key)) set.add(value);
            data.positions.put(key, set);
        }
        return data;
    }
    public boolean contains(ServerLevel level, BlockPos pos) {
        return positions.getOrDefault(level.dimension().location().toString(), Set.of()).contains(pos.asLong());
    }
    public void add(ServerLevel level, BlockPos pos) {
        // Only track plants which the catalog manages, not every placed block in the world.
        var id = com.evandev.fieldguide.entry.EntryResolver.getEntryId(level.getBlockState(pos).getBlock());
        if (org.bmp.fieldguidemastery.compat.GuideCatalog.forTarget(id).isEmpty()) return;
        if (positions.computeIfAbsent(level.dimension().location().toString(), k -> new HashSet<>()).add(pos.asLong()))
            setDirty();
    }
    public void remove(ServerLevel level, BlockPos pos) {
        String dimension = level.dimension().location().toString();
        var set = positions.get(dimension);
        if (set != null && set.remove(pos.asLong())) {
            if (set.isEmpty()) positions.remove(dimension);
            setDirty();
        }
    }
    @Override public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        CompoundTag worlds = new CompoundTag();
        positions.forEach((key, values) -> worlds.putLongArray(key, values.stream().mapToLong(Long::longValue).toArray()));
        tag.put("worlds", worlds); return tag;
    }
}
