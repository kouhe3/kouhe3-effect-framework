package io.github.kouhe3.effectframework.gametest;

import io.github.kouhe3.effectframework.api.BlockKey;
import io.github.kouhe3.effectframework.api.BlockRandomTickRule;
import io.github.kouhe3.effectframework.api.BlockTickContext;
import io.github.kouhe3.effectframework.api.Effect;
import io.github.kouhe3.effectframework.api.RuleResult;
import io.github.kouhe3.effectframework.api.StateCodecs;
import io.github.kouhe3.effectframework.api.StateKey;
import java.util.List;

public final class StatefulClearRule implements BlockRandomTickRule {
    public static final StateKey<Integer> COUNTER = StateKey.of("example:clear_counter", StateCodecs.INT);

    @Override
    public RuleResult apply(BlockTickContext context) {
        int count = context.state().getOrDefault(COUNTER, 0);
        if (count == 0) {
            return RuleResult.of(List.of(
                    Effect.setBlock(context.pos().offset(1, 0, 0), BlockKey.of("minecraft:stone"))
            )).withState(COUNTER, 1);
        }
        return RuleResult.of(List.of(
                Effect.setBlock(context.pos().offset(1, 0, 0), BlockKey.of("minecraft:diamond_block")),
                Effect.clearState(COUNTER)
        ));
    }
}
