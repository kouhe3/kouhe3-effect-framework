package io.github.kouhe3.effectframework.gametest;

import io.github.kouhe3.effectframework.api.BlockKey;
import io.github.kouhe3.effectframework.api.BlockRandomTickRule;
import io.github.kouhe3.effectframework.api.BlockTickContext;
import io.github.kouhe3.effectframework.api.Effect;
import io.github.kouhe3.effectframework.api.RuleResult;
import io.github.kouhe3.effectframework.api.StateCodecs;
import io.github.kouhe3.effectframework.api.StateKey;
import java.util.List;

public final class StatefulCounterRule implements BlockRandomTickRule {
    public static final StateKey<Integer> COUNTER = StateKey.of("example:counter", StateCodecs.INT);

    @Override
    public RuleResult apply(BlockTickContext context) {
        int count = context.state().getOrDefault(COUNTER, 0);
        BlockKey target = count == 0 ? BlockKey.of("minecraft:stone") : BlockKey.of("minecraft:diamond_block");
        return RuleResult.of(List.of(Effect.setBlock(context.pos().offset(1, 0, 0), target)))
                .withState(COUNTER, count + 1);
    }
}
