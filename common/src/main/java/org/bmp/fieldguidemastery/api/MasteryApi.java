package org.bmp.fieldguidemastery.api;

import com.mojang.logging.LogUtils;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import java.util.*;
import java.util.function.Function;

/** Server-thread API. Register global sources during initialization. Close registrations on script unload. */
public final class MasteryApi {
    public interface Listener {
        default void changed(ServerPlayer player, String scope, Progress previous, Progress current) {}
        default void milestone(ServerPlayer player, String scope, int percent) {}
    }
    private static final Map<UUID, Map<String, Progress>> snapshots = new HashMap<>();
    private static final Map<String, Function<ServerPlayer, Progress>> sources = new LinkedHashMap<>();
    private static final List<Listener> listeners = new ArrayList<>();
    public static Progress overall(ServerPlayer player) { return get(player, "overall"); }
    public static Progress category(ServerPlayer player, String id) { return get(player, "category/" + id); }
    public static Progress mod(ServerPlayer player, String id) { return get(player, "mod/" + id); }
    public static Progress get(ServerPlayer player, String scope) {
        return snapshots.getOrDefault(player.getUUID(), Map.of()).getOrDefault(scope, Progress.EMPTY);
    }
    public static AutoCloseable registerSource(ResourceLocation id, Function<ServerPlayer, Progress> source) {
        String key = "source/" + id;
        if (sources.putIfAbsent(key, Objects.requireNonNull(source)) != null) throw new IllegalArgumentException(key);
        return () -> sources.remove(key, source);
    }
    public static AutoCloseable listen(Listener listener) {
        listeners.add(Objects.requireNonNull(listener));
        return () -> listeners.remove(listener);
    }

    /** Internal bridge for the server lifecycle. */
    public static final class Runtime {
        public static void clear() { snapshots.clear(); }
        public static void forget(UUID id) { snapshots.remove(id); }
        public static boolean hasSources() { return !sources.isEmpty(); }
        public static void collect(ServerPlayer player, Map<String, Progress> values) {
            Map.copyOf(sources).forEach((key, source) -> {
                try { values.put(key, Objects.requireNonNull(source.apply(player))); }
                catch (RuntimeException ex) { LogUtils.getLogger().warn("Invalid mastery source {}", key, ex); }
            });
        }
        public static Map<String, Progress> replace(ServerPlayer player, Map<String, Progress> values) {
            return snapshots.put(player.getUUID(), Map.copyOf(values));
        }
        public static void fire(java.util.function.Consumer<Listener> event) {
            for (var listener : List.copyOf(listeners)) {
                try { event.accept(listener); }
                catch (RuntimeException ex) { LogUtils.getLogger().error("Mastery listener failed", ex); }
            }
        }
        private Runtime() {}
    }
    private MasteryApi() {}
}
