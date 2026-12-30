package io.github.kouhe3.effectframework.fabric.bridge;

import io.github.kouhe3.effectframework.api.BlockEvent;
import io.github.kouhe3.effectframework.api.BlockKey;
import io.github.kouhe3.effectframework.api.BlockSnapshot;
import io.github.kouhe3.effectframework.api.ItemSnapshot;
import io.github.kouhe3.effectframework.api.PlayerSnapshot;
import io.github.kouhe3.effectframework.api.Slots;
import module java.base;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/// Thin bridge for player interaction slots (use without item and use with item).
public final class BlockUseBridge {
    private BlockUseBridge() {
    }

    public static boolean handleUseWithoutItem(
            BlockState state,
            ServerLevel level,
            net.minecraft.core.BlockPos pos,
            Player player,
            BlockHitResult hitResult
    ) {
        BlockKey target = target(state);
        if (target == null) {
            return false;
        }
        if (player != null && (player.isSpectator() || !level.mayInteract(player, pos))) {
            return false;
        }
        ItemStack held = player == null ? ItemStack.EMPTY : player.getMainHandItem();
        BlockEvent event = BlockEvent.use(
                itemSnapshot(held),
                actorId(player),
                "",
                face(hitResult),
                player != null && player.isCrouching(),
                playerSnapshot(player)
        );
        return BlockTickDispatch.handle(
                Slots.BLOCK_USE,
                target.id(),
                level,
                pos,
                null,
                MinecraftWorldSnapshot.snapshot(state),
                event,
                player,
                InteractionHand.MAIN_HAND,
                held
        );
    }

    public static boolean handleUseItem(
            ItemStack stack,
            BlockState state,
            ServerLevel level,
            net.minecraft.core.BlockPos pos,
            Player player,
            InteractionHand hand,
            BlockHitResult hitResult
    ) {
        BlockKey target = target(state);
        if (target == null) {
            return false;
        }
        if (player != null && (player.isSpectator() || !level.mayInteract(player, pos))) {
            return false;
        }
        BlockEvent event = BlockEvent.use(
                itemSnapshot(stack),
                actorId(player),
                hand == null ? "" : hand.name(),
                face(hitResult),
                player != null && player.isCrouching(),
                playerSnapshot(player)
        );
        return BlockTickDispatch.handle(
                Slots.BLOCK_USE_ITEM,
                target.id(),
                level,
                pos,
                null,
                MinecraftWorldSnapshot.snapshot(state),
                event,
                player,
                hand,
                stack == null ? ItemStack.EMPTY : stack
        );
    }

    private static BlockKey target(BlockState state) {
        Identifier id = BuiltInRegistries.BLOCK.getKey(state.getBlock());
        return id == null ? null : BlockKey.of(id.toString());
    }

    private static String actorId(Player player) {
        return player == null ? "" : player.getStringUUID();
    }

    private static String face(BlockHitResult hitResult) {
        return hitResult == null ? "" : hitResult.getDirection().name();
    }

    private static PlayerSnapshot playerSnapshot(Player player) {
        if (player == null) {
            return PlayerSnapshot.NONE;
        }
        return new PlayerSnapshot(
                player.hasInfiniteMaterials(),
                player.getFoodData().getFoodLevel(),
                player.experienceLevel
        );
    }

    static ItemSnapshot itemSnapshot(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return ItemSnapshot.empty();
        }
        Identifier id = BuiltInRegistries.ITEM.getKey(stack.getItem());
        if (id == null) {
            throw new IllegalStateException("BRIDGE-E055: unregistered item stack in bridge event");
        }
        Set<String> tags = stack.getItem().builtInRegistryHolder().tags()
                .map(tag -> tag.location().toString())
                .collect(Collectors.toCollection(TreeSet::new));
        Map<String, String> components = new TreeMap<>();
        for (DataComponentType<?> type : stack.getComponents().keySet()) {
            Identifier componentId = BuiltInRegistries.DATA_COMPONENT_TYPE.getKey(type);
            if (componentId == null) {
                continue;
            }
            Object value = stack.getComponents().get(type);
            components.put(componentId.toString(), componentValue(value));
        }
        return ItemSnapshot.of(id.toString(), stack.getCount(), Set.copyOf(tags), Map.copyOf(components));
    }

    private static String componentValue(Object value) {
        if (value instanceof Holder<?> holder) {
            return holder.unwrapKey()
                    .map(key -> key.identifier().toString())
                    .orElseGet(() -> String.valueOf(holder.value()));
        }
        return String.valueOf(value);
    }
}
