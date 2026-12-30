package io.github.kouhe3.effectframework.runtime;

import io.github.kouhe3.effectframework.api.BlockPos;
import io.github.kouhe3.effectframework.api.StateKey;
import module java.base;

/// Pure-JVM state storage, keyed by dimension/position or entity id plus scope. Values are
/// stored as encoded strings so the same representation can be persisted by the bridge. The
/// store is synchronized and bounded by an access-order LRU capacity.
public final class InMemoryStateStore implements StateStore {
    private sealed interface Location permits BlockLocation, EntityLocation {
        String dimension();
    }

    private record BlockLocation(String dimension, BlockPos pos, String scope) implements Location {
    }

    private record EntityLocation(String dimension, String entityId, String scope) implements Location {
    }

    private final int maxLocations;
    private final LinkedHashMap<Location, Map<String, String>> values =
            new LinkedHashMap<>(16, 0.75f, true);

    public InMemoryStateStore() {
        this(DEFAULT_MAX_LOCATIONS);
    }

    public InMemoryStateStore(int maxLocations) {
        if (maxLocations < 1) {
            throw new IllegalArgumentException("maxLocations must be positive: " + maxLocations);
        }
        this.maxLocations = maxLocations;
    }

    @Override
    public synchronized Map<String, String> snapshot(String dimension, BlockPos pos, String scope) {
        Objects.requireNonNull(dimension, "dimension");
        Objects.requireNonNull(pos, "pos");
        Objects.requireNonNull(scope, "scope");
        Map<String, String> stored = values.get(new BlockLocation(dimension, pos, scope));
        return stored == null ? Map.of() : Map.copyOf(stored);
    }

    @Override
    public synchronized void apply(
            String dimension,
            BlockPos pos,
            String scope,
            Map<StateKey<?>, Object> writes
    ) {
        Objects.requireNonNull(dimension, "dimension");
        Objects.requireNonNull(pos, "pos");
        Objects.requireNonNull(scope, "scope");
        applyAt(new BlockLocation(dimension, pos, scope), writes);
    }

    @Override
    public synchronized void clearKey(String dimension, BlockPos pos, String scope, String keyId) {
        Objects.requireNonNull(keyId, "keyId");
        removeKey(new BlockLocation(
                Objects.requireNonNull(dimension, "dimension"),
                Objects.requireNonNull(pos, "pos"),
                Objects.requireNonNull(scope, "scope")), keyId);
    }

    @Override
    public synchronized void clearScope(String dimension, BlockPos pos, String scope) {
        values.remove(new BlockLocation(
                Objects.requireNonNull(dimension, "dimension"),
                Objects.requireNonNull(pos, "pos"),
                Objects.requireNonNull(scope, "scope")));
    }

    @Override
    public synchronized Map<String, String> snapshotEntity(String dimension, String entityId, String scope) {
        Objects.requireNonNull(dimension, "dimension");
        Objects.requireNonNull(entityId, "entityId");
        Objects.requireNonNull(scope, "scope");
        Map<String, String> stored = values.get(new EntityLocation(dimension, entityId, scope));
        return stored == null ? Map.of() : Map.copyOf(stored);
    }

    @Override
    public synchronized void applyEntity(
            String dimension,
            String entityId,
            String scope,
            Map<StateKey<?>, Object> writes
    ) {
        Objects.requireNonNull(dimension, "dimension");
        Objects.requireNonNull(entityId, "entityId");
        Objects.requireNonNull(scope, "scope");
        applyAt(new EntityLocation(dimension, entityId, scope), writes);
    }

    @Override
    public synchronized void clearEntityKey(
            String dimension,
            String entityId,
            String scope,
            String keyId
    ) {
        Objects.requireNonNull(keyId, "keyId");
        removeKey(new EntityLocation(
                Objects.requireNonNull(dimension, "dimension"),
                Objects.requireNonNull(entityId, "entityId"),
                Objects.requireNonNull(scope, "scope")), keyId);
    }

    @Override
    public synchronized void clearEntityScope(String dimension, String entityId, String scope) {
        values.remove(new EntityLocation(
                Objects.requireNonNull(dimension, "dimension"),
                Objects.requireNonNull(entityId, "entityId"),
                Objects.requireNonNull(scope, "scope")));
    }

    @Override
    public synchronized void clearEntity(String dimension, String entityId) {
        Objects.requireNonNull(dimension, "dimension");
        Objects.requireNonNull(entityId, "entityId");
        values.keySet().removeIf(location -> location instanceof EntityLocation entity
                && entity.dimension().equals(dimension) && entity.entityId().equals(entityId));
    }

    @Override
    public synchronized void clearChunk(String dimension, int chunkX, int chunkZ) {
        Objects.requireNonNull(dimension, "dimension");
        values.keySet().removeIf(location -> location instanceof BlockLocation block
                && block.dimension().equals(dimension)
                && Math.floorDiv(block.pos().x(), 16) == chunkX
                && Math.floorDiv(block.pos().z(), 16) == chunkZ);
    }

    @Override
    public synchronized void clearDimension(String dimension) {
        Objects.requireNonNull(dimension, "dimension");
        values.keySet().removeIf(location -> location.dimension().equals(dimension));
    }

    @Override
    public synchronized void clearAll() {
        values.clear();
    }

    @Override
    public synchronized int locationCount() {
        return values.size();
    }

    @Override
    public synchronized void clearPosition(String dimension, BlockPos pos) {
        Objects.requireNonNull(dimension, "dimension");
        Objects.requireNonNull(pos, "pos");
        values.keySet().removeIf(location -> location instanceof BlockLocation block
                && block.dimension().equals(dimension) && block.pos().equals(pos));
    }

    private void applyAt(Location location, Map<StateKey<?>, Object> writes) {
        Objects.requireNonNull(writes, "writes");
        Map<String, String> encoded = StateStore.encodeWrites(writes);
        if (encoded.isEmpty()) {
            return;
        }
        values.computeIfAbsent(location, _ -> new HashMap<>()).putAll(encoded);
        while (values.size() > maxLocations) {
            Iterator<Location> iterator = values.keySet().iterator();
            if (!iterator.hasNext()) {
                break;
            }
            iterator.next();
            iterator.remove();
        }
    }

    private void removeKey(Location location, String keyId) {
        Map<String, String> stored = values.get(location);
        if (stored == null) {
            return;
        }
        stored.remove(keyId);
        if (stored.isEmpty()) {
            values.remove(location);
        }
    }
}
