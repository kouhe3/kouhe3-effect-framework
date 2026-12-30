package io.github.kouhe3.effectframework.fabric.bridge;

import io.github.kouhe3.effectframework.api.BlockEvent;
import io.github.kouhe3.effectframework.api.Slots;
import module java.base;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;

/// Thin bridge for container/inventory slot changes.
public final class ContainerChangedBridge {
    private ContainerChangedBridge() {
    }

    public static boolean handleBlockEntity(
            BlockEntity blockEntity,
            int slot,
            ItemStack before,
            ItemStack after
    ) {
        if (blockEntity.getLevel() == null || !(blockEntity.getLevel() instanceof ServerLevel level)) {
            return false;
        }
        Identifier typeId = BuiltInRegistries.BLOCK_ENTITY_TYPE.getKey(blockEntity.getType());
        if (typeId == null) {
            return false;
        }
        return BlockTickDispatch.handle(
                Slots.CONTAINER_CHANGED,
                typeId.toString(),
                level,
                blockEntity.getBlockPos(),
                null,
                null,
                BlockEvent.container(slot, BlockUseBridge.itemSnapshot(before), BlockUseBridge.itemSnapshot(after))
        );
    }

    public static boolean handlePlayerInventory(
            Player player,
            int slot,
            ItemStack before,
            ItemStack after
    ) {
        if (player == null || !(player.level() instanceof ServerLevel level)) {
            return false;
        }
        String playerId = player.getStringUUID();
        return BlockTickDispatch.handleEntityState(
                Slots.CONTAINER_CHANGED,
                "minecraft:player_inventory",
                level,
                player.blockPosition(),
                playerId,
                BlockEvent.container(
                        slot,
                        BlockUseBridge.itemSnapshot(before),
                        BlockUseBridge.itemSnapshot(after),
                        playerId
                )
        );
    }
}
