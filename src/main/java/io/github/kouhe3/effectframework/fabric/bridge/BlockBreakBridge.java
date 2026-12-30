package io.github.kouhe3.effectframework.fabric.bridge;

import io.github.kouhe3.effectframework.api.BlockEvent;
import io.github.kouhe3.effectframework.api.BlockKey;
import io.github.kouhe3.effectframework.api.BlockSnapshot;
import io.github.kouhe3.effectframework.api.ItemSnapshot;
import io.github.kouhe3.effectframework.api.Slots;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.state.BlockState;

/// Thin bridge for the block break/player-will-destroy slot.
public final class BlockBreakBridge {
    private BlockBreakBridge() {
    }

    public static boolean handle(
            BlockState state,
            net.minecraft.core.BlockPos pos,
            ServerLevel level,
            Player player
    ) {
        BlockKey target = MinecraftWorldSnapshot.blockKey(state);
        ItemSnapshot tool = player == null ? ItemSnapshot.empty() : BlockUseBridge.itemSnapshot(player.getMainHandItem());
        BlockEvent event = BlockEvent.breakBlock(tool, player == null ? "" : player.getStringUUID());
        return BlockTickDispatch.handle(
                Slots.BLOCK_BREAK,
                target.id(),
                level,
                pos,
                null,
                BlockSnapshot.of(target),
                event
        );
    }
}
