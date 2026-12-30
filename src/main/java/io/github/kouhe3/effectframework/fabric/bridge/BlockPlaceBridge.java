package io.github.kouhe3.effectframework.fabric.bridge;

import io.github.kouhe3.effectframework.api.BlockKey;
import io.github.kouhe3.effectframework.api.Slots;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

public final class BlockPlaceBridge {
    private BlockPlaceBridge() {
    }

    public static boolean handle(
            BlockState state,
            Level level,
            net.minecraft.core.BlockPos pos,
            BlockState oldState
    ) {
        if (!(level instanceof ServerLevel serverLevel)) {
            return false;
        }
        BlockKey target = MinecraftWorldSnapshot.blockKey(state);
        BlockKey previous = MinecraftWorldSnapshot.blockKey(oldState);
        return BlockTickDispatch.handle(Slots.BLOCK_PLACED, target.id(), serverLevel, pos, previous);
    }
}
