package io.github.kouhe3.effectframework.api;

import module java.base;

public sealed interface Effect permits Effect.SetBlock, Effect.ScheduleTick, Effect.ClearState,
        Effect.DropItem, Effect.SpawnEntity, Effect.DamageEntity, Effect.RemoveEntity {
    static SetBlock setBlock(BlockPos pos, BlockKey block) {
        return new SetBlock(pos, block);
    }

    static ScheduleTick scheduleTick(BlockPos pos, int delayTicks) {
        return new ScheduleTick(pos, delayTicks);
    }

    static ClearState clearState(StateKey<?> key) {
        return new ClearState(key);
    }

    static DropItem dropItem(BlockPos pos, ItemKey item, int count) {
        return new DropItem(pos, item, count);
    }

    static SpawnEntity spawnEntity(String entityTypeId, BlockPos pos) {
        return new SpawnEntity(entityTypeId, pos);
    }

    static DamageEntity damageEntity(float amount) {
        return new DamageEntity(amount);
    }

    static RemoveEntity removeEntity() {
        return new RemoveEntity();
    }

    record SetBlock(BlockPos pos, BlockKey block) implements Effect {
        public SetBlock {
            Objects.requireNonNull(pos, "pos");
            Objects.requireNonNull(block, "block");
        }
    }

    record ScheduleTick(BlockPos pos, int delayTicks) implements Effect {
        public ScheduleTick {
            Objects.requireNonNull(pos, "pos");
            if (delayTicks < 1) {
                throw new IllegalArgumentException("delayTicks must be positive: " + delayTicks);
            }
        }
    }

    /// Removes one state key from the current provider (or CHAIN) state scope.
    record ClearState(StateKey<?> key) implements Effect {
        public ClearState {
            Objects.requireNonNull(key, "key");
        }
    }

    record DropItem(BlockPos pos, ItemKey item, int count) implements Effect {
        public DropItem {
            Objects.requireNonNull(pos, "pos");
            Objects.requireNonNull(item, "item");
            if (count < 1) {
                throw new IllegalArgumentException("count must be positive: " + count);
            }
        }
    }

    record SpawnEntity(String entityTypeId, BlockPos pos) implements Effect {
        private static final Pattern PATTERN = Pattern.compile("[a-z0-9_.-]+:[a-z0-9_./-]+");

        public SpawnEntity {
            Objects.requireNonNull(entityTypeId, "entityTypeId");
            if (!PATTERN.matcher(entityTypeId).matches()) {
                throw new IllegalArgumentException("invalid entity type id: " + entityTypeId);
            }
            Objects.requireNonNull(pos, "pos");
        }
    }

    /// Damages the entity associated with the current entity slot.
    record DamageEntity(float amount) implements Effect {
        public DamageEntity {
            if (!Float.isFinite(amount) || amount <= 0.0f) {
                throw new IllegalArgumentException("damage amount must be finite and positive: " + amount);
            }
        }
    }

    /// Removes/discards the entity associated with the current entity slot.
    record RemoveEntity() implements Effect {
    }
}
