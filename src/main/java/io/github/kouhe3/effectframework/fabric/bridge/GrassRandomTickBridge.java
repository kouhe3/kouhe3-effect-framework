package io.github.kouhe3.effectframework.fabric.bridge;

import io.github.kouhe3.effectframework.api.BlockTargets;
import io.github.kouhe3.effectframework.api.Slots;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

public final class GrassRandomTickBridge {
    private GrassRandomTickBridge() {
    }

    public static void clearStateForTests(ServerLevel level) {
        BlockTickDispatch.clearStateForTests(level);
    }

    /**
     * Runs random-tick rules against the pre-tick snapshot and applies effects. Returns true
     * when vanilla randomTick must be cancelled (EXCLUSIVE provider).
     */
    public static boolean handle(BlockState state, ServerLevel level, net.minecraft.core.BlockPos pos) {
        if (!state.is(Blocks.GRASS_BLOCK)) {
            return false;
        }
        return BlockTickDispatch.handle(Slots.BLOCK_RANDOM_TICK, BlockTargets.GRASS_BLOCK, level, pos, null);
    }
}
