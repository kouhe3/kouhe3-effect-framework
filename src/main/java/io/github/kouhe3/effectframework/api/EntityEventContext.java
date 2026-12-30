package io.github.kouhe3.effectframework.api;

import module java.base;

/// Pure context for entity damage, death, and spawn behavior slots.
public record EntityEventContext(
        BlockKey target,
        String entityId,
        BlockPos pos,
        WorldSnapshot world,
        TickInput input,
        RuleRandom random,
        StateView state,
        EntityEvent event
) {
    public EntityEventContext {
        Objects.requireNonNull(target, "target");
        Objects.requireNonNull(entityId, "entityId");
        Objects.requireNonNull(pos, "pos");
        Objects.requireNonNull(world, "world");
        Objects.requireNonNull(input, "input");
        Objects.requireNonNull(random, "random");
        Objects.requireNonNull(state, "state");
        Objects.requireNonNull(event, "event");
        if (entityId.isBlank()) {
            throw new IllegalArgumentException("entityId must not be blank");
        }
    }
}
