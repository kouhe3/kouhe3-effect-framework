package io.github.kouhe3.effectframework.fabric.audit;

import io.github.kouhe3.effectframework.api.BlockTargets;
import io.github.kouhe3.effectframework.api.Slots;
import module java.base;

/// Original-game methods that the bridge itself injects into. A raw mixin touching one of these
/// methods can interfere with the bridge and is reported as MAYBE UNSAFE.
public final class BridgeManagedTargets {
    public record ManagedTarget(String className, String methodName, String descriptor, String slot, String target) {
    }

    private static final List<ManagedTarget> ALL = List.of(
            new ManagedTarget(
                    "net/minecraft/world/level/block/SpreadingSnowyBlock",
                    "randomTick",
                    "(Lnet/minecraft/world/level/block/state/BlockState;"
                            + "Lnet/minecraft/server/level/ServerLevel;"
                            + "Lnet/minecraft/core/BlockPos;"
                            + "Lnet/minecraft/util/RandomSource;)V",
                    Slots.BLOCK_RANDOM_TICK,
                    BlockTargets.GRASS_BLOCK
            ),
            new ManagedTarget(
                    "net/minecraft/world/level/block/state/BlockBehaviour",
                    "tick",
                    "(Lnet/minecraft/world/level/block/state/BlockState;"
                            + "Lnet/minecraft/server/level/ServerLevel;"
                            + "Lnet/minecraft/core/BlockPos;"
                            + "Lnet/minecraft/util/RandomSource;)V",
                    Slots.BLOCK_SCHEDULED_TICK,
                    BlockTargets.GRASS_BLOCK
            ),
            new ManagedTarget(
                    "net/minecraft/world/level/block/state/BlockBehaviour",
                    "neighborChanged",
                    "(Lnet/minecraft/world/level/block/state/BlockState;"
                            + "Lnet/minecraft/world/level/Level;"
                            + "Lnet/minecraft/core/BlockPos;"
                            + "Lnet/minecraft/world/level/block/Block;"
                            + "Lnet/minecraft/world/level/redstone/Orientation;Z)V",
                    Slots.BLOCK_NEIGHBOR_CHANGED,
                    BlockTargets.GRASS_BLOCK
            ),
            new ManagedTarget(
                    "net/minecraft/world/level/block/state/BlockBehaviour",
                    "onPlace",
                    "(Lnet/minecraft/world/level/block/state/BlockState;"
                            + "Lnet/minecraft/world/level/Level;"
                            + "Lnet/minecraft/core/BlockPos;"
                            + "Lnet/minecraft/world/level/block/state/BlockState;Z)V",
                    Slots.BLOCK_PLACED,
                    BlockTargets.GRASS_BLOCK
            ),
            new ManagedTarget(
                    "net/minecraft/world/level/block/state/BlockBehaviour",
                    "affectNeighborsAfterRemoval",
                    "(Lnet/minecraft/world/level/block/state/BlockState;"
                            + "Lnet/minecraft/server/level/ServerLevel;"
                            + "Lnet/minecraft/core/BlockPos;Z)V",
                    Slots.BLOCK_REMOVED,
                    BlockTargets.GRASS_BLOCK
            ),
            new ManagedTarget(
                    "net/minecraft/world/level/block/state/BlockBehaviour",
                    "useWithoutItem",
                    "(Lnet/minecraft/world/level/block/state/BlockState;"
                            + "Lnet/minecraft/world/level/Level;"
                            + "Lnet/minecraft/core/BlockPos;"
                            + "Lnet/minecraft/world/entity/player/Player;"
                            + "Lnet/minecraft/world/phys/BlockHitResult;)Lnet/minecraft/world/InteractionResult;",
                    Slots.BLOCK_USE,
                    BlockTargets.GRASS_BLOCK
            ),
            new ManagedTarget(
                    "net/minecraft/world/level/block/state/BlockBehaviour",
                    "useItemOn",
                    "(Lnet/minecraft/world/item/ItemStack;"
                            + "Lnet/minecraft/world/level/block/state/BlockState;"
                            + "Lnet/minecraft/world/level/Level;"
                            + "Lnet/minecraft/core/BlockPos;"
                            + "Lnet/minecraft/world/entity/player/Player;"
                            + "Lnet/minecraft/world/InteractionHand;"
                            + "Lnet/minecraft/world/phys/BlockHitResult;)Lnet/minecraft/world/InteractionResult;",
                    Slots.BLOCK_USE_ITEM,
                    BlockTargets.GRASS_BLOCK
            ),
            new ManagedTarget(
                    "net/minecraft/world/level/block/Block",
                    "playerWillDestroy",
                    "(Lnet/minecraft/world/level/Level;"
                            + "Lnet/minecraft/core/BlockPos;"
                            + "Lnet/minecraft/world/level/block/state/BlockState;"
                            + "Lnet/minecraft/world/entity/player/Player;)"
                            + "Lnet/minecraft/world/level/block/state/BlockState;",
                    Slots.BLOCK_BREAK,
                    BlockTargets.GRASS_BLOCK
            ),
            new ManagedTarget(
                    "net/minecraft/world/level/block/entity/BaseContainerBlockEntity",
                    "setItem",
                    "(ILnet/minecraft/world/item/ItemStack;)V",
                    Slots.CONTAINER_CHANGED,
                    "minecraft:chest"
            ),
            new ManagedTarget(
                    "net/minecraft/world/level/block/entity/BaseContainerBlockEntity",
                    "removeItem",
                    "(II)Lnet/minecraft/world/item/ItemStack;",
                    Slots.CONTAINER_CHANGED,
                    "minecraft:chest"
            ),
            new ManagedTarget(
                    "net/minecraft/world/level/block/entity/BaseContainerBlockEntity",
                    "clearContent",
                    "()V",
                    Slots.CONTAINER_CHANGED,
                    "minecraft:chest"
            ),
            new ManagedTarget(
                    "net/minecraft/world/level/block/entity/AbstractFurnaceBlockEntity",
                    "setItem",
                    "(ILnet/minecraft/world/item/ItemStack;)V",
                    Slots.CONTAINER_CHANGED,
                    "minecraft:furnace"
            ),
            new ManagedTarget(
                    "net/minecraft/world/level/block/entity/HopperBlockEntity",
                    "setItem",
                    "(ILnet/minecraft/world/item/ItemStack;)V",
                    Slots.CONTAINER_CHANGED,
                    "minecraft:hopper"
            ),
            new ManagedTarget(
                    "net/minecraft/world/level/block/entity/HopperBlockEntity",
                    "removeItem",
                    "(II)Lnet/minecraft/world/item/ItemStack;",
                    Slots.CONTAINER_CHANGED,
                    "minecraft:hopper"
            ),
            new ManagedTarget(
                    "net/minecraft/world/entity/vehicle/ContainerEntity",
                    "setChestVehicleItem",
                    "(ILnet/minecraft/world/item/ItemStack;)V",
                    Slots.CONTAINER_CHANGED,
                    "minecraft:hopper_minecart"
            ),
            new ManagedTarget(
                    "net/minecraft/world/entity/vehicle/ContainerEntity",
                    "removeChestVehicleItem",
                    "(II)Lnet/minecraft/world/item/ItemStack;",
                    Slots.CONTAINER_CHANGED,
                    "minecraft:hopper_minecart"
            ),
            new ManagedTarget(
                    "net/minecraft/world/entity/vehicle/ContainerEntity",
                    "clearChestVehicleContent",
                    "()V",
                    Slots.CONTAINER_CHANGED,
                    "minecraft:hopper_minecart"
            ),
            new ManagedTarget(
                    "net/minecraft/world/SimpleContainer",
                    "setItem",
                    "(ILnet/minecraft/world/item/ItemStack;)V",
                    Slots.CONTAINER_CHANGED,
                    "minecraft:simple_container"
            ),
            new ManagedTarget(
                    "net/minecraft/world/SimpleContainer",
                    "removeItem",
                    "(II)Lnet/minecraft/world/item/ItemStack;",
                    Slots.CONTAINER_CHANGED,
                    "minecraft:simple_container"
            ),
            new ManagedTarget(
                    "net/minecraft/world/SimpleContainer",
                    "clearContent",
                    "()V",
                    Slots.CONTAINER_CHANGED,
                    "minecraft:simple_container"
            ),
            new ManagedTarget(
                    "net/minecraft/world/entity/player/Inventory",
                    "setItem",
                    "(ILnet/minecraft/world/item/ItemStack;)V",
                    Slots.CONTAINER_CHANGED,
                    "minecraft:player_inventory"
            ),
            new ManagedTarget(
                    "net/minecraft/world/entity/player/Inventory",
                    "clearContent",
                    "()V",
                    Slots.CONTAINER_CHANGED,
                    "minecraft:player_inventory"
            ),
            new ManagedTarget(
                    "net/minecraft/world/entity/player/Inventory",
                    "removeItem",
                    "(II)Lnet/minecraft/world/item/ItemStack;",
                    Slots.CONTAINER_CHANGED,
                    "minecraft:player_inventory"
            ),
            new ManagedTarget(
                    "net/minecraft/world/entity/player/Inventory",
                    "removeItem",
                    "(Lnet/minecraft/world/item/ItemStack;)V",
                    Slots.CONTAINER_CHANGED,
                    "minecraft:player_inventory"
            ),
            new ManagedTarget(
                    "net/minecraft/world/level/chunk/LevelChunk$BoundTickingBlockEntity",
                    "tick",
                    "()V",
                    Slots.BLOCK_ENTITY_TICK,
                    "minecraft:chest"
            ),
            new ManagedTarget(
                    "net/minecraft/world/entity/Entity",
                    "tick",
                    "()V",
                    Slots.ENTITY_TICK,
                    "minecraft:pig"
            ),
            new ManagedTarget(
                    "net/minecraft/world/entity/Entity",
                    "remove",
                    "(Lnet/minecraft/world/entity/Entity$RemovalReason;)V",
                    Slots.ENTITY_TICK,
                    "minecraft:pig"
            ),
            new ManagedTarget(
                    "net/minecraft/world/entity/LivingEntity",
                    "hurtServer",
                    "(Lnet/minecraft/server/level/ServerLevel;"
                            + "Lnet/minecraft/world/damagesource/DamageSource;F)Z",
                    Slots.ENTITY_DAMAGED,
                    "minecraft:pig"
            ),
            new ManagedTarget(
                    "net/minecraft/world/entity/LivingEntity",
                    "die",
                    "(Lnet/minecraft/world/damagesource/DamageSource;)V",
                    Slots.ENTITY_DEATH,
                    "minecraft:pig"
            ),
            new ManagedTarget(
                    "net/minecraft/server/level/ServerLevel",
                    "addFreshEntity",
                    "(Lnet/minecraft/world/entity/Entity;)Z",
                    Slots.ENTITY_SPAWN,
                    "minecraft:pig"
            ),
            new ManagedTarget(
                    "net/minecraft/server/level/ServerLevel",
                    "unload",
                    "(Lnet/minecraft/world/level/chunk/LevelChunk;)V",
                    Slots.ENTITY_TICK,
                    "minecraft:pig"
            ),
            new ManagedTarget(
                    "net/minecraft/world/level/Level",
                    "setBlock",
                    "(Lnet/minecraft/core/BlockPos;"
                            + "Lnet/minecraft/world/level/block/state/BlockState;II)Z",
                    Slots.BLOCK_REMOVED,
                    BlockTargets.GRASS_BLOCK
            )
    );

    private BridgeManagedTargets() {
    }

    public static List<ManagedTarget> all() {
        return ALL;
    }
}
