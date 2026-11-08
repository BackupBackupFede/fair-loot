package net.emeraude.fairloot.core;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Who holds which loot: container key -> player -> their inventory and when it was rolled.
 *
 * <p>The inventory type is left open ({@code T}) so this stays free of Minecraft and can be tested
 * on its own. A container key is any stable string ({@code "minecraft:overworld|12,64,-30"}).
 */
public final class Ledger<T> {

    public record Entry<T>(T items, long rolledAt) {}

    private final Map<String, Map<UUID, Entry<T>>> containers = new LinkedHashMap<>();
    private boolean dirty;

    /** This player's loot in this container, or null when it must be rolled (never, or expired). */
    public Entry<T> current(String key, UUID player, long now, long refreshTicks) {
        Entry<T> entry = containers.getOrDefault(key, Map.of()).get(player);
        if (entry == null) return null;
        if (refreshTicks > 0 && now - entry.rolledAt() >= refreshTicks) return null;
        return entry;
    }

    public Entry<T> put(String key, UUID player, T items, long now) {
        Entry<T> entry = new Entry<>(items, now);
        containers.computeIfAbsent(key, k -> new LinkedHashMap<>()).put(player, entry);
        dirty = true;
        return entry;
    }

    /** Restores an entry read from disk, as it was. */
    public void restore(String key, UUID player, T items, long rolledAt) {
        containers.computeIfAbsent(key, k -> new LinkedHashMap<>()).put(player, new Entry<>(items, rolledAt));
    }

    /** Players who have rolled this container, in order. */
    public Map<UUID, Entry<T>> holders(String key) {
        return Collections.unmodifiableMap(containers.getOrDefault(key, Map.of()));
    }

    /** Forgets the whole container: every player rolls it again. */
    public Map<UUID, Entry<T>> forget(String key) {
        Map<UUID, Entry<T>> removed = containers.remove(key);
        if (removed != null) dirty = true;
        return removed == null ? Map.of() : removed;
    }

    public boolean has(String key) {
        return containers.containsKey(key);
    }

    public Map<String, Map<UUID, Entry<T>>> all() {
        return Collections.unmodifiableMap(containers);
    }

    /** Something changed since the last save. Inventories edited in place are flagged by the caller. */
    public boolean dirty() {
        return dirty;
    }

    public void markDirty() {
        dirty = true;
    }

    public void markSaved() {
        dirty = false;
    }

    public static String key(String dimension, int x, int y, int z) {
        return dimension + "|" + x + "," + y + "," + z;
    }
}
