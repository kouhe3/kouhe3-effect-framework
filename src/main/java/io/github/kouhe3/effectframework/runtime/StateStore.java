package io.github.kouhe3.effectframework.runtime;

import io.github.kouhe3.effectframework.api.BlockPos;
import io.github.kouhe3.effectframework.api.StateKey;
import module java.base;

/// Encoded, scope-isolated state storage contract. The pure-JVM implementation is used by core
/// tests; the Fabric bridge backs it with Minecraft SavedData for real persistence.
public interface StateStore {
    int MAX_KEY_ID_LENGTH = 256;
    int MAX_VALUE_LENGTH = 4096;
    int DEFAULT_MAX_LOCATIONS = 10_000;

    Map<String, String> snapshot(String dimension, BlockPos pos, String scope);

    void apply(String dimension, BlockPos pos, String scope, Map<StateKey<?>, Object> writes);

    void clearKey(String dimension, BlockPos pos, String scope, String keyId);

    void clearScope(String dimension, BlockPos pos, String scope);

    void clearPosition(String dimension, BlockPos pos);

    Map<String, String> snapshotEntity(String dimension, String entityId, String scope);

    void applyEntity(String dimension, String entityId, String scope, Map<StateKey<?>, Object> writes);

    void clearEntityKey(String dimension, String entityId, String scope, String keyId);

    void clearEntityScope(String dimension, String entityId, String scope);

    void clearEntity(String dimension, String entityId);

    void clearChunk(String dimension, int chunkX, int chunkZ);

    void clearDimension(String dimension);

    void clearAll();

    int locationCount();

    static Map<String, String> encodeWrites(Map<StateKey<?>, Object> writes) {
        Objects.requireNonNull(writes, "writes");
        Map<String, String> encoded = new LinkedHashMap<>();
        for (Map.Entry<StateKey<?>, Object> entry : writes.entrySet()) {
            StateKey<?> key = Objects.requireNonNull(entry.getKey(), "state key");
            Object value = Objects.requireNonNull(entry.getValue(), "state value");
            if (key.id().length() > MAX_KEY_ID_LENGTH) {
                throw new IllegalStateException("BRIDGE-E072: state key too long: " + key.id());
            }
            String encodedValue;
            try {
                encodedValue = encode(key, value);
            } catch (RuntimeException e) {
                throw new IllegalStateException("BRIDGE-E071: cannot encode state " + key.id(), e);
            }
            if (encodedValue.length() > MAX_VALUE_LENGTH) {
                throw new IllegalStateException("BRIDGE-E072: state value too long for " + key.id());
            }
            encoded.put(key.id(), encodedValue);
        }
        return encoded;
    }

    @SuppressWarnings("unchecked")
    private static String encode(StateKey<?> key, Object value) {
        return ((StateKey<Object>) key).codec().encode(value);
    }
}
