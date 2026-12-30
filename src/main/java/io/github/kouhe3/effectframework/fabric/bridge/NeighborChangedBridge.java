package io.github.kouhe3.effectframework.fabric.bridge;

import io.github.kouhe3.effectframework.api.BlockKey;
import io.github.kouhe3.effectframework.api.Slots;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

public final class NeighborChangedBridge {
    private NeighborChangedBridge() {
    }

    public static boolean handle(
            BlockState state,
            Level level,
            net.minecraft.core.BlockPos pos,
            Block changedBlock
    ) {
        if (!(level instanceof ServerLevel serverLevel)) {
            return false;
        }
        BlockKey target = MinecraftWorldSnapshot.blockKey(state);
        BlockKey changed = MinecraftWorldSnapshot.blockKey(changedBlock.defaultBlockState());
        return BlockTickDispatch.handle(Slots.BLOCK_NEIGHBOR_CHANGED, target.id(), serverLevel, pos, changed);
    }
}
