package io.github.kouhe3.effectframework.fabric.bridge;

import io.github.kouhe3.effectframework.api.BlockEvent;
import io.github.kouhe3.effectframework.api.Slots;
import module java.base;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;

/// Thin bridge for container/inventory slot changes.
public final class ContainerChangedBridge {
    private record SimpleContainerContext(
            ServerLevel level,
            net.minecraft.core.BlockPos pos,
            String target,
            String stateEntityId
    ) {
    }

    private static final Map<SimpleContainer, SimpleContainerContext> SIMPLE_CONTAINER_CONTEXTS =
            Collections.synchronizedMap(new WeakHashMap<>());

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

    public static boolean handleEntityContainer(
            Entity entity,
            int slot,
            ItemStack before,
            ItemStack after
    ) {
        if (entity == null || !(entity.level() instanceof ServerLevel level)) {
            return false;
        }
        Identifier typeId = BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType());
        if (typeId == null) {
            return false;
        }
        return BlockTickDispatch.handleEntityState(
                Slots.CONTAINER_CHANGED,
                typeId.toString(),
                level,
                entity.blockPosition(),
                entity.getStringUUID(),
                BlockEvent.container(
                        slot,
                        BlockUseBridge.itemSnapshot(before),
                        BlockUseBridge.itemSnapshot(after)
                )
        );
    }

    public static void bindSimpleContainer(
            SimpleContainer container,
            ServerLevel level,
            net.minecraft.core.BlockPos pos,
            String target,
            String stateEntityId
    ) {
        SIMPLE_CONTAINER_CONTEXTS.put(
                Objects.requireNonNull(container, "container"),
                new SimpleContainerContext(
                        Objects.requireNonNull(level, "level"),
                        Objects.requireNonNull(pos, "pos"),
                        Objects.requireNonNull(target, "target"),
                        stateEntityId
                )
        );
    }

    public static void unbindSimpleContainer(SimpleContainer container) {
        if (container != null) {
            SIMPLE_CONTAINER_CONTEXTS.remove(container);
        }
    }

    public static boolean handleSimpleContainer(
            SimpleContainer container,
            int slot,
            ItemStack before,
            ItemStack after
    ) {
        SimpleContainerContext context = SIMPLE_CONTAINER_CONTEXTS.get(container);
        if (context == null) {
            return false;
        }
        BlockEvent event = BlockEvent.container(
                slot,
                BlockUseBridge.itemSnapshot(before),
                BlockUseBridge.itemSnapshot(after)
        );
        if (context.stateEntityId() == null || context.stateEntityId().isEmpty()) {
            return BlockTickDispatch.handle(
                    Slots.CONTAINER_CHANGED,
                    context.target(),
                    context.level(),
                    context.pos(),
                    null,
                    null,
                    event
            );
        }
        return BlockTickDispatch.handleEntityState(
                Slots.CONTAINER_CHANGED,
                context.target(),
                context.level(),
                context.pos(),
                context.stateEntityId(),
                event
        );
    }
}
