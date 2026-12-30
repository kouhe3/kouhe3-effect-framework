package io.github.kouhe3.effectframework.gametest;

import io.github.kouhe3.effectframework.api.BlockPos;
import io.github.kouhe3.effectframework.api.StateCodecs;
import io.github.kouhe3.effectframework.api.StateKey;
import io.github.kouhe3.effectframework.fabric.state.FabricStateStore;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.chunk.LevelChunk;
import module java.base;

public final class StateCleanupGameTests {
    private static final StateKey<Integer> COUNTER = StateKey.of("example:cleanup_counter", StateCodecs.INT);

    @GameTest
    public void chunkUnloadClearsBlockStateButKeepsEntityAndNeighborState(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        FabricStateStore store = FabricStateStore.forServer(level.getServer());
        String dimension = level.dimension().identifier().toString();
        String scope = "provider:chunk-cleanup-test";
        net.minecraft.core.BlockPos origin = helper.absolutePos(net.minecraft.core.BlockPos.ZERO);
        int chunkX = Math.floorDiv(origin.getX(), 16) + 32;
        int chunkZ = Math.floorDiv(origin.getZ(), 16) + 32;
        LevelChunk chunk = level.getChunk(chunkX, chunkZ);

        BlockPos inChunk = new BlockPos(chunkX * 16 + 4, origin.getY(), chunkZ * 16 + 4);
        BlockPos neighbor = new BlockPos((chunkX + 1) * 16 + 4, origin.getY(), chunkZ * 16 + 4);
        String entityId = "chunk-unload-entity";
        store.apply(dimension, inChunk, scope, Map.of(COUNTER, 1));
        store.applyEntity(dimension, entityId, scope, Map.of(COUNTER, 2));
        store.apply(dimension, neighbor, scope, Map.of(COUNTER, 3));

        level.unload(chunk);

        helper.assertTrue(store.snapshot(dimension, inChunk, scope).isEmpty(),
                "unloading a chunk should clear block-position state inside that chunk");
        helper.assertTrue("2".equals(store.snapshotEntity(dimension, entityId, scope).get(COUNTER.id())),
                "unloading a chunk should not clear entity-scoped state");
        helper.assertTrue("3".equals(store.snapshot(dimension, neighbor, scope).get(COUNTER.id())),
                "unloading a chunk should not clear block state in another chunk");
        store.clearScope(dimension, neighbor, scope);
        store.clearEntityScope(dimension, entityId, scope);
        helper.succeed();
    }
}
