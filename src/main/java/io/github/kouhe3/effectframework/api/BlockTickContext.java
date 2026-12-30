package io.github.kouhe3.effectframework.api;

import module java.base;

public record BlockTickContext(
        BlockKey target,
        BlockPos pos,
        BlockSnapshot self,
        WorldSnapshot world,
        TickInput input,
        RuleRandom random,
        StateView state,
        BlockKey changedBlock,
        BlockEvent event
) {
    public BlockTickContext(
            BlockKey target,
            BlockPos pos,
            BlockSnapshot self,
            WorldSnapshot world,
            TickInput input,
            RuleRandom random,
            StateView state
    ) {
        this(target, pos, self, world, input, random, state, null, BlockEvent.none());
    }

    public BlockTickContext(
            BlockKey target,
            BlockPos pos,
            BlockSnapshot self,
            WorldSnapshot world,
            TickInput input,
            RuleRandom random,
            StateView state,
            BlockKey changedBlock
    ) {
        this(target, pos, self, world, input, random, state, changedBlock, BlockEvent.none());
    }

    public BlockTickContext {
        Objects.requireNonNull(target, "target");
        Objects.requireNonNull(pos, "pos");
        Objects.requireNonNull(self, "self");
        Objects.requireNonNull(world, "world");
        Objects.requireNonNull(input, "input");
        Objects.requireNonNull(random, "random");
        Objects.requireNonNull(state, "state");
        event = Objects.requireNonNull(event, "event");
    }
}
