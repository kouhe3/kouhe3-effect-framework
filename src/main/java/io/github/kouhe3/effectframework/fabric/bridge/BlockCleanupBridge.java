package io.github.kouhe3.effectframework.fabric.bridge;

import io.github.kouhe3.effectframework.api.BlockPos;
import io.github.kouhe3.effectframework.fabric.state.FabricStateStore;
import net.minecraft.server.level.ServerLevel;

/** Clears all bridge state owned by a block position when the block itself changes. */
public final class BlockCleanupBridge {
    private BlockCleanupBridge() {
    }

    public static void clearStateAt(ServerLevel level, net.minecraft.core.BlockPos pos) {
        String dimension = level.dimension().identifier().toString();
        FabricStateStore.forServer(level.getServer()).clearPosition(
                dimension,
                new BlockPos(pos.getX(), pos.getY(), pos.getZ())
        );
    }
}
