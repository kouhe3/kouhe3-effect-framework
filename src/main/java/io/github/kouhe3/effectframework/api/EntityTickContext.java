package io.github.kouhe3.effectframework.api;

import module java.base;

/// Pure entity-tick context. target is the entity type id; entityId is the runtime entity UUID
/// string, so state is isolated per entity rather than per block position.
public record EntityTickContext(
        BlockKey target,
        String entityId,
        BlockPos pos,
        WorldSnapshot world,
        TickInput input,
        RuleRandom random,
        StateView state
) {
    public EntityTickContext {
        Objects.requireNonNull(target, "target");
        Objects.requireNonNull(entityId, "entityId");
        Objects.requireNonNull(pos, "pos");
        Objects.requireNonNull(world, "world");
        Objects.requireNonNull(input, "input");
        Objects.requireNonNull(random, "random");
        Objects.requireNonNull(state, "state");
        if (entityId.isBlank()) {
            throw new IllegalArgumentException("entityId must not be blank");
        }
    }
}
