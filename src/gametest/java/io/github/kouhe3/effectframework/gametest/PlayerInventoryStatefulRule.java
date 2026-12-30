package io.github.kouhe3.effectframework.gametest;

import io.github.kouhe3.effectframework.api.BlockKey;
import io.github.kouhe3.effectframework.api.BlockTickContext;
import io.github.kouhe3.effectframework.api.ContainerChangedRule;
import io.github.kouhe3.effectframework.api.Effect;
import io.github.kouhe3.effectframework.api.RuleResult;
import io.github.kouhe3.effectframework.api.StateCodecs;
import io.github.kouhe3.effectframework.api.StateKey;
import module java.base;

public final class PlayerInventoryStatefulRule implements ContainerChangedRule {
    public static final StateKey<Integer> COUNTER =
            StateKey.of("example:player_inventory_counter", StateCodecs.INT);

    @Override
    public RuleResult apply(BlockTickContext context) {
        if (context.event().slotIndex() < 0 || context.event().actorId().isEmpty()) {
            return RuleResult.empty();
        }
        int next = context.state().getOrDefault(COUNTER, 0) + 1;
        BlockKey block = switch (next) {
            case 1 -> BlockKey.of("minecraft:stone");
            case 2 -> BlockKey.of("minecraft:diamond_block");
            default -> BlockKey.of("minecraft:gold_block");
        };
        return RuleResult.of(List.of(
                Effect.setBlock(context.pos().offset(1, 0, 0), block)
        )).withState(COUNTER, next);
    }
}
