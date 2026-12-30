package io.github.kouhe3.effectframework.gametest;

import io.github.kouhe3.effectframework.api.BlockKey;
import io.github.kouhe3.effectframework.api.BlockRandomTickRule;
import io.github.kouhe3.effectframework.api.BlockTickContext;
import io.github.kouhe3.effectframework.api.Effect;
import io.github.kouhe3.effectframework.api.RuleResult;
import java.util.List;

public final class ChainStateReaderRule implements BlockRandomTickRule {
    @Override
    public RuleResult apply(BlockTickContext context) {
        int value = context.state().getOrDefault(ChainStateKeys.CHAIN_VALUE, -1);
        if (value != 7) {
            return RuleResult.empty();
        }
        return RuleResult.of(List.of(
                Effect.setBlock(context.pos().offset(1, 0, 0), BlockKey.of("minecraft:lapis_block"))
        ));
    }
}
