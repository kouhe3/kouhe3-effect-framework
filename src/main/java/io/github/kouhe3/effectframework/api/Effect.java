package io.github.kouhe3.effectframework.api;

import module java.base;

public sealed interface Effect permits Effect.SetBlock, Effect.ScheduleTick, Effect.ClearState,
        Effect.SetBlockState, Effect.DropItem, Effect.DropLoot, Effect.DamageTool,
        Effect.SpawnEntity, Effect.DamageEntity, Effect.RemoveEntity, Effect.CauseExhaustion,
        Effect.ChangeExperience, Effect.AwardExperience, Effect.PlaySound, Effect.AwardStat {
    static SetBlock setBlock(BlockPos pos, BlockKey block) {
        return new SetBlock(pos, block);
    }

    static SetBlockState setBlockState(BlockPos pos, BlockKey block, Map<String, String> properties) {
        return new SetBlockState(pos, block, properties);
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

    static DropLoot dropLoot(BlockPos pos, boolean removeReplantItem) {
        return new DropLoot(pos, removeReplantItem);
    }

    static DamageTool damageTool(int amount) {
        return new DamageTool(amount);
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

    static CauseExhaustion causeExhaustion(float amount) {
        return new CauseExhaustion(amount);
    }

    static ChangeExperience changeExperience(int amount) {
        return new ChangeExperience(amount);
    }

    static AwardExperience awardExperience(int amount) {
        return new AwardExperience(amount);
    }

    static PlaySound playSound(String soundId, String source, float volume, float pitch) {
        return new PlaySound(soundId, source, volume, pitch);
    }

    static AwardStat awardStat(String statType, String target) {
        return new AwardStat(statType, target);
    }

    record SetBlock(BlockPos pos, BlockKey block) implements Effect {
        public SetBlock {
            Objects.requireNonNull(pos, "pos");
            Objects.requireNonNull(block, "block");
        }
    }

    /// Replaces a block with an explicit block state property set.
    record SetBlockState(BlockPos pos, BlockKey block, Map<String, String> properties) implements Effect {
        public SetBlockState {
            Objects.requireNonNull(pos, "pos");
            Objects.requireNonNull(block, "block");
            properties = Map.copyOf(Objects.requireNonNull(properties, "properties"));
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

    /// Drops the current block's loot using the interaction tool, optionally consuming one
    /// replant item from the drop list.
    record DropLoot(BlockPos pos, boolean removeReplantItem) implements Effect {
        public DropLoot {
            Objects.requireNonNull(pos, "pos");
        }
    }

    /// Damages the current interaction tool in player interaction slots.
    record DamageTool(int amount) implements Effect {
        public DamageTool {
            if (amount < 1) {
                throw new IllegalArgumentException("tool damage must be positive: " + amount);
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

    /// Adds hunger exhaustion to the interacting player.
    record CauseExhaustion(float amount) implements Effect {
        public CauseExhaustion {
            if (!Float.isFinite(amount) || amount <= 0.0f) {
                throw new IllegalArgumentException("exhaustion amount must be finite and positive");
            }
        }
    }

    /// Changes the interacting player's experience points directly; negative values deduct points.
    record ChangeExperience(int amount) implements Effect {
        public ChangeExperience {
            if (amount == 0) {
                throw new IllegalArgumentException("experience change must not be zero");
            }
        }
    }

    /// Awards experience orbs at the interacting player's position.
    record AwardExperience(int amount) implements Effect {
        public AwardExperience {
            if (amount < 1) {
                throw new IllegalArgumentException("experience award must be positive: " + amount);
            }
        }
    }

    /// Plays a registered sound at the current block/entity interaction position.
    record PlaySound(String soundId, String source, float volume, float pitch) implements Effect {
        private static final Pattern PATTERN = Pattern.compile("[a-z0-9_.-]+:[a-z0-9_./-]+");

        public PlaySound {
            Objects.requireNonNull(soundId, "soundId");
            Objects.requireNonNull(source, "source");
            if (!PATTERN.matcher(soundId).matches()) {
                throw new IllegalArgumentException("invalid sound id: " + soundId);
            }
            if (source.isBlank()) {
                throw new IllegalArgumentException("sound source must not be blank");
            }
            if (!Float.isFinite(volume) || volume < 0.0f) {
                throw new IllegalArgumentException("sound volume must be finite and non-negative");
            }
            if (!Float.isFinite(pitch) || pitch <= 0.0f) {
                throw new IllegalArgumentException("sound pitch must be finite and positive");
            }
        }
    }

    /// Awards a registered statistic to the interacting player.
    /// Supported stat types: minecraft:block_mined, minecraft:item_used,
    /// minecraft:entity_killed, minecraft:custom.
    record AwardStat(String statType, String target) implements Effect {
        private static final Pattern PATTERN = Pattern.compile("[a-z0-9_.-]+:[a-z0-9_./-]+");

        public AwardStat {
            Objects.requireNonNull(statType, "statType");
            Objects.requireNonNull(target, "target");
            if (!PATTERN.matcher(statType).matches()) {
                throw new IllegalArgumentException("invalid stat type id: " + statType);
            }
            if (!PATTERN.matcher(target).matches()) {
                throw new IllegalArgumentException("invalid stat target id: " + target);
            }
        }
    }
}
