package io.github.kouhe3.effectframework.fabric.bridge;

import io.github.kouhe3.effectframework.api.BlockEvent;
import io.github.kouhe3.effectframework.api.Slots;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;

/// Thin bridge for block entity ticking; target is the block entity type id.
public final class BlockEntityTickBridge {
    private BlockEntityTickBridge() {
    }

    public static boolean handle(BlockEntity blockEntity) {
        if (blockEntity == null || blockEntity.isRemoved() || !(blockEntity.getLevel() instanceof ServerLevel level)) {
            return false;
        }
        Identifier typeId = BuiltInRegistries.BLOCK_ENTITY_TYPE.getKey(blockEntity.getType());
        if (typeId == null) {
            return false;
        }
        return BlockTickDispatch.handle(
                Slots.BLOCK_ENTITY_TICK,
                typeId.toString(),
                level,
                blockEntity.getBlockPos(),
                null,
                null,
                BlockEvent.blockEntityTick()
        );
    }
}
