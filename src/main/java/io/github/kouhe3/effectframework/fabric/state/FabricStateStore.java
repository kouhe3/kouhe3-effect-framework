package io.github.kouhe3.effectframework.fabric.state;

import io.github.kouhe3.effectframework.api.BlockPos;
import io.github.kouhe3.effectframework.api.StateKey;
import io.github.kouhe3.effectframework.runtime.StateStore;
import java.util.Map;
import net.minecraft.server.MinecraftServer;

/// StateStore adapter backed by one world-level SavedData instance.
public final class FabricStateStore implements StateStore {
    private final StateSavedData data;

    private FabricStateStore(StateSavedData data) {
        this.data = data;
    }

    public static FabricStateStore forServer(MinecraftServer server) {
        return new FabricStateStore(server.getDataStorage().computeIfAbsent(StateSavedData.TYPE));
    }

    @Override
    public Map<String, String> snapshot(String dimension, BlockPos pos, String scope) {
        return data.snapshot(dimension, pos, scope);
    }

    @Override
    public void apply(String dimension, BlockPos pos, String scope, Map<StateKey<?>, Object> writes) {
        data.apply(dimension, pos, scope, writes);
    }

    @Override
    public void clearKey(String dimension, BlockPos pos, String scope, String keyId) {
        data.clearKey(dimension, pos, scope, keyId);
    }

    @Override
    public void clearScope(String dimension, BlockPos pos, String scope) {
        data.clearScope(dimension, pos, scope);
    }

    @Override
    public Map<String, String> snapshotEntity(String dimension, String entityId, String scope) {
        return data.snapshotEntity(dimension, entityId, scope);
    }

    @Override
    public void applyEntity(
            String dimension,
            String entityId,
            String scope,
            Map<StateKey<?>, Object> writes
    ) {
        data.applyEntity(dimension, entityId, scope, writes);
    }

    @Override
    public void clearEntityKey(String dimension, String entityId, String scope, String keyId) {
        data.clearEntityKey(dimension, entityId, scope, keyId);
    }

    @Override
    public void clearEntityScope(String dimension, String entityId, String scope) {
        data.clearEntityScope(dimension, entityId, scope);
    }

    @Override
    public void clearEntity(String dimension, String entityId) {
        data.clearEntity(dimension, entityId);
    }

    @Override
    public void clearChunk(String dimension, int chunkX, int chunkZ) {
        data.clearChunk(dimension, chunkX, chunkZ);
    }

    @Override
    public void clearDimension(String dimension) {
        data.clearDimension(dimension);
    }

    @Override
    public void clearAll() {
        data.clearAll();
    }

    @Override
    public int locationCount() {
        return data.locationCount();
    }

    @Override
    public void clearPosition(String dimension, BlockPos pos) {
        data.clearPosition(dimension, pos);
    }
}
