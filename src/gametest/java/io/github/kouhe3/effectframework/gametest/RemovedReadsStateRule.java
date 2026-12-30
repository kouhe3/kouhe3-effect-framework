package io.github.kouhe3.effectframework.gametest;

import io.github.kouhe3.effectframework.api.BlockKey;
import io.github.kouhe3.effectframework.api.BlockRemovedRule;
import io.github.kouhe3.effectframework.api.BlockTickContext;
import io.github.kouhe3.effectframework.api.Effect;
import io.github.kouhe3.effectframework.api.RuleResult;
import io.github.kouhe3.effectframework.api.StateCodecs;
import io.github.kouhe3.effectframework.api.StateKey;
import module java.base;

public final class RemovedReadsStateRule implements BlockRemovedRule {
    public static final StateKey<Integer> COUNTER = StateKey.of("example:removed_seen", StateCodecs.INT);

    @Override
    public RuleResult apply(BlockTickContext context) {
        BlockKey result = context.state().get(COUNTER).isPresent()
                ? BlockKey.of("minecraft:gold_block")
                : BlockKey.of("minecraft:stone");
        return RuleResult.of(List.of(Effect.setBlock(context.pos().offset(5, 0, 0), result)));
    }
}
