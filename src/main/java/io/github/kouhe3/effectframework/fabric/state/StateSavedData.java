package io.github.kouhe3.effectframework.fabric.state;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.kouhe3.effectframework.EffectFrameworkMod;
import io.github.kouhe3.effectframework.api.BlockPos;
import io.github.kouhe3.effectframework.api.StateKey;
import io.github.kouhe3.effectframework.runtime.StateStore;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import net.minecraft.resources.Identifier;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/// World-saved state storage. Keys and values are plain strings produced by the pure-JVM
/// StateStore encoding. The file carries its own schema version; future versions are discarded
/// safely instead of crashing, and old versions are migrated in place.
public final class StateSavedData extends SavedData {
    public static final int CURRENT_DATA_VERSION = 2;
    private static final Logger LOGGER = LoggerFactory.getLogger("kouhe3_effect_framework");

    private sealed interface Location permits BlockLocation, EntityLocation {
        String dimension();
    }

    private record BlockLocation(String dimension, BlockPos pos, String scope) implements Location {
    }

    private record EntityLocation(String dimension, String entityId, String scope) implements Location {
    }

    private record Entry(
            String dimension,
            int x,
            int y,
            int z,
            String scope,
            Map<String, String> states
    ) {
        private Entry {
            Objects.requireNonNull(dimension, "dimension");
            Objects.requireNonNull(scope, "scope");
            states = Map.copyOf(Objects.requireNonNull(states, "states"));
        }
    }

    private record EntityEntry(
            String dimension,
            String entityId,
            String scope,
            Map<String, String> states
    ) {
        private EntityEntry {
            Objects.requireNonNull(dimension, "dimension");
            Objects.requireNonNull(entityId, "entityId");
            Objects.requireNonNull(scope, "scope");
            states = Map.copyOf(Objects.requireNonNull(states, "states"));
        }
    }

    private static final Codec<Entry> ENTRY_CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.STRING.fieldOf("dimension").forGetter(Entry::dimension),
            Codec.INT.fieldOf("x").forGetter(Entry::x),
            Codec.INT.fieldOf("y").forGetter(Entry::y),
            Codec.INT.fieldOf("z").forGetter(Entry::z),
            Codec.STRING.fieldOf("scope").forGetter(Entry::scope),
            Codec.unboundedMap(Codec.STRING, Codec.STRING).fieldOf("states").forGetter(Entry::states)
    ).apply(instance, Entry::new));

    private static final Codec<EntityEntry> ENTITY_ENTRY_CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.STRING.fieldOf("dimension").forGetter(EntityEntry::dimension),
            Codec.STRING.fieldOf("entityId").forGetter(EntityEntry::entityId),
            Codec.STRING.fieldOf("scope").forGetter(EntityEntry::scope),
            Codec.unboundedMap(Codec.STRING, Codec.STRING).fieldOf("states").forGetter(EntityEntry::states)
    ).apply(instance, EntityEntry::new));

    public static final Codec<StateSavedData> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.INT.optionalFieldOf("version", 1).forGetter(StateSavedData::dataVersion),
            ENTRY_CODEC.listOf().optionalFieldOf("entries", List.of()).forGetter(StateSavedData::entries),
            ENTITY_ENTRY_CODEC.listOf().optionalFieldOf("entities", List.of()).forGetter(StateSavedData::entityEntries)
    ).apply(instance, StateSavedData::new));

    public static final SavedDataType<StateSavedData> TYPE = new SavedDataType<>(
            Identifier.fromNamespaceAndPath(EffectFrameworkMod.MOD_ID, "block_state"),
            StateSavedData::new,
            CODEC,
            DataFixTypes.SAVED_DATA_MAP_DATA
    );

    private final int maxLocations;
    private final int loadedVersion;
    private final boolean recoveredFutureVersion;
    private final LinkedHashMap<Location, Map<String, String>> values =
            new LinkedHashMap<>(16, 0.75f, true);

    public StateSavedData() {
        this(StateStore.DEFAULT_MAX_LOCATIONS);
    }

    public StateSavedData(int maxLocations) {
        this(StateSavedData.CURRENT_DATA_VERSION, List.of(), List.of(), maxLocations);
    }

    private StateSavedData(int version, List<Entry> entries, List<EntityEntry> entities) {
        this(version, entries, entities, StateStore.DEFAULT_MAX_LOCATIONS);
    }

    private StateSavedData(
            int version,
            List<Entry> entries,
            List<EntityEntry> entities,
            int maxLocations
    ) {
        if (maxLocations < 1) {
            throw new IllegalArgumentException("maxLocations must be positive: " + maxLocations);
        }
        this.maxLocations = maxLocations;
        this.loadedVersion = version;
        this.recoveredFutureVersion = version > CURRENT_DATA_VERSION;
        if (recoveredFutureVersion) {
            LOGGER.warn("discarding state data with unsupported future version {} (current {})",
                    version, CURRENT_DATA_VERSION);
            return;
        }
        for (Entry entry : entries) {
            if (entry.states().isEmpty()) {
                continue;
            }
            Location location = new BlockLocation(
                    entry.dimension(),
                    new BlockPos(entry.x(), entry.y(), entry.z()),
                    entry.scope()
            );
            values.computeIfAbsent(location, _ -> new LinkedHashMap<>()).putAll(entry.states());
        }
        for (EntityEntry entry : entities) {
            if (entry.states().isEmpty()) {
                continue;
            }
            Location location = new EntityLocation(entry.dimension(), entry.entityId(), entry.scope());
            values.computeIfAbsent(location, _ -> new LinkedHashMap<>()).putAll(entry.states());
        }
        while (values.size() > maxLocations) {
            Iterator<Location> iterator = values.keySet().iterator();
            if (!iterator.hasNext()) {
                break;
            }
            iterator.next();
            iterator.remove();
        }
    }

    public synchronized int loadedVersion() {
        return loadedVersion;
    }

    public synchronized int dataVersion() {
        return CURRENT_DATA_VERSION;
    }

    public synchronized boolean recoveredFutureVersion() {
        return recoveredFutureVersion;
    }

    public synchronized int locationCount() {
        return values.size();
    }

    private synchronized List<Entry> entries() {
        List<Entry> result = new ArrayList<>();
        for (Map.Entry<Location, Map<String, String>> entry : values.entrySet()) {
            if (entry.getValue().isEmpty() || !(entry.getKey() instanceof BlockLocation location)) {
                continue;
            }
            result.add(new Entry(
                    location.dimension(),
                    location.pos().x(),
                    location.pos().y(),
                    location.pos().z(),
                    location.scope(),
                    Map.copyOf(entry.getValue())
            ));
        }
        return List.copyOf(result);
    }

    private synchronized List<EntityEntry> entityEntries() {
        List<EntityEntry> result = new ArrayList<>();
        for (Map.Entry<Location, Map<String, String>> entry : values.entrySet()) {
            if (entry.getValue().isEmpty() || !(entry.getKey() instanceof EntityLocation location)) {
                continue;
            }
            result.add(new EntityEntry(
                    location.dimension(),
                    location.entityId(),
                    location.scope(),
                    Map.copyOf(entry.getValue())
            ));
        }
        return List.copyOf(result);
    }

    public synchronized Map<String, String> snapshot(String dimension, BlockPos pos, String scope) {
        Map<String, String> states = values.get(new BlockLocation(
                Objects.requireNonNull(dimension, "dimension"),
                Objects.requireNonNull(pos, "pos"),
                Objects.requireNonNull(scope, "scope")
        ));
        return states == null ? Map.of() : Map.copyOf(states);
    }

    public synchronized void apply(
            String dimension,
            BlockPos pos,
            String scope,
            Map<StateKey<?>, Object> writes
    ) {
        applyAt(new BlockLocation(
                Objects.requireNonNull(dimension, "dimension"),
                Objects.requireNonNull(pos, "pos"),
                Objects.requireNonNull(scope, "scope")
        ), writes);
    }

    public synchronized Map<String, String> snapshotEntity(String dimension, String entityId, String scope) {
        Map<String, String> states = values.get(new EntityLocation(
                Objects.requireNonNull(dimension, "dimension"),
                Objects.requireNonNull(entityId, "entityId"),
                Objects.requireNonNull(scope, "scope")
        ));
        return states == null ? Map.of() : Map.copyOf(states);
    }

    public synchronized void applyEntity(
            String dimension,
            String entityId,
            String scope,
            Map<StateKey<?>, Object> writes
    ) {
        applyAt(new EntityLocation(
                Objects.requireNonNull(dimension, "dimension"),
                Objects.requireNonNull(entityId, "entityId"),
                Objects.requireNonNull(scope, "scope")
        ), writes);
    }

    public synchronized void clearKey(String dimension, BlockPos pos, String scope, String keyId) {
        Objects.requireNonNull(keyId, "keyId");
        removeKey(new BlockLocation(
                Objects.requireNonNull(dimension, "dimension"),
                Objects.requireNonNull(pos, "pos"),
                Objects.requireNonNull(scope, "scope")
        ), keyId);
    }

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
                Objects.requireNonNull(scope, "scope")
        ), keyId);
    }

    public synchronized void clearScope(String dimension, BlockPos pos, String scope) {
        Location location = new BlockLocation(
                Objects.requireNonNull(dimension, "dimension"),
                Objects.requireNonNull(pos, "pos"),
                Objects.requireNonNull(scope, "scope")
        );
        if (values.remove(location) != null) {
            setDirty();
        }
    }

    public synchronized void clearEntityScope(String dimension, String entityId, String scope) {
        Location location = new EntityLocation(
                Objects.requireNonNull(dimension, "dimension"),
                Objects.requireNonNull(entityId, "entityId"),
                Objects.requireNonNull(scope, "scope")
        );
        if (values.remove(location) != null) {
            setDirty();
        }
    }

    public synchronized void clearEntity(String dimension, String entityId) {
        Objects.requireNonNull(dimension, "dimension");
        Objects.requireNonNull(entityId, "entityId");
        if (values.keySet().removeIf(location -> location instanceof EntityLocation entity
                && entity.dimension().equals(dimension) && entity.entityId().equals(entityId))) {
            setDirty();
        }
    }

    public synchronized void clearChunk(String dimension, int chunkX, int chunkZ) {
        Objects.requireNonNull(dimension, "dimension");
        if (values.keySet().removeIf(location -> location instanceof BlockLocation block
                && block.dimension().equals(dimension)
                && Math.floorDiv(block.pos().x(), 16) == chunkX
                && Math.floorDiv(block.pos().z(), 16) == chunkZ)) {
            setDirty();
        }
    }

    public synchronized void clearDimension(String dimension) {
        Objects.requireNonNull(dimension, "dimension");
        if (values.keySet().removeIf(location -> location.dimension().equals(dimension))) {
            setDirty();
        }
    }

    public synchronized void clearAll() {
        if (!values.isEmpty()) {
            values.clear();
            setDirty();
        }
    }

    public synchronized void clearPosition(String dimension, BlockPos pos) {
        Objects.requireNonNull(dimension, "dimension");
        Objects.requireNonNull(pos, "pos");
        if (values.keySet().removeIf(location -> location instanceof BlockLocation block
                && block.dimension().equals(dimension) && block.pos().equals(pos))) {
            setDirty();
        }
    }

    private void applyAt(Location location, Map<StateKey<?>, Object> writes) {
        Map<String, String> encoded = StateStore.encodeWrites(writes);
        if (encoded.isEmpty()) {
            return;
        }
        values.computeIfAbsent(location, _ -> new LinkedHashMap<>()).putAll(encoded);
        evictIfNeeded();
        setDirty();
    }

    private void removeKey(Location location, String keyId) {
        Map<String, String> stored = values.get(location);
        if (stored == null) {
            return;
        }
        if (stored.remove(keyId) != null) {
            if (stored.isEmpty()) {
                values.remove(location);
            }
            evictIfNeeded();
            setDirty();
        }
    }

    private void evictIfNeeded() {
        while (values.size() > maxLocations) {
            Iterator<Location> iterator = values.keySet().iterator();
            if (!iterator.hasNext()) {
                break;
            }
            iterator.next();
            iterator.remove();
        }
    }
}
