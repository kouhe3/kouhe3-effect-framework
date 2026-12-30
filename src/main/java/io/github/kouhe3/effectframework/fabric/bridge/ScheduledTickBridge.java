package io.github.kouhe3.effectframework.fabric.bridge;

import io.github.kouhe3.effectframework.api.BlockKey;
import io.github.kouhe3.effectframework.api.Slots;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;

public final class ScheduledTickBridge {
    private ScheduledTickBridge() {
    }

    public static boolean handle(BlockState state, ServerLevel level, net.minecraft.core.BlockPos pos) {
        BlockKey key = MinecraftWorldSnapshot.blockKey(state);
        return BlockTickDispatch.handle(Slots.BLOCK_SCHEDULED_TICK, key.id(), level, pos, null);
    }
}
