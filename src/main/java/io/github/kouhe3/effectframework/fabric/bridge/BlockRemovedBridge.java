package io.github.kouhe3.effectframework.fabric.bridge;

import io.github.kouhe3.effectframework.api.BlockKey;
import io.github.kouhe3.effectframework.api.BlockSnapshot;
import io.github.kouhe3.effectframework.api.Slots;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;

public final class BlockRemovedBridge {
    private BlockRemovedBridge() {
    }

    public static boolean handle(
            BlockState removedState,
            ServerLevel level,
            net.minecraft.core.BlockPos pos,
            boolean movedByPiston
    ) {
        BlockKey removedKey = MinecraftWorldSnapshot.blockKey(removedState);
        BlockKey replacementKey = MinecraftWorldSnapshot.blockKey(level.getBlockState(pos));
        boolean cancelVanilla = BlockTickDispatch.handle(
                Slots.BLOCK_REMOVED,
                removedKey.id(),
                level,
                pos,
                replacementKey,
                BlockSnapshot.of(removedKey)
        );
        // Rules above must observe the removed block's pre-removal state; cleanup happens after.
        BlockCleanupBridge.clearStateAt(level, pos);
        return cancelVanilla;
    }
}
