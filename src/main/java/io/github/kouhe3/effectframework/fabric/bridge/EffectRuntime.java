package io.github.kouhe3.effectframework.fabric.bridge;

import io.github.kouhe3.effectframework.api.BlockKey;
import io.github.kouhe3.effectframework.api.BlockPos;
import io.github.kouhe3.effectframework.api.ItemKey;
import module java.base;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;

/// Shared Minecraft-side effect resolution and application for bridge dispatchers.
final class EffectRuntime {
    private EffectRuntime() {
    }

    static Block resolveBlock(BlockKey key, BlockPos pos) {
        Identifier identifier;
        try {
            identifier = Identifier.parse(key.id());
        } catch (RuntimeException e) {
            throw new IllegalStateException("BRIDGE-E052: invalid block id " + key.id() + " at " + pos, e);
        }
        Block block = BuiltInRegistries.BLOCK.getValue(identifier);
        if (block == null) {
            throw new IllegalStateException("BRIDGE-E053: unknown block " + key.id() + " at " + pos);
        }
        return block;
    }

    static Item resolveItem(ItemKey key, BlockPos pos) {
        Identifier identifier;
        try {
            identifier = Identifier.parse(key.id());
        } catch (RuntimeException e) {
            throw new IllegalStateException("BRIDGE-E055: invalid item id " + key.id() + " at " + pos, e);
        }
        Item item = BuiltInRegistries.ITEM.getValue(identifier);
        if (item == null) {
            throw new IllegalStateException("BRIDGE-E055: unknown item " + key.id() + " at " + pos);
        }
        return item;
    }

    static EntityType<?> resolveEntityType(String id, BlockPos pos) {
        Identifier identifier;
        try {
            identifier = Identifier.parse(id);
        } catch (RuntimeException e) {
            throw new IllegalStateException("BRIDGE-E056: invalid entity type id " + id + " at " + pos, e);
        }
        EntityType<?> type = BuiltInRegistries.ENTITY_TYPE.getValue(identifier);
        if (type == null) {
            throw new IllegalStateException("BRIDGE-E056: unknown entity type " + id + " at " + pos);
        }
        return type;
    }

    static void scheduleTick(ServerLevel level, BlockPos pos, int delayTicks) {
        net.minecraft.core.BlockPos mcPos = toMcPos(pos);
        Block block = level.getBlockState(mcPos).getBlock();
        level.scheduleTick(mcPos, block, delayTicks);
    }

    static void spawnDrop(ServerLevel level, BlockPos pos, ItemKey item, int count) {
        Item resolved = resolveItem(item, pos);
        ItemStack stack = new ItemStack(resolved, count);
        ItemEntity entity = new ItemEntity(
                level,
                pos.x() + 0.5,
                pos.y() + 0.5,
                pos.z() + 0.5,
                stack
        );
        level.addFreshEntity(entity);
    }

    static void spawnEntity(ServerLevel level, String entityTypeId, BlockPos pos) {
        EntityType<?> type = resolveEntityType(entityTypeId, pos);
        Entity entity = type.create(level, EntitySpawnReason.COMMAND);
        if (entity == null) {
            throw new IllegalStateException("BRIDGE-E056: cannot create entity " + entityTypeId + " at " + pos);
        }
        entity.setPos(pos.x() + 0.5, pos.y(), pos.z() + 0.5);
        level.addFreshEntity(entity);
    }

    static void damageEntity(ServerLevel level, Entity entity, float amount) {
        if (!(entity instanceof LivingEntity living)) {
            throw new IllegalStateException(
                    "BRIDGE-E054: DamageEntity effect requires a living entity slot target");
        }
        living.hurtServer(level, level.damageSources().generic(), amount);
    }

    static void removeEntity(Entity entity) {
        entity.discard();
    }

    static boolean isDecodeFailure(Throwable error) {
        Throwable current = error;
        while (current != null) {
            String message = current.getMessage();
            if (message != null && message.contains("BRIDGE-E070")) {
                return true;
            }
            current = current.getCause();
        }
        return false;
    }

    static net.minecraft.core.BlockPos toMcPos(BlockPos pos) {
        return new net.minecraft.core.BlockPos(pos.x(), pos.y(), pos.z());
    }
}
