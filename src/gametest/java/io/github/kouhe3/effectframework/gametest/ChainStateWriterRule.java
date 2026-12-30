package io.github.kouhe3.effectframework.gametest;

import io.github.kouhe3.effectframework.api.BlockRandomTickRule;
import io.github.kouhe3.effectframework.api.BlockTickContext;
import io.github.kouhe3.effectframework.api.RuleResult;

public final class ChainStateWriterRule implements BlockRandomTickRule {
    @Override
    public RuleResult apply(BlockTickContext context) {
        return RuleResult.empty().withState(ChainStateKeys.CHAIN_VALUE, 7);
    }
}
