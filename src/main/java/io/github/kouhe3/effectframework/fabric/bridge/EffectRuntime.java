package io.github.kouhe3.effectframework.fabric.bridge;

import io.github.kouhe3.effectframework.api.BlockKey;
import io.github.kouhe3.effectframework.api.BlockPos;
import io.github.kouhe3.effectframework.api.ItemKey;
import module java.base;
import io.github.kouhe3.effectframework.api.Effect;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stat;
import net.minecraft.stats.Stats;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;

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

    static BlockState resolveBlockState(BlockKey key, BlockPos pos, Map<String, String> properties) {
        Block block = resolveBlock(key, pos);
        BlockState state = block.defaultBlockState();
        for (Map.Entry<String, String> entry : properties.entrySet()) {
            Property<?> property = findProperty(state, entry.getKey());
            if (property == null) {
                throw new IllegalStateException(
                        "BRIDGE-E057: unknown block state property " + entry.getKey()
                                + " for block " + key.id() + " at " + pos
                );
            }
            state = applyProperty(state, property, entry.getValue(), key.id(), pos);
        }
        return state;
    }

    private static Property<?> findProperty(BlockState state, String name) {
        for (Property<?> property : state.getProperties()) {
            if (property.getName().equals(name)) {
                return property;
            }
        }
        return null;
    }

    private static <T extends Comparable<T>> BlockState applyProperty(
            BlockState state,
            Property<T> property,
            String value,
            String blockId,
            BlockPos pos
    ) {
        T parsed = property.getValue(value).orElseThrow(() -> new IllegalStateException(
                "BRIDGE-E057: invalid value " + value + " for block state property "
                        + property.getName() + " of block " + blockId + " at " + pos
        ));
        return state.setValue(property, parsed);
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

    static void dropLoot(
            ServerLevel level,
            BlockPos pos,
            Player actor,
            ItemStack tool,
            boolean removeReplantItem
    ) {
        net.minecraft.core.BlockPos mcPos = toMcPos(pos);
        BlockState state = level.getBlockState(mcPos);
        if (state.isAir()) {
            return;
        }
        ItemStack effectiveTool = tool == null ? ItemStack.EMPTY : tool;
        List<ItemStack> drops = Block.getDrops(state, level, mcPos, null, actor, effectiveTool);
        if (!removeReplantItem) {
            for (ItemStack stack : drops) {
                Block.popResource(level, mcPos, stack);
            }
            state.spawnAfterBreak(level, mcPos, effectiveTool, true, actor);
            return;
        }
        Item replant = state.getCloneItemStack(level, mcPos, true).getItem();
        boolean removedReplant = false;
        for (ItemStack stack : drops) {
            if (!removedReplant && stack.getItem() == replant) {
                stack.setCount(stack.getCount() - 1);
                removedReplant = true;
            }
            Block.popResource(level, mcPos, stack);
        }
        state.spawnAfterBreak(level, mcPos, effectiveTool, true, actor);
    }

    static void damageTool(Player actor, InteractionHand hand, int amount) {
        if (actor == null || hand == null) {
            throw new IllegalStateException(
                    "BRIDGE-E054: DamageTool requires a player interaction context");
        }
        ItemStack stack = actor.getItemInHand(hand);
        if (!stack.isEmpty()) {
            stack.hurtAndBreak(amount, actor, hand);
        }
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

    static void causeExhaustion(Player actor, float amount) {
        if (actor == null) {
            throw new IllegalStateException(
                    "BRIDGE-E054: CauseExhaustion requires a player interaction context");
        }
        actor.causeFoodExhaustion(amount);
    }

    static void changeExperience(Player actor, int amount) {
        if (actor == null) {
            throw new IllegalStateException(
                    "BRIDGE-E054: ChangeExperience requires a player interaction context");
        }
        actor.giveExperiencePoints(amount);
    }

    static void awardExperience(ServerLevel level, Player actor, int amount) {
        if (actor == null) {
            throw new IllegalStateException(
                    "BRIDGE-E054: AwardExperience requires a player interaction context");
        }
        ExperienceOrb.award(level, actor.position(), amount);
    }

    static void playSound(ServerLevel level, BlockPos pos, Effect.PlaySound sound) {
        Identifier id = Identifier.tryParse(sound.soundId());
        if (id == null) {
            throw new IllegalStateException("BRIDGE-E059: invalid sound id " + sound.soundId());
        }
        SoundEvent event = BuiltInRegistries.SOUND_EVENT.getValue(id);
        if (event == null) {
            throw new IllegalStateException("BRIDGE-E059: unknown sound event " + sound.soundId());
        }
        SoundSource source;
        try {
            source = SoundSource.valueOf(sound.source().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException error) {
            throw new IllegalStateException(
                    "BRIDGE-E059: unknown sound source " + sound.source(), error);
        }
        level.playSound(
                null,
                toMcPos(pos),
                event,
                source,
                sound.volume(),
                sound.pitch()
        );
    }

    static void awardStat(Player actor, String statType, String target) {
        if (!(actor instanceof ServerPlayer player)) {
            throw new IllegalStateException(
                    "BRIDGE-E054: AwardStat requires a server player interaction context");
        }
        player.awardStat(resolveStat(statType, target));
    }

    private static Stat<?> resolveStat(String statType, String target) {
        Identifier id = Identifier.tryParse(target);
        if (id == null) {
            throw new IllegalStateException("BRIDGE-E059: invalid stat target " + target);
        }
        return switch (statType) {
            case "minecraft:block_mined" -> {
                Block block = BuiltInRegistries.BLOCK.getValue(id);
                if (block == null) {
                    throw new IllegalStateException("BRIDGE-E059: unknown stat block " + target);
                }
                yield Stats.BLOCK_MINED.get(block);
            }
            case "minecraft:item_used" -> {
                Item item = BuiltInRegistries.ITEM.getValue(id);
                if (item == null) {
                    throw new IllegalStateException("BRIDGE-E059: unknown stat item " + target);
                }
                yield Stats.ITEM_USED.get(item);
            }
            case "minecraft:entity_killed" -> {
                EntityType<?> type = BuiltInRegistries.ENTITY_TYPE.getValue(id);
                if (type == null) {
                    throw new IllegalStateException("BRIDGE-E059: unknown stat entity " + target);
                }
                yield Stats.ENTITY_KILLED.get(type);
            }
            case "minecraft:custom" -> {
                if (!BuiltInRegistries.CUSTOM_STAT.containsKey(id)) {
                    throw new IllegalStateException("BRIDGE-E059: unknown custom stat " + target);
                }
                yield Stats.CUSTOM.get(id);
            }
            default -> throw new IllegalStateException("BRIDGE-E059: unknown stat type " + statType);
        };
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
