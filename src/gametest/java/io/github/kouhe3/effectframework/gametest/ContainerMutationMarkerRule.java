package io.github.kouhe3.effectframework.gametest;

import io.github.kouhe3.effectframework.api.BlockKey;
import io.github.kouhe3.effectframework.api.BlockTickContext;
import io.github.kouhe3.effectframework.api.ContainerChangedRule;
import io.github.kouhe3.effectframework.api.Effect;
import io.github.kouhe3.effectframework.api.RuleResult;
import io.github.kouhe3.effectframework.api.StateCodecs;
import io.github.kouhe3.effectframework.api.StateKey;
import module java.base;

public final class ContainerMutationMarkerRule implements ContainerChangedRule {
    public static final StateKey<Integer> EVENTS =
            StateKey.of("example:container_mutation_events", StateCodecs.INT);

    @Override
    public RuleResult apply(BlockTickContext context) {
        if (context.event().slotIndex() < 0) {
            return RuleResult.empty();
        }
        int next = context.state().getOrDefault(EVENTS, 0) + 1;
        boolean clearedOrRemoved = context.event().afterItem().isEmpty();
        Effect effect = clearedOrRemoved
                ? Effect.setBlock(context.pos().offset(3, 0, 0), BlockKey.of("minecraft:emerald_block"))
                : Effect.setBlock(context.pos().offset(2, 0, 0), BlockKey.of("minecraft:gold_block"));
        return RuleResult.of(List.of(effect)).withState(EVENTS, next);
    }
}
